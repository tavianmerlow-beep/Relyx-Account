package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = RelyxDarkPrimary,
    onPrimary = RelyxDarkOnPrimary,
    primaryContainer = RelyxDarkPrimaryContainer,
    onPrimaryContainer = RelyxDarkOnPrimaryContainer,
    secondary = RelyxDarkSecondary,
    secondaryContainer = RelyxDarkSecondaryContainer,
    onSecondaryContainer = RelyxDarkOnSecondaryContainer,
    background = RelyxDarkBackground,
    onBackground = RelyxDarkOnBackground,
    surface = RelyxDarkSurface,
    onSurface = RelyxDarkOnSurface,
    surfaceVariant = RelyxDarkSurfaceVariant,
    onSurfaceVariant = RelyxDarkOnSurfaceVariant,
    surfaceContainer = RelyxDarkSurfaceContainer,
    surfaceContainerLow = RelyxDarkSurface,
    surfaceContainerHigh = RelyxDarkSurfaceVariant,
    outline = RelyxDarkOutline,
    outlineVariant = RelyxDarkOutline,
    error = RelyxDarkError,
    errorContainer = RelyxDarkErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = RelyxLightPrimary,
    onPrimary = RelyxLightOnPrimary,
    primaryContainer = RelyxLightPrimaryContainer,
    onPrimaryContainer = RelyxLightOnPrimaryContainer,
    secondary = RelyxLightSecondary,
    secondaryContainer = RelyxLightSecondaryContainer,
    onSecondaryContainer = RelyxLightOnSecondaryContainer,
    background = RelyxLightBackground,
    onBackground = RelyxLightOnBackground,
    surface = RelyxLightSurface,
    onSurface = RelyxLightOnSurface,
    surfaceVariant = RelyxLightSurfaceVariant,
    onSurfaceVariant = RelyxLightOnSurfaceVariant,
    surfaceContainer = RelyxLightSurfaceContainer,
    surfaceContainerLow = RelyxLightSurface,
    surfaceContainerHigh = RelyxLightSurfaceVariant,
    outline = RelyxLightOutline,
    outlineVariant = RelyxLightOutline,
    error = RelyxLightError,
    errorContainer = RelyxLightErrorContainer
)

@Immutable
data class RelyxExtraColors(
    val success: Color,
    val successContainer: Color
)

val LocalRelyxColors = staticCompositionLocalOf {
    RelyxExtraColors(
        success = RelyxLightSuccess,
        successContainer = RelyxLightSuccessContainer
    )
}

@Composable
fun RelyxAccountsTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extraColors = if (darkTheme) {
        RelyxExtraColors(
            success = RelyxDarkSuccess,
            successContainer = RelyxDarkSuccessContainer
        )
    } else {
        RelyxExtraColors(
            success = RelyxLightSuccess,
            successContainer = RelyxLightSuccessContainer
        )
    }

    CompositionLocalProvider(LocalRelyxColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
