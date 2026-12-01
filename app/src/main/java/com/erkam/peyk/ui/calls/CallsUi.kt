package com.erkam.peyk.ui.calls

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.erkam.peyk.call.CallManager
import com.erkam.peyk.call.CallParticipant
import com.erkam.peyk.call.CallUi
import com.erkam.peyk.call.IncomingCall
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.Call
import com.erkam.peyk.data.CallRsvp
import com.erkam.peyk.data.ConversationRow
import com.erkam.peyk.data.Repo
import com.erkam.peyk.ui.Nav
import com.erkam.peyk.ui.chat.ScheduleDialog
import com.erkam.peyk.ui.common.Avatar
import com.erkam.peyk.ui.common.SectionLabel
import com.erkam.peyk.ui.common.SquareButton
import com.erkam.peyk.ui.common.clock
import com.erkam.peyk.ui.common.dayLabel
import com.erkam.peyk.ui.common.durationText
import com.erkam.peyk.ui.common.listTime
import com.erkam.peyk.ui.home.InboxViewModel
import com.erkam.peyk.ui.theme.LocalPeyk
import com.erkam.peyk.util.shareText
import com.erkam.peyk.util.toast
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.track.RemoteVideoTrack
import io.livekit.android.room.track.video.ViewVisibility
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.OffsetDateTime
import com.erkam.peyk.util.friendly

@Composable
fun CallsTab(nav: Nav, inbox: InboxViewModel) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val convs by inbox.list.collectAsState()
    val profiles by Repo.profiles.collectAsState()
    var calls by remember { mutableStateOf<List<Call>>(emptyList()) }
    var rsvps by remember { mutableStateOf<List<CallRsvp>>(emptyList()) }
    var notes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var pickFor by remember { mutableStateOf<String?>(null) } // "plan" | "audio" | "video"
    var planConv by remember { mutableStateOf<ConversationRow?>(null) }
    var reload by remember { mutableStateOf(0) }
    val me = Backend.myId

    LaunchedEffect(reload) {
        calls = Repo.recentCalls()
        rsvps = Repo.rsvps(calls.filter { it.status == "scheduled" }.map { it.id })
        notes = Repo.callNotes()
        Repo.loadProfiles(calls.mapNotNull { it.startedBy })
        loading = false
    }

    val convMap = convs.associateBy { it.id }
    val upcoming = calls.filter { it.status == "scheduled" && (it.scheduledTime?.isAfter(OffsetDateTime.now().minusHours(2)) ?: false) }
        .sortedBy { it.scheduledFor }
    val history = calls.filter { it.status != "scheduled" }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Aramalar", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp, color = p.text, modifier = Modifier.weight(1f))
                SquareButton(Icons.Rounded.Add, "Yeni arama", { pickFor = "video" })
            }
        }
        upcoming.forEach { c ->
            item(key = "up-" + c.id) {
                val conv = convMap[c.conversationId]
                val going = rsvps.filter { it.callId == c.id && it.going }
                val iGo = going.any { it.userId == me }
                Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.dark).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("PLANLI ARAMA", color = Color(0xFFF3C25B), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.7.sp, modifier = Modifier.weight(1f))
                        Text("${c.scheduledTime?.let { dayLabel(it) } ?: ""} · ${clock(c.scheduledTime)}", color = p.onDarkMuted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(conv?.displayTitle ?: "?", conv?.otherUser ?: c.conversationId, conv?.avatarPath, size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${conv?.displayTitle ?: "Sohbet"} · ${if (c.video) "Görüntülü" else "Sesli"}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${going.size} kişi katılacağını söyledi", color = Color(0xFFC9CEDA), fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val startable = c.scheduledTime?.isBefore(OffsetDateTime.now().plusMinutes(10)) == true
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(14.dp)).background(if (iGo && !startable) Color(0xFF1B2130) else p.primary)
                                .clickable {
                                    if (startable) CallManager.answer(c, conv?.displayTitle ?: "Arama")
                                    else scope.launch { Repo.rsvp(c.id, !iGo); reload++ }
                                },
                            contentAlignment = Alignment.Center
                        ) { Text(if (startable) "Aramaya katıl" else if (iGo) "Katılıyorum ✓" else "Katılacağım", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                        Row(
                            Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1B2130))
                                .border(1.dp, Color(0xFF2E3647), RoundedCornerShape(14.dp))
                                .clickable {
                                    shareText(ctx, "Peyk'te ${if (c.video) "görüntülü" else "sesli"} arama: ${conv?.displayTitle ?: ""}\n${c.scheduledTime?.let { dayLabel(it) }} ${clock(c.scheduledTime)}\nKatılmak için Peyk'te Aramalar sekmesini aç.")
                                },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Videocam, null, tint = Color(0xFFF3C25B), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Bağlantı paylaş", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton(Icons.Rounded.Schedule, "Arama planla", Modifier.weight(1f)) { pickFor = "plan" }
                BigButton(Icons.Rounded.Add, "Yeni arama", Modifier.weight(1f)) { pickFor = "video" }
            }
        }
        item { SectionLabel("Son aramalar") }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.primary) } }
        if (!loading && history.isEmpty()) item {
            Text("Henüz arama yok. Bir sohbetin üstündeki kamera ya da telefon simgesine dokun.", color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 28.dp))
        }
        items(history, key = { it.id }) { c ->
            val conv = convMap[c.conversationId]
            val outgoing = c.startedBy == me
            val missed = !outgoing && (c.status == "missed" || c.status == "assistant")
            val note = notes[c.id]
            Column(
                Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (note != null) p.surface else Color.Transparent).padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(conv?.displayTitle ?: "?", conv?.otherUser ?: c.conversationId, conv?.avatarPath, size = 46.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(conv?.displayTitle ?: "Sohbet", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (missed) p.danger else p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when { missed -> Icons.AutoMirrored.Rounded.CallMissed; outgoing -> Icons.AutoMirrored.Rounded.CallMade; else -> Icons.AutoMirrored.Rounded.CallReceived },
                                null, tint = when { missed -> p.danger; outgoing -> Color(0xFF1F8A55); else -> p.primary }, modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            val kind = if (c.video) "Görüntülü" else "Sesli"
                            val dur = c.durationMinutes?.let { " · ${if (it < 1) "<1" else it} dk" } ?: ""
                            val label = when {
                                missed -> "Cevapsız"
                                c.status == "declined" -> "Reddedildi"
                                outgoing -> "Giden"
                                else -> "Gelen"
                            }
                            Text("$label · $kind$dur · ${listTime(c.createdAt)}", fontSize = 13.sp, color = p.muted, maxLines = 1)
                        }
                    }
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (missed) p.primarySoft else Color.Transparent)
                            .clickable { CallManager.start(c.conversationId, c.video, conv?.displayTitle ?: "Arama") },
                        contentAlignment = Alignment.Center
                    ) { Icon(if (c.video) Icons.Rounded.Videocam else Icons.Rounded.Call, "Tekrar ara", tint = if (missed) p.primary else p.text, modifier = Modifier.size(21.dp)) }
                }
                if (note != null) {
                    Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.surface2).padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFB07A00), modifier = Modifier.size(15.dp).padding(top = 2.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Asistan not aldı: \"$note\"", fontSize = 13.sp, color = p.text, lineHeight = 18.sp)
                    }
                }
            }
        }
    }

    pickFor?.let { mode ->
        ConversationPicker(convs, title = if (mode == "plan") "Kimle arama planlansın?" else "Kimi arayalım?", onDismiss = { pickFor = null },
            onPick = { c, video ->
                pickFor = null
                if (mode == "plan") planConv = c.copy(kind = if (video) "video:${c.kind}" else c.kind)
                else CallManager.start(c.id, video, c.displayTitle)
            })
    }
    planConv?.let { c ->
        val video = c.kind.startsWith("video:")
        ScheduleDialog(onDismiss = { planConv = null }) { at ->
            planConv = null
            scope.launch {
                runCatching { val call = Repo.startCall(c.id, video, at); Repo.rsvp(call.id, true) }
                    .onSuccess { toast(ctx, "Arama planlandı"); reload++ }
                    .onFailure { toast(ctx, it.friendly("Planlanamadı.")) }
            }
        }
    }
}

@Composable
private fun BigButton(icon: ImageVector, text: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(p.surface).border(1.dp, p.line, RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = p.primary, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.text)
    }
}

@Composable
private fun ConversationPicker(convs: List<ConversationRow>, title: String, onDismiss: () -> Unit, onPick: (ConversationRow, Boolean) -> Unit) {
    val p = LocalPeyk.current
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surface,
        title = { Text(title, fontWeight = FontWeight.ExtraBold) },
        text = {
            LazyColumn(Modifier.height(380.dp)) {
                items(convs, key = { it.id }) { c ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(c.displayTitle, c.otherUser ?: c.id, c.avatarPath, size = 40.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(c.displayTitle, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { onPick(c, false) }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Call, "Sesli", tint = p.primary) }
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { onPick(c, true) }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Videocam, "Görüntülü", tint = p.primary) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat", color = p.muted) } }
    )
}

// ---------------- Süren arama ----------------

@Composable
fun CallScreen(s: CallUi) {
    if (s.assistantMode) { AssistantNoteView(s); return }
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    LaunchedEffect(Unit) {
        val need = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (s.call.video) add(Manifest.permission.CAMERA)
        }.filter { ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) permLauncher.launch(need.toTypedArray())
    }
    val shareLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK && r.data != null) CallManager.startScreenShare(r.data!!)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0E14)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val status = when {
                    s.error != null -> "Bağlantı yok"
                    !s.connected -> "Bağlanıyor…"
                    // Karşı telefon aramayı alınca "Çalıyor", o zamana kadar "Aranıyor"
                    s.participants.size <= 1 && s.call.startedBy == com.erkam.peyk.data.Backend.myId ->
                        if (s.call.rangAt != null) "Çalıyor…" else "Aranıyor…"
                    s.participants.size <= 1 -> "Bağlanıyor…"
                    else -> "${s.participants.size} kişi · ${durationText(now - s.startedAt)}"
                }
                Text(status, color = Color(0xFFA9B0C0), fontSize = 13.sp)
            }
            if (s.weak && s.connected && s.error == null) {
                Text("Bağlantı zayıf", color = Color(0xFF0B0E14), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFE8A317)).padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
            if (s.error != null) {
                Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.error, color = Color.White, fontSize = 16.sp, lineHeight = 22.sp)
                    Spacer(Modifier.height(16.dp))
                    Text("Kapat", color = Color(0xFFF3C25B), fontWeight = FontWeight.Bold, modifier = Modifier.clickable { CallManager.dismissError() })
                }
            } else {
                val list = s.participants
                val cols = if (list.size <= 2) 1 else 2
                LazyVerticalGrid(GridCells.Fixed(cols), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                    items(list, key = { it.id }) { pt -> ParticipantTile(pt, cols, list.size) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.Center) {
            PillAction(if (s.sharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare, if (s.sharing) "Paylaşımı durdur" else "Ekran paylaş") {
                if (s.sharing) CallManager.stopScreenShare()
                else {
                    val mpm = ctx.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    shareLauncher.launch(mpm.createScreenCaptureIntent())
                }
            }
        }
        Row(
            Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF151A25)).padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            RoundAction(if (s.micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff, if (s.micOn) "Mikrofonu kapat" else "Mikrofonu aç", active = !s.micOn) { CallManager.toggleMic() }
            RoundAction(if (s.cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, if (s.cameraOn) "Kamerayı kapat" else "Kamerayı aç", active = s.cameraOn) {
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) permLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                else CallManager.toggleCamera()
            }
            RoundAction(Icons.Rounded.Cameraswitch, "Kamerayı çevir") { CallManager.flipCamera() }
            RoundAction(if (s.speakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.VolumeDown, "Hoparlör", active = s.speakerOn) { CallManager.toggleSpeaker() }
            Box(Modifier.width(64.dp).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFFE5484D)).clickable { CallManager.hangup() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CallEnd, "Aramayı bitir", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun ParticipantTile(pt: CallParticipant, cols: Int, count: Int) {
    val p = LocalPeyk.current
    val room = CallManager.room
    Box(
        Modifier.fillMaxWidth().aspectRatio(if (cols == 1) (if (count == 1) 0.7f else 1.15f) else 0.72f)
            .clip(RoundedCornerShape(22.dp)).background(Color(0xFF1A2236))
            .then(if (pt.speaking) Modifier.border(3.dp, Color(0xFF4C7BFF), RoundedCornerShape(22.dp)) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        val track = pt.video
        if (track != null && room != null) {
            key(track.sid) { VideoRenderer(track, mirror = pt.isLocal) }
        } else {
            Avatar(pt.name, pt.id, Repo.profiles.value[pt.id]?.avatarPath, size = 84.dp)
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(12.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x990B0E14)).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!pt.micOn) { Icon(Icons.Rounded.MicOff, "Mikrofon kapalı", tint = Color(0xFFFF8A8A), modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)) }
            Text(pt.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (pt.speaking) Text("konuşuyor", color = Color(0xFF0B0E14), fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF9DB8FF)).padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

@Composable
private fun VideoRenderer(track: VideoTrack, mirror: Boolean) {
    val room = CallManager.room ?: return
    AndroidView(
        factory = { c ->
            TextureViewRenderer(c).also { r ->
                room.initVideoRenderer(r)
                r.setMirror(mirror)
                if (track is RemoteVideoTrack) track.addRenderer(r, ViewVisibility(r)) else track.addRenderer(r)
            }
        },
        onRelease = { r -> runCatching { track.removeRenderer(r); r.release() } },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(52.dp).clip(CircleShape).background(if (active) Color.White else Color(0xFF262D3D)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (active) Color(0xFF11151F) else Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun PillAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF151A25)).border(1.dp, Color(0xFF2E3647), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color(0xFFF3C25B), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

// ---------------- Gelen arama ----------------

@Composable
fun IncomingCallScreen(inc: IncomingCall, onAssistant: () -> Unit, onMessage: () -> Unit) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val caller = inc.call.startedBy?.let { Repo.profiles.collectAsState().value[it] }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { CallManager.answer(inc.call, inc.title) }
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0E14)).statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Row(Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFF151A25)).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Peyk", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(4.dp).clip(CircleShape).background(p.gold))
            Spacer(Modifier.width(8.dp))
            Text(if (inc.call.video) "Görüntülü arama" else "Sesli arama", color = Color(0xFFC9CEDA), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(280.dp).clip(CircleShape).border(1.dp, Color(0x2E4C7BFF), CircleShape))
            Box(Modifier.size(208.dp).clip(CircleShape).border(1.dp, Color(0x524C7BFF), CircleShape))
            Box(Modifier.size(140.dp).clip(CircleShape).background(Color(0x2E2D5BE3)))
            Avatar(inc.title, inc.call.startedBy ?: inc.call.id, caller?.avatarPath, size = 124.dp)
        }
        Spacer(Modifier.height(22.dp))
        Text(inc.title, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.dp))
        Text(if (inc.title != (caller?.name ?: inc.title)) "${caller?.name} arıyor…" else "arıyor…", color = Color(0xFFA9B0C0), fontSize = 15.sp)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IncomingOption(Icons.Rounded.Chat, "Mesajla cevapla", Modifier.weight(1f), gold = false, onClick = onMessage)
            IncomingOption(Icons.Rounded.Schedule, "Sonra hatırlat", Modifier.weight(1f), gold = false) {
                com.erkam.peyk.push.Notifier.scheduleReminder(ctx, com.erkam.peyk.Reminder(java.util.UUID.randomUUID().toString(), inc.call.conversationId, "${inc.title} seni aradı, geri dön", System.currentTimeMillis() + 30 * 60_000))
                toast(ctx, "30 dakika sonra hatırlatacağım")
                CallManager.decline(inc.call)
            }
            IncomingOption(Icons.Rounded.AutoAwesome, "Asistan karşılasın", Modifier.weight(1f), gold = true, onClick = onAssistant)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 34.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(74.dp).clip(CircleShape).background(Color(0xFFE5484D)).clickable { CallManager.decline(inc.call) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CallEnd, "Reddet", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(10.dp)); Text("Reddet", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(74.dp).clip(CircleShape).background(Color(0xFF1FA463)).clickable {
                        val need = buildList { add(Manifest.permission.RECORD_AUDIO); if (inc.call.video) add(Manifest.permission.CAMERA) }
                            .filter { ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED }
                        if (need.isEmpty()) CallManager.answer(inc.call, inc.title) else permLauncher.launch(need.toTypedArray())
                    },
                    contentAlignment = Alignment.Center
                ) { Icon(if (inc.call.video) Icons.Rounded.Videocam else Icons.Rounded.Call, "Cevapla", tint = Color.White, modifier = Modifier.size(30.dp)) }
                Spacer(Modifier.height(10.dp)); Text("Cevapla", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun IncomingOption(icon: ImageVector, label: String, modifier: Modifier, gold: Boolean, onClick: () -> Unit) {
    Column(
        modifier.height(80.dp).clip(RoundedCornerShape(20.dp)).background(if (gold) Color(0xFF2B2414) else Color(0xFF151A25))
            .border(1.dp, if (gold) Color(0xFF6B5320) else Color(0xFF262D3D), RoundedCornerShape(20.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = if (gold) Color(0xFFF3C25B) else Color.White, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(8.dp))
        Text(label, color = if (gold) Color(0xFFF3C25B) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}


@Composable
private fun AssistantNoteView(s: CallUi) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { com.erkam.peyk.util.VoiceRecorder(ctx) }
    var recording by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(recording) {
        while (recording) {
            elapsed = recorder.elapsed(); delay(200)
            if (elapsed > 30_000) { recording = false }
        }
    }
    fun finish() {
        val r = recorder.stop() ?: run { CallManager.finishAssistantNote(); return }
        sending = true
        scope.launch {
            runCatching {
                val path = Repo.uploadMedia(s.call.conversationId, r.first.readBytes(), "m4a")
                val me = Backend.myId ?: return@runCatching
                val msg = Repo.send(com.erkam.peyk.data.NewMessage(
                    id = java.util.UUID.randomUUID().toString(), conversationId = s.call.conversationId, senderId = me, kind = "voice", mediaPath = path,
                    mediaMeta = kotlinx.serialization.json.buildJsonObject {
                        put("duration_ms", kotlinx.serialization.json.JsonPrimitive(r.second))
                        put("assistant_note", kotlinx.serialization.json.JsonPrimitive(true))
                        put("call_id", kotlinx.serialization.json.JsonPrimitive(s.call.id))
                    }
                ))
                Repo.ai("call_note", mapOf("message_id" to msg.id, "call_id" to s.call.id))
            }
            toast(ctx, "Notun iletildi")
            CallManager.finishAssistantNote()
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0E14)).statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(60.dp))
        Box(Modifier.size(96.dp).clip(CircleShape).background(Color(0xFF2B2414)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFF3C25B), modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("Peyk Asistan", color = Color(0xFFF3C25B), fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        Text("${s.title} şu an açamıyor. Mesajını söyle, ben not alıp ileteyim.", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.weight(1f))
        if (recording) Text("Dinliyorum…  ${durationText(elapsed)} / 0:30", color = Color(0xFFC9CEDA), fontSize = 15.sp)
        Spacer(Modifier.height(20.dp))
        if (sending) CircularProgressIndicator(color = p.gold)
        else Box(
            Modifier.size(84.dp).clip(CircleShape).background(if (recording) Color(0xFFE5484D) else p.primary).clickable {
                if (recording) { recording = false; finish() }
                else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) recording = recorder.start()
                else toast(ctx, "Mikrofon izni gerekli")
            },
            contentAlignment = Alignment.Center
        ) { Icon(if (recording) Icons.Rounded.CallEnd else Icons.Rounded.Mic, if (recording) "Bitir ve gönder" else "Konuşmaya başla", tint = Color.White, modifier = Modifier.size(36.dp)) }
        Spacer(Modifier.height(16.dp))
        Text(if (recording) "Bitince dokun" else "Konuşmak için dokun", color = Color(0xFFA9B0C0), fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))
        Text("Vazgeç", color = Color(0xFFA9B0C0), fontWeight = FontWeight.Bold, modifier = Modifier.clickable { recorder.cancel(); CallManager.finishAssistantNote() })
        Spacer(Modifier.height(20.dp))
    }
}
