package com.kjvbible.reader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Serif face used for scripture text. */
val ScriptureFont = FontFamily.Serif

private val LightColors = lightColorScheme(
    primary = Color(0xFF702737),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0D5D5),
    onPrimaryContainer = Color(0xFF431622),
    secondary = Color(0xFF806A4A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF2E3C8),
    onSecondaryContainer = Color(0xFF352719),
    background = Color(0xFFF5EBDD),
    onBackground = Color(0xFF332521),
    surface = Color(0xFFFFFAF1),
    onSurface = Color(0xFF332521),
    surfaceVariant = Color(0xFFEDE0D0),
    onSurfaceVariant = Color(0xFF6B5B50),
    tertiary = Color(0xFFB27A2C),
    tertiaryContainer = Color(0xFFF7E4B8),
    onTertiaryContainer = Color(0xFF4A2F08),
    surfaceContainerLow = Color(0xFFFFF8ED),
    surfaceContainer = Color(0xFFF2E4D5),
    surfaceContainerHigh = Color(0xFFEADACB),
    surfaceContainerHighest = Color(0xFFE4D2C2),
    outlineVariant = Color(0xFFDCCABC),
    outline = Color(0xFF9A806C),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF0A9B2),
    onPrimary = Color(0xFF501521),
    primaryContainer = Color(0xFF6B2635),
    onPrimaryContainer = Color(0xFFFFD9DC),
    secondary = Color(0xFFE6C58E),
    onSecondary = Color(0xFF3D2A10),
    secondaryContainer = Color(0xFF5C4728),
    onSecondaryContainer = Color(0xFFFBE6BB),
    background = Color(0xFF211416),
    onBackground = Color(0xFFF7E9DF),
    surface = Color(0xFF2A1B1C),
    onSurface = Color(0xFFF7E9DF),
    surfaceVariant = Color(0xFF493033),
    onSurfaceVariant = Color(0xFFD9BFC0),
    tertiary = Color(0xFFF0C36C),
    tertiaryContainer = Color(0xFF59411D),
    onTertiaryContainer = Color(0xFFFFE7B0),
    surfaceContainerLow = Color(0xFF251719),
    surfaceContainer = Color(0xFF321F21),
    surfaceContainerHigh = Color(0xFF3B2729),
    surfaceContainerHighest = Color(0xFF462E30),
    outlineVariant = Color(0xFF5C4143),
    outline = Color(0xFFA47E7F),
)

private val KjvTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
    ),
)

@Composable
fun KjvTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = KjvTypography,
        content = content,
    )
}
