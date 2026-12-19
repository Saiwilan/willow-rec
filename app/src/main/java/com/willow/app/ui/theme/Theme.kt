package com.willow.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.willow.app.R

// Willow accent palette — mirrors the reference imagery: black chrome, warm
// red record controls, and soft pastel aurora washes.
val WillowRed = Color(0xFFFF3B30)
val WillowRedDeep = Color(0xFFE22B1F)
val WillowInk = Color(0xFF000000)
val WillowCard = Color(0xFF1C1C1E)
val WillowCardBright = Color(0xFF2C2C2E)
val WillowTextDim = Color(0xFF8E8E93)

// Aurora hues used by the record screen gradients.
object AuroraColors {
    val slateBlue = Color(0xFF3D5A80)
    val deepNavy = Color(0xFF1D2D44)
    val violet = Color(0xFF9B5DE5)
    val magenta = Color(0xFFF15BB5)
    val peach = Color(0xFFF8961E)
    val apricot = Color(0xFFF9C74F)
    val rose = Color(0xFFEE6C9B)
    val lilac = Color(0xFFB99FE8)
}

/**
 * Google Sans Flex (SIL OFL 1.1, bundled variable TTF with a wght axis).
 * Each weight gets an explicit variation so Compose renders real weights
 * instead of synthesising them.
 */
@OptIn(ExperimentalTextApi::class)
private fun flexFont(weight: FontWeight) = Font(
    R.font.google_sans_flex,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val GoogleSansFlex = FontFamily(
    flexFont(FontWeight.Light),
    flexFont(FontWeight.Normal),
    flexFont(FontWeight.Medium),
    flexFont(FontWeight.SemiBold),
    flexFont(FontWeight.Bold),
    flexFont(FontWeight.ExtraBold),
)

private val WillowColorScheme = darkColorScheme(
    primary = WillowRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A1512),
    onPrimaryContainer = Color(0xFFFFDAD4),
    secondary = Color(0xFFB9C3FF),
    onSecondary = Color(0xFF253B77),
    tertiary = Color(0xFFFFB4A8),
    background = WillowInk,
    onBackground = Color(0xFFF4F4F5),
    surface = WillowInk,
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = WillowCard,
    onSurfaceVariant = Color(0xFFC9C9CF),
    surfaceContainer = WillowCard,
    surfaceContainerHigh = WillowCardBright,
    outline = Color(0xFF48484C),
    outlineVariant = Color(0xFF2E2E32),
    error = Color(0xFFFF6B62),
)

private val WillowTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = GoogleSansFlex,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun WillowTheme(content: @Composable () -> Unit) {
    // Willow is intentionally dark-first: the record chrome and library are
    // black in the references. Light scheme is not part of the identity.
    isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = WillowColorScheme,
        typography = WillowTypography,
        shapes = WillowShapes,
        content = content,
    )
}
