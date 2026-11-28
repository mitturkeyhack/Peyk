package com.erkam.peyk.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.erkam.peyk.R

object Brand {
    val Lapis = Color(0xFF2D5BE3)
    val LapisBright = Color(0xFF4C7BFF)
    val Ink = Color(0xFF11151F)
    val Gold = Color(0xFFE8A317)
    val GoldSoft = Color(0xFFF3C25B)
    val Teal = Color(0xFF0B7A75)
    val TealBright = Color(0xFF2EC4B6)
    val Danger = Color(0xFFC42F35)
    val DangerFill = Color(0xFFE5484D)
    val Online = Color(0xFF1FA463)
}

@Immutable
data class PeykColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val primary: Color,
    val primarySoft: Color,
    val onPrimary: Color,
    val teal: Color,
    val tealSoft: Color,
    val onTealSoft: Color,
    val gold: Color,
    val goldSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val dark: Color,          // koyu kartlar (açık temada da koyu kalır)
    val onDark: Color,
    val onDarkMuted: Color,
    val bubbleIn: Color,
    val bubbleOut: Color,
    val chatBg: Color,
    val isDark: Boolean,
)

val LightPeyk = PeykColors(
    bg = Color(0xFFF5F6FA), surface = Color.White, surface2 = Color(0xFFF2F4F9), line = Color(0xFFE6E9F0),
    text = Brand.Ink, muted = Color(0xFF5B6272), primary = Brand.Lapis, primarySoft = Color(0xFFE4EBFD), onPrimary = Color.White,
    teal = Brand.Teal, tealSoft = Color(0xFFE0F6F4), onTealSoft = Color(0xFF0B5F5B),
    gold = Brand.Gold, goldSoft = Color(0xFFFDECC8), danger = Brand.Danger, dangerSoft = Color(0xFFFBE1E2),
    dark = Brand.Ink, onDark = Color.White, onDarkMuted = Color(0xFFA9B0C0),
    bubbleIn = Color.White, bubbleOut = Brand.Lapis, chatBg = Color(0xFFEEF1F7), isDark = false,
)

val DarkPeyk = PeykColors(
    bg = Color(0xFF0B0E14), surface = Color(0xFF151A25), surface2 = Color(0xFF1E2433), line = Color(0xFF262D3D),
    text = Color(0xFFF2F4F8), muted = Color(0xFFA9B0C0), primary = Brand.LapisBright, primarySoft = Color(0xFF1A2A52), onPrimary = Color.White,
    teal = Brand.TealBright, tealSoft = Color(0xFF0F2E2C), onTealSoft = Color(0xFF7FE3D8),
    gold = Brand.Gold, goldSoft = Color(0xFF2B2414), danger = Color(0xFFFF6B70), dangerSoft = Color(0xFF3A1B1E),
    dark = Color(0xFF1B2130), onDark = Color.White, onDarkMuted = Color(0xFFA9B0C0),
    bubbleIn = Color(0xFF1B2130), bubbleOut = Color(0xFF2D5BE3), chatBg = Color(0xFF0B0E14), isDark = true,
)

val LocalPeyk = staticCompositionLocalOf { LightPeyk }

val Jakarta = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)

private val base = TextStyle(fontFamily = Jakarta)
private val PeykTypography = Typography(
    displaySmall = base.copy(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp),
    headlineSmall = base.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
    titleLarge = base.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
    titleMedium = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    titleSmall = base.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
    bodyLarge = base.copy(fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = base.copy(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = base.copy(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = base.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
    labelMedium = base.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
    labelSmall = base.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun PeykTheme(mode: String = "system", content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val p = if (dark) DarkPeyk else LightPeyk
    val scheme = if (dark) darkColorScheme(
        primary = p.primary, onPrimary = p.onPrimary, secondary = p.teal, tertiary = p.gold,
        background = p.bg, surface = p.surface, surfaceVariant = p.surface2, onBackground = p.text, onSurface = p.text,
        onSurfaceVariant = p.muted, outline = p.line, error = p.danger, surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface, surfaceContainerLow = p.surface,
    ) else lightColorScheme(
        primary = p.primary, onPrimary = p.onPrimary, secondary = p.teal, tertiary = p.gold,
        background = p.bg, surface = p.surface, surfaceVariant = p.surface2, onBackground = p.text, onSurface = p.text,
        onSurfaceVariant = p.muted, outline = p.line, error = p.danger, surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface, surfaceContainerLow = p.surface,
    )
    CompositionLocalProvider(LocalPeyk provides p) {
        MaterialTheme(colorScheme = scheme, typography = PeykTypography, content = content)
    }
}

/** Avatar renk çiftleri (arka plan, yazı) */
fun avatarColors(seed: String, dark: Boolean): Pair<Color, Color> {
    val light = listOf(
        Color(0xFFDCE6FF) to Color(0xFF1E3A8A), Color(0xFFF6DDE5) to Color(0xFF8A1F44),
        Color(0xFFD9F2E6) to Color(0xFF0F5C3A), Color(0xFFE5E0FA) to Color(0xFF4B2C9B),
        Color(0xFFFDECC8) to Color(0xFF7A4B00), Color(0xFFDDEFF5) to Color(0xFF0B5568),
    )
    val darkList = listOf(
        Color(0xFF1A2A52) to Color(0xFFB8CBFF), Color(0xFF3A1B29) to Color(0xFFF6B9CC),
        Color(0xFF16302A) to Color(0xFFA6E8C8), Color(0xFF2A2152) to Color(0xFFCDC2F7),
        Color(0xFF2B2414) to Color(0xFFF3C25B), Color(0xFF13303A) to Color(0xFFA9DCEB),
    )
    val list = if (dark) darkList else light
    return list[(seed.hashCode() and 0x7fffffff) % list.size]
}
