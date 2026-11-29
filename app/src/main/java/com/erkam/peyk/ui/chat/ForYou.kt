package com.erkam.peyk.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkam.peyk.data.Digest
import com.erkam.peyk.data.DigestQuestion
import com.erkam.peyk.ui.theme.LocalPeyk

/**
 * "Senin için" kartı: okunmamış mesajlardan sana sorulanı, kesinleşen kararı ve senden bekleneni gösterir.
 * Tasarım: SeninIcin.dc.html
 */
@Composable
fun ForYouCard(
    state: ChatViewModel.ForYou,
    onReply: (DigestQuestion) -> Unit,
    onDone: () -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPeyk.current
    val goldBorder = if (p.isDark) Color(0xFF5A4720) else Color(0xFFF3D58C)
    Column(
        modifier.fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(22.dp), clip = false)
            .clip(RoundedCornerShape(22.dp)).background(p.surface)
            .border(1.5.dp, goldBorder, RoundedCornerShape(22.dp))
            .semantics { contentDescription = "Senin için" }
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(p.gold), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text("Senin için", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = p.text, modifier = Modifier.weight(1f))
            val sub = when (state) {
                is ChatViewModel.ForYou.Loading -> "${state.unread} mesaj okunuyor…"
                is ChatViewModel.ForYou.Ready -> if (state.digest.total > 0) "${state.digest.count} mesajdan ${state.digest.total} şey" else "${state.digest.count} yeni mesaj"
            }
            Text(sub, fontSize = 11.5.sp, color = p.muted, fontWeight = FontWeight.SemiBold)
        }

        when (state) {
            is ChatViewModel.ForYou.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = p.gold, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Text("Peyk Asistan sana düşenleri ayıklıyor", fontSize = 14.sp, color = p.muted)
            }
            is ChatViewModel.ForYou.Ready -> {
                val d = state.digest
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    d.sorulan.forEach { q ->
                        Item(Icons.AutoMirrored.Rounded.HelpOutline, p.primarySoft, p.primary, "SANA SORULAN") {
                            Text(buildAnnotatedString {
                                if (q.kim.isNotBlank()) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${q.kim}: ") }
                                append("“${q.metin}”")
                            }, fontSize = 14.sp, lineHeight = 19.6.sp, color = p.text)
                            Spacer(Modifier.height(6.dp))
                            Box(
                                Modifier.height(32.dp).clip(RoundedCornerShape(10.dp)).background(p.primary)
                                    .clickable { onReply(q) }.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) { Text("Cevapla", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    d.karar.forEach { k ->
                        Item(Icons.Rounded.Check, p.tealSoft, p.teal, "KARAR") {
                            Text(k, fontSize = 14.sp, lineHeight = 19.6.sp, color = p.text)
                        }
                    }
                    d.beklenen.forEach { b ->
                        val amber = if (p.isDark) p.gold else Color(0xFFB57A05)
                        Item(Icons.Rounded.PanTool, p.goldSoft, amber, "SENDEN BEKLENEN") {
                            Text(b, fontSize = 14.sp, lineHeight = 19.6.sp, color = p.text)
                        }
                    }
                    if (d.total == 0) {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Sana bir şey yok. ") }
                                append(d.ozet.ifBlank { "Rahatça okuyabilirsin." })
                            },
                            fontSize = 14.sp, lineHeight = 19.6.sp, color = p.text
                        )
                    }
                }
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(12.dp)).background(p.surface2).clickable(onClick = onDone),
                contentAlignment = Alignment.Center
            ) { Text("Tamam, okudum", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.text) }
            Box(
                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onSeeAll),
                contentAlignment = Alignment.Center
            ) { Text("Tüm mesajları gör", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.primary) }
        }
    }
}

@Composable
private fun Item(icon: ImageVector, bg: Color, fg: Color, label: String, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp, color = fg)
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}
