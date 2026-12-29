package com.kuotix.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Strict 60-30-10 palette from the redesign spec. */
data class KuotixPalette(
    val background: Color,
    val surface: Color,
    val onBackground: Color,
    val muted: Color,
    val border: Color,
    val accent: Color = Color(0xFF10B981),
    val onAccent: Color = Color.White,
    val accentSoft: Color,
    val warning: Color = Color(0xFFF59E0B),
    val warningSoft: Color,
    val danger: Color = Color(0xFFEF4444),
    val dangerSoft: Color
)

fun kuotixPalette(dark: Boolean): KuotixPalette = if (dark) {
    KuotixPalette(
        background = Color(0xFF0F172A),
        surface = Color(0xFF1E293B),
        onBackground = Color(0xFFF8FAFC),
        muted = Color(0xFF94A3B8),
        border = Color(0xFF334155),
        accentSoft = Color(0x1A10B981),
        warningSoft = Color(0x26F59E0B),
        dangerSoft = Color(0x26EF4444)
    )
} else {
    KuotixPalette(
        background = Color(0xFFF8FAFC),
        surface = Color(0xFFFFFFFF),
        onBackground = Color(0xFF0F172A),
        muted = Color(0xFF64748B),
        border = Color(0xFFE2E8F0),
        accentSoft = Color(0xE6D1FAE5),
        warningSoft = Color(0xE6FEF3C7),
        dangerSoft = Color(0xE6FEE2E2)
    )
}
