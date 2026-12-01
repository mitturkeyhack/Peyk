package com.erkam.peyk.ui.chat

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.erkam.peyk.PeykApp
import com.erkam.peyk.Prefs
import com.erkam.peyk.Reminder
import com.erkam.peyk.call.CallManager
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.MemberRead
import com.erkam.peyk.data.MemberWithProfile
import com.erkam.peyk.data.Message
import com.erkam.peyk.data.NewMessage
import com.erkam.peyk.data.PollOption
import com.erkam.peyk.data.PollVote
import com.erkam.peyk.data.Repo
import com.erkam.peyk.push.Notifier
import com.erkam.peyk.util.mimeOf
import com.erkam.peyk.util.readBytes
import com.erkam.peyk.util.readImageBytes
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.add
import java.io.File
import kotlinx.serialization.builtins.serializer
import java.time.OffsetDateTime
import java.util.UUID
import com.erkam.peyk.util.friendly

data class Pending(val msg: NewMessage, val secondsLeft: Int)

private val tickSer = kotlinx.serialization.builtins.MapSerializer(String.serializer(), String.serializer())

data class ChatInfo(
    val kind: String = "direct",
    val title: String = "",
    val avatarPath: String? = null,
    val secretMode: Boolean = false,
    val otherId: String? = null,
    val mutedUntil: String? = null,
) { val isGroup get() = kind == "group" }

@OptIn(kotlinx.coroutines.FlowPreview::class)
class ChatViewModel(val conv: String) : ViewModel() {
    private val _info = MutableStateFlow(ChatInfo())
    val info: StateFlow<ChatInfo> = _info.asStateFlow()
    private val _members = MutableStateFlow<List<MemberWithProfile>>(emptyList())
    val members: StateFlow<List<MemberWithProfile>> = _members.asStateFlow()
    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()
    private val _pending = MutableStateFlow<List<Pending>>(emptyList())
    val pending: StateFlow<List<Pending>> = _pending.asStateFlow()
    private val _reads = MutableStateFlow<Map<String, OffsetDateTime>>(emptyMap())
    val reads: StateFlow<Map<String, OffsetDateTime>> = _reads.asStateFlow()
    /** Kimin telefonuna hangi ana kadar mesaj ulaştı (çift gri tik) */
    private val _delivered = MutableStateFlow<Map<String, OffsetDateTime>>(emptyMap())
    val delivered: StateFlow<Map<String, OffsetDateTime>> = _delivered.asStateFlow()
    private val _options = MutableStateFlow<Map<String, List<PollOption>>>(emptyMap())
    val options: StateFlow<Map<String, List<PollOption>>> = _options.asStateFlow()
    private val _votes = MutableStateFlow<Map<String, List<PollVote>>>(emptyMap())
    val votes: StateFlow<Map<String, List<PollVote>>> = _votes.asStateFlow()
    private val _typing = MutableStateFlow<Set<String>>(emptySet())
    val typing: StateFlow<Set<String>> = _typing.asStateFlow()
    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy.asStateFlow()
    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()
    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private var endReached = false


    private var channel: RealtimeChannel? = null
    private val timers = mutableMapOf<String, Job>()
    private var lastTypingSent = 0L
    private val typingJobs = mutableMapOf<String, Job>()

    val me get() = Backend.myId ?: ""

    init {
        Repo.convCache[conv]?.let { c ->
            _info.value = ChatInfo(kind = c.kind, title = c.displayTitle, avatarPath = c.avatarPath, secretMode = c.secretMode, otherId = c.otherUser, mutedUntil = c.mutedUntil)
        }
        // Telefondaki son mesajları hemen göster (gizli sohbetler saklanmaz)
        if (Repo.convCache[conv]?.secretMode != true) {
            val cached = Repo.cachedMessages(conv)
            if (cached.isNotEmpty()) { _messages.value = cached; _loading.value = false }
            _delivered.value = loadTicks("dlv")
            _reads.value = loadTicks("read")
        }
        PeykApp.openConversation = conv
        viewModelScope.launch { load() }
        viewModelScope.launch { subscribe() }
        viewModelScope.launch { PeykApp.resync.collect { catchUp() } }
        // Değişen mesajları (en son 60) telefona yaz
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _messages.drop(1).debounce(800).collect { list ->
                if (_info.value.secretMode) Repo.dropCachedMessages(conv) else Repo.cacheMessages(conv, list)
            }
        }
    }

    private suspend fun load() = coroutineScope {
        // Üç iş aynı anda: bilgi + üyeler, mesajlar, okunma bilgisi
        val meta = async { runCatching { loadMeta() } }
        val reads = async { runCatching { refreshReads(); refreshDeliveries() } }
        val msgs = runCatching { Repo.messages(conv).reversed() }
        msgs.onSuccess { list ->
            _messages.update { cur ->
                val newest = list.lastOrNull()?.createdAt
                // Sorgudan sonra canlı gelenleri kaybetme
                val arrived = if (newest == null) emptyList() else cur.filter { it.createdAt != null && it.createdAt > newest && list.none { x -> x.id == it.id } }
                list + arrived
            }
            endReached = list.size < 60
        }.onFailure { if (_messages.value.isEmpty()) _toast.value = it.friendly("Sohbet yüklenemedi.") }
        _loading.value = false
        reads.await()
        if (msgs.isSuccess) Repo.markRead(conv)
        meta.await()
        runCatching { loadPolls(_messages.value) }
    }

    private suspend fun loadMeta() = coroutineScope {
        val objD = async { Repo.conversationInfo(conv) }
        val membersD = async { Repo.members(conv) }
        val obj = objD.await()
        val members = membersD.await()
        val kind = obj?.get("kind")?.jsonPrimitive?.content ?: _info.value.kind
        _members.value = members
        val other = members.firstOrNull { it.userId != me }
        _info.value = ChatInfo(
            kind = kind,
            title = if (kind == "group") obj?.get("title")?.jsonPrimitive?.content ?: "Grup" else other?.profiles?.name ?: "Peyk kullanıcısı",
            avatarPath = if (kind == "group") obj?.get("avatar_path")?.jsonPrimitive?.content?.takeIf { it != "null" } else other?.profiles?.avatarPath,
            secretMode = obj?.get("secret_mode")?.jsonPrimitive?.content == "true",
            otherId = if (kind == "direct") other?.userId else null,
            mutedUntil = Repo.convCache[conv]?.mutedUntil ?: _info.value.mutedUntil,
        )
    }

    /** Arka plandan dönünce / internet gelince: kaçan mesajları tamamla */
    private suspend fun catchUp() {
        val newest = _messages.value.lastOrNull()?.createdAt
        runCatching { if (newest == null) Repo.messages(conv).reversed() else Repo.messagesAfter(conv, newest) }
            .onSuccess { fresh ->
                if (fresh.isNotEmpty()) _messages.update { (it + fresh).distinctBy { m -> m.id }.sortedBy { m -> m.createdAt } }
                refreshReads()
                refreshDeliveries()
                if (PeykApp.foreground && PeykApp.openConversation == conv) Repo.markRead(conv)
            }
    }

    fun loadOlder() {
        if (endReached || _loading.value) return
        val first = _messages.value.firstOrNull()?.createdAt ?: return
        _loading.value = true
        viewModelScope.launch {
            runCatching { Repo.messages(conv, before = first).reversed() }.onSuccess { older ->
                if (older.size < 60) endReached = true
                _messages.update { (older + it).distinctBy { m -> m.id } }
                loadPolls(older)
            }
            _loading.value = false
        }
    }

    private suspend fun loadPolls(list: List<Message>) {
        val ids = list.filter { it.kind == "poll" }.map { it.id }
        if (ids.isEmpty()) return
        val opts = Repo.pollOptions(ids).groupBy { it.messageId }
        val votes = Repo.pollVotes(ids).groupBy { it.messageId }
        _options.update { it + opts }
        _votes.update { it + ids.associateWith { id -> votes[id] ?: emptyList() } }
    }

    // Tik bilgisi de telefonda saklanır: internetsiz açılışta tikler doğru görünsün
    private fun tickCache(kind: String) = "ticks_${kind}_${Backend.myId}_$conv.json"
    private fun loadTicks(kind: String): Map<String, OffsetDateTime> =
        (com.erkam.peyk.data.LocalCache.read(tickCache(kind), tickSer) ?: emptyMap())
            .mapNotNull { (k, v) -> runCatching { k to OffsetDateTime.parse(v) }.getOrNull() }.toMap()
    private fun saveTicks(kind: String, map: Map<String, OffsetDateTime>) {
        if (map.isNotEmpty() && !_info.value.secretMode) com.erkam.peyk.data.LocalCache.write(tickCache(kind), tickSer, map.mapValues { it.value.toString() })
    }

    private suspend fun refreshDeliveries() {
        val list = Repo.deliveries(conv)
        if (list.isEmpty()) return // internet yoksa eldekini koru
        _delivered.value = list.mapNotNull { d -> d.time?.let { d.userId to it } }.toMap()
        saveTicks("dlv", _delivered.value)
    }

    private suspend fun refreshReads() {
        val list = Repo.reads(conv)
        if (list.isEmpty() && _reads.value.isNotEmpty()) return
        _reads.value = list.mapNotNull { r -> r.time?.let { r.userId to it } }.toMap()
        saveTicks("read", _reads.value)
    }

    private suspend fun subscribe() {
        runCatching {
            val ch = Backend.client.channel("peyk-chat-$conv")
            channel = ch
            val msgFlow = ch.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "messages"
                filter("conversation_id", FilterOperator.EQ, conv)
            }
            val readFlow = ch.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "member_reads"
                filter("conversation_id", FilterOperator.EQ, conv)
            }
            val deliveryFlow = ch.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "member_deliveries"
                filter("conversation_id", FilterOperator.EQ, conv)
            }
            val voteFlow = ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "poll_votes" }
            val typingFlow = ch.broadcastFlow<JsonObject>(event = "typing")
            ch.subscribe()
            viewModelScope.launch {
                msgFlow.collect { a ->
                    when (a) {
                        is PostgresAction.Insert -> {
                            val m = a.decodeRecord<Message>()
                            _messages.update { (it.filterNot { x -> x.id == m.id } + m).sortedBy { x -> x.createdAt } }
                            if (m.kind == "poll") loadPolls(listOf(m))
                            if (m.senderId != me) {
                                m.senderId?.let { s -> _typing.update { it - s } }
                                if (PeykApp.foreground && PeykApp.openConversation == conv) Repo.markRead(conv)
                                else Repo.markDelivered(conv)
                            }
                        }
                        is PostgresAction.Update -> {
                            val m = a.decodeRecord<Message>()
                            _messages.update { list -> list.map { if (it.id == m.id) m else it } }
                        }
                        is PostgresAction.Delete -> {
                            val id = a.oldRecord["id"]?.jsonPrimitive?.content
                            if (id != null) _messages.update { list -> list.filterNot { it.id == id } }
                        }
                        else -> {}
                    }
                }
            }
            viewModelScope.launch { readFlow.collect { refreshReads() } }
            viewModelScope.launch { deliveryFlow.collect { refreshDeliveries() } }
            viewModelScope.launch {
                voteFlow.collect {
                    val ids = _messages.value.filter { it.kind == "poll" }.map { it.id }
                    if (ids.isNotEmpty()) {
                        val votes = Repo.pollVotes(ids).groupBy { it.messageId }
                        _votes.value = ids.associateWith { id -> votes[id] ?: emptyList() }
                    }
                }
            }
            viewModelScope.launch {
                typingFlow.collect { obj ->
                    val uid = obj["user"]?.jsonPrimitive?.content ?: return@collect
                    if (uid == me) return@collect
                    _typing.update { it + uid }
                    typingJobs[uid]?.cancel()
                    typingJobs[uid] = viewModelScope.launch { delay(4000); _typing.update { it - uid } }
                }
            }
        }
    }

    fun onTyping() {
        val now = System.currentTimeMillis()
        if (now - lastTypingSent < 2500) return
        lastTypingSent = now
        val ch = channel ?: return
        viewModelScope.launch { runCatching { ch.broadcast(event = "typing", message = buildJsonObject { put("user", me) }) } }
    }

    // ---------- Gönderme (geri al ile) ----------
    fun send(text: String, replyTo: String?, mentions: List<String>, silent: Boolean) {
        val body = text.trim()
        if (body.isEmpty()) return
        val m = NewMessage(
            id = UUID.randomUUID().toString(), conversationId = conv, senderId = me, kind = "text", body = body,
            replyTo = replyTo, mentions = mentions.distinct(), silentMention = silent && mentions.isNotEmpty()
        )
        queue(m) {
            if (body.contains("@asistan", ignoreCase = true)) askAssistant(body)
        }
    }

    private fun queue(m: NewMessage, after: suspend () -> Unit = {}) {
        val secs = Prefs.undoSeconds
        if (secs <= 0) {
            viewModelScope.launch { deliver(m); after() }
            return
        }
        _pending.update { it + Pending(m, secs) }
        timers[m.id] = viewModelScope.launch {
            for (left in secs - 1 downTo 0) {
                delay(1000)
                _pending.update { list -> list.map { if (it.msg.id == m.id) it.copy(secondsLeft = left) else it } }
            }
            _pending.update { list -> list.filterNot { it.msg.id == m.id } }
            timers.remove(m.id)
            deliver(m)
            after()
        }
    }

    private suspend fun deliver(m: NewMessage) {
        runCatching { Repo.send(m) }
            .onSuccess { sent -> _messages.update { (it.filterNot { x -> x.id == sent.id } + sent).sortedBy { x -> x.createdAt } } }
            .onFailure { _toast.value = it.friendly("Mesaj gönderilemedi.") }
    }

    /** Geri al: mesaj hiç gitmez; metni geri döndürür */
    fun undo(id: String): String? {
        timers.remove(id)?.cancel()
        val p = _pending.value.firstOrNull { it.msg.id == id }
        _pending.update { list -> list.filterNot { it.msg.id == id } }
        return p?.msg?.body
    }

    /** Ekran kapanırken bekleyenleri hemen gönder */
    fun flushPending() {
        val list = _pending.value
        _pending.value = emptyList()
        timers.values.forEach { it.cancel() }
        timers.clear()
        list.forEach { p -> PeykApp.appScope.launch { runCatching { Repo.send(p.msg) } } }
    }

    fun sendMedia(ctx: Context, uri: Uri) {
        viewModelScope.launch {
            _busy.value = "Yükleniyor…"
            runCatching {
                val mime = mimeOf(ctx, uri)
                val isVideo = mime.startsWith("video")
                val bytes = if (isVideo) readBytes(ctx, uri) else readImageBytes(ctx, uri)
                if (bytes.size > 50 * 1024 * 1024) error("Dosya 50 MB'tan büyük")
                val path = Repo.uploadMedia(conv, bytes, if (isVideo) "mp4" else "jpg")
                deliver(NewMessage(id = UUID.randomUUID().toString(), conversationId = conv, senderId = me, kind = if (isVideo) "video" else "image", mediaPath = path,
                    mediaMeta = buildJsonObject { put("mime", mime); put("size", bytes.size) }))
            }.onFailure { _toast.value = it.friendly("Gönderilemedi. Tekrar dene.") }
            _busy.value = null
        }
    }

    fun sendVoice(file: File, durationMs: Long, wave: List<Int>) {
        viewModelScope.launch {
            runCatching {
                val path = Repo.uploadMedia(conv, file.readBytes(), "m4a")
                file.delete()
                val sent = Repo.send(NewMessage(id = UUID.randomUUID().toString(), conversationId = conv, senderId = me, kind = "voice", mediaPath = path,
                    mediaMeta = buildJsonObject { put("duration_ms", durationMs); putJsonArray("wave") { wave.forEach { add(it) } } }))
                _messages.update { (it.filterNot { x -> x.id == sent.id } + sent).sortedBy { x -> x.createdAt } }
                if (Prefs.autoTranscribe) transcribe(sent.id, quiet = true)
            }.onFailure { _toast.value = it.friendly("Sesli mesaj gönderilemedi.") }
        }
    }

    fun transcribe(id: String, quiet: Boolean = false) {
        viewModelScope.launch {
            Repo.ai("transcribe", mapOf("message_id" to id))
                .onSuccess { t -> _messages.update { list -> list.map { if (it.id == id) it.copy(transcript = t) else it } } }
                .onFailure { if (!quiet) _toast.value = it.friendly("Yazıya çevrilemedi.") }
        }
    }

    fun askAssistant(prompt: String) {
        viewModelScope.launch {
            _busy.value = "Peyk Asistan düşünüyor…"
            Repo.ai("assistant", mapOf("conversation_id" to conv, "prompt" to prompt))
                .onFailure { _toast.value = it.friendly("Asistan şu an cevap veremedi.") }
            _busy.value = null
        }
    }

    fun createPoll(question: String, options: List<String>) {
        viewModelScope.launch {
            runCatching { Repo.createPoll(conv, question, options) }
                .onSuccess { m -> _messages.update { (it.filterNot { x -> x.id == m.id } + m).sortedBy { x -> x.createdAt } }; loadPolls(listOf(m)) }
                .onFailure { _toast.value = it.friendly("Anket oluşturulamadı.") }
        }
    }

    fun vote(msgId: String, optionId: String) {
        _votes.update { map ->
            val list = (map[msgId] ?: emptyList()).filterNot { it.userId == me } + PollVote(msgId, optionId, me)
            map + (msgId to list)
        }
        viewModelScope.launch { runCatching { Repo.vote(msgId, optionId) } }
    }

    fun deleteForEveryone(id: String) {
        _messages.update { list -> list.filterNot { it.id == id } }
        viewModelScope.launch { runCatching { Repo.deleteForEveryone(id) }.onFailure { _toast.value = it.friendly("Silinemedi.") } }
    }

    fun deleteForMe(id: String) { Prefs.hideForMe(id) }

    fun edit(id: String, body: String) {
        _messages.update { list -> list.map { if (it.id == id) it.copy(body = body, editedAt = OffsetDateTime.now().toString()) else it } }
        viewModelScope.launch { runCatching { Repo.editMessage(id, body) } }
    }

    fun pin(m: Message) {
        _messages.update { list -> list.map { if (it.id == m.id) it.copy(pinned = !m.pinned) else it } }
        viewModelScope.launch { runCatching { Repo.setPinned(m.id, !m.pinned) }.onFailure { _toast.value = "Sadece kendi mesajını sabitleyebilirsin" } }
    }

    fun save(m: Message, senderName: String?) {
        viewModelScope.launch { runCatching { Repo.save(m, senderName) }.onSuccess { _toast.value = "Kaydedilenlere eklendi" } }
    }

    fun remind(ctx: Context, m: Message, at: Long, senderName: String?) {
        val text = "${senderName ?: ""}: ${m.body ?: m.transcript ?: when (m.kind) { "voice" -> "Sesli mesaj"; "image" -> "Fotoğraf"; else -> "Mesaj" }}".trim(':', ' ')
        Notifier.scheduleReminder(ctx, Reminder(UUID.randomUUID().toString(), conv, text, at))
        _toast.value = "Hatırlatma kuruldu"
    }

    fun schedule(text: String, at: OffsetDateTime) {
        viewModelScope.launch {
            runCatching { Repo.schedule(conv, text.trim(), at) }
                .onSuccess { _toast.value = "Zamanlandı: ${com.erkam.peyk.ui.common.dayLabel(at)} ${com.erkam.peyk.ui.common.clock(at)}" }
                .onFailure { _toast.value = "Zamanlanamadı" }
        }
    }

    fun startCall(video: Boolean) = CallManager.start(conv, video, _info.value.title)

    fun setSecret(on: Boolean) {
        _info.update { it.copy(secretMode = on) }
        viewModelScope.launch { runCatching { Repo.setSecretMode(conv, on) }.onFailure { _toast.value = "Değiştirilemedi" } }
    }

    fun rename(title: String) {
        _info.update { it.copy(title = title) }
        viewModelScope.launch { runCatching { Repo.renameGroup(conv, title) } }
    }

    fun toggleMute() {
        val muted = _info.value.mutedUntil?.let { runCatching { OffsetDateTime.parse(it).isAfter(OffsetDateTime.now()) }.getOrNull() } == true
        val until = if (muted) null else OffsetDateTime.now().plusYears(1).toString()
        _info.update { it.copy(mutedUntil = until) }
        viewModelScope.launch { runCatching { Repo.setMuted(conv, until) } }
    }

    fun addMembers(ids: List<String>) {
        viewModelScope.launch {
            runCatching { Repo.addMembers(conv, ids); _members.value = Repo.members(conv) }
                .onFailure { _toast.value = "Sadece yöneticiler kişi ekleyebilir" }
        }
    }

    fun leave(done: () -> Unit) {
        viewModelScope.launch { runCatching { Repo.leave(conv) }; done() }
    }

    fun clearToast() { _toast.value = null }

    override fun onCleared() {
        if (PeykApp.openConversation == conv) PeykApp.openConversation = null
        flushPending()
        val ch = channel
        if (ch != null) PeykApp.appScope.launch { runCatching { ch.unsubscribe() } }
    }

    class Factory(private val conv: String) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = ChatViewModel(conv) as T
    }
}
