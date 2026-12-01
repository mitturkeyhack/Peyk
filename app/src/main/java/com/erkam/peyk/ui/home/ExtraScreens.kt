package com.erkam.peyk.ui.home

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkam.peyk.Prefs
import com.erkam.peyk.Reminder
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.Profile
import com.erkam.peyk.data.Repo
import com.erkam.peyk.data.SavedMessage
import com.erkam.peyk.data.ScheduledMessage
import com.erkam.peyk.ui.Nav
import com.erkam.peyk.ui.auth.peykFieldColors
import com.erkam.peyk.ui.common.Avatar
import com.erkam.peyk.ui.common.Card
import com.erkam.peyk.ui.common.PrimaryButton
import com.erkam.peyk.ui.common.SectionLabel
import com.erkam.peyk.ui.common.TopBar
import com.erkam.peyk.ui.common.clock
import com.erkam.peyk.ui.common.dayLabel
import com.erkam.peyk.ui.common.listTime
import com.erkam.peyk.ui.theme.LocalPeyk
import com.erkam.peyk.util.copyText
import com.erkam.peyk.util.toast
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import com.erkam.peyk.util.friendly

@Composable
fun NewChatScreen(nav: Nav, groupMode: Boolean, secret: Boolean) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Profile>>(emptyList()) }
    val picked = remember { mutableStateListOf<Profile>() }
    var title by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf<List<Profile>>(emptyList()) }

    LaunchedEffect(Unit) {
        val ids = Repo.conversations().filter { !it.isGroup }.mapNotNull { it.otherUser }
        Repo.loadProfiles(ids)
        recent = ids.mapNotNull { Repo.profiles.value[it] }
    }
    LaunchedEffect(query) { if (query.length >= 2) { delay(300); results = Repo.searchPeople(query) } else results = emptyList() }
    val list = if (query.length >= 2) results else recent

    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().imePadding()) {
        TopBar(if (groupMode) "Yeni grup" else if (secret) "Gizli sohbet başlat" else "Yeni sohbet", onBack = { nav.back() })
        if (secret) Text("Mesajlar 24 saat sonra kendiliğinden silinir, ekran görüntüsü alınamaz.", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp))
        if (groupMode) {
            OutlinedTextField(title, { title = it.take(50) }, label = { Text("Grup adı") }, singleLine = true, colors = peykFieldColors(), shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth())
            if (picked.isNotEmpty()) Row(Modifier.padding(horizontal = 20.dp)) {
                picked.take(6).forEach { pr ->
                    Box(Modifier.padding(end = 8.dp).clickable { picked.remove(pr) }) {
                        Avatar(pr.name, pr.id, pr.avatarPath, size = 44.dp)
                        Box(Modifier.align(Alignment.TopEnd).size(16.dp).clip(CircleShape).background(p.danger), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "Çıkar", tint = Color.White, modifier = Modifier.size(11.dp))
                        }
                    }
                }
                if (picked.size > 6) Text("+${picked.size - 6}", color = p.muted, modifier = Modifier.align(Alignment.CenterVertically))
            }
        }
        OutlinedTextField(query, { query = it }, label = { Text("Kullanıcı adı veya isim ara") }, singleLine = true, colors = peykFieldColors(), shape = RoundedCornerShape(16.dp),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth())
        LazyColumn(Modifier.weight(1f)) {
            if (query.length < 2 && recent.isNotEmpty()) item { SectionLabel("Sohbet ettiklerin") }
            items(list, key = { it.id }) { pr ->
                val on = picked.any { it.id == pr.id }
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (groupMode) { if (on) picked.removeAll { it.id == pr.id } else picked.add(pr) }
                        else scope.launch {
                            busy = true
                            runCatching {
                                val id = Repo.openDirect(pr.id)
                                if (secret) Repo.setSecretMode(id, true)
                                id
                            }.onSuccess { nav.replaceWithChat(it) }.onFailure { toast(ctx, it.friendly("Sohbet açılamadı.")) }
                            busy = false
                        }
                    }.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(pr.name, pr.id, pr.avatarPath, size = 46.dp, online = pr.isOnline)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pr.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.text)
                        Text("@${pr.username ?: ""}", fontSize = 13.sp, color = p.muted)
                    }
                    if (groupMode) {
                        if (on) Box(Modifier.size(26.dp).clip(CircleShape).background(p.primary), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                        else Box(Modifier.size(26.dp).clip(CircleShape).background(p.line))
                    }
                }
            }
            if (query.length >= 2 && results.isEmpty()) item { Text("Kimse bulunamadı.", color = p.muted, modifier = Modifier.padding(20.dp)) }
        }
        if (groupMode) PrimaryButton(
            "Grubu oluştur (${picked.size})", enabled = !busy && title.isNotBlank() && picked.isNotEmpty(),
            modifier = Modifier.padding(20.dp).fillMaxWidth(),
            onClick = {
                scope.launch {
                    busy = true
                    runCatching { Repo.createGroup(title.trim(), picked.map { it.id }) }
                        .onSuccess { nav.replaceWithChat(it) }.onFailure { toast(ctx, it.friendly("Grup oluşturulamadı.")) }
                    busy = false
                }
            }
        )
        if (busy) Box(Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.primary) }
    }
}

@Composable
fun SavedScreen(nav: Nav) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<SavedMessage>?>(null) }
    LaunchedEffect(Unit) { list = runCatching { Repo.saved() }.getOrDefault(emptyList()) }
    LazyColumn(Modifier.fillMaxSize().background(p.bg).statusBarsPadding(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { TopBar("Kaydedilenler", onBack = { nav.back() }) }
        if (list == null) item { Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.primary) } }
        if (list?.isEmpty() == true) item { Text("Bir mesaja basılı tutup \"Kaydedilenlere ekle\" dersen burada saklanır.", color = p.muted, modifier = Modifier.padding(24.dp)) }
        items(list ?: emptyList(), key = { it.id ?: it.hashCode().toString() }) { s ->
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surface)
                    .clickable { copyText(ctx, s.body ?: "") }.padding(14.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${s.senderName ?: ""} · ${listTime(s.originalAt)}", fontSize = 12.sp, color = p.teal, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(s.body ?: when (s.kind) { "image" -> "Fotoğraf"; "voice" -> "Sesli mesaj"; else -> "" }, fontSize = 15.sp, color = p.text)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).clickable {
                    scope.launch { s.id?.let { Repo.deleteSaved(it) }; list = list?.filterNot { it.id == s.id } }
                }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.DeleteOutline, "Sil", tint = p.muted) }
            }
        }
    }
}

@Composable
fun ScheduledScreen(nav: Nav) {
    val p = LocalPeyk.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<ScheduledMessage>?>(null) }
    val convs = remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(Unit) {
        list = runCatching { Repo.scheduled() }.getOrDefault(emptyList())
        convs.value = runCatching { Repo.conversations().associate { it.id to it.displayTitle } }.getOrDefault(emptyMap())
    }
    LazyColumn(Modifier.fillMaxSize().background(p.bg).statusBarsPadding(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { TopBar("Zamanlı mesajlar", onBack = { nav.back() }) }
        if (list?.isEmpty() == true) item { Text("Sohbette gönder tuşuna basılı tutarak mesajı ileri bir saate kurabilirsin.", color = p.muted, modifier = Modifier.padding(24.dp)) }
        items(list ?: emptyList(), key = { it.id ?: it.sendAt }) { s ->
            val t = runCatching { OffsetDateTime.parse(s.sendAt) }.getOrNull()
            Row(Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surface).padding(14.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("${convs.value[s.conversationId] ?: "Sohbet"} · ${t?.let { dayLabel(it) } ?: ""} ${clock(t)}", fontSize = 12.sp, color = p.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(s.body ?: "", fontSize = 15.sp, color = p.text)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).clickable {
                    scope.launch { s.id?.let { Repo.deleteScheduled(it) }; list = list?.filterNot { it.id == s.id } }
                }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.DeleteOutline, "İptal et", tint = p.muted) }
            }
        }
    }
}

@Composable
fun RemindersScreen(nav: Nav) {
    val p = LocalPeyk.current
    var list by remember { mutableStateOf(Prefs.reminders()) }
    LazyColumn(Modifier.fillMaxSize().background(p.bg).statusBarsPadding(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { TopBar("Hatırlatılacaklar", onBack = { nav.back() }) }
        if (list.isEmpty()) item { Text("Bir mesaja basılı tutup \"Sonra hatırlat\" dersen burada görünür.", color = p.muted, modifier = Modifier.padding(24.dp)) }
        items(list, key = { it.id }) { r ->
            val t = Instant.ofEpochMilli(r.at).atZone(ZoneId.systemDefault()).toOffsetDateTime()
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surface)
                    .clickable { nav.openChat(r.conversationId) }.padding(14.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${dayLabel(t)} ${clock(t)}", fontSize = 12.sp, color = p.teal, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(r.text, fontSize = 15.sp, color = p.text)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).clickable { Prefs.removeReminder(r.id); list = Prefs.reminders() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.DeleteOutline, "Sil", tint = p.muted)
                }
            }
        }
    }
}

@Composable
fun QrScreen(nav: Nav) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val profiles by Repo.profiles.collectAsState()
    val me = Backend.myId?.let { profiles[it] }
    val bmp = remember(me?.username) {
        me?.username?.let { u ->
            val m = QRCodeWriter().encode("peyk:user:$u", BarcodeFormat.QR_CODE, 640, 640)
            Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888).apply {
                for (x in 0 until 640) for (y in 0 until 640) setPixel(x, y, if (m[x, y]) 0xFF11151F.toInt() else 0xFFFFFFFF.toInt())
            }
        }
    }
    val scan = rememberLauncherForActivityResult(ScanContract()) { r ->
        val text = r.contents ?: return@rememberLauncherForActivityResult
        val u = text.removePrefix("peyk:user:").removePrefix("@").trim()
        scope.launch {
            val pr = Repo.profileByUsername(u)
            if (pr == null) toast(ctx, "Kullanıcı bulunamadı")
            else runCatching { Repo.openDirect(pr.id) }.onSuccess { nav.replaceWithChat(it) }
        }
    }
    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TopBar("QR kodum", onBack = { nav.back() })
        Spacer(Modifier.height(20.dp))
        Column(Modifier.padding(horizontal = 32.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.White).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(me?.name ?: "", Backend.myId ?: "", me?.avatarPath, size = 64.dp, goldRing = true)
            Spacer(Modifier.height(8.dp))
            Text(me?.name ?: "", color = Color(0xFF11151F), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text("@${me?.username ?: ""}", color = Color(0xFF5B6272), fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            if (bmp != null) Image(bmp.asImageBitmap(), "QR kod", modifier = Modifier.size(240.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("Arkadaşın bu kodu Peyk'te okutunca seninle sohbet açılır.", color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 32.dp))
        Spacer(Modifier.weight(1f))
        PrimaryButton("Kod okut", icon = Icons.Rounded.QrCodeScanner, modifier = Modifier.padding(24.dp).fillMaxWidth(), onClick = {
            scan.launch(ScanOptions().setPrompt("Arkadaşının Peyk QR kodunu okut").setBeepEnabled(false).setOrientationLocked(true).setDesiredBarcodeFormats(ScanOptions.QR_CODE))
        })
    }
}

@Composable
fun AssistantScreen(nav: Nav) {
    val p = LocalPeyk.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf<Pair<String, String?>>() }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().imePadding()) {
        TopBar("Peyk Asistan", onBack = { nav.back() })
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            if (history.isEmpty()) item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.dark).padding(18.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = p.gold)
                    Spacer(Modifier.height(8.dp))
                    Text("Merhaba! Bir mesaj yazdırmak, bir şey sormak ya da plan yapmak için bana yaz.", color = Color.White, fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
            items(history.size) { i ->
                val (q, a) = history[i]
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                        Text(q, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)).background(p.primary).padding(12.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    if (a == null) CircularProgressIndicator(color = p.gold, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    else Text(a, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)).background(if (p.isDark) Color(0xFF1B2130) else Color(0xFF11151F)).padding(12.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(p.surface).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(prompt, { prompt = it }, placeholder = { Text("Asistana sor…") }, colors = peykFieldColors(), shape = RoundedCornerShape(22.dp), modifier = Modifier.weight(1f), maxLines = 4)
            Spacer(Modifier.width(8.dp))
            PrimaryButton("Sor", enabled = prompt.isNotBlank() && !busy, onClick = {
                val q = prompt.trim(); prompt = ""
                history.add(q to null)
                val idx = history.size - 1
                scope.launch {
                    busy = true
                    val a = Repo.ai("ask", mapOf("prompt" to q)).getOrElse { it.friendly("Şu an cevap veremiyorum. Biraz sonra tekrar dene.") }
                    history[idx] = q to a
                    busy = false
                }
            })
        }
    }
}
