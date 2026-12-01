package com.erkam.peyk.ui.auth

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.erkam.peyk.BuildConfig
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.Repo
import com.erkam.peyk.ui.common.Avatar
import com.erkam.peyk.ui.common.PrimaryButton
import com.erkam.peyk.ui.theme.LocalPeyk
import com.erkam.peyk.util.readImageBytes
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.providers.builtin.OTP
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.UUID
import com.erkam.peyk.util.friendly
import com.erkam.peyk.util.NO_INTERNET

@Composable
fun peykFieldColors() = LocalPeyk.current.let { p ->
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = p.primary, unfocusedBorderColor = p.line,
        focusedContainerColor = p.surface, unfocusedContainerColor = p.surface,
        focusedTextColor = p.text, unfocusedTextColor = p.text, cursorColor = p.primary,
        focusedLabelColor = p.primary, unfocusedLabelColor = p.muted,
    )
}

@Composable
fun LoginScreen() {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().background(p.bg).statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
    ) {
        Spacer(Modifier.height(48.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Peyk", fontSize = 46.sp, fontWeight = FontWeight.ExtraBold, color = p.text, letterSpacing = (-2).sp)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.padding(top = 16.dp).size(12.dp).clip(CircleShape).background(p.gold))
        }
        Text("Dostlarınla hızlı, reklamsız ve özel sohbet.", color = p.muted, fontSize = 16.sp)
        Spacer(Modifier.height(40.dp))

        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp)).background(p.dark)
                    .clickable(enabled = !busy) {
                        scope.launch {
                            busy = true; error = null
                            runCatching { googleSignIn(ctx as Activity) }.onFailure { error = it.friendly("Google ile giriş yapılamadı. Tekrar dene.") }
                            busy = false
                        }
                    },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
            ) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Text("G", color = Color(0xFF4285F4), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
                Spacer(Modifier.width(12.dp))
                Text("Google ile devam et", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(1.dp).background(p.line))
                Text("  veya e-posta ile  ", color = p.muted, fontSize = 13.sp)
                Box(Modifier.weight(1f).height(1.dp).background(p.line))
            }
        }

        if (!codeSent) {
            OutlinedTextField(
                value = email, onValueChange = { email = it.trim() }, label = { Text("E-posta adresin") },
                leadingIcon = { Icon(Icons.Rounded.Mail, null, tint = p.muted) },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = peykFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            if (error == NO_INTERNET) { Spacer(Modifier.height(14.dp)); NoInternetCard("Kodu gönderebilmek için internete bağlan, sonra tekrar dene.") }
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                if (error == NO_INTERNET) "Tekrar dene" else "Kod gönder", enabled = !busy && email.contains("@") && email.contains("."),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        busy = true; error = null
                        runCatching { Backend.client.auth.signInWith(OTP) { this.email = email } }
                            .onSuccess { codeSent = true }
                            .onFailure { error = it.friendly("Kod gönderilemedi. E-posta adresini kontrol edip tekrar dene.") }
                        busy = false
                    }
                }
            )
        } else {
            Text("$email adresine 6 haneli bir kod gönderdik.", color = p.text, fontSize = 15.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = code, onValueChange = { v -> code = v.filter { it.isDigit() }.take(8) }, label = { Text("Kod") },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = peykFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                "Giriş yap", enabled = !busy && code.length >= 6, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        busy = true; error = null
                        runCatching { Backend.client.auth.verifyEmailOtp(type = OtpType.Email.EMAIL, email = email, token = code) }
                            .onFailure { error = it.friendly("Kod hatalı ya da süresi dolmuş.") }
                        busy = false
                    }
                }
            )
            Text(
                "E-postayı değiştir", color = p.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.padding(top = 16.dp).clickable { codeSent = false; code = "" }
            )
        }
        if (busy) { Spacer(Modifier.height(20.dp)); CircularProgressIndicator(color = p.primary, modifier = Modifier.align(Alignment.CenterHorizontally)) }
        error?.let {
            Spacer(Modifier.height(16.dp))
            when {
                it == NO_INTERNET && !codeSent -> Unit // yukarıda, düğmenin üstünde gösteriliyor
                it == NO_INTERNET -> NoInternetCard("İnternete bağlanınca tekrar dene.")
                else -> Text(it, color = p.danger, fontSize = 14.sp)
            }
        }
    }
}

/** İnternet yokken çıkan sarı uyarı kartı (sunucu adı ya da teknik hata yazmaz) */
@Composable
fun NoInternetCard(body: String) {
    val p = LocalPeyk.current
    val bg = if (p.isDark) Color(0xFF2B2414) else Color(0xFFFDF3DC)
    val borderC = if (p.isDark) Color(0xFF4A3A14) else Color(0xFFF1D9A0)
    val tileBg = if (p.isDark) Color(0xFF3A2F12) else Color(0xFFFBE6B5)
    val title = if (p.isDark) Color(0xFFF3C25B) else Color(0xFF7A4B00)
    val text = if (p.isDark) Color(0xFFE6DCC4) else Color(0xFF5A4A28)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg)
            .border(1.dp, borderC, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(tileBg), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.WifiOff, null, tint = title, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("İnternet bağlantısı yok", color = title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(body, color = text, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

private suspend fun googleSignIn(activity: Activity) {
    val raw = UUID.randomUUID().toString()
    val hashed = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
    val option = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
        .setNonce(hashed)
        .build()
    val req = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val res = CredentialManager.create(activity).getCredential(activity, req)
    val cred = GoogleIdTokenCredential.createFrom(res.credential.data)
    Backend.client.auth.signInWith(IDToken) {
        idToken = cred.idToken
        provider = Google
        nonce = raw
    }
}

@Composable
fun SetupProfileScreen(onDone: () -> Unit) {
    val p = LocalPeyk.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var avatarPath by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        run {
            Repo.me()?.let { me ->
                name = me.displayName
                avatarPath = me.avatarPath
                if (me.username != null) username = me.username
                else username = me.displayName.lowercase().replace(Regex("[^a-z0-9_.]"), "").take(20)
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            busy = true
            runCatching { avatarPath = Repo.uploadAvatar(readImageBytes(ctx, uri, 512)) }
                .onFailure { error = it.friendly("Fotoğraf yüklenemedi.") }
            busy = false
        }
    }

    Column(
        Modifier.fillMaxSize().background(p.bg).statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(32.dp))
        Text("Profilini oluştur", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = p.text)
        Text("Arkadaşların seni kullanıcı adınla bulur.", color = p.muted, fontSize = 15.sp)
        Spacer(Modifier.height(28.dp))
        Box(Modifier.clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Avatar(name.ifBlank { "?" }, Backend.myId ?: "x", avatarPath, size = 104.dp, goldRing = true)
            Box(
                Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(p.primary),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.CameraAlt, "Fotoğraf seç", tint = Color.White, modifier = Modifier.size(18.dp)) }
        }
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(40) }, label = { Text("Adın") },
            singleLine = true, shape = RoundedCornerShape(16.dp), colors = peykFieldColors(), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = username, onValueChange = { v -> username = v.lowercase().filter { it.isLetterOrDigit() && it.code < 128 || it == '_' || it == '.' }.take(24) },
            label = { Text("Kullanıcı adı") }, leadingIcon = { Icon(Icons.Rounded.AlternateEmail, null, tint = p.muted) },
            supportingText = { Text("En az 3 karakter: küçük harf, rakam, _ ve .", color = p.muted) },
            singleLine = true, shape = RoundedCornerShape(16.dp), colors = peykFieldColors(), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(18.dp))
        PrimaryButton(
            "Devam et", enabled = !busy && name.isNotBlank() && username.length >= 3, modifier = Modifier.fillMaxWidth(),
            onClick = {
                scope.launch {
                    busy = true; error = null
                    if (!Repo.usernameFree(username)) { error = "Bu kullanıcı adı alınmış."; busy = false; return@launch }
                    runCatching { Repo.updateMe(displayName = name.trim(), username = username) }
                        .onSuccess { onDone() }
                        .onFailure { error = it.friendly("Kaydedilemedi. Tekrar dene.") }
                    busy = false
                }
            }
        )
        error?.let { Spacer(Modifier.height(14.dp)); Text(it, color = p.danger) }
    }
}
