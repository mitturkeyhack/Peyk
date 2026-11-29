package com.erkam.peyk.data

import com.erkam.peyk.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.add
import kotlinx.serialization.builtins.ListSerializer
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.hours

object Backend {
    val client: SupabaseClient by lazy {
        createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) {
            install(Auth) {
                scheme = "peyk"
                host = "login"
            }
            install(Postgrest)
            install(Realtime)
            install(Storage)
            install(Functions)
        }
    }

    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    val myId: String? get() = client.auth.currentUserOrNull()?.id
}

/** Bütün veri işlemleri burada. */
object Repo {
    private val db get() = Backend.client.postgrest
    private val storage get() = Backend.client.storage

    // ---------- Profiller ----------
    private val _profiles = MutableStateFlow<Map<String, Profile>>(emptyMap())
    val profiles: StateFlow<Map<String, Profile>> = _profiles.asStateFlow()

    fun cacheProfiles(list: List<Profile>) {
        if (list.isEmpty()) return
        _profiles.value = _profiles.value + list.associateBy { it.id }
    }

    suspend fun me(): Profile? = meResult().getOrNull()

    /** Başarısızlık (internet yok) ile "profil yok" ayrımı yapılabilsin diye Result döner. */
    suspend fun meResult(): Result<Profile?> {
        val id = Backend.myId ?: return Result.success(null)
        return runCatching {
            db.from("profiles").select { filter { eq("id", id) } }.decodeSingleOrNull<Profile>()
        }.onSuccess { it?.let { p -> cacheProfiles(listOf(p)) } }
    }

    suspend fun profile(id: String): Profile? {
        _profiles.value[id]?.let { return it }
        return runCatching {
            db.from("profiles").select { filter { eq("id", id) } }.decodeSingle<Profile>()
        }.getOrNull()?.also { cacheProfiles(listOf(it)) }
    }

    suspend fun loadProfiles(ids: Collection<String>) {
        val missing = ids.filter { it !in _profiles.value }
        if (missing.isEmpty()) return
        runCatching {
            db.from("profiles").select { filter { isIn("id", missing) } }.decodeList<Profile>()
        }.getOrNull()?.let { cacheProfiles(it) }
    }

    suspend fun updateMe(displayName: String? = null, username: String? = null, about: String? = null, avatarPath: String? = null, readReceipts: String? = null) {
        val id = Backend.myId ?: return
        db.from("profiles").update({
            displayName?.let { set("display_name", it) }
            username?.let { set("username", it) }
            about?.let { set("about", it) }
            avatarPath?.let { set("avatar_path", it) }
            readReceipts?.let { set("read_receipts", it) }
        }) { filter { eq("id", id) } }
        me()
    }

    suspend fun touchLastSeen() {
        val id = Backend.myId ?: return
        runCatching {
            db.from("profiles").update({ set("last_seen", OffsetDateTime.now().toString()) }) { filter { eq("id", id) } }
        }
    }

    suspend fun usernameFree(name: String): Boolean = runCatching {
        db.from("profiles").select { filter { eq("username", name) } }.decodeList<Profile>()
            .none { it.id != Backend.myId }
    }.getOrDefault(false)

    suspend fun searchPeople(q: String): List<Profile> {
        val me = Backend.myId
        if (q.isBlank()) return emptyList()
        return runCatching {
            db.from("profiles").select {
                filter {
                    or {
                        ilike("username", "%${q.trim().lowercase()}%")
                        ilike("display_name", "%${q.trim()}%")
                    }
                }
                limit(30)
            }.decodeList<Profile>().filter { it.id != me && it.username != null }
        }.getOrDefault(emptyList()).also { cacheProfiles(it) }
    }

    suspend fun profileByUsername(u: String): Profile? = runCatching {
        db.from("profiles").select { filter { eq("username", u.lowercase()) } }.decodeSingleOrNull<Profile>()
    }.getOrNull()?.also { cacheProfiles(listOf(it)) }

    fun avatarUrl(path: String?): String? = path?.let { storage.from("avatars").publicUrl(it) }

    suspend fun uploadAvatar(bytes: ByteArray): String {
        val id = Backend.myId ?: error("giriş yok")
        val path = "$id/${UUID.randomUUID()}.jpg"
        storage.from("avatars").upload(path, bytes) { upsert = true }
        updateMe(avatarPath = path)
        return path
    }

    // ---------- Okundu bilgisi izinleri ----------
    suspend fun readAllowList(): Set<String> {
        val id = Backend.myId ?: return emptySet()
        return runCatching {
            db.from("read_receipt_allow").select { filter { eq("owner_id", id) } }
                .decodeList<JsonObject>().mapNotNull { it["allowed_id"]?.jsonPrimitive?.content }.toSet()
        }.getOrDefault(emptySet())
    }

    suspend fun setReadAllowed(other: String, allowed: Boolean) {
        val id = Backend.myId ?: return
        if (allowed) {
            db.from("read_receipt_allow").upsert(buildJsonObject { put("owner_id", id); put("allowed_id", other) })
        } else {
            db.from("read_receipt_allow").delete { filter { eq("owner_id", id); eq("allowed_id", other) } }
        }
    }

    // ---------- Sohbetler ----------
    val convCache = ConcurrentHashMap<String, ConversationRow>()

    private val convListSer = ListSerializer(ConversationRow.serializer())
    private fun inboxCacheName() = "inbox_${Backend.myId}.json"

    suspend fun conversations(): List<ConversationRow> =
        db.rpc("my_conversations").decodeList<ConversationRow>().also { list ->
            list.forEach { convCache[it.id] = it }
            LocalCache.write(inboxCacheName(), convListSer, list)
        }

    /** Son bilinen sohbet listesi (internet beklemeden göstermek için) */
    fun cachedConversations(): List<ConversationRow> {
        if (Backend.myId == null) return emptyList()
        return (LocalCache.read(inboxCacheName(), convListSer) ?: emptyList()).also { list ->
            list.forEach { convCache.putIfAbsent(it.id, it) }
        }
    }

    suspend fun openDirect(other: String): String =
        db.rpc("open_direct", buildJsonObject { put("other", other) }).data.trim('"')

    suspend fun createGroup(title: String, members: List<String>): String =
        db.rpc("create_group", buildJsonObject {
            put("group_title", title)
            putJsonArray("member_ids") { members.forEach { add(it) } }
        }).data.trim('"')

    suspend fun addMembers(conv: String, members: List<String>) {
        db.rpc("add_members", buildJsonObject {
            put("conv", conv)
            putJsonArray("member_ids") { members.forEach { add(it) } }
        })
    }

    suspend fun members(conv: String): List<MemberWithProfile> =
        db.from("conversation_members").select(
            io.github.jan.supabase.postgrest.query.Columns.raw("user_id, role, profiles(*)")
        ) { filter { eq("conversation_id", conv) } }
            .decodeList<MemberWithProfile>().also { list -> cacheProfiles(list.mapNotNull { it.profiles }) }

    suspend fun conversationInfo(conv: String): JsonObject? = runCatching {
        db.from("conversations").select { filter { eq("id", conv) } }.decodeSingle<JsonObject>()
    }.getOrNull()

    suspend fun setSecretMode(conv: String, on: Boolean) {
        db.from("conversations").update({ set("secret_mode", on) }) { filter { eq("id", conv) } }
    }

    suspend fun renameGroup(conv: String, title: String) {
        db.from("conversations").update({ set("title", title) }) { filter { eq("id", conv) } }
    }

    suspend fun setMuted(conv: String, untilIso: String?) {
        val id = Backend.myId ?: return
        db.from("conversation_members").update({ set("muted_until", untilIso) }) {
            filter { eq("conversation_id", conv); eq("user_id", id) }
        }
    }

    suspend fun setPinnedConversation(conv: String, pinned: Boolean) {
        val id = Backend.myId ?: return
        db.from("conversation_members").update({ set("pinned", pinned) }) {
            filter { eq("conversation_id", conv); eq("user_id", id) }
        }
    }

    suspend fun leave(conv: String) {
        val id = Backend.myId ?: return
        db.from("conversation_members").delete { filter { eq("conversation_id", conv); eq("user_id", id) } }
    }

    suspend fun markRead(conv: String) {
        runCatching { db.rpc("mark_read", buildJsonObject { put("conv", conv) }) }
    }

    suspend fun markAllRead() {
        runCatching { db.rpc("mark_all_read") }
    }

    suspend fun reads(conv: String): List<MemberRead> = runCatching {
        db.from("member_reads").select { filter { eq("conversation_id", conv) } }.decodeList<MemberRead>()
    }.getOrDefault(emptyList())

    // ---------- Mesajlar ----------
    private val msgListSer = ListSerializer(Message.serializer())
    private fun msgCacheName(conv: String) = "msgs_${Backend.myId}_$conv.json"

    fun cachedMessages(conv: String): List<Message> = LocalCache.read(msgCacheName(conv), msgListSer) ?: emptyList()

    fun cacheMessages(conv: String, list: List<Message>) {
        LocalCache.write(msgCacheName(conv), msgListSer, list.takeLast(60))
    }

    fun dropCachedMessages(conv: String) = LocalCache.remove(msgCacheName(conv))

    suspend fun messagesAfter(conv: String, after: String): List<Message> =
        db.from("messages").select {
            filter { eq("conversation_id", conv); gt("created_at", after) }
            order("created_at", Order.ASCENDING)
            limit(200)
        }.decodeList<Message>()

    suspend fun messages(conv: String, before: String? = null, limit: Long = 60): List<Message> =
        db.from("messages").select {
            filter {
                eq("conversation_id", conv)
                if (before != null) lt("created_at", before)
            }
            order("created_at", Order.DESCENDING)
            limit(limit)
        }.decodeList<Message>()

    suspend fun send(m: NewMessage): Message =
        db.from("messages").insert(m) { select() }.decodeSingle<Message>()

    suspend fun deleteForEveryone(id: String) {
        db.from("messages").delete { filter { eq("id", id) } }
    }

    suspend fun editMessage(id: String, body: String) {
        db.from("messages").update({
            set("body", body)
            set("edited_at", OffsetDateTime.now().toString())
        }) { filter { eq("id", id) } }
    }

    suspend fun setPinned(id: String, pinned: Boolean) {
        db.from("messages").update({ set("pinned", pinned) }) { filter { eq("id", id) } }
    }

    suspend fun messageById(id: String): Message? = runCatching {
        db.from("messages").select { filter { eq("id", id) } }.decodeSingle<Message>()
    }.getOrNull()

    // ---------- Medya ----------
    private val signedCache = ConcurrentHashMap<String, Pair<String, Long>>()

    suspend fun uploadMedia(conv: String, bytes: ByteArray, ext: String): String {
        val path = "$conv/${UUID.randomUUID()}.$ext"
        storage.from("media").upload(path, bytes) { upsert = false }
        return path
    }

    suspend fun mediaUrl(path: String): String? {
        val now = System.currentTimeMillis()
        signedCache[path]?.let { (url, exp) -> if (exp > now) return url }
        return runCatching { storage.from("media").createSignedUrl(path, 6.hours) }.getOrNull()?.also {
            signedCache[path] = it to now + 5 * 3600_000L
        }
    }

    // ---------- Anket ----------
    suspend fun createPoll(conv: String, question: String, options: List<String>): Message {
        val me = Backend.myId ?: error("giriş yok")
        val msg = send(NewMessage(id = UUID.randomUUID().toString(), conversationId = conv, senderId = me, kind = "poll", body = question))
        db.from("poll_options").insert(options.mapIndexed { i, label ->
            buildJsonObject { put("message_id", msg.id); put("label", label); put("position", i) }
        })
        return msg
    }

    suspend fun pollOptions(messageIds: List<String>): List<PollOption> = if (messageIds.isEmpty()) emptyList() else runCatching {
        db.from("poll_options").select { filter { isIn("message_id", messageIds) }; order("position", Order.ASCENDING) }.decodeList<PollOption>()
    }.getOrDefault(emptyList())

    suspend fun pollVotes(messageIds: List<String>): List<PollVote> = if (messageIds.isEmpty()) emptyList() else runCatching {
        db.from("poll_votes").select { filter { isIn("message_id", messageIds) } }.decodeList<PollVote>()
    }.getOrDefault(emptyList())

    suspend fun vote(messageId: String, optionId: String) {
        val me = Backend.myId ?: return
        db.from("poll_votes").upsert(PollVote(messageId, optionId, me))
    }

    // ---------- Kaydedilenler ----------
    suspend fun save(m: Message, senderName: String?) {
        val me = Backend.myId ?: return
        db.from("saved_messages").insert(
            SavedMessage(userId = me, sourceMessageId = m.id, senderName = senderName, kind = m.kind, body = m.body ?: m.transcript, mediaPath = m.mediaPath, originalAt = m.createdAt)
        )
    }

    suspend fun saved(): List<SavedMessage> {
        val me = Backend.myId ?: return emptyList()
        return db.from("saved_messages").select { filter { eq("user_id", me) }; order("created_at", Order.DESCENDING) }.decodeList()
    }

    suspend fun deleteSaved(id: String) {
        db.from("saved_messages").delete { filter { eq("id", id) } }
    }

    // ---------- Zamanlı ----------
    suspend fun schedule(conv: String, body: String, at: OffsetDateTime) {
        val me = Backend.myId ?: return
        db.from("scheduled_messages").insert(ScheduledMessage(conversationId = conv, senderId = me, body = body, sendAt = at.toString()))
    }

    suspend fun scheduled(): List<ScheduledMessage> {
        val me = Backend.myId ?: return emptyList()
        return db.from("scheduled_messages").select { filter { eq("sender_id", me) }; order("send_at", Order.ASCENDING) }.decodeList()
    }

    suspend fun deleteScheduled(id: String) {
        db.from("scheduled_messages").delete { filter { eq("id", id) } }
    }

    // ---------- Aramalar ----------
    suspend fun startCall(conv: String, video: Boolean, scheduledFor: OffsetDateTime? = null): Call {
        val me = Backend.myId ?: error("giriş yok")
        return db.from("calls").insert(buildJsonObject {
            put("conversation_id", conv)
            put("started_by", me)
            put("video", video)
            put("status", if (scheduledFor != null) "scheduled" else "ringing")
            if (scheduledFor != null) put("scheduled_for", scheduledFor.toString())
        }) { select() }.decodeSingle<Call>()
    }

    suspend fun updateCall(id: String, status: String) {
        db.from("calls").update({
            set("status", status)
            when (status) {
                "active" -> set("started_at", OffsetDateTime.now().toString())
                "ended", "missed", "declined" -> set("ended_at", OffsetDateTime.now().toString())
            }
        }) { filter { eq("id", id) } }
    }

    suspend fun call(id: String): Call? = runCatching {
        db.from("calls").select { filter { eq("id", id) } }.decodeSingle<Call>()
    }.getOrNull()

    suspend fun recentCalls(): List<Call> = runCatching {
        db.from("calls").select { order("created_at", Order.DESCENDING); limit(60) }.decodeList<Call>()
    }.getOrDefault(emptyList())

    suspend fun rsvps(callIds: List<String>): List<CallRsvp> = if (callIds.isEmpty()) emptyList() else runCatching {
        db.from("call_rsvps").select { filter { isIn("call_id", callIds) } }.decodeList<CallRsvp>()
    }.getOrDefault(emptyList())

    suspend fun rsvp(callId: String, going: Boolean) {
        val me = Backend.myId ?: return
        db.from("call_rsvps").upsert(CallRsvp(callId, me, going))
    }

    suspend fun callNotes(): Map<String, String> = runCatching {
        db.from("call_notes").select().decodeList<JsonObject>().mapNotNull { o ->
            val c = o["call_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            c to (o["note"]?.jsonPrimitive?.content ?: "")
        }.toMap()
    }.getOrDefault(emptyMap())

    suspend fun callToken(callId: String): Pair<String, String>? = runCatching {
        val res = Backend.client.functions.invoke("call-token", buildJsonObject { put("call_id", callId) })
        val obj = Backend.json.parseToJsonElement(res.bodyAsText()) as JsonObject
        val token = obj["token"]?.jsonPrimitive?.content ?: return null
        val url = obj["url"]?.jsonPrimitive?.content ?: BuildConfig.LIVEKIT_URL
        token to url
    }.getOrNull()

    // ---------- Yapay zekâ ----------
    suspend fun ai(action: String, args: Map<String, String> = emptyMap()): Result<String> = runCatching {
        val res = Backend.client.functions.invoke("ai", buildJsonObject {
            put("action", action)
            args.forEach { (k, v) -> put(k, v) }
        })
        val obj = Backend.json.parseToJsonElement(res.bodyAsText()) as JsonObject
        obj["error"]?.jsonPrimitive?.content?.let { error(it) }
        obj["text"]?.jsonPrimitive?.content ?: ""
    }

    // ---------- "Senin için" ----------
    private val digestCache = ConcurrentHashMap<String, DigestRow>()
    private val _digests = MutableStateFlow<Map<String, DigestRow>>(emptyMap())
    val digests: StateFlow<Map<String, DigestRow>> = _digests.asStateFlow()

    /** Sunucuda hazır duran özetleri çeker (yapay zekâ çağırmaz, hızlıdır). */
    suspend fun loadDigests() {
        val me = Backend.myId ?: return
        runCatching {
            db.from("digests").select { filter { eq("user_id", me) } }.decodeList<DigestRow>()
        }.onSuccess { list ->
            list.forEach { digestCache[it.conversationId] = it }
            _digests.value = digestCache.toMap()
        }
    }

    /** Özeti üretir ya da sunucudaki hazırını döndürür. since verilirse o andan sonrası özetlenir. */
    suspend fun digest(conv: String, since: String? = null): Result<Digest> =
        ai("digest", buildMap { put("conversation_id", conv); if (since != null) put("since", since) }).mapCatching { t ->
            Backend.json.decodeFromString(Digest.serializer(), t)
        }.onSuccess { d ->
            val c = convCache[conv]
            digestCache[conv] = DigestRow(conv, c?.lastMessageAt ?: OffsetDateTime.now().toString(), d.count, d)
            _digests.value = digestCache.toMap()
        }

    fun clearLocal() {
        convCache.clear(); digestCache.clear(); _digests.value = emptyMap(); _profiles.value = emptyMap()
        LocalCache.clearAll()
    }

    // ---------- Bildirim cihazı ----------
    suspend fun registerDevice(token: String) {
        val me = Backend.myId ?: return
        runCatching {
            db.from("devices").upsert(buildJsonObject {
                put("token", token); put("user_id", me); put("updated_at", OffsetDateTime.now().toString())
            })
        }
    }
}
