package com.maabhajan.app

import com.maabhajan.app.data.local.BhajanLibraryStore
import com.maabhajan.app.data.model.AppLanguage
import com.maabhajan.app.data.model.Bhajan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class BhajanLibraryStoreTest {

    @Test
    fun addFavoriteReorderAndReload() {
        val tempDir: File = createTempDirectory("maabhajan_test").toFile()
        try {
            val store = BhajanLibraryStore(tempDir)
            store.addOrReplace(Bhajan(id = "1", title = "गायत्री मंत्र 108", durationSec = 342, sizeBytes = 5_100_000))
            store.addOrReplace(Bhajan(id = "2", title = "गणेश लक्ष्मी स्तोत्र", durationSec = 933, sizeBytes = 8_900_000))
            store.toggleFavorite("2")
            store.move("2", -1)
            store.toggleLanguage()
            store.cycleFontScale()

            // Reload from disk to confirm atomic persistence
            val reloaded = BhajanLibraryStore(tempDir)
            assertEquals(2, reloaded.bhajans.value.size)
            assertEquals("2", reloaded.bhajans.value.first().id)
            assertTrue(reloaded.bhajans.value.first().isFavorite)
            assertEquals(AppLanguage.ENGLISH, reloaded.prefs.value.language)
            assertEquals(1.15f, reloaded.prefs.value.fontScale, 0.001f)
            assertEquals(14_000_000L, reloaded.totalSizeBytes())
            assertEquals(1, reloaded.search("गायत्री").size)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
