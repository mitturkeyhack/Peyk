package com.erkam.peyk.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import java.time.OffsetDateTime

@Serializable
data class Profile(
    val id: String,
    val username: String? = null,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("avatar_path") val avatarPath: String? = null,
    val about: String = "",
    @SerialName("last_seen") val lastSeen: String? = null,
    @SerialName("read_receipts") val readReceipts: String = "all",
) {
    val name: String get() = displayName.ifBlank { username ?: "Peyk kullanıcısı" }
    val initials: String
        get() = name.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifBlank { "?" }
    val isOnline: Boolean
        get() = lastSeen?.let { runCatching { OffsetDateTime.parse(it).isAfter(OffsetDateTime.now().minusMinutes(2)) }.getOrNull() } ?: false
}

@Serializable
data class ConversationRow(
    val id: String,
    val kind: String,
    val title: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
    @SerialName("last_body") val lastBody: String? = null,
    @SerialName("last_kind") val lastKind: String? = null,
    @SerialName("last_sender") val lastSender: String? = null,
    @SerialName("last_sender_name") val lastSenderName: String? = null,
    val unread: Int = 0,
    @SerialName("other_user") val otherUser: String? = null,
    @SerialName("muted_until") val mutedUntil: String? = null,
    val pinned: Boolean = false,
    @SerialName("secret_mode") val secretMode: Boolean = false,
) {
    val isGroup get() = kind == "group"
    val displayTitle get() = title?.ifBlank { null } ?: if (isGroup) "Grup" else "Peyk kullanıcısı"
    val isMuted: Boolean
        get() = mutedUntil?.let { runCatching { OffsetDateTime.parse(it).isAfter(OffsetDateTime.now()) }.getOrNull() } ?: false
}

@Serializable
data class Message(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String? = null,
    val kind: String = "text",
    val body: String? = null,
    @SerialName("media_path") val mediaPath: String? = null,
    @SerialName("media_meta") val mediaMeta: JsonObject? = null,
    val transcript: String? = null,
    @SerialName("reply_to") val replyTo: String? = null,
    val mentions: List<String> = emptyList(),
    @SerialName("silent_mention") val silentMention: Boolean = false,
    val pinned: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("edited_at") val editedAt: String? = null,
) {
    val time: OffsetDateTime? get() = createdAt?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
}

@Serializable
data class NewMessage(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val kind: String = "text",
    val body: String? = null,
    @SerialName("media_path") val mediaPath: String? = null,
    @SerialName("media_meta") val mediaMeta: JsonObject? = null,
    @SerialName("reply_to") val replyTo: String? = null,
    val mentions: List<String> = emptyList(),
    @SerialName("silent_mention") val silentMention: Boolean = false,
)

@Serializable
data class MemberWithProfile(
    @SerialName("user_id") val userId: String,
    val role: String = "member",
    val profiles: Profile? = null,
)

@Serializable
data class MemberRead(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("last_read_at") val lastReadAt: String,
) {
    val time: OffsetDateTime? get() = runCatching { OffsetDateTime.parse(lastReadAt) }.getOrNull()
}

@Serializable
data class PollOption(
    val id: String,
    @SerialName("message_id") val messageId: String,
    val label: String,
    val position: Int = 0,
)

@Serializable
data class PollVote(
    @SerialName("message_id") val messageId: String,
    @SerialName("option_id") val optionId: String,
    @SerialName("user_id") val userId: String,
)

@Serializable
data class Call(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("started_by") val startedBy: String? = null,
    val video: Boolean = false,
    val status: String = "ringing",
    val room: String = "",
    @SerialName("scheduled_for") val scheduledFor: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
) {
    val time: OffsetDateTime? get() = createdAt?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
    val scheduledTime: OffsetDateTime? get() = scheduledFor?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
    val durationMinutes: Long?
        get() {
            val s = startedAt?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() } ?: return null
            val e = endedAt?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() } ?: return null
            return java.time.Duration.between(s, e).toMinutes()
        }
}

@Serializable
data class CallRsvp(
    @SerialName("call_id") val callId: String,
    @SerialName("user_id") val userId: String,
    val going: Boolean = true,
)

@Serializable
data class SavedMessage(
    val id: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("source_message_id") val sourceMessageId: String? = null,
    @SerialName("sender_name") val senderName: String? = null,
    val kind: String = "text",
    val body: String? = null,
    @SerialName("media_path") val mediaPath: String? = null,
    @SerialName("original_at") val originalAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class ScheduledMessage(
    val id: String? = null,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val kind: String = "text",
    val body: String? = null,
    @SerialName("send_at") val sendAt: String,
)

/** "Senin için" özeti: okunmamış mesajlardan bu kişiye düşenler */
@Serializable
data class DigestQuestion(
    val kim: String = "",
    val metin: String = "",
    val mid: String? = null,
)

@Serializable
data class Digest(
    val sorulan: List<DigestQuestion> = emptyList(),
    val karar: List<String> = emptyList(),
    val beklenen: List<String> = emptyList(),
    val ozet: String = "",
    val count: Int = 0,
) {
    /** Kişiye doğrudan düşen iş sayısı (soru + beklenen) */
    val forMe: Int get() = sorulan.size + beklenen.size
    val total: Int get() = sorulan.size + karar.size + beklenen.size
}

@Serializable
data class DigestRow(
    @SerialName("conversation_id") val conversationId: String,
    val upto: String,
    val unread: Int = 0,
    val data: Digest = Digest(),
)
