package com.kuotix.app.core.theme

object ThemeRules {
    fun useDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    fun parseMode(value: String?): ThemeMode = runCatching {
        ThemeMode.valueOf(value?.trim()?.uppercase().orEmpty())
    }.getOrDefault(ThemeMode.SYSTEM)

    fun parsePalette(value: String?): ThemePalette = runCatching {
        ThemePalette.valueOf(value?.trim()?.uppercase().orEmpty())
    }.getOrDefault(ThemePalette.KUOTIX)
}
