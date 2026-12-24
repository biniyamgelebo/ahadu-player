package com.zemen.player.ui.theme

import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.zemen.player.R
import com.zemen.player.data.Accent

@Composable
fun ZemenPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: Accent = Accent.Violet,
    customColors: Pair<Color, Color>? = null,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        // Material You: follow the wallpaper colors on Android 12+.
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> {
            val (primary, secondary) = customColors ?: accentColors(accent)
            if (darkTheme) darkScheme(primary, secondary) else lightScheme(primary, secondary)
        }
    }
    MaterialTheme(colorScheme = colorScheme, typography = PlayerTypography, content = content)
}

/** Parses a "#RRGGBB" color, returning null when it is malformed. */
fun parseHexColor(hex: String): Color? =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()

fun accentColors(accent: Accent): Pair<Color, Color> = when (accent) {
    Accent.Violet -> Color(0xFF7C5CFF) to Color(0xFFC084FC)
    Accent.Teal -> Color(0xFF0D9488) to Color(0xFF2DD4BF)
    Accent.Amber -> Color(0xFFF59E0B) to Color(0xFFFB923C)
    Accent.Rose -> Color(0xFFF43F5E) to Color(0xFFFB7185)
    Accent.Ocean -> Color(0xFF2563EB) to Color(0xFF38BDF8)
    Accent.Lime -> Color(0xFF65A30D) to Color(0xFFA3E635)
    Accent.Sunset -> Color(0xFFF97316) to Color(0xFFEC4899)
    Accent.Indigo -> Color(0xFF6366F1) to Color(0xFF8B5CF6)
}

private fun darkScheme(primary: Color, secondary: Color) = darkColorScheme(
    primary = primary,
    onPrimary = contrastColor(primary),
    secondary = secondary,
    onSecondary = contrastColor(secondary),
    tertiary = secondary,
    background = Color(0xFF090A10),
    onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF12141D),
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF1B1E2A),
    onSurfaceVariant = Color(0xFFB7BCCB),
    outline = Color(0xFF3A3F52),
    error = Color(0xFFFF6B6B),
)

private fun lightScheme(primary: Color, secondary: Color) = lightColorScheme(
    primary = primary,
    onPrimary = contrastColor(primary),
    secondary = secondary,
    onSecondary = contrastColor(secondary),
    tertiary = secondary,
    background = Color(0xFFF6F5FB),
    onBackground = Color(0xFF11131A),
    surface = Color.White,
    onSurface = Color(0xFF11131A),
    surfaceVariant = Color(0xFFECEBF3),
    onSurfaceVariant = Color(0xFF555A6A),
    outline = Color(0xFFC7C9D6),
    error = Color(0xFFB3261E),
)

private fun contrastColor(background: Color): Color =
    if (background.luminance() > 0.18f) Color(0xFF14121A) else Color.White

private fun variableWeight(weight: Int) = FontVariation.Settings(FontVariation.weight(weight))

/** Bundled variable font; requesting the real weight axis keeps letterforms crisp. */
@OptIn(ExperimentalTextApi::class)
val Manrope = FontFamily(
    Font(R.font.manrope, FontWeight.Normal, variationSettings = variableWeight(400)),
    Font(R.font.manrope, FontWeight.Medium, variationSettings = variableWeight(500)),
    Font(R.font.manrope, FontWeight.SemiBold, variationSettings = variableWeight(600)),
    Font(R.font.manrope, FontWeight.Bold, variationSettings = variableWeight(700)),
    Font(R.font.manrope, FontWeight.ExtraBold, variationSettings = variableWeight(800)),
    Font(R.font.manrope, FontWeight.Black, variationSettings = variableWeight(800)),
)

val PlayerTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1).sp,
    ),
    headlineMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 33.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Manrope, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Manrope, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.5.sp),
)
