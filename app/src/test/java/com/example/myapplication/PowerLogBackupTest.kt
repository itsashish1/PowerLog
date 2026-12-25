package com.example.myapplication

import com.example.myapplication.powerlog.PowerLogBackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PowerLogBackupTest {

    @Test
    fun validatesGoogleAppsScriptUrlsOnly() {
        assertTrue(
            PowerLogBackupManager.isValidAppsScriptUrl(
                "https://script.google.com/macros/s/AKfycbx123/exec",
            ),
        )
        assertTrue(
            PowerLogBackupManager.isValidAppsScriptUrl(
                "  https://script.googleusercontent.com/macros/echo?user_content_key=abc  ",
            ),
        )
        assertFalse(PowerLogBackupManager.isValidAppsScriptUrl(""))
        assertFalse(PowerLogBackupManager.isValidAppsScriptUrl("http://script.google.com/macros/s/1/exec"))
        assertFalse(PowerLogBackupManager.isValidAppsScriptUrl("https://evil.example.com/upload"))
    }

    @Test
    fun nextMidnightTriggerTargets000005NextDay() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 25, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val trigger = Calendar.getInstance().apply {
            timeInMillis = PowerLogBackupManager.nextMidnightTriggerMillis(now)
        }

        assertEquals(2026, trigger.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, trigger.get(Calendar.MONTH))
        assertEquals(26, trigger.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, trigger.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, trigger.get(Calendar.MINUTE))
        assertEquals(5, trigger.get(Calendar.SECOND))
        assertTrue(trigger.timeInMillis > now)
    }

    @Test
    fun nextMidnightJustAfterMidnightTargetsFollowingNight() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 26, 0, 0, 6)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val trigger = Calendar.getInstance().apply {
            timeInMillis = PowerLogBackupManager.nextMidnightTriggerMillis(now)
        }

        assertEquals(27, trigger.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, trigger.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, trigger.get(Calendar.MINUTE))
        assertEquals(5, trigger.get(Calendar.SECOND))
    }

    @Test
    fun backupFileNameIncludesDate() {
        val dec25 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 25, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(
            "powerlog-backup-2026-12-25.json",
            PowerLogBackupManager.buildBackupFileName(dec25),
        )
    }

    @Test
    fun appsScriptTemplateIncludesFolderAndPruneLogic() {
        val script = PowerLogBackupManager.APPS_SCRIPT_TEMPLATE
        assertTrue(script.contains("function doPost(e)"))
        assertTrue(script.contains("PowerLog Backups"))
        assertTrue(script.contains("MAX_FILES = 30"))
    }
}
