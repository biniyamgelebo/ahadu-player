package com.ahadu.player.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahadu.player.R
import com.ahadu.player.data.Accent

@Composable
fun AhaduPlayerTheme(
    darkTheme: Boolean = true,
    accent: Accent = Accent.Violet,
    customColors: Pair<Color, Color>? = null,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val (primary, secondary) = customColors ?: accentColors(accent)
    val tertiary = if (customColors != null) secondary else accentTertiary(accent)
    val colorScheme = when {
        // Material You: follow the wallpaper colors on Android 12+.
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> darkScheme(primary, secondary, tertiary)
        else -> lightScheme(primary, secondary, tertiary)
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = PlayerTypography,
        shapes = AhaduShapes,
        content = content,
    )
}

/** Parses a "#RRGGBB" color, returning null when it is malformed. */
fun parseHexColor(hex: String): Color? =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()

fun accentColors(accent: Accent): Pair<Color, Color> = when (accent) {
    Accent.Violet -> Color(0xFF7B5CFF) to Color(0xFFE06BFF)
    Accent.Teal -> Color(0xFF0FB5A5) to Color(0xFF4DE3C1)
    Accent.Amber -> Color(0xFFF59E0B) to Color(0xFFFFC857)
    Accent.Rose -> Color(0xFFF43F6E) to Color(0xFFFF86AD)
    Accent.Ocean -> Color(0xFF2F7BFF) to Color(0xFF45C8FF)
    Accent.Lime -> Color(0xFF5FA818) to Color(0xFFA8E63F)
    Accent.Sunset -> Color(0xFFF97316) to Color(0xFFF0438F)
    Accent.Indigo -> Color(0xFF5B6CFF) to Color(0xFF9B6BFF)
}

/** Third aurora stop used for three-color gradients. */
fun accentTertiary(accent: Accent): Color = when (accent) {
    Accent.Violet -> Color(0xFF39D0FF)
    Accent.Teal -> Color(0xFF3E8BFF)
    Accent.Amber -> Color(0xFFFF7A59)
    Accent.Rose -> Color(0xFFFFB36B)
    Accent.Ocean -> Color(0xFF8B6BFF)
    Accent.Lime -> Color(0xFF2DD4BF)
    Accent.Sunset -> Color(0xFFFFC14D)
    Accent.Indigo -> Color(0xFF2ED3F5)
}

private fun darkScheme(primary: Color, secondary: Color, tertiary: Color) = darkColorScheme(
    primary = primary,
    onPrimary = Color.White,
    primaryContainer = lerp(Color(0xFF070810), primary, 0.34f),
    onPrimaryContainer = lerp(primary, Color.White, 0.62f),
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = lerp(Color(0xFF070810), secondary, 0.26f),
    onSecondaryContainer = lerp(secondary, Color.White, 0.60f),
    tertiary = tertiary,
    onTertiary = Color.White,
    tertiaryContainer = lerp(Color(0xFF070810), tertiary, 0.24f),
    onTertiaryContainer = lerp(tertiary, Color.White, 0.62f),
    background = Color(0xFF070810),
    onBackground = Color(0xFFF4F2FF),
    surface = Color(0xFF0F111B),
    onSurface = Color(0xFFF4F2FF),
    surfaceVariant = Color(0xFF1B1E30),
    onSurfaceVariant = Color(0xFFA9AFCB),
    surfaceTint = primary,
    inverseSurface = Color(0xFFEDEBFA),
    inverseOnSurface = Color(0xFF1A1C2A),
    inversePrimary = lerp(primary, Color.White, 0.25f),
    error = Color(0xFFFF6B81),
    onError = Color.White,
    errorContainer = Color(0xFF4A1424),
    onErrorContainer = Color(0xFFFFD9E0),
    outline = Color(0xFF474E72),
    outlineVariant = Color(0xFF272C44),
    scrim = Color.Black,
    surfaceBright = Color(0xFF2E3354),
    surfaceDim = Color(0xFF0A0B14),
    surfaceContainerLowest = Color(0xFF090A12),
    surfaceContainerLow = Color(0xD9131624),
    surfaceContainer = Color(0xE6161A2B),
    surfaceContainerHigh = Color(0xF01C2136),
    surfaceContainerHighest = Color(0xF7252B45),
)

private fun lightScheme(primary: Color, secondary: Color, tertiary: Color) = lightColorScheme(
    primary = primary,
    onPrimary = Color.White,
    primaryContainer = lerp(Color.White, primary, 0.16f),
    onPrimaryContainer = lerp(primary, Color(0xFF14121F), 0.42f),
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = lerp(Color.White, secondary, 0.16f),
    onSecondaryContainer = lerp(secondary, Color(0xFF14121F), 0.42f),
    tertiary = tertiary,
    onTertiary = Color.White,
    tertiaryContainer = lerp(Color.White, tertiary, 0.16f),
    onTertiaryContainer = lerp(tertiary, Color(0xFF14121F), 0.45f),
    background = Color(0xFFF4F2FC),
    onBackground = Color(0xFF14121F),
    surface = Color.White,
    onSurface = Color(0xFF14121F),
    surfaceVariant = Color(0xFFEAE8F6),
    onSurfaceVariant = Color(0xFF5B5974),
    surfaceTint = primary,
    inverseSurface = Color(0xFF1B1B28),
    inverseOnSurface = Color(0xFFF5F3FF),
    inversePrimary = lerp(primary, Color.White, 0.30f),
    error = Color(0xFFBA1A3C),
    onError = Color.White,
    errorContainer = Color(0xFFFFD9E0),
    onErrorContainer = Color(0xFF4A0E1E),
    outline = Color(0xFFC4C0DC),
    outlineVariant = Color(0xFFE1DDF0),
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE5E1F2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xD9FFFFFF),
    surfaceContainer = Color(0xE6FFFFFF),
    surfaceContainerHigh = Color(0xF2FFFFFF),
    surfaceContainerHighest = Color(0xFAFFFFFF),
)

/** Rounded shape scale for the 2027 look. */
val AhaduShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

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
    displayLarge = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 52.sp,
        lineHeight = 56.sp,
        letterSpacing = (-1.8).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.4).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.2).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(fontFamily = Manrope, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Manrope, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.5.sp),
)
