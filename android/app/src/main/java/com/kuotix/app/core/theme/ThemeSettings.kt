package com.kuotix.app.core.theme

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val privacy: Boolean = false
)
