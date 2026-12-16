package dev.lewandrade.zmkflasher.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EverforestLightColors = lightColorScheme(
    primary = Color(0xFF35A77C),
    onPrimary = Color(0xFFF3EAD3),
    primaryContainer = Color(0xFFE5E6C5),
    onPrimaryContainer = Color(0xFF425047),
    secondary = Color(0xFF3A94C5),
    onSecondary = Color(0xFFF3EAD3),
    secondaryContainer = Color(0xFFE1E7DD),
    onSecondaryContainer = Color(0xFF3B4D54),
    tertiary = Color(0xFFF57D26),
    background = Color(0xFFF3EAD3),
    onBackground = Color(0xFF5C6A72),
    surface = Color(0xFFEAE4CA),
    onSurface = Color(0xFF5C6A72),
    surfaceVariant = Color(0xFFE5DFC5),
    onSurfaceVariant = Color(0xFF708089),
    outline = Color(0xFFB9C0AB),
    error = Color(0xFFF85552),
    onError = Color(0xFFF3EAD3),
)

private val EverforestDarkColors = darkColorScheme(
    primary = Color(0xFF83C092),
    onPrimary = Color(0xFF293136),
    primaryContainer = Color(0xFF48584E),
    onPrimaryContainer = Color(0xFFD3C6AA),
    secondary = Color(0xFF7FBBB3),
    onSecondary = Color(0xFF293136),
    secondaryContainer = Color(0xFF3F5865),
    onSecondaryContainer = Color(0xFFD3C6AA),
    tertiary = Color(0xFFE69875),
    background = Color(0xFF333C43),
    onBackground = Color(0xFFD3C6AA),
    surface = Color(0xFF3A464C),
    onSurface = Color(0xFFD3C6AA),
    surfaceVariant = Color(0xFF434F55),
    onSurfaceVariant = Color(0xFF9DA9A0),
    outline = Color(0xFF5D6B66),
    error = Color(0xFFE67E80),
    onError = Color(0xFF293136),
)

@Composable
fun EverforestTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) EverforestDarkColors else EverforestLightColors,
        content = content,
    )
}
