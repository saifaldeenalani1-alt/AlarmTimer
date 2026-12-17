package com.saif.alarmtimer

import com.saif.alarmtimer.util.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun resolvesGithubShortAndFullUrlsAndDirectJson() {
        assertEquals(
            "https://api.github.com/repos/saif/AlarmTimer/releases/latest",
            AppUpdater.resolveEndpointUrl("saif/AlarmTimer")
        )
        assertEquals(
            "https://api.github.com/repos/saif/AlarmTimer/releases/latest",
            AppUpdater.resolveEndpointUrl("https://github.com/saif/AlarmTimer")
        )
        assertEquals(
            "https://api.github.com/repos/saif/AlarmTimer/releases/latest",
            AppUpdater.resolveEndpointUrl("https://github.com/saif/AlarmTimer/releases/latest")
        )
        assertEquals(
            "https://example.com/update.json",
            AppUpdater.resolveEndpointUrl("https://example.com/update.json")
        )
        assertNull(AppUpdater.resolveEndpointUrl(""))
        assertNull(AppUpdater.resolveEndpointUrl("invalid_without_slash"))
    }

    @Test
    fun comparesSemanticVersionsAndVersionCodesAccurately() {
        assertTrue(AppUpdater.isNewerVersion("2.9.0", "2.10.0", 13, null))
        assertTrue(AppUpdater.isNewerVersion("2.9.0", "v3.0.0", 13, null))
        assertTrue(AppUpdater.isNewerVersion("2.9.0-debug", "2.9.1", 13, null))
        assertFalse(AppUpdater.isNewerVersion("2.9.0", "2.9.0", 13, null))
        assertFalse(AppUpdater.isNewerVersion("2.9.0", "2.8.9", 13, null))

        // versionCode takes precedence when provided
        assertTrue(AppUpdater.isNewerVersion("2.9.0", "2.9.0", 13, 14))
        assertFalse(AppUpdater.isNewerVersion("2.9.0", "3.0.0", 13, 13))
    }
}
