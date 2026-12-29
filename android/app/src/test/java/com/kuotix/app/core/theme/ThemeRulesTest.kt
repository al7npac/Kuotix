package com.kuotix.app.core.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeRulesTest {

    @Test
    fun system_mode_follows_system_setting() {
        assertEquals(true, ThemeRules.useDarkTheme(ThemeMode.SYSTEM, true))
        assertEquals(false, ThemeRules.useDarkTheme(ThemeMode.SYSTEM, false))
    }

    @Test
    fun explicit_modes_override_system_setting() {
        assertEquals(false, ThemeRules.useDarkTheme(ThemeMode.LIGHT, true))
        assertEquals(true, ThemeRules.useDarkTheme(ThemeMode.DARK, false))
    }

    @Test
    fun parse_mode_is_case_insensitive_and_falls_back_to_system() {
        assertEquals(ThemeMode.DARK, ThemeRules.parseMode(" dark "))
        assertEquals(ThemeMode.LIGHT, ThemeRules.parseMode("LIGHT"))
        assertEquals(ThemeMode.SYSTEM, ThemeRules.parseMode("unknown"))
        assertEquals(ThemeMode.SYSTEM, ThemeRules.parseMode(null))
    }

    @Test
    fun parse_palette_is_case_insensitive_and_falls_back_to_kuotix() {
        assertEquals(ThemePalette.MENTA, ThemeRules.parsePalette(" menta "))
        assertEquals(ThemePalette.VIOLETA, ThemeRules.parsePalette("VIOLETA"))
        assertEquals(ThemePalette.AMBAR, ThemeRules.parsePalette("AMBAR"))
        assertEquals(ThemePalette.KUOTIX, ThemeRules.parsePalette("unknown"))
    }
}
