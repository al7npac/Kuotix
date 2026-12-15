package com.kuotix.app.core.update

object UpdateRules {
    const val CHECK_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L
    const val SNOOZE_MS: Long = 12L * 60L * 60L * 1000L

    fun shouldCheck(now: Long, lastCheckAt: Long, snoozeUntil: Long): Boolean {
        if (snoozeUntil > now) return false
        if (lastCheckAt <= 0L) return true
        return now - lastCheckAt >= CHECK_INTERVAL_MS
    }

    fun isUpdateAvailable(latestCode: Int, minCode: Int, installedCode: Int): Boolean {
        return latestCode > installedCode || minCode > installedCode
    }

    fun isMandatory(minCode: Int, installedCode: Int): Boolean = minCode > installedCode

    fun versionCodeFor(versionName: String): Int? {
        val parts = versionName.trim().removePrefix("v").split(".")
        if (parts.size != 3 || parts.any { it.toIntOrNull() == null }) return null
        val major = parts[0].toInt()
        val minor = parts[1].toInt()
        val patch = parts[2].toInt()
        return major * 10000 + minor * 100 + patch
    }

    fun notesPreview(notes: String?, maxLines: Int = 4): String {
        if (notes.isNullOrBlank()) return "Sin notas de la versión."
        return notes.lineSequence()
            .take(maxLines)
            .joinToString("\n")
            .trim()
            .ifBlank { "Sin notas de la versión." }
    }
}
