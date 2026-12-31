package com.pmpmastery.ai.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pmpmastery.ai.R

val Sans = FontFamily(Font(R.font.figtree_regular, FontWeight.Normal), Font(R.font.figtree_medium, FontWeight.Medium), Font(R.font.figtree_semibold, FontWeight.SemiBold), Font(R.font.figtree_bold, FontWeight.Bold))
/** For titles, questions and lessons: anything meant to be read slowly. */
val Serif = FontFamily(Font(R.font.serif_regular, FontWeight.Normal), Font(R.font.serif_semibold, FontWeight.SemiBold))

/** Colours the Material scheme has no name for. */
@Immutable data class Ink(val gold: Color, val goldText: Color, val goldSoft: Color, val line: Color, val good: Color, val goodSoft: Color, val bad: Color, val badSoft: Color, val warnSoft: Color, val warn: Color, val blueSoft: Color, val lilacSoft: Color, val people: Color, val process: Color, val business: Color, val dark: Boolean)
private val LightInk = Ink(Color(0xFFB8924A), Color(0xFF7A5C24), Color(0xFFF5EDDA), Color(0xFFE5DFD2), Color(0xFF2E6B4A), Color(0xFFE2EFE6), Color(0xFFA23B32), Color(0xFFF8E5E2), Color(0xFFFBF0D3), Color(0xFF7A5608), Color(0xFFE8EEF7), Color(0xFFEDEBF6), Color(0xFF3E5C92), Color(0xFFB8924A), Color(0xFF4F7D6B), false)
private val DarkInk = Ink(Color(0xFFD4B26C), Color(0xFFE2C88F), Color(0xFF3A3222), Color(0xFF353B55), Color(0xFF8CCBA6), Color(0xFF1E3A2C), Color(0xFFEFA59C), Color(0xFF4A2522), Color(0xFF43371A), Color(0xFFF0D48E), Color(0xFF233353), Color(0xFF2D2B4A), Color(0xFF92AEE0), Color(0xFFD4B26C), Color(0xFF8DBFAB), true)
val LocalInk = staticCompositionLocalOf { LightInk }
val ink: Ink @Composable @ReadOnlyComposable get() = LocalInk.current
val LocalReading = staticCompositionLocalOf { 1f }

private val Light = lightColorScheme(
    primary = Color(0xFF1B2140), onPrimary = Color(0xFFFDFBF6), primaryContainer = Color(0xFFE3E5F0), onPrimaryContainer = Color(0xFF1B2140), secondary = Color(0xFF3E5C92), onSecondary = Color.White, secondaryContainer = Color(0xFFE8EEF7), onSecondaryContainer = Color(0xFF1F3560),
    tertiary = Color(0xFF80602A), background = Color(0xFFFAF8F3), onBackground = Color(0xFF1E2235), surface = Color(0xFFFAF8F3), onSurface = Color(0xFF1E2235), surfaceVariant = Color(0xFFF0ECE2), onSurfaceVariant = Color(0xFF5E6070),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF5F2EA), surfaceContainerHighest = Color(0xFFEFEBE0), outline = Color(0xFF8B8B95), outlineVariant = Color(0xFFDDD7C9), error = Color(0xFFA23B32), errorContainer = Color(0xFFF8E5E2), onErrorContainer = Color(0xFF6A1F18))
private val Dark = darkColorScheme(
    primary = Color(0xFFD4B26C), onPrimary = Color(0xFF1B2140), primaryContainer = Color(0xFF2E3557), onPrimaryContainer = Color(0xFFE9EAF4), secondary = Color(0xFF9DB6E4), onSecondary = Color(0xFF14233F), secondaryContainer = Color(0xFF233353), onSecondaryContainer = Color(0xFFDCE6F8),
    tertiary = Color(0xFFE2C88F), background = Color(0xFF11152A), onBackground = Color(0xFFEAE8E1), surface = Color(0xFF11152A), onSurface = Color(0xFFEAE8E1), surfaceVariant = Color(0xFF262C48), onSurfaceVariant = Color(0xFFB4B7C6),
    surfaceContainerLowest = Color(0xFF1A1F38), surfaceContainerLow = Color(0xFF1A1F38), surfaceContainer = Color(0xFF1A1F38), surfaceContainerHigh = Color(0xFF232944), surfaceContainerHighest = Color(0xFF2B3150), outline = Color(0xFF8D91A6), outlineVariant = Color(0xFF383F5C), error = Color(0xFFEFA59C), errorContainer = Color(0xFF4A2522), onErrorContainer = Color(0xFFF8E5E2))

@Composable
fun PmpTheme(theme: String = "SYSTEM", reading: Float = 1f, content: @Composable () -> Unit) {
    val dark = when (theme) { "LIGHT" -> false; "DARK" -> true; else -> isSystemInDarkTheme() }
    fun t(size: Int, line: Int, w: FontWeight = FontWeight.Normal, f: FontFamily = Sans) = TextStyle(fontFamily = f, fontSize = size.sp, lineHeight = line.sp, fontWeight = w)
    CompositionLocalProvider(LocalInk provides if (dark) DarkInk else LightInk, LocalReading provides reading) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light, shapes = Shapes(extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp)),
            typography = Typography(displaySmall = t(34, 40, FontWeight.SemiBold, Serif), headlineMedium = t(26, 32, FontWeight.SemiBold, Serif), headlineSmall = t(22, 28, FontWeight.SemiBold, Serif), titleLarge = t(19, 25, FontWeight.SemiBold, Serif), titleMedium = t(16, 22, FontWeight.SemiBold), titleSmall = t(14, 20, FontWeight.SemiBold),
                bodyLarge = t(16, 24), bodyMedium = t(14, 21), bodySmall = t(13, 18), labelLarge = t(14, 20, FontWeight.SemiBold), labelMedium = t(12, 16, FontWeight.Medium), labelSmall = t(11, 15, FontWeight.Medium)), content = content)
    }
}
/** Long-form reading text, sized by the learner's text setting. */
val readingStyle: TextStyle @Composable get() { val s = LocalReading.current; return TextStyle(fontFamily = Serif, fontSize = (17 * s).sp, lineHeight = (26 * s).sp) }
@Composable fun domainColor(code: String): Color = when (code.take(1)) { "P" -> ink.people; "R" -> ink.process; else -> ink.business }
