package com.erkam.peyk.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.ConversationRow
import com.erkam.peyk.data.Message
import com.erkam.peyk.data.Profile
import com.erkam.peyk.data.Repo
import com.erkam.peyk.ui.Nav
import com.erkam.peyk.ui.calls.CallsTab
import com.erkam.peyk.ui.common.Avatar
import com.erkam.peyk.ui.common.Badge
import com.erkam.peyk.ui.common.IconTile
import com.erkam.peyk.ui.common.SquareButton
import com.erkam.peyk.ui.common.listTime
import com.erkam.peyk.ui.profile.ProfileTab
import com.erkam.peyk.ui.theme.Jakarta
import com.erkam.peyk.ui.theme.LocalPeyk
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import com.erkam.peyk.util.friendly
import androidx.compose.material.icons.rounded.Lock

class InboxViewModel : ViewModel() {
    // Telefondaki son listeyi hemen göster, internetten gelen gelince yerine koy
    private val _list = MutableStateFlow(Repo.cachedConversations())
    val list = _list.asStateFlow()
    private val _loading = MutableStateFlow(_list.value.isEmpty())
    val loading = _loading.asStateFlow()
    private var channel: RealtimeChannel? = null
    private var pending: Job? = null
    private var refreshing: Job? = null

    init {
        refresh()
        viewModelScope.launch {
            runCatching {
                val ch = Backend.client.channel("peyk-inbox-${Backend.myId}")
                channel = ch
                val msgs = ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "messages" }
                val reads = ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "member_reads" }
                val members = ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "conversation_members" }
                ch.subscribe()
                launch {
                    msgs.collect { a ->
                        soon()
                        // Yeni mesaj bu telefona ulaştı: gönderen çift gri tik görsün
                        if (a is PostgresAction.Insert) {
                            val conv = a.record["conversation_id"]?.toString()?.trim('"')
                            val sender = a.record["sender_id"]?.toString()?.trim('"')
                            if (conv != null && sender != Backend.myId) Repo.markDelivered(conv)
                        }
                    }
                }
                launch { reads.collect { soon() } }
                launch { members.collect { soon() } }
            }
        }
        // Uygulama öne gelince / internet geri gelince yenile
        viewModelScope.launch { com.erkam.peyk.PeykApp.resync.collect { refresh() } }
    }

    private fun soon() {
        pending?.cancel()
        pending = viewModelScope.launch { delay(350); refresh() }
    }

    fun refresh() {
        if (refreshing?.isActive == true) return
        refreshing = viewModelScope.launch {
            // İnternet yoksa artan aralıklarla birkaç kez daha dene
            for (attempt in 1..5) {
                val r = runCatching { Repo.conversations() }
                if (r.isSuccess) {
                    val list = r.getOrThrow()
                    _list.value = list
                    _loading.value = false
                    Repo.loadProfiles(list.mapNotNull { it.otherUser })
                    break
                }
                _loading.value = false
                delay(1500L * attempt)
            }
        }
    }

    override fun onCleared() {
        val ch = channel
        if (ch != null) com.erkam.peyk.PeykApp.appScope.launch { runCatching { ch.unsubscribe() } }
    }
}

enum class Tab { Chats, Calls, Groups, Profile }

@Composable
fun HomeScreen(nav: Nav, startTab: Tab = Tab.Chats) {
    val p = LocalPeyk.current
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(startTab) }
    val vm: InboxViewModel = viewModel()
    val profiles by Repo.profiles.collectAsState()
    val me = Backend.myId?.let { profiles[it] }
    LaunchedEffect(Unit) { Repo.me() }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        when (tab) {
            Tab.Chats -> ChatsTab(nav, vm, groupsOnly = false)
            Tab.Groups -> ChatsTab(nav, vm, groupsOnly = true)
            Tab.Calls -> CallsTab(nav, vm)
            Tab.Profile -> ProfileTab(nav)
        }
        PillNav(
            selected = tab, me = me, onSelect = { tab = it },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
        )
    }
}

@Composable
fun PillNav(selected: Tab, me: Profile?, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPeyk.current
    Row(
        modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp).fillMaxWidth().height(68.dp)
            .shadow(18.dp, RoundedCornerShape(34.dp), clip = false)
            .clip(RoundedCornerShape(34.dp)).background(Color(0xFF11151F))
            .then(if (p.isDark) Modifier.border(1.dp, Color(0xFF262D3D), RoundedCornerShape(34.dp)) else Modifier)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        NavItem(Icons.Rounded.ChatBubble, "Sohbetler", selected == Tab.Chats) { onSelect(Tab.Chats) }
        NavItem(Icons.Rounded.Call, "Aramalar", selected == Tab.Calls) { onSelect(Tab.Calls) }
        NavItem(Icons.Rounded.Groups, "Gruplar", selected == Tab.Groups) { onSelect(Tab.Groups) }
        val active = selected == Tab.Profile
        Row(
            Modifier.height(52.dp).clip(RoundedCornerShape(26.dp)).background(if (active) p.primary else Color.Transparent)
                .clickable { onSelect(Tab.Profile) }
                .semantics(mergeDescendants = true) { contentDescription = "Profil" }
                .padding(start = 8.dp, end = if (active) 16.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(me?.name ?: "Sen", Backend.myId ?: "me", me?.avatarPath, size = 36.dp, goldRing = !active)
            if (active) { Spacer(Modifier.width(8.dp)); Text("Profil", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Row(
        Modifier.height(52.dp).clip(RoundedCornerShape(26.dp)).background(if (active) p.primary else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = if (active) 18.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = if (active) Color.White else Color(0xFFA9B0C0), modifier = Modifier.size(23.dp))
        if (active) { Spacer(Modifier.width(8.dp)); Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
    }
}

// ---------------- Sohbetler ----------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsTab(nav: Nav, vm: InboxViewModel, groupsOnly: Boolean) {
    val p = LocalPeyk.current
    val list by vm.list.collectAsState()
    val loading by vm.loading.collectAsState()
    val profiles by Repo.profiles.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) } // 0 tümü 1 okunmamış 2 gruplar 3 sabitli
    var menuOpen by remember { mutableStateOf(false) }
    var people by remember { mutableStateOf<List<Profile>>(emptyList()) }
    var actionFor by remember { mutableStateOf<ConversationRow?>(null) }
    var summaryFor by remember { mutableStateOf<ConversationRow?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(query) {
        if (query.length >= 2) { delay(300); people = Repo.searchPeople(query) } else people = emptyList()
    }

    val shown = list.filter { c ->
        (!groupsOnly || c.isGroup) &&
            (query.isBlank() || c.displayTitle.contains(query, true) || (c.lastBody ?: "").contains(query, true)) &&
            when (filter) { 1 -> c.unread > 0; 2 -> c.isGroup; 3 -> c.pinned; else -> true }
    }
    val missed = list.filter { it.isGroup && it.unread >= 15 }.maxByOrNull { it.unread }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 110.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (groupsOnly) "Gruplar" else "Peyk", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp, color = p.text)
                    Spacer(Modifier.weight(1f))
                    if (groupsOnly) SquareButton(Icons.Rounded.GroupAdd, "Yeni grup", { nav.newGroup() })
                    else {
                        SquareButton(Icons.Rounded.QrCodeScanner, "QR ile ekle", { nav.go("qr") })
                        Spacer(Modifier.width(8.dp))
                        Box {
                            SquareButton(Icons.Rounded.MoreHoriz, "Menü", { menuOpen = true })
                            if (menuOpen) MainMenu(nav, vm, onDismiss = { menuOpen = false })
                        }
                    }
                }
            }
            item {
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(p.surface).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = p.muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text(if (groupsOnly) "Gruplarda ara" else "Sohbet ya da kişi ara", color = p.muted, fontSize = 15.sp)
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = TextStyle(color = p.text, fontSize = 15.sp, fontFamily = Jakarta),
                            cursorBrush = SolidColor(p.primary), modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            if (!groupsOnly) item {
                val unread = list.count { it.unread > 0 }
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Chip("Tümü", filter == 0) { filter = 0 } }
                    item { Chip("Okunmamış", filter == 1, count = unread) { filter = 1 } }
                    item { Chip("Gruplar", filter == 2) { filter = 2 } }
                    item { Chip("Sabitli", filter == 3) { filter = 3 } }
                }
            } else item { Spacer(Modifier.height(12.dp)) }

            if (missed != null && query.isBlank() && !groupsOnly) item {
                Column(
                    Modifier.padding(horizontal = 20.dp).padding(bottom = 10.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(p.dark).padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.AutoAwesome, p.gold, Color(0xFF11151F), size = 28.dp, iconSize = 16.dp, radius = 9.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Kaçırdıkların", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("${missed.displayTitle} · ${missed.unread} mesaj", color = p.onDarkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Okumadığın mesajların özetini Peyk Asistan iki satırda çıkarsın.", color = Color(0xFFE6E9F0), fontSize = 14.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Text("Özeti göster", color = p.gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { summaryFor = missed })
                        Spacer(Modifier.width(18.dp))
                        Text("Sohbete git →", color = Color(0xFFF3C25B), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { nav.openChat(missed.id) })
                    }
                }
            }

            if (loading && list.isEmpty()) item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.primary) }
            }
            if (!loading && shown.isEmpty() && people.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (query.isBlank()) "Henüz sohbet yok" else "Sonuç yok", fontWeight = FontWeight.Bold, color = p.text, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (query.isBlank()) "Yukarıdaki arama kutusuna arkadaşının kullanıcı adını yaz." else "Başka bir isim dene.",
                        color = p.muted, fontSize = 14.sp
                    )
                }
            }
            items(shown, key = { it.id }) { c ->
                ConversationItem(
                    c, profiles[c.otherUser],
                    onClick = { nav.openChat(c.id) },
                    onLong = { actionFor = c }
                )
            }
            if (people.isNotEmpty()) {
                item { com.erkam.peyk.ui.common.SectionLabel("Kişiler") }
                items(people, key = { "p" + it.id }) { pr ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            scope.launch { runCatching { Repo.openDirect(pr.id) }.onSuccess { nav.openChat(it) } }
                        }.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(pr.name, pr.id, pr.avatarPath, size = 46.dp, online = pr.isOnline)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pr.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.text)
                            Text("@${pr.username}", color = p.muted, fontSize = 13.sp)
                        }
                        Text("Yaz", color = p.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    actionFor?.let { c -> ConversationActions(c, onDismiss = { actionFor = null; vm.refresh() }) }
    summaryFor?.let { c -> SummaryDialog(c) { summaryFor = null } }
}

@Composable
fun Chip(text: String, active: Boolean, count: Int = 0, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Row(
        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
            .background(if (active) (if (p.isDark) p.primary else p.text) else p.surface)
            .then(if (!active) Modifier.border(1.dp, p.line, RoundedCornerShape(18.dp)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = if (active) (if (p.isDark) Color.White else p.bg) else p.text, fontSize = 14.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
        if (count > 0) { Spacer(Modifier.width(5.dp)); Text(count.toString(), color = if (active) p.gold else p.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationItem(c: ConversationRow, other: Profile?, onClick: () -> Unit, onLong: () -> Unit) {
    val p = LocalPeyk.current
    val me = Backend.myId
    Row(
        Modifier.padding(horizontal = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (c.unread > 0) p.surface else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(c.displayTitle, c.otherUser ?: c.id, c.avatarPath, size = 52.dp, online = other?.isOnline == true, secret = c.secretMode)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.displayTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (c.isMuted) { Spacer(Modifier.width(5.dp)); Icon(Icons.Rounded.NotificationsOff, "Sessizde", tint = p.muted, modifier = Modifier.size(15.dp)) }
                Spacer(Modifier.weight(1f))
                Text(listTime(c.lastMessageAt), fontSize = 12.sp, color = if (c.unread > 0) p.primary else p.muted, fontWeight = if (c.unread > 0) FontWeight.SemiBold else FontWeight.Normal)
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val prefix = when {
                    c.lastSender == null -> ""
                    c.lastSender == me -> "Sen: "
                    c.isGroup -> "${c.lastSenderName?.split(" ")?.firstOrNull() ?: ""}: "
                    else -> ""
                }
                val (icon, text) = when (c.lastKind) {
                    "voice" -> Icons.Rounded.Mic to "Sesli mesaj"
                    "image" -> Icons.Rounded.Image to "Fotoğraf"
                    "video" -> Icons.Rounded.Videocam to "Video"
                    "poll" -> Icons.Rounded.Poll to "Anket: ${c.lastBody ?: ""}"
                    "assistant" -> Icons.Rounded.AutoAwesome to "Peyk Asistan: ${c.lastBody ?: ""}"
                    null -> null to "Sohbete başla"
                    else -> null to (c.lastBody ?: "")
                }
                Text(prefix, fontSize = 14.sp, color = p.muted, maxLines = 1)
                if (icon != null) { Icon(icon, null, tint = p.primary, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)) }
                Text(text, fontSize = 14.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (c.pinned) { Icon(Icons.Rounded.PushPin, "Sabitli", tint = p.muted, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)) }
                if (c.unread > 0) Badge(c.unread)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationActions(c: ConversationRow, onDismiss: () -> Unit) {
    val p = LocalPeyk.current
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.surface) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(c.displayTitle, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = p.text, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            com.erkam.peyk.ui.common.SettingRow(Icons.Rounded.PushPin, p.tealSoft, p.teal, if (c.pinned) "Sabitlemeyi kaldır" else "Sabitle", onClick = {
                scope.launch { Repo.setPinnedConversation(c.id, !c.pinned); onDismiss() }
            }, trailing = {})
            com.erkam.peyk.ui.common.SettingRow(
                if (c.isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff, p.tealSoft, p.teal,
                if (c.isMuted) "Sesi aç" else "8 saat sessize al", onClick = {
                    scope.launch { Repo.setMuted(c.id, if (c.isMuted) null else OffsetDateTime.now().plusHours(8).toString()); onDismiss() }
                }, trailing = {})
            com.erkam.peyk.ui.common.SettingRow(Icons.Rounded.DoneAll, p.tealSoft, p.teal, "Okundu yap", onClick = {
                scope.launch { Repo.markRead(c.id); onDismiss() }
            }, trailing = {})
        }
    }
}

@Composable
fun SummaryDialog(c: ConversationRow, onDismiss: () -> Unit) {
    val p = LocalPeyk.current
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(c.id) {
        text = Repo.ai("summarize", mapOf("conversation_id" to c.id)).getOrElse { it.friendly("Özet şu an alınamadı. Biraz sonra tekrar dene.") }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surface,
        icon = { Icon(Icons.Rounded.AutoAwesome, null, tint = p.gold) },
        title = { Text("Kaçırdıkların · ${c.displayTitle}", fontWeight = FontWeight.ExtraBold) },
        text = { if (text == null) CircularProgressIndicator(color = p.primary) else Text(text!!, fontSize = 15.sp, lineHeight = 22.sp) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tamam", color = p.primary, fontWeight = FontWeight.Bold) } }
    )
}

@Composable
fun MainMenu(nav: Nav, vm: InboxViewModel, onDismiss: () -> Unit) {
    val p = LocalPeyk.current
    val scope = rememberCoroutineScope()
    Popup(alignment = Alignment.TopEnd, offset = androidx.compose.ui.unit.IntOffset(0, 140), onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier.width(300.dp).shadow(24.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(p.surface).padding(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MenuTile(Icons.Rounded.GroupAdd, "Yeni grup", p.primary, Color.White, Modifier.weight(1f)) { onDismiss(); nav.newGroup() }
                MenuTile(Icons.Rounded.QrCode2, "QR ile ekle", if (p.isDark) p.surface2 else Color(0xFF11151F), Color.White, Modifier.weight(1f)) { onDismiss(); nav.go("qr") }
                MenuTile(Icons.Rounded.AutoAwesome, "Asistana sor", p.gold, Color(0xFF11151F), Modifier.weight(1f)) { onDismiss(); nav.go("assistant") }
            }
            Spacer(Modifier.height(6.dp))
            MenuRow(Icons.Rounded.Schedule, p.primarySoft, p.primary, "Zamanlı mesajlar", "Saati gelince kendisi gider") { onDismiss(); nav.go("scheduled") }
            MenuRow(Icons.Rounded.Bookmark, p.goldSoft, if (p.isDark) p.gold else Color(0xFF7A4B00), "Kaydedilenler", "Kendine notlar ve saklanan mesajlar") { onDismiss(); nav.go("saved") }
            MenuRow(Icons.Rounded.NotificationsActive, p.tealSoft, p.teal, "Hatırlatılacaklar", "\"Sonra hatırlat\" dediğin mesajlar") { onDismiss(); nav.go("reminders") }
            MenuRow(Icons.Rounded.Lock, if (p.isDark) p.surface2 else Color(0xFF11151F), Color.White, "Gizli sohbet", "Ekran görüntüsü alınamaz, 24 saatte silinir") { onDismiss(); nav.go("new?secret=true") }
            MenuRow(Icons.Rounded.DoneAll, p.surface2, p.text, "Tümünü okundu yap", null) {
                onDismiss(); scope.launch { Repo.markAllRead(); vm.refresh() }
            }
            Box(Modifier.padding(horizontal = 10.dp, vertical = 2.dp).fillMaxWidth().height(1.dp).background(p.line))
            MenuRow(Icons.Rounded.Settings, p.surface2, p.text, "Ayarlar", null, chevron = true) { onDismiss(); nav.go("settings") }
        }
    }
}

@Composable
private fun MenuTile(icon: ImageVector, label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Column(
        modifier.height(84.dp).clip(RoundedCornerShape(18.dp)).background(p.surface2).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        IconTile(icon, bg, fg, size = 36.dp, iconSize = 19.dp)
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.text)
    }
}

@Composable
private fun MenuRow(icon: ImageVector, bg: Color, fg: Color, title: String, sub: String?, chevron: Boolean = false, onClick: () -> Unit) {
    val p = LocalPeyk.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon, bg, fg, size = 36.dp, iconSize = 18.dp, radius = 11.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.text)
            if (sub != null) Text(sub, fontSize = 12.sp, color = p.muted)
        }
        if (chevron) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = p.muted)
    }
}
