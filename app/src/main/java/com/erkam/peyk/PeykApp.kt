package com.erkam.peyk

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.erkam.peyk.call.CallWatcher
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.Repo
import com.erkam.peyk.push.Push
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PeykApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        CrashReporter.install(this)
        Prefs.init(this)
        createChannels()
        Backend.client // erken başlat
        // İnternet geri gelince ekranlar kaçırdıklarını tamamlasın
        runCatching {
            getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                private var lost = false
                override fun onLost(network: Network) { lost = true }
                override fun onAvailable(network: Network) { if (lost) { lost = false; requestResync() } }
            })
        }
        // Öne gelince / internet dönünce: bekleyen mesajlar bu telefona ulaştı say
        appScope.launch { resync.collect { Repo.markDelivered() } }
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            private var job: Job? = null
            private var started = false
            override fun onStart(owner: LifecycleOwner) {
                foreground = true
                if (started) requestResync() // arka plandan dönüş
                started = true
                job = appScope.launch {
                    while (isActive) {
                        if (Backend.myId != null) Repo.touchLastSeen()
                        delay(60_000)
                    }
                }
                CallWatcher.start()
                Push.refreshToken()
            }
            override fun onStop(owner: LifecycleOwner) {
                foreground = false
                job?.cancel()
            }
        })
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        val msg = NotificationChannel(CH_MESSAGES, "Mesajlar", NotificationManager.IMPORTANCE_HIGH)
        val silent = NotificationChannel(CH_SILENT, "Sessiz bahsetmeler", NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null); enableVibration(false)
        }
        val calls = NotificationChannel(CH_CALLS, "Gelen aramalar", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            enableVibration(true)
        }
        val reminders = NotificationChannel(CH_REMINDERS, "Hatırlatmalar", NotificationManager.IMPORTANCE_DEFAULT)
        val ongoing = NotificationChannel(CH_ONGOING, "Süren arama", NotificationManager.IMPORTANCE_LOW)
        nm.createNotificationChannels(listOf(msg, silent, calls, reminders, ongoing))
    }

    companion object {
        lateinit var instance: PeykApp
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        @Volatile var foreground = false
        @Volatile var openConversation: String? = null
        private val _resync = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        /** Uygulama öne gelince ya da internet geri gelince tetiklenir */
        val resync: SharedFlow<Unit> = _resync
        fun requestResync() { _resync.tryEmit(Unit) }
        const val CH_MESSAGES = "peyk_mesaj"
        const val CH_SILENT = "peyk_sessiz"
        const val CH_CALLS = "peyk_arama"
        const val CH_REMINDERS = "peyk_hatirlat"
        const val CH_ONGOING = "peyk_suren"
    }
}

/** Telefonda saklanan küçük ayarlar */
object Prefs {
    private lateinit var sp: SharedPreferences
    private val _theme = MutableStateFlow("system")
    val theme: StateFlow<String> = _theme.asStateFlow()
    private val _hidden = MutableStateFlow<Set<String>>(emptySet())
    val hidden: StateFlow<Set<String>> = _hidden.asStateFlow()

    fun init(c: Context) {
        sp = c.getSharedPreferences("peyk", Context.MODE_PRIVATE)
        _theme.value = sp.getString("theme", "system") ?: "system"
        _hidden.value = sp.getStringSet("hidden", emptySet()) ?: emptySet()
    }

    /** Son giriş yapan kişinin kimliği: internetsiz açılışta oturum yenilenemezse bununla devam edilir */
    var lastUid: String?
        get() = if (::sp.isInitialized) sp.getString("last_uid", null) else null
        set(v) { if (::sp.isInitialized) { if (v == null) sp.edit().remove("last_uid").apply() else sp.edit().putString("last_uid", v).apply() } }

    /** Profil kurulumu bitti mi? (açılışta internet beklememek için hatırlanır) */
    fun profileReady(uid: String): Boolean = sp.getBoolean("ready_$uid", false)
    fun setProfileReady(uid: String, ready: Boolean) { sp.edit().putBoolean("ready_$uid", ready).apply() }

    fun setTheme(m: String) { _theme.value = m; sp.edit().putString("theme", m).apply() }

    fun hideForMe(id: String) {
        _hidden.value = _hidden.value + id
        sp.edit().putStringSet("hidden", _hidden.value).apply()
    }

    var autoTranscribe: Boolean
        get() = sp.getBoolean("auto_transcribe", true)
        set(v) { sp.edit().putBoolean("auto_transcribe", v).apply() }

    var autoDownload: Boolean
        get() = sp.getBoolean("auto_download", true)
        set(v) { sp.edit().putBoolean("auto_download", v).apply() }

    var undoSeconds: Int
        get() = sp.getInt("undo_seconds", 5)
        set(v) { sp.edit().putInt("undo_seconds", v).apply() }

    fun draft(conv: String): String = sp.getString("draft_$conv", "") ?: ""
    fun setDraft(conv: String, text: String) {
        if (text.isBlank()) sp.edit().remove("draft_$conv").apply() else sp.edit().putString("draft_$conv", text).apply()
    }

    /** Hatırlatmalar: id|konuşma|metin|zaman */
    fun reminders(): List<Reminder> = (sp.getStringSet("reminders", emptySet()) ?: emptySet()).mapNotNull { Reminder.parse(it) }.sortedBy { it.at }
    fun addReminder(r: Reminder) { sp.edit().putStringSet("reminders", (sp.getStringSet("reminders", emptySet()) ?: emptySet()) + r.encode()).apply() }
    fun removeReminder(id: String) {
        val set = (sp.getStringSet("reminders", emptySet()) ?: emptySet()).filterNot { it.startsWith("$id|") }.toSet()
        sp.edit().putStringSet("reminders", set).apply()
    }
}

data class Reminder(val id: String, val conversationId: String, val text: String, val at: Long) {
    fun encode() = listOf(id, conversationId, text.replace("|", " "), at.toString()).joinToString("|")
    companion object {
        fun parse(s: String): Reminder? {
            val p = s.split("|")
            if (p.size < 4) return null
            return Reminder(p[0], p[1], p[2], p[3].toLongOrNull() ?: return null)
        }
    }
}
