package com.notch.app.ui.theme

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class NotchExtendedColors(
    val paper: Color,
    val card: Color,
    val parchment: Color,
    val hairline: Color,
    val ink: Color,
    val sepia: Color,
    val terracotta: Color,
    val terracottaSoft: Color,
    val ochre: Color,
    val ochreContainer: Color,
    val sage: Color,
    val sageContainer: Color,
    val chartBand: Color
)

private val LightNotchColors = NotchExtendedColors(
    paper = Color(0xFFFAF7F2),
    card = Color(0xFFFFFDF9),
    parchment = Color(0xFFF2ECE2),
    hairline = Color(0xFFE5DDD2),
    ink = Color(0xFF1E1B18),
    sepia = Color(0xFF6E655C),
    terracotta = Color(0xFFC25E3E),
    terracottaSoft = Color(0xFFFAECE6),
    ochre = Color(0xFF9C6615),
    ochreContainer = Color(0xFFFDF2DC),
    sage = Color(0xFF47694E),
    sageContainer = Color(0xFFE9F2EA),
    chartBand = Color(0xFFB8ADA0)
)

private val DarkNotchColors = NotchExtendedColors(
    paper = Color(0xFF161412),
    card = Color(0xFF201D1A),
    parchment = Color(0xFF2B2621),
    hairline = Color(0xFF38322B),
    ink = Color(0xFFF3EDE4),
    sepia = Color(0xFFADA295),
    terracotta = Color(0xFFE07A5B),
    terracottaSoft = Color(0xFF3A241D),
    ochre = Color(0xFFE8B054),
    ochreContainer = Color(0xFF372B17),
    sage = Color(0xFF83B18B),
    sageContainer = Color(0xFF1E2D21),
    chartBand = Color(0xFF70675E)
)

val LocalNotchColors = staticCompositionLocalOf { LightNotchColors }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFC25E3E),
    onPrimary = Color(0xFFFFFDF9),
    primaryContainer = Color(0xFFFAECE6),
    onPrimaryContainer = Color(0xFF5A2312),
    secondary = Color(0xFF47694E),
    onSecondary = Color(0xFFFFFDF9),
    secondaryContainer = Color(0xFFE9F2EA),
    onSecondaryContainer = Color(0xFF1D3322),
    tertiary = Color(0xFF9C6615),
    onTertiary = Color(0xFFFFFDF9),
    tertiaryContainer = Color(0xFFFDF2DC),
    onTertiaryContainer = Color(0xFF4A2E04),
    background = Color(0xFFFAF7F2),
    onBackground = Color(0xFF1E1B18),
    surface = Color(0xFFFFFDF9),
    onSurface = Color(0xFF1E1B18),
    surfaceVariant = Color(0xFFF2ECE2),
    onSurfaceVariant = Color(0xFF6E655C),
    outline = Color(0xFFD6CCC0),
    outlineVariant = Color(0xFFE5DDD2)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFE07A5B),
    onPrimary = Color(0xFF241009),
    primaryContainer = Color(0xFF3A241D),
    onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFF83B18B),
    onSecondary = Color(0xFF112114),
    secondaryContainer = Color(0xFF1E2D21),
    onSecondaryContainer = Color(0xFFCDE7D1),
    tertiary = Color(0xFFE8B054),
    onTertiary = Color(0xFF291A03),
    tertiaryContainer = Color(0xFF372B17),
    onTertiaryContainer = Color(0xFFFFE5B8),
    background = Color(0xFF161412),
    onBackground = Color(0xFFF3EDE4),
    surface = Color(0xFF201D1A),
    onSurface = Color(0xFFF3EDE4),
    surfaceVariant = Color(0xFF2B2621),
    onSurfaceVariant = Color(0xFFADA295),
    outline = Color(0xFF524A42),
    outlineVariant = Color(0xFF38322B)
)

private val NotchTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.7.sp,
        fontFeatureSettings = "tnum"
    )
)

object NotchTheme {
    val colors: NotchExtendedColors
        @Composable
        get() = LocalNotchColors.current
}

@Composable
fun NotchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val extended = if (darkTheme) DarkNotchColors else LightNotchColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalNotchColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NotchTypography,
            content = content
        )
    }
}
