package com.erkam.peyk.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.erkam.peyk.data.Repo
import com.erkam.peyk.ui.theme.Brand
import com.erkam.peyk.ui.theme.LocalPeyk
import com.erkam.peyk.ui.theme.avatarColors
import java.time.Duration
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.foundation.layout.offset

val TR: Locale = Locale.forLanguageTag("tr-TR")

@Composable
fun Avatar(
    name: String,
    seed: String,
    avatarPath: String? = null,
    size: Dp = 52.dp,
    online: Boolean = false,
    goldRing: Boolean = false,
    group: Boolean = false,
    secret: Boolean = false,
) {
    val p = LocalPeyk.current
    val (bg, fg) = avatarColors(seed, p.isDark)
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase(TR) }.ifBlank { "?" }
    Box(Modifier.size(size)) {
        val ringMod = if (goldRing) Modifier.border(2.dp, p.gold, CircleShape).padding(3.dp) else Modifier
        Box(
            Modifier.size(size).then(ringMod).clip(CircleShape).background(bg),
            contentAlignment = Alignment.Center
        ) {
            val url = Repo.avatarUrl(avatarPath)
            if (url != null) {
                AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            } else {
                Text(initials, color = fg, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.33f).sp)
            }
        }
        if (online) {
            // Gizli sohbette sağ alt köşe kilide ayrıldı, çevrimiçi noktası sağ üste geçer
            Box(
                Modifier.align(if (secret) Alignment.TopEnd else Alignment.BottomEnd).size(size * 0.24f).clip(CircleShape)
                    .background(p.bg).padding(2.dp).clip(CircleShape).background(Brand.Online)
            )
        }
        if (secret) {
            val badge = size * 0.42f
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp).size(badge).clip(CircleShape)
                    .background(p.bg).padding(2.dp).clip(CircleShape).background(p.teal),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Lock, "Gizli sohbet", tint = p.bg, modifier = Modifier.size(badge * 0.5f)) }
        }
    }
}

@Composable
fun IconTile(icon: ImageVector, bg: Color, fg: Color, size: Dp = 38.dp, iconSize: Dp = 20.dp, radius: Dp = 12.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun SquareButton(icon: ImageVector, label: String, onClick: () -> Unit, bg: Color? = null, fg: Color? = null) {
    val p = LocalPeyk.current
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(bg ?: p.surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = fg ?: p.text, modifier = Modifier.size(22.dp)) }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val p = LocalPeyk.current
    Row(modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(TR), color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, dark: Boolean = false, padding: PaddingValues = PaddingValues(vertical = 4.dp), content: @Composable () -> Unit) {
    val p = LocalPeyk.current
    Column(
        modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(if (dark) p.dark else p.surface).padding(padding)
    ) { content() }
}

@Composable
fun SettingRow(
    icon: ImageVector,
    tileBg: Color,
    tileFg: Color,
    title: String,
    subtitle: String? = null,
    titleColor: Color? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = LocalPeyk.current
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon, tileBg, tileFg)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = titleColor ?: p.text)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = p.muted)
        }
        if (trailing != null) trailing()
        else if (onClick != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = p.muted)
    }
}

@Composable
fun PeykSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String) {
    val p = LocalPeyk.current
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedTrackColor = p.primary, checkedThumbColor = Color.White,
            uncheckedTrackColor = p.surface2, uncheckedBorderColor = p.line, uncheckedThumbColor = p.muted
        ),
        modifier = Modifier
    )
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val p = LocalPeyk.current
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", tint = p.text)
        }
        Spacer(Modifier.width(6.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = p.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, color: Color? = null) {
    val p = LocalPeyk.current
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(if (enabled) (color ?: p.primary) else p.line)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = if (enabled) Color.White else p.muted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, onDark: Boolean = false) {
    val p = LocalPeyk.current
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(14.dp))
            .background(if (onDark) Color(0xFF1B2130) else p.surface)
            .border(BorderStroke(1.dp, if (onDark) Color(0xFF2E3647) else p.line), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon(icon, null, tint = if (onDark) p.gold else p.primary, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(7.dp)) }
        Text(text, color = if (onDark) Color.White else p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun Badge(count: Int) {
    val p = LocalPeyk.current
    Box(
        Modifier.widthIn(min = 22.dp).height(22.dp).clip(RoundedCornerShape(11.dp)).background(p.primary).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) { Text(if (count > 99) "99+" else count.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
}

// ---------- Zaman biçimleri ----------
private val hm = DateTimeFormatter.ofPattern("HH:mm", TR)
private val dayName = DateTimeFormatter.ofPattern("EEEE", TR)
private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", TR)
private val full = DateTimeFormatter.ofPattern("d MMMM yyyy", TR)

fun OffsetDateTime.local() = atZoneSameInstant(ZoneId.systemDefault())

fun listTime(iso: String?): String {
    val t = iso?.let { runCatching { OffsetDateTime.parse(it).local() }.getOrNull() } ?: return ""
    val today = LocalDate.now()
    val d = t.toLocalDate()
    return when {
        d == today -> t.format(hm)
        d == today.minusDays(1) -> "Dün"
        d.isAfter(today.minusDays(7)) -> t.format(dayName).replaceFirstChar { it.titlecase(TR) }
        else -> t.format(DateTimeFormatter.ofPattern("dd.MM.yy"))
    }
}

fun clock(t: OffsetDateTime?): String = t?.local()?.format(hm) ?: ""

fun dayLabel(t: OffsetDateTime): String {
    val d = t.local().toLocalDate()
    val today = LocalDate.now()
    return when {
        d == today -> "Bugün"
        d == today.minusDays(1) -> "Dün"
        d.year == today.year -> t.local().format(dayMonth)
        else -> t.local().format(full)
    }
}

fun lastSeenText(iso: String?): String {
    val t = iso?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() } ?: return ""
    val mins = Duration.between(t, OffsetDateTime.now()).toMinutes()
    return when {
        mins < 2 -> "çevrimiçi"
        mins < 60 -> "$mins dk önce görüldü"
        else -> "son görülme ${listTime(iso).lowercase(TR)}${if (t.local().toLocalDate() == LocalDate.now()) "" else " " + clock(t)}"
    }
}

fun durationText(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
