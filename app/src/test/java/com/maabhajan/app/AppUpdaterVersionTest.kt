package com.maabhajan.app

import com.maabhajan.app.data.network.AppUpdater
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterVersionTest {

    @Test
    fun comparesDottedVersionsNumerically() {
        assertTrue(AppUpdater.isNewerVersion("v1.1", "1.0"))
        assertTrue(AppUpdater.isNewerVersion("1.10", "1.9"))
        assertFalse(AppUpdater.isNewerVersion("1.0", "1.0"))
        assertFalse(AppUpdater.isNewerVersion("0.9", "1.0"))
    }
}
