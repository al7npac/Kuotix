package com.kuotix.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.kuotix.app.core.theme.ThemeRules
import com.kuotix.app.core.theme.ThemeSettings

val LocalKuotixPalette = staticCompositionLocalOf { kuotixPalette(false) }

@Composable
fun KuotixTheme(
    settings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit
) {
    val darkTheme = ThemeRules.useDarkTheme(settings.mode, isSystemInDarkTheme())
    val p = kuotixPalette(darkTheme)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = p.accent,
            onPrimary = p.onAccent,
            primaryContainer = p.accentSoft,
            onPrimaryContainer = p.accent,
            secondary = p.warning,
            onSecondary = p.onBackground,
            secondaryContainer = p.warningSoft,
            onSecondaryContainer = p.warning,
            tertiary = p.muted,
            onTertiary = p.onBackground,
            tertiaryContainer = p.surface,
            onTertiaryContainer = p.onBackground,
            background = p.background,
            onBackground = p.onBackground,
            surface = p.surface,
            onSurface = p.onBackground,
            surfaceVariant = p.surface,
            onSurfaceVariant = p.muted,
            error = p.danger,
            onError = p.onAccent,
            errorContainer = p.dangerSoft,
            onErrorContainer = p.danger,
            outline = p.border,
            outlineVariant = p.border,
            inverseSurface = p.onBackground,
            inverseOnSurface = p.background,
            inversePrimary = p.accent,
            scrim = Color.Black
        )
    } else {
        lightColorScheme(
            primary = p.accent,
            onPrimary = p.onAccent,
            primaryContainer = p.accentSoft,
            onPrimaryContainer = p.accent,
            secondary = p.warning,
            onSecondary = p.onBackground,
            secondaryContainer = p.warningSoft,
            onSecondaryContainer = p.warning,
            tertiary = p.muted,
            onTertiary = p.onBackground,
            tertiaryContainer = p.surface,
            onTertiaryContainer = p.onBackground,
            background = p.background,
            onBackground = p.onBackground,
            surface = p.surface,
            onSurface = p.onBackground,
            surfaceVariant = p.surface,
            onSurfaceVariant = p.muted,
            error = p.danger,
            onError = p.onAccent,
            errorContainer = p.dangerSoft,
            onErrorContainer = p.danger,
            outline = p.border,
            outlineVariant = p.border,
            inverseSurface = p.onBackground,
            inverseOnSurface = p.background,
            inversePrimary = p.accent,
            scrim = Color.Black
        )
    }

    CompositionLocalProvider(LocalKuotixPalette provides p) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
