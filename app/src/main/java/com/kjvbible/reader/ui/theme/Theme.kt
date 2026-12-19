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
    primary = Color(0xFF6B2638),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF1D8D6),
    onPrimaryContainer = Color(0xFF421724),
    secondary = Color(0xFF77614B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1E4D3),
    onSecondaryContainer = Color(0xFF33271D),
    background = Color(0xFFF4EBDD),
    onBackground = Color(0xFF342622),
    surface = Color(0xFFFFFBF5),
    onSurface = Color(0xFF342622),
    surfaceVariant = Color(0xFFEDE0D3),
    onSurfaceVariant = Color(0xFF6E5E52),
    tertiary = Color(0xFFB27A2C),
    tertiaryContainer = Color(0xFFF5E1B4),
    onTertiaryContainer = Color(0xFF49300B),
    surfaceContainerLow = Color(0xFFFFF8EF),
    surfaceContainer = Color(0xFFF1E2D3),
    surfaceContainerHigh = Color(0xFFE9D8C8),
    surfaceContainerHighest = Color(0xFFE3CFBE),
    outlineVariant = Color(0xFFDCC9B9),
    outline = Color(0xFF977E6A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF0A7AF),
    onPrimary = Color(0xFF511522),
    primaryContainer = Color(0xFF6C2637),
    onPrimaryContainer = Color(0xFFFFD9DD),
    secondary = Color(0xFFE1C391),
    onSecondary = Color(0xFF3D2A12),
    secondaryContainer = Color(0xFF5A462A),
    onSecondaryContainer = Color(0xFFF8E5BC),
    background = Color(0xFF201416),
    onBackground = Color(0xFFF5E9DF),
    surface = Color(0xFF2B1B1D),
    onSurface = Color(0xFFF5E9DF),
    surfaceVariant = Color(0xFF493034),
    onSurfaceVariant = Color(0xFFD8BFC0),
    tertiary = Color(0xFFEFC16A),
    tertiaryContainer = Color(0xFF59421E),
    onTertiaryContainer = Color(0xFFFFE7B0),
    surfaceContainerLow = Color(0xFF251719),
    surfaceContainer = Color(0xFF321F21),
    surfaceContainerHigh = Color(0xFF3B2729),
    surfaceContainerHighest = Color(0xFF462E31),
    outlineVariant = Color(0xFF5D4144),
    outline = Color(0xFFA47E80),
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
