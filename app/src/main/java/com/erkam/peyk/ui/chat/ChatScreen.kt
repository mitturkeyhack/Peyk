package com.erkam.peyk.ui.chat

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.erkam.peyk.Prefs
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.MemberWithProfile
import com.erkam.peyk.data.Message
import com.erkam.peyk.data.PollOption
import com.erkam.peyk.data.PollVote
import com.erkam.peyk.data.Profile
import com.erkam.peyk.data.Repo
import com.erkam.peyk.ui.Nav
import com.erkam.peyk.ui.auth.peykFieldColors
import com.erkam.peyk.ui.common.Avatar
import com.erkam.peyk.ui.common.IconTile
import com.erkam.peyk.ui.common.PeykSwitch
import com.erkam.peyk.ui.common.PrimaryButton
import com.erkam.peyk.ui.common.SettingRow
import com.erkam.peyk.ui.common.TR
import com.erkam.peyk.ui.common.clock
import com.erkam.peyk.ui.common.dayLabel
import com.erkam.peyk.ui.common.durationText
import com.erkam.peyk.ui.common.lastSeenText
import com.erkam.peyk.ui.common.local
import com.erkam.peyk.ui.theme.Jakarta
import com.erkam.peyk.ui.theme.LocalPeyk
import com.erkam.peyk.util.VoicePlayer
import com.erkam.peyk.util.VoiceRecorder
import com.erkam.peyk.util.copyText
import com.erkam.peyk.util.openUrl
import com.erkam.peyk.util.toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Calendar
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.PhonelinkErase
import androidx.compose.material.icons.rounded.Shield

private val nameColorsLight = listOf(Color(0xFFB4580B), Color(0xFF0F7A4A), Color(0xFF8A1F44), Color(0xFF4B2C9B), Color(0xFF0B5568), Color(0xFF1E3A8A))
private val nameColorsDark = listOf(Color(0xFFF3A35B), Color(0xFF6FD9A4), Color(0xFFF09AB7), Color(0xFFBBA8F5), Color(0xFF7FCFE6), Color(0xFF9DB8FF))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(conv: String, nav: Nav) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val vm: ChatViewModel = viewModel(key = "chat-$conv", factory = ChatViewModel.Factory(conv))
    val info by vm.info.collectAsState()
    val members by vm.members.collectAsState()
    val messages by vm.messages.collectAsState()
    val pending by vm.pending.collectAsState()
    val reads by vm.reads.collectAsState()
    val delivered by vm.delivered.collectAsState()
    val options by vm.options.collectAsState()
    val votes by vm.votes.collectAsState()
    val typing by vm.typing.collectAsState()
    val busy by vm.busy.collectAsState()
    val toastMsg by vm.toast.collectAsState()
    val hidden by Prefs.hidden.collectAsState()
    val profiles by Repo.profiles.collectAsState()
    val me = vm.me
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf(TextFieldValue(Prefs.draft(conv))) }
    var replyTo by remember { mutableStateOf<Message?>(null) }
    var editing by remember { mutableStateOf<Message?>(null) }
    var selected by remember { mutableStateOf<Message?>(null) }
    val mentions = remember { mutableStateListOf<String>() }
    var silentMention by remember { mutableStateOf(true) }
    var showAttach by remember { mutableStateOf(false) }
    var showPoll by remember { mutableStateOf(false) }
    var showSchedule by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showSecretInfo by remember { mutableStateOf(false) }
    var seenFor by remember { mutableStateOf<Message?>(null) }

    LaunchedEffect(toastMsg) { toastMsg?.let { toast(ctx, it); vm.clearToast() } }
    LaunchedEffect(input.text) { Prefs.setDraft(conv, input.text) }

    // Gizli sohbette ekran görüntüsü engeli
    DisposableEffect(info.secretMode) {
        val w = (ctx as? Activity)?.window
        if (info.secretMode) w?.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else w?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    val memberMap = members.associateBy { it.userId }
    fun nameOf(id: String?): String = when {
        id == null -> "Peyk Asistan"
        id == me -> "Sen"
        else -> memberMap[id]?.profiles?.name ?: profiles[id]?.name ?: "Biri"
    }

    val visible = messages.filter { it.id !in hidden }
    val listState = rememberLazyListState()
    val atBottom by remember { derivedStateOf { listState.firstVisibleItemIndex <= 1 } }
    LaunchedEffect(visible.size, pending.size) { if (atBottom) listState.animateScrollToItem(0) }
    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last -> if (last >= listState.layoutInfo.totalItemsCount - 3) vm.loadOlder() }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.sendMedia(ctx, uri)
    }

    Column(Modifier.fillMaxSize().background(p.chatBg)) {
        // ---- Üst bar ----
        Row(
            Modifier.fillMaxWidth().background(p.surface).statusBarsPadding().padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { nav.back() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", tint = p.text)
            }
            Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { showInfo = true }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                val other = info.otherId?.let { profiles[it] }
                if (info.title.isBlank()) Box(Modifier.size(42.dp).clip(CircleShape).background(p.surface2))
                else Avatar(info.title, info.otherId ?: conv, info.avatarPath, size = 42.dp, online = other?.isOnline == true, secret = info.secretMode)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(info.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                    }
                    val sub = when {
                        typing.isNotEmpty() -> if (info.isGroup) typing.joinToString { nameOf(it).split(" ").first() } + " yazıyor…" else "yazıyor…"
                        info.isGroup -> members.filter { it.userId != me }.take(3).joinToString { it.profiles?.name?.split(" ")?.first() ?: "" } +
                            (if (members.size > 4) " ve ${members.size - 4} kişi" else "")
                        else -> lastSeenText(other?.lastSeen)
                    }
                    if (info.secretMode && typing.isEmpty()) {
                        // Gizli sohbette alt satır: süreyi söyler, dokununca bilgi kartı açılır
                        Text("Gizli sohbet · 24 saatte silinir", fontSize = 12.sp, color = p.teal, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { showSecretInfo = true })
                    } else Text(sub, fontSize = 12.sp, color = if (typing.isNotEmpty()) p.primary else p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (typing.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
            HeaderIcon(Icons.Rounded.Videocam, "Görüntülü arama") { vm.startCall(true) }
            Spacer(Modifier.width(8.dp))
            HeaderIcon(Icons.Rounded.Call, "Sesli arama") { vm.startCall(false) }
        }

        val pinned = visible.lastOrNull { it.pinned }
        if (pinned != null) {
            Row(Modifier.fillMaxWidth().background(p.surface).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PushPin, null, tint = p.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Sabitlenen mesaj", fontSize = 11.sp, color = p.primary, fontWeight = FontWeight.Bold)
                    Text(preview(pinned), fontSize = 13.sp, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // ---- Mesajlar ----
        Box(Modifier.weight(1f)) {
            val rows = remember(visible, pending) { buildRows(visible, pending.map { it.msg.id }) }
            LazyColumn(
                state = listState, reverseLayout = true, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(pending.reversed(), key = { "pend-" + it.msg.id }) { pd ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Column(
                            Modifier.widthIn(max = 300.dp).alpha(0.7f).clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp))
                                .background(p.bubbleOut).padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(pd.msg.body ?: "", color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
                            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Schedule, null, tint = Color(0xFFDCE4FB), modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${pd.secondsLeft} sn", color = Color(0xFFDCE4FB), fontSize = 11.sp)
                            }
                        }
                    }
                }
                items(rows.reversed(), key = { it.key }) { row ->
                    when (row) {
                        is Row_.Day -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(row.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(p.surface).padding(horizontal = 12.dp, vertical = 5.dp))
                        }
                        is Row_.Msg -> {
                            val m = row.m
                            val mine = m.senderId == me
                            val replied = m.replyTo?.let { id -> visible.firstOrNull { it.id == id } }
                            val readers = if (mine) reads.filter { (uid, t) -> uid != me && m.time?.let { !t.isBefore(it) } == true }.keys else emptySet()
                            // Çift gri tik: diğer herkesin telefonuna ulaştı (okuyan da almıştır)
                            // Üye listesi internetsiz gelmez: o zaman telefonda saklanan tik bilgisindeki kişiler
                            val others = (members.map { it.userId }.ifEmpty { delivered.keys.toList() }).filter { it != me }
                            // Bilgi henüz yüklenmediyse (ör. internetsiz açılış) eski davranış: çift tik
                            val unknown = others.isEmpty() || delivered.isEmpty()
                            val reached = mine && (unknown || others.all { uid ->
                                uid in readers || (delivered[uid]?.let { t -> m.time?.let { !t.isBefore(it) } } == true)
                            })
                            MessageBubble(
                                m = m, mine = mine, group = info.isGroup, showName = row.showName,
                                senderName = nameOf(m.senderId), senderColorSeed = m.senderId ?: "",
                                replied = replied, repliedName = replied?.let { nameOf(it.senderId) },
                                selected = selected?.id == m.id,
                                readByAll = mine && !info.isGroup && readers.isNotEmpty(),
                                delivered = reached,
                                seenCount = if (info.isGroup) readers.size else 0,
                                pollOptions = options[m.id] ?: emptyList(), pollVotes = votes[m.id] ?: emptyList(), me = me,
                                onVote = { vm.vote(m.id, it) },
                                onLong = { selected = m },
                                onTranscribe = { vm.transcribe(m.id) },
                                mentionNames = m.mentions.associateWith { nameOf(it) },
                            )
                        }
                    }
                }
            }
            if (busy != null) {
                Row(
                    Modifier.align(Alignment.TopCenter).padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).background(p.dark).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = p.gold, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(busy!!, color = Color.White, fontSize = 13.sp)
                }
            }
        }

        // ---- Geri al şeridi ----
        val last = pending.lastOrNull()
        AnimatedVisibility(last != null) {
            if (last != null) Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                Row(
                    Modifier.shadow(10.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Color(0xFF11151F))
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mesaj gönderildi", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(12.dp))
                    Row(
                        Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFF3C25B))
                            .clickable {
                                val text = vm.undo(last.msg.id)
                                if (text != null) input = TextFieldValue(text, TextRange(text.length))
                            }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, null, tint = Color(0xFF11151F), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Geri al · ${last.secondsLeft}", color = Color(0xFF11151F), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
            }
        }

        // ---- Bahsetme listesi ----
        val mentionQuery = mentionQueryOf(input)
        if (info.isGroup && mentionQuery != null) {
            val candidates = members.filter { it.userId != me }.filter { (it.profiles?.name ?: "").contains(mentionQuery, true) || (it.profiles?.username ?: "").contains(mentionQuery, true) }
            MentionPicker(
                candidates = candidates.take(5), silent = silentMention, onSilent = { silentMention = it },
                onPick = { mp ->
                    val name = mp.profiles?.name?.split(" ")?.first() ?: "kişi"
                    input = replaceMention(input, name)
                    mentions += mp.userId
                },
                onAll = {
                    input = replaceMention(input, "herkes")
                    mentions += members.map { it.userId }.filter { it != me }
                },
                onAssistant = { input = replaceMention(input, "asistan") }
            )
        }

        // ---- Yanıt / düzenleme çubuğu ----
        val bar = editing ?: replyTo
        if (bar != null) {
            Row(Modifier.fillMaxWidth().background(p.surface).padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(34.dp).clip(RoundedCornerShape(2.dp)).background(if (editing != null) p.gold else p.teal))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (editing != null) "Mesajı düzenle" else "${nameOf(bar.senderId)} kişisine yanıt", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (editing != null) p.gold else p.teal)
                    Text(preview(bar), fontSize = 13.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { if (editing != null) input = TextFieldValue(""); editing = null; replyTo = null }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Kapat", tint = p.muted)
                }
            }
        }

        Composer(
            value = input,
            onValue = { input = it; vm.onTyping(); if (it.text.isBlank()) mentions.clear() },
            onAttach = { showAttach = true },
            onSend = {
                // İnternet yokken mesaj gitmez; yazılan metin kutuda kalsın
                if (!com.erkam.peyk.util.isOnline(ctx)) { com.erkam.peyk.util.toast(ctx, com.erkam.peyk.util.NO_INTERNET); return@Composer }
                val text = input.text
                if (editing != null) { vm.edit(editing!!.id, text.trim()); editing = null }
                else vm.send(text, replyTo?.id, mentions.toList(), silentMention)
                input = TextFieldValue(""); replyTo = null; mentions.clear()
            },
            onSchedule = { if (input.text.isNotBlank()) showSchedule = true },
            onVoice = { f, d, w -> vm.sendVoice(f, d, w) },
        )
    }

    // ---- Mesaj işlemleri (turkuaz panel) ----
    selected?.let { m ->
        MessageActionsSheet(
            m = m, mine = m.senderId == me, isGroup = info.isGroup,
            onDismiss = { selected = null },
            onReply = { replyTo = m; selected = null },
            onCopy = { copyText(ctx, m.body ?: m.transcript ?: ""); selected = null },
            onEdit = { editing = m; input = TextFieldValue(m.body ?: "", TextRange((m.body ?: "").length)); selected = null },
            onPin = { vm.pin(m); selected = null },
            onRemind = { at -> vm.remind(ctx, m, at, nameOf(m.senderId)); selected = null },
            onSave = { vm.save(m, nameOf(m.senderId)); selected = null },
            onDeleteAll = { vm.deleteForEveryone(m.id); selected = null },
            onDeleteMe = { vm.deleteForMe(m.id); selected = null },
            onTranscribe = { vm.transcribe(m.id); selected = null },
            onSeen = { seenFor = m; selected = null },
        )
    }

    if (showAttach) AttachSheet(
        onDismiss = { showAttach = false },
        onMedia = { showAttach = false; photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
        onPoll = { showAttach = false; showPoll = true },
        onSchedule = { showAttach = false; if (input.text.isNotBlank()) showSchedule = true else toast(ctx, "Önce mesajı yaz, sonra zamanla") },
        onAssistant = { showAttach = false; input = TextFieldValue("@asistan " + input.text, TextRange(9 + input.text.length)) },
    )
    if (showPoll) PollDialog(onDismiss = { showPoll = false }) { q, opts -> vm.createPoll(q, opts); showPoll = false }
    if (showSchedule) ScheduleDialog(onDismiss = { showSchedule = false }) { at ->
        vm.schedule(input.text, at); input = TextFieldValue(""); showSchedule = false
    }
    seenFor?.let { m ->
        val readers = reads.filter { (uid, t) -> uid != me && m.time?.let { !t.isBefore(it) } == true }.keys
        AlertDialog(
            onDismissRequest = { seenFor = null }, containerColor = p.surface,
            title = { Text("Kimler gördü", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column {
                    if (readers.isEmpty()) Text("Henüz kimse görmedi ya da görenler okundu bilgisini kapatmış.", color = p.muted)
                    readers.forEach { uid ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(nameOf(uid), uid, memberMap[uid]?.profiles?.avatarPath, size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(nameOf(uid), fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Text(clock(reads[uid]), color = p.muted, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { seenFor = null }) { Text("Tamam", color = p.primary) } }
        )
    }
    if (showSecretInfo) SecretInfoSheet(onClose = { showSecretInfo = false }, onTurnOff = { vm.setSecret(false); showSecretInfo = false })
    if (showInfo) ChatInfoSheet(vm, info, members, onDismiss = { showInfo = false }, onLeft = { showInfo = false; nav.back() })
}

@Composable
private fun HeaderIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(p.surface2).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = p.text, modifier = Modifier.size(22.dp))
    }
}

sealed class Row_ {
    abstract val key: String
    data class Day(val label: String, override val key: String) : Row_()
    data class Msg(val m: Message, val showName: Boolean, override val key: String) : Row_()
}

private fun buildRows(list: List<Message>, pendingIds: List<String>): List<Row_> {
    val out = mutableListOf<Row_>()
    var lastDay: LocalDate? = null
    var lastSender: String? = "__"
    list.forEach { m ->
        val t = m.time
        val d = t?.local()?.toLocalDate()
        if (d != null && d != lastDay) { out += Row_.Day(dayLabel(t), "day-$d"); lastDay = d; lastSender = "__" }
        if (m.id !in pendingIds) out += Row_.Msg(m, showName = m.senderId != lastSender, key = m.id)
        lastSender = m.senderId
    }
    return out
}

fun preview(m: Message): String = when (m.kind) {
    "voice" -> "Sesli mesaj" + (m.transcript?.let { ": $it" } ?: "")
    "image" -> "Fotoğraf"
    "video" -> "Video"
    "poll" -> "Anket: ${m.body ?: ""}"
    else -> m.body ?: ""
}

private fun mentionQueryOf(v: TextFieldValue): String? {
    val cursor = v.selection.start
    if (cursor <= 0 || cursor > v.text.length) return null
    val before = v.text.substring(0, cursor)
    val at = before.lastIndexOf('@')
    if (at < 0) return null
    if (at > 0 && !before[at - 1].isWhitespace()) return null
    val q = before.substring(at + 1)
    if (q.contains(' ') || q.length > 20) return null
    return q
}

private fun replaceMention(v: TextFieldValue, name: String): TextFieldValue {
    val cursor = v.selection.start
    val before = v.text.substring(0, cursor)
    val at = before.lastIndexOf('@')
    val newText = v.text.substring(0, at) + "@$name " + v.text.substring(cursor)
    val pos = at + name.length + 2
    return TextFieldValue(newText, TextRange(pos))
}

// ---------------- Balon ----------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    m: Message, mine: Boolean, group: Boolean, showName: Boolean, senderName: String, senderColorSeed: String,
    replied: Message?, repliedName: String?, selected: Boolean, readByAll: Boolean, seenCount: Int, delivered: Boolean = true,
    pollOptions: List<PollOption>, pollVotes: List<PollVote>, me: String,
    onVote: (String) -> Unit, onLong: () -> Unit, onTranscribe: () -> Unit, mentionNames: Map<String, String>,
) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val assistant = m.kind == "assistant"
    val bg = when {
        selected -> p.teal
        assistant -> if (p.isDark) Color(0xFF1B2130) else Color(0xFF11151F)
        mine -> p.bubbleOut
        else -> p.bubbleIn
    }
    val onBg = if (mine || selected || assistant) Color.White else p.text
    val metaColor = if (mine || selected) Color(0xFFDCE4FB) else if (assistant) p.onDarkMuted else p.muted
    val shape = if (mine) RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
    val nameColors = if (p.isDark) nameColorsDark else nameColorsLight

    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = if (m.kind == "poll" || assistant) 320.dp else 300.dp)
                .then(if (selected) Modifier.shadow(8.dp, shape) else Modifier)
                .clip(shape).background(bg)
                .combinedClickable(onClick = {}, onLongClick = onLong)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (assistant) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = p.gold, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Peyk Asistan", color = Color(0xFFF3C25B), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(Modifier.height(4.dp))
            } else if (group && !mine && showName) {
                Text(senderName, color = nameColors[(senderColorSeed.hashCode() and 0x7fffffff) % nameColors.size], fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            if (replied != null) {
                Row(
                    Modifier.padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (mine || selected || assistant) Color.White.copy(alpha = 0.16f) else p.surface2).padding(8.dp)
                ) {
                    Column {
                        Text(repliedName ?: "", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (mine || selected) Color.White else p.teal)
                        Text(preview(replied), fontSize = 13.sp, color = onBg.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            when (m.kind) {
                "image" -> MediaImage(m.mediaPath)
                "video" -> VideoTile(m.mediaPath)
                "voice" -> VoiceContent(m, onBg, metaColor, mine || selected, onTranscribe)
                "poll" -> PollContent(m, pollOptions, pollVotes, me, onVote, onBg, metaColor, mine || selected)
                else -> {}
            }
            if (!m.body.isNullOrBlank() && m.kind != "poll") {
                Text(highlightMentions(m.body, if (mine || selected || assistant) Color(0xFFF3C25B) else p.primary), color = onBg, fontSize = 15.sp, lineHeight = 21.sp)
            }
            Row(Modifier.align(Alignment.End).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (m.silentMention && m.mentions.contains(me)) {
                    Icon(Icons.Rounded.NotificationsOff, "Sessiz bahsetme", tint = metaColor, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(3.dp))
                }
                if (m.pinned) { Icon(Icons.Rounded.PushPin, null, tint = metaColor, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(3.dp)) }
                if (m.editedAt != null) Text("düzenlendi · ", color = metaColor, fontSize = 11.sp)
                Text(clock(m.time), color = metaColor, fontSize = 11.sp)
                if (mine) {
                    Spacer(Modifier.width(3.dp))
                    if (group) {
                        if (seenCount > 0) Text("· Görüldü $seenCount", color = metaColor, fontSize = 11.sp)
                        else if (delivered) Icon(Icons.Rounded.DoneAll, "İletildi", tint = metaColor, modifier = Modifier.size(15.dp))
                        else Icon(Icons.Rounded.Done, "Gönderildi", tint = metaColor, modifier = Modifier.size(14.dp))
                    } else when {
                        // Tek tik: sunucuda. Çift gri: karşı telefona ulaştı. Çift mavi: okundu.
                        readByAll -> Icon(Icons.Rounded.DoneAll, "Okundu", tint = Color(0xFF9DE7FF), modifier = Modifier.size(15.dp))
                        delivered -> Icon(Icons.Rounded.DoneAll, "İletildi", tint = metaColor, modifier = Modifier.size(15.dp))
                        else -> Icon(Icons.Rounded.Done, "Gönderildi", tint = metaColor, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

private fun highlightMentions(text: String, color: Color) = buildAnnotatedString {
    val regex = Regex("@[\\p{L}0-9_.]+")
    var last = 0
    regex.findAll(text).forEach { r ->
        append(text.substring(last, r.range.first))
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(r.value) }
        last = r.range.last + 1
    }
    append(text.substring(last))
}

@Composable
private fun MediaImage(path: String?) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val url by produceState<String?>(null, path) { value = path?.let { Repo.mediaUrl(it) } }
    Box(
        Modifier.padding(vertical = 4.dp).widthIn(min = 180.dp, max = 270.dp).heightIn(min = 140.dp, max = 340.dp)
            .clip(RoundedCornerShape(14.dp)).background(p.surface2).clickable { url?.let { openUrl(ctx, it, "image/*") } },
        contentAlignment = Alignment.Center
    ) {
        if (url == null) CircularProgressIndicator(color = p.primary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        else AsyncImage(model = url, contentDescription = "Fotoğraf", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun VideoTile(path: String?) {
    val ctx = LocalContext.current
    val url by produceState<String?>(null, path) { value = path?.let { Repo.mediaUrl(it) } }
    Box(
        Modifier.padding(vertical = 4.dp).width(240.dp).height(150.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF0B0E14))
            .clickable { url?.let { openUrl(ctx, it, "video/*") } },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, "Videoyu oynat", tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Text("Video", color = Color.White, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
    }
}

@Composable
private fun VoiceContent(m: Message, onBg: Color, meta: Color, onColored: Boolean, onTranscribe: () -> Unit) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val play by VoicePlayer.state.collectAsState()
    val isMe = play.id == m.id
    val dur = m.mediaMeta?.get("duration_ms")?.jsonPrimitive?.longOrNull ?: 0L
    val wave = (m.mediaMeta?.get("wave") as? JsonArray)?.mapNotNull { it.jsonPrimitive.intOrNull } ?: List(28) { 3 + (it * 7 % 6) }
    val progress = if (isMe && play.duration > 0) play.position.toFloat() / play.duration else 0f
    Column(Modifier.width(250.dp).padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(if (onColored) Color.White else p.primary)
                    .clickable { scope.launch { Repo.mediaUrl(m.mediaPath ?: return@launch)?.let { VoicePlayer.toggle(m.id, it) } } },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (isMe && play.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Oynat", tint = if (onColored) p.primary else Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Row(Modifier.weight(1f).height(28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                wave.take(32).forEachIndexed { i, h ->
                    val done = i.toFloat() / wave.size.coerceAtLeast(1) < progress
                    Box(Modifier.width(3.dp).height((4 + h * 2.2).dp).clip(RoundedCornerShape(2.dp))
                        .background(if (onColored) (if (done) Color.White else Color.White.copy(alpha = 0.45f)) else (if (done) p.primary else p.primary.copy(alpha = 0.35f))))
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(durationText(if (isMe && play.position > 0) play.position else dur), color = meta, fontSize = 12.sp)
                if (isMe) Text("${play.speed}x".replace(".0x", "x"), color = if (onColored) Color.White else p.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                    modifier = Modifier.clickable { VoicePlayer.cycleSpeed() })
            }
        }
        if (!m.transcript.isNullOrBlank()) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (onColored) Color.White else p.primary)) { append("Yazıya çevrildi · ") }
                    append(m.transcript)
                },
                fontSize = 13.sp, lineHeight = 18.sp, color = onBg,
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (onColored) Color.White.copy(alpha = 0.16f) else p.surface2).padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun PollContent(m: Message, options: List<PollOption>, votes: List<PollVote>, me: String, onVote: (String) -> Unit, onBg: Color, meta: Color, onColored: Boolean) {
    val p = LocalPeyk.current
    val total = votes.size
    val myVote = votes.firstOrNull { it.userId == me }?.optionId
    Column(Modifier.width(270.dp).padding(vertical = 4.dp)) {
        Row {
            Text("ANKET", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = meta, modifier = Modifier.weight(1f))
            Text("$total oy", fontSize = 12.sp, color = meta)
        }
        Spacer(Modifier.height(4.dp))
        Text(m.body ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onBg)
        Spacer(Modifier.height(8.dp))
        options.forEach { o ->
            val count = votes.count { it.optionId == o.id }
            val frac = if (total == 0) 0f else count.toFloat() / total
            val mineOpt = myVote == o.id
            Box(
                Modifier.padding(bottom = 6.dp).fillMaxWidth().height(38.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (onColored) Color.White.copy(alpha = 0.14f) else p.surface2)
                    .then(if (mineOpt) Modifier.border(2.dp, if (onColored) Color.White else p.primary, RoundedCornerShape(10.dp)) else Modifier)
                    .clickable { onVote(o.id) }
            ) {
                Box(Modifier.fillMaxWidth(frac).height(38.dp).background(if (onColored) Color.White.copy(alpha = 0.22f) else p.primarySoft))
                Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(o.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = onBg, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(count.toString(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (onColored) Color.White else p.primary)
                }
            }
        }
    }
}

// ---------------- Yazma alanı ----------------

@Composable
private fun Composer(
    value: TextFieldValue, onValue: (TextFieldValue) -> Unit, onAttach: () -> Unit, onSend: () -> Unit,
    onSchedule: () -> Unit, onVoice: (java.io.File, Long, List<Int>) -> Unit,
) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val recorder = remember { VoiceRecorder(ctx) }
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val level by recorder.level.collectAsState()
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) recording = recorder.start() else toast(ctx, "Sesli mesaj için mikrofon izni gerekli")
    }
    LaunchedEffect(recording) { while (recording) { elapsed = recorder.elapsed(); delay(200) } }

    Row(
        Modifier.fillMaxWidth().background(p.surface).navigationBarsPadding().imePadding().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (recording) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(p.dangerSoft).clickable { recorder.cancel(); recording = false }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Delete, "Kaydı sil", tint = p.danger)
            }
            Spacer(Modifier.width(10.dp))
            Row(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(p.surface2).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size((8 + level * 8).dp).clip(CircleShape).background(p.danger))
                Spacer(Modifier.width(10.dp))
                Text("Kaydediliyor  ${durationText(elapsed)}", color = p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(p.primary).clickable {
                    val r = recorder.stop(); recording = false
                    if (r != null) onVoice(r.first, r.second, r.third)
                },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Rounded.Send, "Gönder", tint = Color.White) }
            return@Row
        }
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(p.surface2).clickable(onClick = onAttach), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, "Ekle", tint = p.text)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(p.surface2).padding(horizontal = 16.dp, vertical = 11.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.text.isEmpty()) Text("Mesaj yaz", color = p.muted, fontSize = 15.sp)
            BasicTextField(
                value = value, onValueChange = onValue, maxLines = 6,
                textStyle = TextStyle(color = p.text, fontSize = 15.sp, fontFamily = Jakarta, lineHeight = 20.sp),
                cursorBrush = SolidColor(p.primary),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Mesaj yaz" }
            )
        }
        Spacer(Modifier.width(8.dp))
        val hasText = value.text.isNotBlank()
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(p.primary)
                .combinedClickableCompat(
                    onClick = {
                        if (hasText) onSend()
                        else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) recording = recorder.start()
                        else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onLong = { if (hasText) onSchedule() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (hasText) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic, if (hasText) "Gönder (basılı tut: zamanla)" else "Sesli mesaj", tint = Color.White)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit, onLong: () -> Unit) = this.combinedClickable(onClick = onClick, onLongClick = onLong)

@Composable
private fun MentionPicker(
    candidates: List<MemberWithProfile>, silent: Boolean, onSilent: (Boolean) -> Unit,
    onPick: (MemberWithProfile) -> Unit, onAll: () -> Unit, onAssistant: () -> Unit,
) {
    val p = LocalPeyk.current
    Column(
        Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().shadow(16.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp)).background(p.surface).padding(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF11151F)).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTile(Icons.Rounded.NotificationsOff, p.gold, Color(0xFF11151F), size = 34.dp, iconSize = 19.dp, radius = 11.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Sessiz bahset", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Bildirim düşer ama telefonu çalmaz", color = Color(0xFFC9CEDA), fontSize = 12.sp)
            }
            PeykSwitch(silent, onSilent, "Sessiz bahset")
        }
        Text("KİMİ ETİKETLEYECEKSİN?", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 4.dp))
        candidates.forEach { c ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(c) }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(c.profiles?.name ?: "?", c.userId, c.profiles?.avatarPath, size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(c.profiles?.name ?: "", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.text)
                    c.profiles?.username?.let { Text("@$it", fontSize = 12.sp, color = p.muted) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onAll).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.Groups, Color(0xFF11151F), Color.White, size = 38.dp, iconSize = 19.dp, radius = 19.dp)
            Spacer(Modifier.width(12.dp))
            Text("Herkes", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.text)
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onAssistant).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.AutoAwesome, p.gold, Color(0xFF11151F), size = 38.dp, iconSize = 19.dp, radius = 19.dp)
            Spacer(Modifier.width(12.dp))
            Text("Peyk Asistan", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.text)
        }
    }
}

// ---------------- Paneller ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionsSheet(
    m: Message, mine: Boolean, isGroup: Boolean, onDismiss: () -> Unit, onReply: () -> Unit, onCopy: () -> Unit, onEdit: () -> Unit,
    onPin: () -> Unit, onRemind: (Long) -> Unit, onSave: () -> Unit, onDeleteAll: () -> Unit, onDeleteMe: () -> Unit,
    onTranscribe: () -> Unit, onSeen: () -> Unit,
) {
    val p = LocalPeyk.current
    var remindOpen by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), scrimColor = Color.Black.copy(alpha = 0.32f)) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTile(Icons.AutoMirrored.Rounded.Reply, "Yanıtla", Modifier.weight(1f), onReply)
                QuickTile(Icons.Rounded.ContentCopy, "Kopyala", Modifier.weight(1f), onCopy)
                if (mine && m.kind == "text") QuickTile(Icons.Rounded.Edit, "Düzenle", Modifier.weight(1f), onEdit)
                QuickTile(Icons.Rounded.PushPin, if (m.pinned) "Kaldır" else "Sabitle", Modifier.weight(1f), onPin)
            }
            Spacer(Modifier.height(8.dp))
            if (!remindOpen) {
                TealRow(Icons.Rounded.AlarmAdd, "Sonra hatırlat", "1 saat sonra · Akşam · Yarın sabah") { remindOpen = true }
            } else {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val now = System.currentTimeMillis()
                    fun at(day: Long, h: Int) = LocalDate.now().plusDays(day).atTime(LocalTime.of(h, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val evening = at(0, 20).let { if (it < now) at(1, 20) else it }
                    RemindChip("1 saat", Modifier.weight(1f)) { onRemind(now + 3600_000) }
                    RemindChip("Akşam 20:00", Modifier.weight(1f)) { onRemind(evening) }
                    RemindChip("Yarın 09:00", Modifier.weight(1f)) { onRemind(at(1, 9)) }
                }
            }
            TealRow(Icons.Rounded.Bookmark, "Kaydedilenlere ekle", "Sohbet silinse de sende kalır", onSave)
            if (m.kind == "voice" && m.transcript.isNullOrBlank()) TealRow(Icons.Rounded.Subtitles, "Yazıya çevir", "Peyk Asistan sesi yazıya döker", onTranscribe)
            if (mine && isGroup) TealRow(Icons.Rounded.Visibility, "Kimler gördü", null, onSeen)
            if (mine) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onDeleteAll).padding(horizontal = 6.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.DeleteOutline, p.dangerSoft, p.danger)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Herkesten sil", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.danger)
                        Text("İz bırakmaz, \"mesaj silindi\" yazısı çıkmaz", fontSize = 12.sp, color = p.muted)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onDeleteMe).padding(horizontal = 6.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.PersonOutline, p.surface2, p.muted)
                Spacer(Modifier.width(14.dp))
                Text("Sadece benden sil", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = p.text)
            }
        }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Column(
        modifier.height(72.dp).clip(RoundedCornerShape(18.dp)).background(p.tealSoft).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = p.onTealSoft, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.onTealSoft)
    }
}

@Composable
private fun TealRow(icon: ImageVector, title: String, sub: String?, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, p.tealSoft, p.teal)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.onTealSoft)
            if (sub != null) Text(sub, fontSize = 12.sp, color = p.muted)
        }
    }
}

@Composable
private fun RemindChip(text: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Box(modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(p.teal).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachSheet(onDismiss: () -> Unit, onMedia: () -> Unit, onPoll: () -> Unit, onSchedule: () -> Unit, onAssistant: () -> Unit) {
    val p = LocalPeyk.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.surface) {
        Column(Modifier.padding(bottom = 24.dp)) {
            SettingRow(Icons.Rounded.Image, p.primarySoft, p.primary, "Fotoğraf veya video", "Galeriden seç", onClick = onMedia, trailing = {})
            SettingRow(Icons.Rounded.Poll, p.tealSoft, p.teal, "Anket", "Grupça karar verin", onClick = onPoll, trailing = {})
            SettingRow(Icons.Rounded.Schedule, p.goldSoft, if (p.isDark) p.gold else Color(0xFF7A4B00), "Zamanlı mesaj", "Yazdığın mesajı ileri bir saate kur", onClick = onSchedule, trailing = {})
            SettingRow(Icons.Rounded.AutoAwesome, Color(0xFF11151F), p.gold, "Peyk Asistan", "Sohbette @asistan'a sor", onClick = onAssistant, trailing = {})
        }
    }
}

@Composable
private fun PollDialog(onDismiss: () -> Unit, onCreate: (String, List<String>) -> Unit) {
    val p = LocalPeyk.current
    var q by remember { mutableStateOf("") }
    val opts = remember { mutableStateListOf("", "") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surface,
        title = { Text("Anket oluştur", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, label = { Text("Soru") }, colors = peykFieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                opts.forEachIndexed { i, o ->
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(o, { opts[i] = it }, label = { Text("Seçenek ${i + 1}") }, singleLine = true, colors = peykFieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
                if (opts.size < 8) Text("+ Seçenek ekle", color = p.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp).clickable { opts.add("") })
            }
        },
        confirmButton = {
            val ready = q.isNotBlank() && opts.count { it.isNotBlank() } >= 2
            TextButton(enabled = ready, onClick = { onCreate(q.trim(), opts.filter { it.isNotBlank() }.map { it.trim() }) }) { Text("Gönder", color = if (ready) p.primary else p.muted, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç", color = p.muted) } }
    )
}

@Composable
fun ScheduleDialog(onDismiss: () -> Unit, onPick: (OffsetDateTime) -> Unit) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    fun at(day: Long, h: Int, mi: Int = 0) = LocalDate.now().plusDays(day).atTime(h, mi).atZone(ZoneId.systemDefault()).toOffsetDateTime()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surface,
        icon = { Icon(Icons.Rounded.Schedule, null, tint = p.primary) },
        title = { Text("Ne zaman gitsin?", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val now = OffsetDateTime.now()
                listOf(
                    "1 saat sonra" to now.plusHours(1),
                    "Bu akşam 20:00" to at(0, 20).let { if (it.isBefore(now)) at(1, 20) else it },
                    "Yarın sabah 09:00" to at(1, 9),
                ).forEach { (label, t) ->
                    Box(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp)).background(p.surface2).clickable { onPick(t) }.padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                        Text(label, fontWeight = FontWeight.SemiBold, color = p.text)
                    }
                }
                Box(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp)).background(p.primarySoft).clickable {
                    val c = Calendar.getInstance()
                    DatePickerDialog(ctx, { _, y, mo, d ->
                        TimePickerDialog(ctx, { _, h, mi ->
                            onPick(java.time.LocalDateTime.of(y, mo + 1, d, h, mi).atZone(ZoneId.systemDefault()).toOffsetDateTime())
                        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
                    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).apply { datePicker.minDate = System.currentTimeMillis() }.show()
                }.padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    Text("Tarih ve saat seç…", fontWeight = FontWeight.Bold, color = p.primary)
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç", color = p.muted) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatInfoSheet(vm: ChatViewModel, info: ChatInfo, members: List<MemberWithProfile>, onDismiss: () -> Unit, onLeft: () -> Unit) {
    val p = LocalPeyk.current
    val scope = rememberCoroutineScope()
    var renaming by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf(info.title) }
    var adding by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Profile>>(emptyList()) }
    LaunchedEffect(query) { if (query.length >= 2) { delay(300); found = Repo.searchPeople(query) } }
    val muted = info.mutedUntil?.let { runCatching { OffsetDateTime.parse(it).isAfter(OffsetDateTime.now()) }.getOrNull() } == true
    val iAmAdmin = members.firstOrNull { it.userId == vm.me }?.role == "admin"

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.bg, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 30.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(info.title, info.otherId ?: vm.conv, info.avatarPath, size = 88.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(info.title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = p.text)
                    if (info.isGroup) Text("${members.size} kişi", color = p.muted)
                    else members.firstOrNull { it.userId != vm.me }?.profiles?.let { pr ->
                        Text("@${pr.username ?: ""}", color = p.muted)
                        if (pr.about.isNotBlank()) Text(pr.about, color = p.text, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            item {
                com.erkam.peyk.ui.common.Card {
                    SettingRow(Icons.Rounded.NotificationsOff, p.goldSoft, if (p.isDark) p.gold else Color(0xFF7A4B00), "Sessize al", if (muted) "Bildirimler kapalı" else "Bildirimler açık",
                        trailing = { PeykSwitch(muted, { vm.toggleMute() }, "Sessize al") })
                    SettingRow(Icons.Rounded.Lock, Color(0xFF11151F), Color.White, "Gizli sohbet", "24 saatte silinir, ekran görüntüsü engellenir",
                        trailing = { PeykSwitch(info.secretMode, { vm.setSecret(it) }, "Gizli sohbet") })
                    if (info.isGroup && iAmAdmin) SettingRow(Icons.Rounded.Edit, p.primarySoft, p.primary, "Grup adını değiştir", onClick = { renaming = true })
                }
            }
            if (info.isGroup) {
                item { com.erkam.peyk.ui.common.SectionLabel("Üyeler") { if (iAmAdmin) Text("+ Ekle", color = p.primary, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { adding = !adding }) } }
                if (adding) item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        OutlinedTextField(query, { query = it }, label = { Text("Kullanıcı adı ara") }, singleLine = true, colors = peykFieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        found.filter { f -> members.none { it.userId == f.id } }.forEach { f ->
                            Row(Modifier.fillMaxWidth().clickable { vm.addMembers(listOf(f.id)); adding = false; query = "" }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(f.name, f.id, f.avatarPath, size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(f.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text("Ekle", color = p.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                items(members, key = { it.userId }) { mb ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(mb.profiles?.name ?: "?", mb.userId, mb.profiles?.avatarPath, size = 42.dp, online = mb.profiles?.isOnline == true)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (mb.userId == vm.me) "Sen" else mb.profiles?.name ?: "", fontWeight = FontWeight.SemiBold, color = p.text)
                            Text(lastSeenText(mb.profiles?.lastSeen), fontSize = 12.sp, color = p.muted)
                        }
                        if (mb.role == "admin") Text("Yönetici", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.teal,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(p.tealSoft).padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
                item {
                    Spacer(Modifier.height(12.dp))
                    Text("Gruptan çık", color = p.danger, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).clickable { vm.leave(onLeft) })
                }
            }
        }
    }
    if (renaming) AlertDialog(
        onDismissRequest = { renaming = false }, containerColor = p.surface,
        title = { Text("Grup adı", fontWeight = FontWeight.ExtraBold) },
        text = { OutlinedTextField(newTitle, { newTitle = it.take(50) }, singleLine = true, colors = peykFieldColors(), shape = RoundedCornerShape(14.dp)) },
        confirmButton = { TextButton(onClick = { vm.rename(newTitle.trim()); renaming = false }) { Text("Kaydet", color = p.primary, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { renaming = false }) { Text("Vazgeç", color = p.muted) } }
    )
}


/** Gizli sohbet bilgi kartı: "Gizli sohbet · 24 saatte silinir" yazısına dokununca açılır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SecretInfoSheet(onClose: () -> Unit, onTurnOff: () -> Unit) {
    val p = LocalPeyk.current
    ModalBottomSheet(onDismissRequest = onClose, containerColor = p.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(p.tealSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Shield, null, tint = p.teal, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text("Bu sohbet gizli", fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, color = p.text)
            Text("Sohbetteki herkes için aynı kurallar geçerli.", fontSize = 13.sp, color = p.muted)
            Spacer(Modifier.height(18.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surface2).padding(vertical = 4.dp)) {
                SecretRule(Icons.Rounded.Timer, "24 saatte silinir", "Her mesaj gönderildikten 24 saat sonra kaybolur")
                Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(p.line))
                SecretRule(Icons.Rounded.ScreenLockPortrait, "Ekran görüntüsü alınamaz", "Ekran kaydında da sohbet siyah görünür")
                Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(p.line))
                SecretRule(Icons.Rounded.PhonelinkErase, "Telefonda saklanmaz", "Mesajlar telefonun hafızasına yazılmaz")
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton("Anladım", onClick = onClose, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onTurnOff),
                contentAlignment = Alignment.Center
            ) { Text("Gizli sohbeti kapat", color = p.danger, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
    }
}

@Composable
private fun SecretRule(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    val p = LocalPeyk.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(p.tealSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = p.teal, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.text)
            Text(body, fontSize = 12.sp, color = p.muted)
        }
    }
}
