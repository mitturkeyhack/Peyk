package com.erkam.peyk

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.erkam.peyk.call.CallManager
import com.erkam.peyk.call.CallWatcher
import com.erkam.peyk.data.Backend
import com.erkam.peyk.data.Repo
import com.erkam.peyk.push.Push
import com.erkam.peyk.ui.Nav
import com.erkam.peyk.ui.auth.LoginScreen
import com.erkam.peyk.ui.auth.SetupProfileScreen
import com.erkam.peyk.ui.calls.CallScreen
import com.erkam.peyk.ui.calls.IncomingCallScreen
import com.erkam.peyk.ui.chat.ChatScreen
import com.erkam.peyk.ui.home.AssistantScreen
import com.erkam.peyk.ui.home.HomeScreen
import com.erkam.peyk.ui.home.NewChatScreen
import com.erkam.peyk.ui.home.QrScreen
import com.erkam.peyk.ui.home.RemindersScreen
import com.erkam.peyk.ui.home.SavedScreen
import com.erkam.peyk.ui.home.ScheduledScreen
import com.erkam.peyk.ui.home.Tab
import com.erkam.peyk.ui.profile.EditProfileScreen
import com.erkam.peyk.ui.profile.ReadReceiptsScreen
import com.erkam.peyk.ui.theme.LocalPeyk
import com.erkam.peyk.ui.theme.PeykTheme
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingIntent = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        runCatching { Backend.client.handleDeeplinks(intent) }
        pendingIntent.value = intent
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        setContent {
            val theme by Prefs.theme.collectAsState()
            PeykTheme(theme) { Root(pendingIntent) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        runCatching { Backend.client.handleDeeplinks(intent) }
        pendingIntent.value = intent
    }
}

@Composable
private fun Root(pendingIntent: MutableStateFlow<Intent?>) {
    val status by Backend.client.auth.sessionStatus.collectAsState()
    // Daha önce profil kurulduysa internet beklemeden doğrudan uygulamayı aç
    var profileReady by remember { mutableStateOf<Boolean?>(Backend.myId?.let { if (Prefs.profileReady(it)) true else null }) }
    val setReady: (Boolean) -> Unit = { r -> profileReady = r; Backend.myId?.let { Prefs.setProfileReady(it, r) } }
    // İnternet yokken oturum yenilenemez (Initializing / RefreshFailure); daha önce giriş yapıldıysa
    // telefondaki sohbetlerle uygulama yine açılır. Sadece gerçekten çıkış yapılmışsa giriş ekranı.
    val known = Prefs.lastUid != null
    val signedIn = when (status) {
        is SessionStatus.Authenticated -> true
        is SessionStatus.NotAuthenticated -> false
        else -> known && profileReady == true
    }

    when {
        status is SessionStatus.NotAuthenticated -> {
            LaunchedEffect(Unit) { Prefs.lastUid = null }
            profileReady = null
            LoginScreen()
        }
        signedIn -> {
            if (status is SessionStatus.Authenticated) {
                LaunchedEffect(Backend.myId) {
                    val uid = Backend.myId
                    if (uid != null && Prefs.profileReady(uid)) profileReady = true
                    CallWatcher.start()
                    Push.refreshToken()
                    Repo.markDelivered()
                    // Profil bilgisini arka planda doğrula; internet yoksa önceki durumu koru
                    var tries = 0
                    while (true) {
                        val r = Repo.meResult()
                        if (r.isSuccess) {
                            val ready = r.getOrNull()?.username != null
                            profileReady = ready
                            if (uid != null) Prefs.setProfileReady(uid, ready)
                            break
                        }
                        if (profileReady == true) break
                        tries++
                        kotlinx.coroutines.delay(minOf(8000L, 1000L * tries))
                    }
                }
            }
            Main(pendingIntent, profileReady, setReady)
        }
        status is SessionStatus.RefreshFailure && Backend.myId == null -> LoginScreen()
        else -> Splash()
    }
}

@Composable
private fun Splash() {
    val p = LocalPeyk.current
    Box(Modifier.fillMaxSize().background(p.bg), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.primary) }
}

@Composable
private fun Main(pendingIntent: MutableStateFlow<Intent?>, profileReady: Boolean?, setReady: (Boolean) -> Unit) {
    when (profileReady) {
        null -> Splash()
        false -> SetupProfileScreen(onDone = { setReady(true) })
        true -> App(pendingIntent)
    }
}

@Composable
private fun App(pendingIntent: MutableStateFlow<Intent?>) {
    val p = LocalPeyk.current
    val nc = rememberNavController()
    val nav = remember(nc) { Nav(nc) }
    val call by CallManager.state.collectAsState()
    val incoming by CallWatcher.incoming.collectAsState()
    val intent by pendingIntent.collectAsState()

    LaunchedEffect(intent) {
        val i = intent ?: return@LaunchedEffect
        pendingIntent.value = null
        val callId = i.getStringExtra("call_id")
        val conv = i.getStringExtra("conversation_id")
        if (callId != null) {
            if (i.getBooleanExtra("answer", false)) {
                Repo.call(callId)?.let { c -> CallManager.answer(c, CallWatcher.titleFor(c)) }
            } else CallWatcher.showIncoming(callId)
        } else if (conv != null) nav.openChat(conv)
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        NavHost(
            nc, startDestination = "home",
            enterTransition = { slideInHorizontally { it / 4 } + fadeIn() },
            exitTransition = { fadeOut() },
            popEnterTransition = { fadeIn() },
            popExitTransition = { slideOutHorizontally { it / 4 } + fadeOut() },
        ) {
            composable("home") { HomeScreen(nav) }
            composable("settings") { HomeScreen(nav, startTab = Tab.Profile) }
            composable("chat/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                ChatScreen(e.arguments?.getString("id") ?: "", nav)
            }
            composable("new?group={group}&secret={secret}", arguments = listOf(
                navArgument("group") { type = NavType.BoolType; defaultValue = false },
                navArgument("secret") { type = NavType.BoolType; defaultValue = false },
            )) { e -> NewChatScreen(nav, e.arguments?.getBoolean("group") == true, e.arguments?.getBoolean("secret") == true) }
            composable("readreceipts") { ReadReceiptsScreen(nav) }
            composable("editprofile") { EditProfileScreen(nav) }
            composable("saved") { SavedScreen(nav) }
            composable("scheduled") { ScheduledScreen(nav) }
            composable("reminders") { RemindersScreen(nav) }
            composable("qr") { QrScreen(nav) }
            composable("assistant") { AssistantScreen(nav) }
        }
        val c = call
        val inc = incoming
        if (c != null) CallScreen(c)
        else if (inc != null) IncomingCallScreen(
            inc,
            onAssistant = { CallManager.assistantAnswer(inc.call) },
            onMessage = { CallManager.decline(inc.call); nav.openChat(inc.call.conversationId) }
        )
    }
}
