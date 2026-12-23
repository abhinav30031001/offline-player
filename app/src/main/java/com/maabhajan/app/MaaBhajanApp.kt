package com.maabhajan.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.maabhajan.app.data.local.BhajanDownloadManager
import com.maabhajan.app.data.local.BhajanLibraryStore
import com.maabhajan.app.data.local.ExtractorPrefs
import com.maabhajan.app.player.BhajanPlayerManager
import com.maabhajan.app.player.ResumePositionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MaaBhajanApp : Application() {

    lateinit var libraryStore: BhajanLibraryStore
        private set
    lateinit var resumeStore: ResumePositionStore
        private set
    lateinit var downloadManager: BhajanDownloadManager
        private set
    lateinit var playerManager: BhajanPlayerManager
        private set

    val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        ExtractorPrefs.init(this)
        libraryStore = BhajanLibraryStore(this)
        libraryStore.cleanupOrphans()
        resumeStore = ResumePositionStore(this)
        downloadManager = BhajanDownloadManager(this, libraryStore)
        playerManager = BhajanPlayerManager(this, libraryStore, resumeStore)
        downloadManager.onTrackFileReplaced = { updated, oldFile ->
            playerManager.onTrackFileReplaced(updated, oldFile)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    PLAYBACK_CHANNEL_ID,
                    "Bhajan Playback",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Offline bhajan playback controls" }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    DOWNLOAD_CHANNEL_ID,
                    "Bhajan Downloads",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Progress while saving new bhajans offline" }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    REMINDER_CHANNEL_ID,
                    "Morning Bhajan Bell",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Daily gentle reminder for morning bhajans" }
            )
        }
    }

    companion object {
        const val PLAYBACK_CHANNEL_ID = "maa_bhajan_playback"
        const val DOWNLOAD_CHANNEL_ID = "maa_bhajan_downloads"
        const val REMINDER_CHANNEL_ID = "maa_bhajan_reminders"
    }
}
