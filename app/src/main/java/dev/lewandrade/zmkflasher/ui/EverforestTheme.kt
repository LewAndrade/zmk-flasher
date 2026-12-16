package dev.lewandrade.zmkflasher.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.lewandrade.zmkflasher.data.ThemeMode

private val EverforestLightColors = lightColorScheme(
    primary = Color(0xFF35A77C),
    onPrimary = Color(0xFFFDF6E3),
    primaryContainer = Color(0xFFDFE8D5),
    onPrimaryContainer = Color(0xFF2E4A3E),
    secondary = Color(0xFF3A94C5),
    onSecondary = Color(0xFFFDF6E3),
    secondaryContainer = Color(0xFFDCE6E2),
    onSecondaryContainer = Color(0xFF2C4A56),
    tertiary = Color(0xFFD6731E),
    onTertiary = Color(0xFFFDF6E3),
    tertiaryContainer = Color(0xFFF3E2C6),
    onTertiaryContainer = Color(0xFF6B3D12),
    background = Color(0xFFF3EAD3),
    onBackground = Color(0xFF4F5D65),
    surface = Color(0xFFEBE4CB),
    onSurface = Color(0xFF4F5D65),
    surfaceVariant = Color(0xFFE2DCC3),
    onSurfaceVariant = Color(0xFF7B8880),
    surfaceContainer = Color(0xFFE8E1C8),
    surfaceContainerHigh = Color(0xFFE3DCC2),
    outline = Color(0xFFC5C9B4),
    outlineVariant = Color(0xFFD6D3BA),
    error = Color(0xFFE6514E),
    onError = Color(0xFFFDF6E3),
)

private val EverforestDarkColors = darkColorScheme(
    primary = Color(0xFF83C092),
    onPrimary = Color(0xFF232A2E),
    primaryContainer = Color(0xFF3C4F46),
    onPrimaryContainer = Color(0xFFD3E4D2),
    secondary = Color(0xFF7FBBB3),
    onSecondary = Color(0xFF232A2E),
    secondaryContainer = Color(0xFF364B52),
    onSecondaryContainer = Color(0xFFCDE3DF),
    tertiary = Color(0xFFE69875),
    onTertiary = Color(0xFF232A2E),
    tertiaryContainer = Color(0xFF53453B),
    onTertiaryContainer = Color(0xFFF2D6C3),
    background = Color(0xFF2D353B),
    onBackground = Color(0xFFD3C6AA),
    surface = Color(0xFF343F44),
    onSurface = Color(0xFFD3C6AA),
    surfaceVariant = Color(0xFF3D484D),
    onSurfaceVariant = Color(0xFF9DA9A0),
    surfaceContainer = Color(0xFF323C41),
    surfaceContainerHigh = Color(0xFF3A454B),
    outline = Color(0xFF56635F),
    outlineVariant = Color(0xFF455055),
    error = Color(0xFFE67E80),
    onError = Color(0xFF232A2E),
)

@Composable
fun isEverforestDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun EverforestTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) EverforestDarkColors else EverforestLightColors,
        content = content,
    )
}
