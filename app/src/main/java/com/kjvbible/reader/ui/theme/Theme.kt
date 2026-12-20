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
    primary = Color(0xFF762238),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF6DFD9),
    onPrimaryContainer = Color(0xFF421724),
    secondary = Color(0xFF77614B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1E4D3),
    onSecondaryContainer = Color(0xFF33271D),
    background = Color(0xFFFFF9EE),
    onBackground = Color(0xFF30231C),
    surface = Color(0xFFFFFCF6),
    onSurface = Color(0xFF30231C),
    surfaceVariant = Color(0xFFEDE0D3),
    onSurfaceVariant = Color(0xFF6E5E52),
    tertiary = Color(0xFF9D6927),
    tertiaryContainer = Color(0xFFF5E1B4),
    onTertiaryContainer = Color(0xFF49300B),
    surfaceContainerLow = Color(0xFFFFF8EF),
    surfaceContainer = Color(0xFFF4E6CD),
    surfaceContainerHigh = Color(0xFFEEE0CA),
    surfaceContainerHighest = Color(0xFFE3CFBE),
    outlineVariant = Color(0xFFE1CEAF),
    outline = Color(0xFF977E6A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF0A799),
    onPrimary = Color(0xFF511522),
    primaryContainer = Color(0xFF6C2637),
    onPrimaryContainer = Color(0xFFFFD9DD),
    secondary = Color(0xFFE1C391),
    onSecondary = Color(0xFF3D2A12),
    secondaryContainer = Color(0xFF5A462A),
    onSecondaryContainer = Color(0xFFF8E5BC),
    background = Color(0xFF1B1515),
    onBackground = Color(0xFFF5E9DF),
    surface = Color(0xFF291F1E),
    onSurface = Color(0xFFF5E9DF),
    surfaceVariant = Color(0xFF493034),
    onSurfaceVariant = Color(0xFFD8BFC0),
    tertiary = Color(0xFFEFC16A),
    tertiaryContainer = Color(0xFF59421E),
    onTertiaryContainer = Color(0xFFFFE7B0),
    surfaceContainerLow = Color(0xFF251719),
    surfaceContainer = Color(0xFF30201D),
    surfaceContainerHigh = Color(0xFF3B2729),
    surfaceContainerHighest = Color(0xFF462E31),
    outlineVariant = Color(0xFF5D4144),
    outline = Color(0xFFA47E80),
)

private val LightTeal = LightColors.copy(
    primary = Color(0xFF135556), primaryContainer = Color(0xFFD9EBE5),
    onPrimaryContainer = Color(0xFF0C393B), secondaryContainer = Color(0xFFDCE9E2),
    onSecondaryContainer = Color(0xFF133E3C), surfaceContainer = Color(0xFFE6ECE1),
)
private val DarkTeal = DarkColors.copy(
    primary = Color(0xFF96D4C9), onPrimary = Color(0xFF002F32),
    primaryContainer = Color(0xFF124B51), onPrimaryContainer = Color(0xFFDBF7ED),
    secondaryContainer = Color(0xFF214C48), onSecondaryContainer = Color(0xFFD0F1E8),
    background = Color(0xFF101A1B), surface = Color(0xFF192626),
    surfaceContainerLow = Color(0xFF132020), surfaceContainer = Color(0xFF1C2E2E),
    surfaceContainerHigh = Color(0xFF233A39), surfaceContainerHighest = Color(0xFF2B4040),
    surfaceVariant = Color(0xFF344645), onSurfaceVariant = Color(0xFFC0CECA),
    outline = Color(0xFF889C98), outlineVariant = Color(0xFF415654),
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
fun KjvTheme(darkTheme: Boolean = isSystemInDarkTheme(), teal: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = when {
            teal && darkTheme -> DarkTeal
            teal -> LightTeal
            darkTheme -> DarkColors
            else -> LightColors
        },
        typography = KjvTypography,
        content = content,
    )
}
