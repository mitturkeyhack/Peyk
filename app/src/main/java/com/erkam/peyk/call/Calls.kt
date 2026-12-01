package com.erkam.peyk.call

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.erkam.peyk.MainActivity
import com.erkam.peyk.PeykApp
import com.erkam.peyk.R
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.Call
import com.erkam.peyk.data.Repo
import com.erkam.peyk.push.Notifier
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.livekit.android.AudioOptions
import io.livekit.android.LiveKit
import io.livekit.android.LiveKitOverrides
import io.livekit.android.RoomOptions
import io.livekit.android.room.participant.AudioTrackPublishDefaults
import io.livekit.android.room.participant.ConnectionQuality
import io.livekit.android.room.participant.VideoTrackPublishDefaults
import io.livekit.android.room.track.LocalAudioTrackOptions
import io.livekit.android.room.track.LocalVideoTrackOptions
import io.livekit.android.room.track.VideoPreset169
import com.twilio.audioswitch.AudioDevice
import livekit.org.webrtc.RtpParameters
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.participant.Participant
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import io.livekit.android.room.track.screencapture.ScreenCaptureParams
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import com.erkam.peyk.util.friendly

data class CallParticipant(
    val id: String,
    val name: String,
    val video: VideoTrack?,
    val micOn: Boolean,
    val speaking: Boolean,
    val isLocal: Boolean,
)

data class CallUi(
    val call: Call,
    val title: String,
    val connected: Boolean = false,
    val error: String? = null,
    val micOn: Boolean = true,
    val cameraOn: Boolean = false,
    val speakerOn: Boolean = true,
    val sharing: Boolean = false,
    val participants: List<CallParticipant> = emptyList(),
    val startedAt: Long = System.currentTimeMillis(),
    val assistantMode: Boolean = false,
    val weak: Boolean = false,
)

data class IncomingCall(val call: Call, val title: String)

/** Gelen aramaları uygulama açıkken dinler. */
object CallWatcher {
    private var channel: RealtimeChannel? = null
    private val _incoming = MutableStateFlow<IncomingCall?>(null)
    val incoming: StateFlow<IncomingCall?> = _incoming.asStateFlow()

    fun start() {
        if (channel != null || Backend.myId == null) return
        PeykApp.appScope.launch {
            runCatching {
                val ch = Backend.client.channel("peyk-calls-${Backend.myId}")
                channel = ch
                val flow = ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "calls" }
                ch.subscribe()
                flow.collect { action ->
                    when (action) {
                        is PostgresAction.Insert -> handle(action.decodeRecord<Call>())
                        is PostgresAction.Update -> handle(action.decodeRecord<Call>())
                        else -> {}
                    }
                }
            }.onFailure { channel = null }
        }
    }

    fun stop() {
        val ch = channel ?: return
        channel = null
        PeykApp.appScope.launch { runCatching { ch.unsubscribe() } }
    }

    suspend fun handle(c: Call) {
        val me = Backend.myId ?: return
        // Kendi açtığım arama güncellendi (ör. karşı telefon çalmaya başladı)
        CallManager.onCallUpdated(c)
        if (c.status == "ringing" && c.startedBy != me) {
            val fresh = c.time?.isAfter(OffsetDateTime.now().minusSeconds(50)) ?: true
            if (!fresh || CallManager.state.value?.call?.id == c.id) return
            if (_incoming.value?.call?.id == c.id) return // aynı aramanın güncellemesi
            Repo.markCallRinging(c.id)
            val title = titleFor(c)
            _incoming.value = IncomingCall(c, title)
            if (!PeykApp.foreground) Notifier.incomingCall(PeykApp.instance, c.id, title, c.video, c.conversationId)
            // 45 sn içinde cevap yoksa cevapsız say
            PeykApp.appScope.launch {
                delay(45_000)
                if (_incoming.value?.call?.id == c.id) {
                    _incoming.value = null
                    Notifier.cancelCall(PeykApp.instance, c.id)
                    if (c.startedBy != null) runCatching { Repo.updateCall(c.id, "missed") }
                }
            }
        } else if (c.status != "ringing") {
            if (_incoming.value?.call?.id == c.id && c.status != "active") {
                _incoming.value = null
                Notifier.cancelCall(PeykApp.instance, c.id)
            }
            if (_incoming.value?.call?.id == c.id && c.status == "active" && CallManager.state.value?.call?.id != c.id) {
                // başka cihazdan / başka biri cevapladı; grup aramasında hâlâ katılabilir
            }
            val active = CallManager.state.value
            if (active?.call?.id == c.id && c.status == "assistant" && active.call.startedBy == me) {
                CallManager.enterAssistantMode()
                return
            }
            if (active?.call?.id == c.id && (c.status == "declined" || c.status == "missed")) {
                val conv = Repo.conversationInfo(c.conversationId)
                val isDirect = conv?.get("kind")?.toString()?.contains("direct") == true
                if (isDirect) CallManager.hangup(remote = true)
            }
        }
    }

    fun clearIncoming() { _incoming.value = null }

    fun showIncoming(callId: String) {
        PeykApp.appScope.launch {
            val c = Repo.call(callId) ?: return@launch
            if (c.status == "ringing" || (c.status == "active")) _incoming.value = IncomingCall(c, titleFor(c))
        }
    }

    suspend fun titleFor(c: Call): String {
        val info = Repo.conversationInfo(c.conversationId)
        val kind = info?.get("kind")?.toString()?.trim('"')
        return if (kind == "group") info["title"]?.toString()?.trim('"') ?: "Grup araması"
        else c.startedBy?.let { Repo.profile(it)?.name } ?: "Peyk"
    }
}

/** LiveKit odası ve arama durumu */
object CallManager {
    private val _state = MutableStateFlow<CallUi?>(null)
    val state: StateFlow<CallUi?> = _state.asStateFlow()
    var room: Room? = null
        private set
    private var eventsJob: Job? = null

    fun start(conversationId: String, video: Boolean, title: String) {
        PeykApp.appScope.launch {
            val call = runCatching { Repo.startCall(conversationId, video) }.getOrElse {
                _state.value = CallUi(Call(id = "", conversationId = conversationId, video = video), title, error = "Arama başlatılamadı")
                return@launch
            }
            join(call, title, outgoing = true)
        }
    }

    fun onCallUpdated(c: Call) {
        _state.update { s -> if (s != null && s.call.id == c.id) s.copy(call = c) else s }
    }

    fun answer(call: Call, title: String) {
        CallWatcher.clearIncoming()
        Notifier.cancelCall(PeykApp.instance, call.id)
        PeykApp.appScope.launch {
            runCatching { if (call.status == "ringing") Repo.updateCall(call.id, "active") }
            join(call, title, outgoing = false)
        }
    }

    /** Aranan kişi "Asistan karşılasın" dedi: arayan sesli not bırakır */
    fun enterAssistantMode() {
        val r = room
        room = null
        eventsJob?.cancel()
        PeykApp.appScope.launch { runCatching { r?.disconnect(); r?.release() } }
        _state.update { it?.copy(assistantMode = true, connected = false) }
    }

    fun assistantAnswer(call: Call) {
        CallWatcher.clearIncoming()
        Notifier.cancelCall(PeykApp.instance, call.id)
        PeykApp.appScope.launch { runCatching { Repo.updateCall(call.id, "assistant") } }
    }

    fun finishAssistantNote() {
        _state.value = null
        stopService(PeykApp.instance)
    }

    fun decline(call: Call) {
        CallWatcher.clearIncoming()
        Notifier.cancelCall(PeykApp.instance, call.id)
        PeykApp.appScope.launch { runCatching { Repo.updateCall(call.id, "declined") } }
    }

    private suspend fun join(call: Call, title: String, outgoing: Boolean) {
        _state.value = CallUi(call, title, cameraOn = call.video)
        if (outgoing) {
            // Canlı güncelleme kaçarsa diye: karşı telefon çaldı mı, birkaç saniyede bir bak
            PeykApp.appScope.launch {
                repeat(15) {
                    delay(3000)
                    val s = _state.value ?: return@launch
                    if (s.call.id != call.id || s.call.rangAt != null || s.participants.size > 1) return@launch
                    Repo.call(call.id)?.let { onCallUpdated(it) }
                }
            }
        }
        val creds = Repo.callToken(call.id)
        if (creds == null) {
            _state.update { it?.copy(error = "Aramalar henüz ayarlanmadı. LiveKit anahtarları eklenince çalışacak.") }
            if (outgoing) runCatching { Repo.updateCall(call.id, "ended") }
            return
        }
        val ctx = PeykApp.instance
        val r = LiveKit.create(appContext = ctx, options = roomOptions(), overrides = overrides())
        // Sesli aramada ahize, görüntülüde hoparlör. Kulaklık / Bluetooth varsa her zaman onlar.
        runCatching {
            r.audioSwitchHandler?.preferredDeviceList = listOf(
                AudioDevice.BluetoothHeadset::class.java,
                AudioDevice.WiredHeadset::class.java,
                if (call.video) AudioDevice.Speakerphone::class.java else AudioDevice.Earpiece::class.java,
                if (call.video) AudioDevice.Earpiece::class.java else AudioDevice.Speakerphone::class.java,
            )
        }
        _state.update { it?.copy(speakerOn = call.video) }
        room = r
        eventsJob?.cancel()
        eventsJob = PeykApp.appScope.launch {
            r.events.collect { e ->
                when (e) {
                    is RoomEvent.Disconnected -> { if (_state.value != null) hangup(remote = true) }
                    is RoomEvent.ConnectionQualityChanged -> {
                        if (e.participant == r.localParticipant) {
                            val weak = e.quality == ConnectionQuality.POOR || e.quality == ConnectionQuality.LOST
                            _state.update { it?.copy(weak = weak) }
                        }
                    }
                    is RoomEvent.ActiveSpeakersChanged, is RoomEvent.TrackSubscribed, is RoomEvent.TrackUnsubscribed,
                    is RoomEvent.TrackMuted, is RoomEvent.TrackUnmuted, is RoomEvent.TrackPublished, is RoomEvent.TrackUnpublished,
                    is RoomEvent.LocalTrackSubscribed, is RoomEvent.ParticipantConnected -> refresh()
                    is RoomEvent.Reconnecting -> _state.update { it?.copy(weak = true) }
                    is RoomEvent.Reconnected -> { _state.update { it?.copy(weak = false) }; refresh() }
                    is RoomEvent.ParticipantDisconnected -> {
                        refresh()
                        if (r.remoteParticipants.isEmpty() && _state.value?.connected == true) {
                            val conv = Repo.conversationInfo(call.conversationId)
                            if (conv?.get("kind")?.toString()?.contains("direct") == true) hangup()
                        }
                    }
                    else -> {}
                }
            }
        }
        runCatching {
            r.connect(creds.second, creds.first)
            r.localParticipant.setMicrophoneEnabled(true)
            // Kamera açılamazsa arama düşmesin, sesli devam etsin
            if (call.video) runCatching { r.localParticipant.setCameraEnabled(true) }
                .onFailure { _state.update { s -> s?.copy(cameraOn = false) } }
            _state.update { it?.copy(connected = true, startedAt = System.currentTimeMillis()) }
            startService(ctx, call.video)
            refresh()
        }.onFailure {
            _state.update { s -> s?.copy(error = it.friendly("Bağlanılamadı. Tekrar dene.")) }
        }
    }

    // Kalite ayarları: yankı/gürültü engelleme, 540p (mobil internette takılmadan akıcı), zayıf internette kendini ayarlayan görüntü
    private fun roomOptions() = RoomOptions(
        adaptiveStream = true,
        dynacast = true,
        audioTrackCaptureDefaults = LocalAudioTrackOptions(
            noiseSuppression = true, echoCancellation = true, autoGainControl = true,
            highPassFilter = true, typingNoiseDetection = true,
        ),
        videoTrackCaptureDefaults = LocalVideoTrackOptions(captureParams = VideoPreset169.H540.capture),
        // Konuşma için 48 kbps Opus; RED kayıp paketleri telafi eder. DTX kapalı: cümle başları kesilmesin.
        audioTrackPublishDefaults = AudioTrackPublishDefaults(audioBitrate = 48_000, dtx = false, red = true),
        videoTrackPublishDefaults = VideoTrackPublishDefaults(
            videoEncoding = VideoPreset169.H540.encoding,
            simulcast = true,
            videoCodec = "vp8",
            // İnternet zayıflayınca hem netlik hem akıcılık dengeli düşsün (sadece bulanıklaşmasın)
            degradationPreference = RtpParameters.DegradationPreference.BALANCED,
            simulcastLayers = listOf(VideoPreset169.H180, VideoPreset169.H360),
        ),
    )

    // Telefonun kendi (donanım) yankı ve gürültü engelleyicisi varsa onu kullan: Samsung gibi telefonlarda
    // yazılım engelleyicisinden çok daha temiz ses verir. Yoksa WebRTC'ninki devreye girer.
    private fun overrides() = LiveKitOverrides(
        audioOptions = AudioOptions(
            javaAudioDeviceModuleCustomizer = { b ->
                b.setUseHardwareAcousticEchoCanceler(runCatching { android.media.audiofx.AcousticEchoCanceler.isAvailable() }.getOrDefault(false))
                b.setUseHardwareNoiseSuppressor(runCatching { android.media.audiofx.NoiseSuppressor.isAvailable() }.getOrDefault(false))
            },
        ),
    )

    fun refresh() {
        val r = room ?: return
        val speakers = r.activeSpeakers.map { it.identity?.value }.toSet()
        val list = buildList {
            val lp = r.localParticipant
            add(lp.toUi(true, speakers))
            r.remoteParticipants.values.forEach { add(it.toUi(false, speakers)) }
        }
        _state.update { it?.copy(participants = list) }
    }

    private fun Participant.toUi(local: Boolean, speakers: Set<String?>): CallParticipant {
        val pubCam = getTrackPublication(Track.Source.CAMERA)
        val pubScreen = getTrackPublication(Track.Source.SCREEN_SHARE)
        val video = (pubScreen?.track as? VideoTrack)?.takeIf { pubScreen.muted.not() }
            ?: (pubCam?.track as? VideoTrack)?.takeIf { pubCam.muted.not() }
        val mic = getTrackPublication(Track.Source.MICROPHONE)
        return CallParticipant(
            id = identity?.value ?: sid.value,
            name = if (local) "Sen" else (name?.ifBlank { null } ?: identity?.value?.let { Repo.profiles.value[it]?.name } ?: "Katılımcı"),
            video = video,
            micOn = mic != null && !mic.muted,
            speaking = identity?.value in speakers,
            isLocal = local,
        )
    }

    fun toggleMic() {
        val r = room ?: return
        val on = !(_state.value?.micOn ?: true)
        PeykApp.appScope.launch { r.localParticipant.setMicrophoneEnabled(on); _state.update { it?.copy(micOn = on) }; refresh() }
    }

    fun toggleCamera() {
        val r = room ?: return
        val on = !(_state.value?.cameraOn ?: false)
        PeykApp.appScope.launch { r.localParticipant.setCameraEnabled(on); _state.update { it?.copy(cameraOn = on) }; refresh() }
    }

    fun flipCamera() {
        val track = room?.localParticipant?.getTrackPublication(Track.Source.CAMERA)?.track as? LocalVideoTrack ?: return
        runCatching { track.switchCamera() }
    }

    fun toggleSpeaker() {
        val r = room ?: return
        val on = !(_state.value?.speakerOn ?: true)
        runCatching {
            val handler = r.audioSwitchHandler
            val devices = handler?.availableAudioDevices ?: emptyList()
            val target = devices.firstOrNull { d ->
                val n = d.javaClass.simpleName.lowercase()
                if (on) "speaker" in n else ("earpiece" in n || "wired" in n || "bluetooth" in n)
            }
            if (target != null) handler?.selectDevice(target)
        }
        _state.update { it?.copy(speakerOn = on) }
    }

    fun startScreenShare(data: Intent) {
        val r = room ?: return
        PeykApp.appScope.launch {
            runCatching {
                r.localParticipant.setScreenShareEnabled(true, ScreenCaptureParams(data))
                _state.update { it?.copy(sharing = true) }
                refresh()
            }
        }
    }

    fun stopScreenShare() {
        val r = room ?: return
        PeykApp.appScope.launch {
            runCatching { r.localParticipant.setScreenShareEnabled(false) }
            _state.update { it?.copy(sharing = false) }
            refresh()
        }
    }

    fun hangup(remote: Boolean = false) {
        val s = _state.value
        _state.value = null
        eventsJob?.cancel()
        val r = room
        room = null
        PeykApp.appScope.launch {
            runCatching { r?.disconnect() }
            runCatching { r?.release() }
            if (!remote && s != null && s.call.id.isNotBlank()) {
                val others = s.participants.count { !it.isLocal }
                val status = if (!s.connected || (others == 0 && s.call.startedBy == Backend.myId && s.participants.size <= 1)) {
                    if (s.call.startedBy == Backend.myId) "missed" else "ended"
                } else "ended"
                runCatching { if (others == 0) Repo.updateCall(s.call.id, status) }
            }
        }
        stopService(PeykApp.instance)
    }

    fun dismissError() {
        if (_state.value?.error != null) hangup(remote = true)
    }

    private fun startService(c: Context, video: Boolean) {
        val mic = androidx.core.content.ContextCompat.checkSelfPermission(c, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!mic) return
        val cam = androidx.core.content.ContextCompat.checkSelfPermission(c, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val i = Intent(c, CallService::class.java).putExtra("video", video && cam)
        runCatching { c.startForegroundService(i) }
    }

    private fun stopService(c: Context) {
        runCatching { c.stopService(Intent(c, CallService::class.java)) }
    }
}

class CallService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val video = intent?.getBooleanExtra("video", false) ?: false
        val open = PendingIntent.getActivity(
            this, 99, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = NotificationCompat.Builder(this, PeykApp.CH_ONGOING)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF2D5BE3.toInt())
            .setContentTitle("Peyk araması sürüyor")
            .setContentText(CallManager.state.value?.title ?: "")
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        var types = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            if (video) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        }
        runCatching { ServiceCompat.startForeground(this, 4242, n, types) }
            .onFailure { runCatching { ServiceCompat.startForeground(this, 4242, n, 0) }.onFailure { stopSelf() } }
        return START_NOT_STICKY
    }
}
