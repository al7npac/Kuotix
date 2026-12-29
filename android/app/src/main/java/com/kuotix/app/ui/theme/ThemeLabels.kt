package com.kuotix.app.ui.theme

import com.kuotix.app.core.theme.ThemeMode
import com.kuotix.app.core.theme.ThemePalette

fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "Sistema"
    ThemeMode.LIGHT -> "Claro"
    ThemeMode.DARK -> "Oscuro"
}

fun ThemePalette.label(): String = when (this) {
    ThemePalette.KUOTIX -> "Kuotix"
    ThemePalette.MENTA -> "Menta"
    ThemePalette.VIOLETA -> "Violeta"
    ThemePalette.AMBAR -> "Ámbar"
}

fun ThemePalette.description(): String = when (this) {
    ThemePalette.KUOTIX -> "Verde institucional"
    ThemePalette.MENTA -> "Verde azulado"
    ThemePalette.VIOLETA -> "Lavanda"
    ThemePalette.AMBAR -> "Cálido"
}
