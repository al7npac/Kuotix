package com.kuotix.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.kuotix.app.core.theme.ThemePalette

data class PaletteColors(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val outline: Color,
    val outlineVariant: Color,
    val scrim: Color = Color.Black
)

private val ErrorLight = Color(0xFFB3261E)
private val OnErrorLight = Color.White
private val ErrorContainerLight = Color(0xFFF9DEDC)
private val OnErrorContainerLight = Color(0xFF410E0B)
private val ErrorDark = Color(0xFFF2B8B5)
private val OnErrorDark = Color(0xFF601410)
private val ErrorContainerDark = Color(0xFF8C1D18)
private val OnErrorContainerDark = Color(0xFFF9DEDC)

private fun light(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    onSecondary: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    tertiary: Color,
    onTertiary: Color,
    tertiaryContainer: Color,
    onTertiaryContainer: Color,
    background: Color,
    onBackground: Color,
    surface: Color,
    onSurface: Color,
    surfaceVariant: Color,
    onSurfaceVariant: Color,
    outline: Color,
    outlineVariant: Color
) = PaletteColors(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    background = background,
    onBackground = onBackground,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onSurfaceVariant,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    outline = outline,
    outlineVariant = outlineVariant
)

private fun dark(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    onSecondary: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    tertiary: Color,
    onTertiary: Color,
    tertiaryContainer: Color,
    onTertiaryContainer: Color,
    background: Color,
    onBackground: Color,
    surface: Color,
    onSurface: Color,
    surfaceVariant: Color,
    onSurfaceVariant: Color,
    outline: Color,
    outlineVariant: Color
) = PaletteColors(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    background = background,
    onBackground = onBackground,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onSurfaceVariant,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    outline = outline,
    outlineVariant = outlineVariant
)

private val KuotixLight = light(
    primary = Color(0xFF0E6F55),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF0E8),
    onPrimaryContainer = Color(0xFF052E24),
    secondary = Color(0xFF3E6B60),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6F0EC),
    onSecondaryContainer = Color(0xFF183B31),
    tertiary = Color(0xFF8A4B00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBEBD0),
    onTertiaryContainer = Color(0xFF2E1700),
    background = Color(0xFFF6F7F5),
    onBackground = Color(0xFF15211C),
    surface = Color.White,
    onSurface = Color(0xFF15211C),
    surfaceVariant = Color(0xFFEBEEEB),
    onSurfaceVariant = Color(0xFF42524B),
    outline = Color(0xFF6B7B74),
    outlineVariant = Color(0xFFD6DFDA)
)

private val KuotixDark = dark(
    primary = Color(0xFF7DD3B0),
    onPrimary = Color(0xFF0B1F18),
    primaryContainer = Color(0xFF14483A),
    onPrimaryContainer = Color(0xFFDDF0E8),
    secondary = Color(0xFFA7C8BE),
    onSecondary = Color(0xFF122B23),
    secondaryContainer = Color(0xFF173B31),
    onSecondaryContainer = Color(0xFFE6F0EC),
    tertiary = Color(0xFFE8B980),
    onTertiary = Color(0xFF2E1700),
    tertiaryContainer = Color(0xFF4A2D00),
    onTertiaryContainer = Color(0xFFFBEBD0),
    background = Color(0xFF101714),
    onBackground = Color(0xFFE4ECE8),
    surface = Color(0xFF16211D),
    onSurface = Color(0xFFE4ECE8),
    surfaceVariant = Color(0xFF24332D),
    onSurfaceVariant = Color(0xFFB8C7C0),
    outline = Color(0xFF8FA099),
    outlineVariant = Color(0xFF3A4A43)
)

private val MentaLight = light(
    primary = Color(0xFF00897B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F2EE),
    onPrimaryContainer = Color(0xFF00342F),
    secondary = Color(0xFF4F6D9A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2EAF5),
    onSecondaryContainer = Color(0xFF122640),
    tertiary = Color(0xFF8A4B00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBEBD0),
    onTertiaryContainer = Color(0xFF2E1700),
    background = Color(0xFFF5F8F7),
    onBackground = Color(0xFF12201F),
    surface = Color.White,
    onSurface = Color(0xFF12201F),
    surfaceVariant = Color(0xFFE7EEEB),
    onSurfaceVariant = Color(0xFF3F514B),
    outline = Color(0xFF62756F),
    outlineVariant = Color(0xFFD3E0DB)
)

private val MentaDark = dark(
    primary = Color(0xFF7BE0D0),
    onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF00564E),
    onPrimaryContainer = Color(0xFFD9F2EE),
    secondary = Color(0xFFAEC7EE),
    onSecondary = Color(0xFF122640),
    secondaryContainer = Color(0xFF1E3554),
    onSecondaryContainer = Color(0xFFE2EAF5),
    tertiary = Color(0xFFE8B980),
    onTertiary = Color(0xFF2E1700),
    tertiaryContainer = Color(0xFF4A2D00),
    onTertiaryContainer = Color(0xFFFBEBD0),
    background = Color(0xFF0F1718),
    onBackground = Color(0xFFE2EAE8),
    surface = Color(0xFF152122),
    onSurface = Color(0xFFE2EAE8),
    surfaceVariant = Color(0xFF21302F),
    onSurfaceVariant = Color(0xFFB4C6C1),
    outline = Color(0xFF849992),
    outlineVariant = Color(0xFF34433F)
)

private val VioletaLight = light(
    primary = Color(0xFF6750A4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFFA8638A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF7DDE8),
    onTertiaryContainer = Color(0xFF3A0E26),
    background = Color(0xFFF8F6FB),
    onBackground = Color(0xFF1B1B20),
    surface = Color.White,
    onSurface = Color(0xFF1B1B20),
    surfaceVariant = Color(0xFFEDEAF1),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFDDD9E3)
)

private val VioletaDark = dark(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8D0),
    onTertiary = Color(0xFF3A0E26),
    tertiaryContainer = Color(0xFF633B51),
    onTertiaryContainer = Color(0xFFF7DDE8),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE6E1E8),
    surface = Color(0xFF1E1B25),
    onSurface = Color(0xFFE6E1E8),
    surfaceVariant = Color(0xFF2E2A36),
    onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF45434E)
)

private val AmbarLight = light(
    primary = Color(0xFFA65D00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6E0C0),
    onPrimaryContainer = Color(0xFF351A00),
    secondary = Color(0xFF4F6D9A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2EAF5),
    onSecondaryContainer = Color(0xFF122640),
    tertiary = Color(0xFF0E6F55),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDF0E8),
    onTertiaryContainer = Color(0xFF052E24),
    background = Color(0xFFFAF7F2),
    onBackground = Color(0xFF211B14),
    surface = Color.White,
    onSurface = Color(0xFF211B14),
    surfaceVariant = Color(0xFFF0EAE0),
    onSurfaceVariant = Color(0xFF524B41),
    outline = Color(0xFF7A7064),
    outlineVariant = Color(0xFFDED6C9)
)

private val AmbarDark = dark(
    primary = Color(0xFFFFB74D),
    onPrimary = Color(0xFF3E2500),
    primaryContainer = Color(0xFF704200),
    onPrimaryContainer = Color(0xFFF6E0C0),
    secondary = Color(0xFFA9C7F5),
    onSecondary = Color(0xFF122640),
    secondaryContainer = Color(0xFF1E3554),
    onSecondaryContainer = Color(0xFFE2EAF5),
    tertiary = Color(0xFF7DD3B0),
    onTertiary = Color(0xFF0B1F18),
    tertiaryContainer = Color(0xFF14483A),
    onTertiaryContainer = Color(0xFFDDF0E8),
    background = Color(0xFF17130F),
    onBackground = Color(0xFFF1E9DE),
    surface = Color(0xFF211B14),
    onSurface = Color(0xFFF1E9DE),
    surfaceVariant = Color(0xFF30281E),
    onSurfaceVariant = Color(0xFFCBBFAF),
    outline = Color(0xFF948877),
    outlineVariant = Color(0xFF453B2F)
)

fun ThemePalette.colors(dark: Boolean): PaletteColors = when (this) {
    ThemePalette.KUOTIX -> if (dark) KuotixDark else KuotixLight
    ThemePalette.MENTA -> if (dark) MentaDark else MentaLight
    ThemePalette.VIOLETA -> if (dark) VioletaDark else VioletaLight
    ThemePalette.AMBAR -> if (dark) AmbarDark else AmbarLight
}

fun ThemePalette.swatch(dark: Boolean): Color = colors(dark).primary
