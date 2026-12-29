package com.kuotix.app.core.theme

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class ThemePalette {
    KUOTIX,
    MENTA,
    VIOLETA,
    AMBAR
}

data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val palette: ThemePalette = ThemePalette.KUOTIX
)
