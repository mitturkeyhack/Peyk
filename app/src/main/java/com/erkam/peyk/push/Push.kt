package com.erkam.peyk.push

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.erkam.peyk.MainActivity
import com.erkam.peyk.PeykApp
import com.erkam.peyk.Prefs
import com.erkam.peyk.R
import com.erkam.peyk.Reminder
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.NewMessage
import com.erkam.peyk.data.Repo
import com.google.firebase.FirebaseApp
import io.github.jan.supabase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.TimeUnit

object Push {
    fun available(c: Context): Boolean = runCatching { FirebaseApp.getApps(c).isNotEmpty() }.getOrDefault(false)

    fun refreshToken() {
        val c = PeykApp.instance
        if (!available(c) || Backend.myId == null) return
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { t ->
                PeykApp.appScope.launch { Repo.registerDevice(t) }
            }
        }
    }
}

class PeykMessagingService : FirebaseMessagingService() {
    /** Uygulama kapalıyken de oturum yüklendikten sonra sunucuya "bu telefona ulaştı" de */
    private fun reached(block: suspend () -> Unit) {
        PeykApp.appScope.launch {
            runCatching {
                kotlinx.coroutines.withTimeout(15_000) { Backend.client.auth.awaitInitialization() }
                block()
            }
        }
    }

    override fun onNewToken(token: String) {
        PeykApp.appScope.launch { Repo.registerDevice(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val d = message.data
        when (d["type"]) {
            "call" -> {
                val callId = d["call_id"] ?: return
                Notifier.incomingCall(
                    this, callId = callId, title = d["title"] ?: "Peyk",
                    video = d["video"] == "true", conversationId = d["conversation_id"] ?: ""
                )
                reached { Repo.markCallRinging(callId) }
            }
            "call_end" -> Notifier.cancelCall(this, d["call_id"] ?: return)
            // Sessize alınmış sohbet: bildirim yok, sadece "iletildi" bilgisini gönder
            "sync" -> d["conversation_id"]?.let { conv -> reached { Repo.markDelivered(conv) } }
            else -> {
                val conv = d["conversation_id"] ?: return
                reached { Repo.markDelivered(conv) }
                if (PeykApp.foreground && PeykApp.openConversation == conv) return
                Notifier.message(
                    this, conversationId = conv, title = d["title"] ?: "Peyk", sender = d["sender"] ?: "",
                    body = d["body"] ?: "", silent = d["silent"] == "true"
                )
            }
        }
    }
}

object Notifier {
    private fun canPost(c: Context) =
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openIntent(c: Context, conv: String?, callId: String? = null, answer: Boolean = false): PendingIntent {
        val i = Intent(c, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            conv?.let { putExtra("conversation_id", it) }
            callId?.let { putExtra("call_id", it) }
            putExtra("answer", answer)
        }
        val code = (conv ?: callId ?: "x").hashCode() + if (answer) 1 else 0
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun message(c: Context, conversationId: String, title: String, sender: String, body: String, silent: Boolean) {
        if (!canPost(c)) return
        val id = conversationId.hashCode()
        val reply = RemoteInput.Builder("reply").setLabel("Yanıtla").build()
        val replyIntent = PendingIntent.getBroadcast(
            c, id, Intent(c, NotificationActionReceiver::class.java).setAction("reply").putExtra("conversation_id", conversationId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val readIntent = PendingIntent.getBroadcast(
            c, id + 7, Intent(c, NotificationActionReceiver::class.java).setAction("read").putExtra("conversation_id", conversationId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val style = NotificationCompat.MessagingStyle(Person.Builder().setName("Sen").build())
            .setConversationTitle(if (sender.isNotBlank() && sender != title) title else null)
            .setGroupConversation(sender.isNotBlank() && sender != title)
            .addMessage(body, System.currentTimeMillis(), Person.Builder().setName(sender.ifBlank { title }).build())
        val n = NotificationCompat.Builder(c, if (silent) PeykApp.CH_SILENT else PeykApp.CH_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF2D5BE3.toInt())
            .setStyle(style)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setSilent(silent)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(openIntent(c, conversationId))
            .addAction(NotificationCompat.Action.Builder(0, "Yanıtla", replyIntent).addRemoteInput(reply).build())
            .addAction(0, "Okundu", readIntent)
            .build()
        NotificationManagerCompat.from(c).notify(id, n)
    }

    fun incomingCall(c: Context, callId: String, title: String, video: Boolean, conversationId: String) {
        if (!canPost(c)) return
        val full = openIntent(c, conversationId, callId)
        val answer = openIntent(c, conversationId, callId, answer = true)
        val decline = PendingIntent.getBroadcast(
            c, callId.hashCode() + 3, Intent(c, NotificationActionReceiver::class.java).setAction("decline").putExtra("call_id", callId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val caller = Person.Builder().setName(title).setImportant(true).build()
        val n = NotificationCompat.Builder(c, PeykApp.CH_CALLS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF2D5BE3.toInt())
            .setContentTitle(title)
            .setContentText(if (video) "Görüntülü arama" else "Sesli arama")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setTimeoutAfter(45_000)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(caller, decline, answer))
            .build()
        NotificationManagerCompat.from(c).notify(callId.hashCode(), n)
    }

    fun cancelCall(c: Context, callId: String) = NotificationManagerCompat.from(c).cancel(callId.hashCode())

    fun reminder(c: Context, r: Reminder) {
        if (!canPost(c)) return
        val n = NotificationCompat.Builder(c, PeykApp.CH_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0B7A75.toInt())
            .setContentTitle("Hatırlatma")
            .setContentText(r.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.text))
            .setAutoCancel(true)
            .setContentIntent(openIntent(c, r.conversationId))
            .build()
        NotificationManagerCompat.from(c).notify(r.id.hashCode(), n)
    }

    fun scheduleReminder(c: Context, r: Reminder) {
        Prefs.addReminder(r)
        val delay = (r.at - System.currentTimeMillis()).coerceAtLeast(0)
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("id" to r.id))
            .build()
        WorkManager.getInstance(c).enqueue(req)
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.success()
        val r = Prefs.reminders().firstOrNull { it.id == id } ?: return Result.success()
        Notifier.reminder(applicationContext, r)
        Prefs.removeReminder(id)
        return Result.success()
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        PeykApp.appScope.launch {
            try {
                when (intent.action) {
                    "reply" -> {
                        val conv = intent.getStringExtra("conversation_id") ?: return@launch
                        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence("reply")?.toString() ?: return@launch
                        val me = Backend.myId ?: return@launch
                        Repo.send(NewMessage(id = UUID.randomUUID().toString(), conversationId = conv, senderId = me, body = text))
                        Repo.markRead(conv)
                        NotificationManagerCompat.from(context).cancel(conv.hashCode())
                    }
                    "read" -> {
                        val conv = intent.getStringExtra("conversation_id") ?: return@launch
                        Repo.markRead(conv)
                        NotificationManagerCompat.from(context).cancel(conv.hashCode())
                    }
                    "decline" -> {
                        val id = intent.getStringExtra("call_id") ?: return@launch
                        Repo.updateCall(id, "declined")
                        Notifier.cancelCall(context, id)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
