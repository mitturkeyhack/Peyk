package com.erkam.peyk.ui.profile

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkam.peyk.Prefs
import com.erkam.peyk.call.CallWatcher
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.Profile
import com.erkam.peyk.data.Repo
import com.erkam.peyk.ui.Nav
import com.erkam.peyk.ui.auth.peykFieldColors
import com.erkam.peyk.ui.common.Avatar
import com.erkam.peyk.ui.common.Card
import com.erkam.peyk.ui.common.PeykSwitch
import com.erkam.peyk.ui.common.PrimaryButton
import com.erkam.peyk.ui.common.SectionLabel
import com.erkam.peyk.ui.common.SettingRow
import com.erkam.peyk.ui.common.SquareButton
import com.erkam.peyk.ui.common.TopBar
import com.erkam.peyk.ui.theme.LocalPeyk
import com.erkam.peyk.util.readImageBytes
import com.erkam.peyk.util.shareText
import com.erkam.peyk.util.toast
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import com.erkam.peyk.util.friendly

@Composable
fun ProfileTab(nav: Nav) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val profiles by Repo.profiles.collectAsState()
    val me = Backend.myId?.let { profiles[it] }
    var themeOpen by remember { mutableStateOf(false) }
    var traceInfo by remember { mutableStateOf(false) }
    var undo by remember { mutableStateOf(Prefs.undoSeconds) }
    var undoOpen by remember { mutableStateOf(false) }
    val theme by Prefs.theme.collectAsState()

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Profil", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp, color = p.text, modifier = Modifier.weight(1f))
                SquareButton(Icons.Rounded.QrCode2, "QR kodum", { nav.go("qr") })
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.dark).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(me?.name ?: "Sen", Backend.myId ?: "me", me?.avatarPath, size = 72.dp, goldRing = true)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(me?.name ?: "", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        Text("@${me?.username ?: ""}", color = p.onDarkMuted, fontSize = 13.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF3DD68C)))
                            Spacer(Modifier.width(6.dp))
                            Text(me?.about?.ifBlank { "Müsait" } ?: "Müsait", color = Color(0xFFE6E9F0), fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(p.primary).clickable { nav.go("editprofile") }, contentAlignment = Alignment.Center) {
                        Text("Profili düzenle", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1B2130)).border(1.dp, Color(0xFF2E3647), RoundedCornerShape(14.dp))
                            .clickable { shareText(ctx, "Peyk'te benimle yazış! Kullanıcı adım: @${me?.username ?: ""}") },
                        contentAlignment = Alignment.Center
                    ) { Text("Arkadaş davet et", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
                }
            }
        }
        item { SectionLabel("Ayarlar") }
        item {
            Card {
                SettingRow(Icons.Rounded.Lock, p.primarySoft, p.primary, "Hesap ve gizlilik", "Okundu bilgisi, son görülme", onClick = { nav.go("readreceipts") })
                SettingRow(Icons.Rounded.Notifications, p.goldSoft, if (p.isDark) p.gold else Color(0xFF7A4B00), "Bildirimler", "Mesaj, grup ve arama sesleri", onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                })
                SettingRow(Icons.Rounded.DarkMode, Color(0xFFE5E0FA).let { if (p.isDark) Color(0xFF2A2152) else it }, if (p.isDark) Color(0xFFCDC2F7) else Color(0xFF4B2C9B),
                    "Görünüm", when (theme) { "dark" -> "Koyu tema"; "light" -> "Açık tema"; else -> "Telefona göre" }, onClick = { themeOpen = true })
            }
        }
        item { SectionLabel("Peyk'e özel") }
        item {
            var autoTr by remember { mutableStateOf(Prefs.autoTranscribe) }
            var autoDl by remember { mutableStateOf(Prefs.autoDownload) }
            Card {
                SettingRow(Icons.Rounded.AutoAwesome, Color(0xFF11151F), p.gold, "Peyk Asistan", "Sesli mesajları otomatik yazıya çevir",
                    trailing = { PeykSwitch(autoTr, { autoTr = it; Prefs.autoTranscribe = it }, "Otomatik yazıya çevir") })
                SettingRow(Icons.Rounded.Timer, p.tealSoft, p.teal, "Gönderimi geri al", if (undo == 0) "Kapalı" else "$undo saniye", onClick = { undoOpen = true })
                SettingRow(Icons.Rounded.DeleteOutline, p.dangerSoft, p.danger, "İz bırakmadan sil", "\"Mesaj silindi\" yazısı çıkmaz",
                    trailing = { PeykSwitch(true, { traceInfo = true }, "İz bırakmadan sil") })
                SettingRow(Icons.Rounded.Storage, Color(0xFFDDEFF5).let { if (p.isDark) Color(0xFF13303A) else it }, if (p.isDark) Color(0xFFA9DCEB) else Color(0xFF0B5568),
                    "Depolama ve veri", "Fotoğrafları otomatik yükle", trailing = { PeykSwitch(autoDl, { autoDl = it; Prefs.autoDownload = it }, "Otomatik indir") })
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
        item {
            Card {
                SettingRow(Icons.Rounded.Logout, p.surface2, p.muted, "Çıkış yap", titleColor = p.danger, onClick = {
                    scope.launch { CallWatcher.stop(); runCatching { Backend.client.auth.signOut() }; com.erkam.peyk.data.Repo.clearLocal() }
                }, trailing = {})
            }
        }
        item {
            Text("Peyk ${com.erkam.peyk.BuildConfig.VERSION_NAME} · Erkam Yazılım", color = p.muted, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(20.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }

    if (themeOpen) AlertDialog(
        onDismissRequest = { themeOpen = false }, containerColor = p.surface,
        title = { Text("Görünüm", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                listOf("system" to "Telefona göre", "light" to "Açık tema", "dark" to "Koyu tema").forEach { (k, label) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { Prefs.setTheme(k); themeOpen = false }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (theme == k) Icon(Icons.Rounded.Check, null, tint = p.primary)
                    }
                }
            }
        },
        confirmButton = {}
    )
    if (undoOpen) UndoSecondsSheet(current = undo, onPick = { undo = it; Prefs.undoSeconds = it; undoOpen = false }, onDismiss = { undoOpen = false })
    if (traceInfo) AlertDialog(
        onDismissRequest = { traceInfo = false }, containerColor = p.surface,
        title = { Text("İz bırakmadan sil", fontWeight = FontWeight.ExtraBold) },
        text = { Text("Peyk'te \"Herkesten sil\" dediğin mesaj herkesten tamamen kaldırılır. Karşı tarafta \"Bu mesaj silindi\" gibi bir yazı kalmaz. Bu Peyk'in temel özelliği, kapatılamaz.") },
        confirmButton = { TextButton(onClick = { traceInfo = false }) { Text("Tamam", color = p.primary) } }
    )
}

@Composable
fun EditProfileScreen(nav: Nav) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val profiles by Repo.profiles.collectAsState()
    val me = Backend.myId?.let { profiles[it] }
    var name by remember(me?.id) { mutableStateOf(me?.displayName ?: "") }
    var about by remember(me?.id) { mutableStateOf(me?.about ?: "") }
    var username by remember(me?.id) { mutableStateOf(me?.username ?: "") }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch { busy = true; runCatching { Repo.uploadAvatar(readImageBytes(ctx, uri, 512)) }.onFailure { toast(ctx, it.friendly("Yüklenemedi.")) }; busy = false }
    }
    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().imePadding()) {
        TopBar("Profili düzenle", onBack = { nav.back() })
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Avatar(name.ifBlank { "?" }, Backend.myId ?: "x", me?.avatarPath, size = 104.dp, goldRing = true)
                Box(Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(p.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CameraAlt, "Fotoğraf değiştir", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(name, { name = it.take(40) }, label = { Text("Adın") }, singleLine = true, colors = peykFieldColors(), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(username, { v -> username = v.lowercase().filter { (it.isLetterOrDigit() && it.code < 128) || it == '_' || it == '.' }.take(24) },
                label = { Text("Kullanıcı adı") }, singleLine = true, colors = peykFieldColors(), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(about, { about = it.take(80) }, label = { Text("Durum") }, placeholder = { Text("Müsait") }, singleLine = true, colors = peykFieldColors(), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Kaydet", enabled = !busy && name.isNotBlank() && username.length >= 3, modifier = Modifier.fillMaxWidth(), onClick = {
                scope.launch {
                    busy = true
                    if (username != me?.username && !Repo.usernameFree(username)) { toast(ctx, "Bu kullanıcı adı alınmış"); busy = false; return@launch }
                    runCatching { Repo.updateMe(displayName = name.trim(), username = username, about = about.trim()) }
                        .onSuccess { nav.back() }.onFailure { toast(ctx, it.friendly("Kaydedilemedi.")) }
                    busy = false
                }
            })
        }
    }
}

@Composable
fun ReadReceiptsScreen(nav: Nav) {
    val p = LocalPeyk.current
    val scope = rememberCoroutineScope()
    val profiles by Repo.profiles.collectAsState()
    val me = Backend.myId?.let { profiles[it] }
    var mode by remember(me?.readReceipts) { mutableStateOf(me?.readReceipts ?: "all") }
    var allowed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var contacts by remember { mutableStateOf<List<Profile>>(emptyList()) }
    LaunchedEffect(Unit) {
        allowed = Repo.readAllowList()
        val ids = Repo.conversations().filter { !it.isGroup }.mapNotNull { it.otherUser }
        Repo.loadProfiles(ids)
        contacts = ids.mapNotNull { Repo.profiles.value[it] }.sortedBy { it.name }
    }
    LazyColumn(Modifier.fillMaxSize().background(p.bg).statusBarsPadding(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item { TopBar("Okundu bilgisi", onBack = { nav.back() }) }
        item {
            Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.dark).padding(16.dp)) {
                val sample = contacts.firstOrNull { it.id in allowed }
                val sample2 = contacts.firstOrNull { it.id !in allowed }
                ReceiptSample(sample?.name ?: "Arkadaşın", sample?.id ?: "a", true, mode)
                Box(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(1.dp).background(Color(0xFF232A3A)))
                ReceiptSample(sample2?.name ?: "Başka biri", sample2?.id ?: "y", false, mode)
            }
        }
        item {
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.line).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("all" to "Herkes", "selected" to "Seçtiklerim", "none" to "Kimse").forEach { (k, label) ->
                    val on = mode == k
                    Box(
                        Modifier.weight(1f).height(44.dp).then(if (on) Modifier.shadow(4.dp, RoundedCornerShape(14.dp)) else Modifier)
                            .clip(RoundedCornerShape(14.dp)).background(if (on) p.surface else Color.Transparent)
                            .clickable { mode = k; scope.launch { Repo.updateMe(readReceipts = k) } },
                        contentAlignment = Alignment.Center
                    ) { Text(label, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (on) p.primary else p.muted, fontSize = 14.sp) }
                }
            }
        }
        item {
            Text(
                when (mode) {
                    "all" -> "Mesajını okuduğunu herkes görür."
                    "none" -> "Kimse mesajını okuduğunu bilmez. Tikler hep gri kalır."
                    else -> "Sadece aşağıda seçtiğin kişiler mavi tiki görür."
                },
                color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 28.dp, vertical = 10.dp)
            )
        }
        if (mode == "selected") {
            item { SectionLabel("Kimler görsün? · ${allowed.size} seçili") }
            item {
                Card {
                    if (contacts.isEmpty()) Text("Birebir sohbetin olan kişiler burada görünür.", color = p.muted, modifier = Modifier.padding(16.dp))
                    contacts.forEach { c ->
                        val on = c.id in allowed
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                allowed = if (on) allowed - c.id else allowed + c.id
                                scope.launch { Repo.setReadAllowed(c.id, !on) }
                            }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(c.name, c.id, c.avatarPath, size = 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(c.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.text, modifier = Modifier.weight(1f))
                            if (on) Box(Modifier.size(26.dp).clip(CircleShape).background(p.primary), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, "Seçili", tint = Color.White, modifier = Modifier.size(16.dp))
                            } else Box(Modifier.size(26.dp).clip(CircleShape).border(2.dp, p.line, CircleShape))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptSample(name: String, seed: String, allowedPerson: Boolean, mode: String) {
    val sees = when (mode) { "all" -> true; "none" -> false; else -> allowedPerson }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(name, seed, null, size = 28.dp)
        Spacer(Modifier.width(8.dp))
        Text("${name.split(" ").first()} ${if (sees) "görür" else "görmez"}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF1E2433)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.DoneAll, null, tint = if (sees) Color(0xFF8FB0FF) else Color(0xFFA9B0C0), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (sees) "Okundu" else "İletildi", color = if (sees) Color(0xFF8FB0FF) else Color(0xFFA9B0C0), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}


/** "Gönderimi geri al" süresi: alttan açılan seçim penceresi. Seçince kendiliğinden kapanır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UndoSecondsSheet(current: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPeyk.current
    val options = listOf(
        0 to ("Kapalı" to "Mesaj hemen gider"),
        3 to ("3 saniye" to "Hızlı yazanlar için"),
        5 to ("5 saniye" to "Önerilen"),
        10 to ("10 saniye" to "Düşünmeye zaman kalsın"),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = p.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(p.tealSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Timer, null, tint = p.teal, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Gönderimi geri al", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = p.text)
                    Text("Mesajın bu süre boyunca bekler, istersen geri çekersin.", fontSize = 13.sp, color = p.muted, lineHeight = 18.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            options.forEach { (secs, labels) ->
                val selected = secs == current
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) p.tealSoft else p.surface2)
                        .border(if (selected) 1.5.dp else 1.dp, if (selected) p.teal else p.line, RoundedCornerShape(16.dp))
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onPick(secs) })
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(labels.first, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, fontSize = 15.sp, color = p.text)
                        Text(labels.second, fontSize = 12.sp, color = if (selected) p.onTealSoft else p.muted)
                    }
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (selected) p.teal else p.line, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(p.teal)) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.bg).padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text("SOHBETTE BÖYLE GÖRÜNÜR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.muted, letterSpacing = 0.7.sp)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF11151F))
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (current == 0) "Mesaj hemen gider" else "Mesaj gönderildi", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (current > 0) {
                            Spacer(Modifier.width(12.dp))
                            Row(
                                Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFF3C25B)).padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, null, tint = Color(0xFF11151F), modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Geri al · $current", color = Color(0xFF11151F), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
