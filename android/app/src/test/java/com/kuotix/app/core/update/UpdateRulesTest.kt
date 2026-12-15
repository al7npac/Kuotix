package com.kuotix.app.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {
    @Test
    fun `checks updates at most every six hours`() {
        val now = 100_000_000L

        assertTrue(UpdateRules.shouldCheck(now, 0L, 0L))
        assertFalse(UpdateRules.shouldCheck(now, now - UpdateRules.CHECK_INTERVAL_MS + 1, 0L))
        assertTrue(UpdateRules.shouldCheck(now, now - UpdateRules.CHECK_INTERVAL_MS, 0L))
    }

    @Test
    fun `snoozed update is skipped for twelve hours`() {
        val now = 10_000_000L

        assertFalse(UpdateRules.shouldCheck(now, 0L, now + 1L))
        assertTrue(UpdateRules.shouldCheck(now, 0L, now))
    }

    @Test
    fun `mandatory update is detected from minimum version`() {
        assertTrue(UpdateRules.isUpdateAvailable(10100, 10000, 10000))
        assertFalse(UpdateRules.isUpdateAvailable(10000, 10000, 10000))
        assertTrue(UpdateRules.isMandatory(10100, 10000))
        assertFalse(UpdateRules.isMandatory(10000, 10000))
    }

    @Test
    fun `version code follows release tag format`() {
        assertEquals(10500, UpdateRules.versionCodeFor("1.5.0"))
        assertEquals(10500, UpdateRules.versionCodeFor("v1.5.0"))
        assertEquals(null, UpdateRules.versionCodeFor("1.5"))
    }

    @Test
    fun `notes preview uses first lines`() {
        assertEquals("Primera\nSegunda", UpdateRules.notesPreview("Primera\nSegunda\nTercera", 2))
        assertEquals("Sin notas de la versión.", UpdateRules.notesPreview(null))
    }
}
