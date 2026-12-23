package com.maabhajan.app

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.maabhajan.app.data.local.LocalAudioImporter
import com.maabhajan.app.data.model.Bhajan
import com.maabhajan.app.data.network.AppUpdater
import com.maabhajan.app.player.BhajanPlayerService
import com.maabhajan.app.reminders.MorningBellScheduler
import com.maabhajan.app.ui.screens.HomeScreen
import com.maabhajan.app.ui.sheets.AddBhajanSheet
import com.maabhajan.app.ui.sheets.BhajanMenuSheet
import com.maabhajan.app.ui.sheets.MorningBellSheet
import com.maabhajan.app.ui.sheets.SleepTimerSheet
import com.maabhajan.app.ui.strings.ProvideAppStrings
import com.maabhajan.app.ui.theme.MaaBhajanTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onStart() {
        super.onStart()
        // Connects to BhajanPlayerService so lockscreen & background notification work cleanly
        val sessionToken = SessionToken(this, ComponentName(this, BhajanPlayerService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
    }

    override fun onStop() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppUpdater.cleanupOldUpdates(this)
        val app = application as MaaBhajanApp
        val store = app.libraryStore
        val downloader = app.downloadManager
        val player = app.playerManager

        setContent {
            val scope = rememberCoroutineScope()
            val prefs by store.prefs.collectAsState()
            val bhajans by store.bhajans.collectAsState()
            val activeProgress by downloader.activeProgress.collectAsState()
            val lastDownloadError by downloader.lastError.collectAsState()
            val currentBhajan by player.currentBhajan.collectAsState()
            val isPlaying by player.isPlaying.collectAsState()
            val positionMs by player.positionMs.collectAsState()
            val durationMs by player.durationMs.collectAsState()
            val repeatOne by player.repeatOne.collectAsState()
            val sleepRemainingSec by player.sleepRemainingSec.collectAsState()
            val sleepAtEndOfTrack by player.sleepAtEndOfTrack.collectAsState()

            var showTimer by remember { mutableStateOf(false) }
            var showAdd by remember { mutableStateOf(false) }
            var showBell by remember { mutableStateOf(false) }
            var menuBhajan by remember { mutableStateOf<Bhajan?>(null) }
            var availableUpdate by remember { mutableStateOf<AppUpdater.UpdateInfo?>(null) }

            val notificationPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments()
            ) { uris ->
                if (uris.isNotEmpty()) {
                    scope.launch {
                        val count = LocalAudioImporter.importUris(this@MainActivity, uris, store)
                        Toast.makeText(
                            this@MainActivity,
                            "Imported $count audio file(s)",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            // Strictly offline-first: only check for app updates when Add sheet opens
            LaunchedEffect(showAdd) {
                if (showAdd && availableUpdate == null) {
                    val res = AppUpdater.checkForUpdate(this@MainActivity)
                    if (res is AppUpdater.CheckResult.Available) {
                        availableUpdate = res.info
                    }
                }
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            MaaBhajanTheme(fontScale = prefs.fontScale) {
                ProvideAppStrings(language = prefs.language) {
                    HomeScreen(
                        bhajans = bhajans,
                        totalSizeBytes = bhajans.sumOf { it.sizeBytes },
                        currentBhajan = currentBhajan,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        repeatOne = repeatOne,
                        sleepRemainingSec = sleepRemainingSec,
                        sleepAtEndOfTrack = sleepAtEndOfTrack,
                        onPlayBhajan = { player.playBhajan(it, bhajans) },
                        onTogglePlayPause = { player.togglePlayPause() },
                        onSeekBy = { player.seekBy(it) },
                        onSeekTo = { player.seekTo(it) },
                        onNext = { player.next() },
                        onPrevious = { player.previous() },
                        onToggleRepeatOne = { player.toggleRepeatOne() },
                        onOpenTimer = { showTimer = true },
                        onOpenAdd = { showAdd = true },
                        onOpenBell = { showBell = true },
                        onToggleLanguage = { store.toggleLanguage() },
                        onCycleFontScale = { store.cycleFontScale() },
                        onOpenMenu = { menuBhajan = it }
                    )

                    if (showAdd) {
                        val savedIds = remember(bhajans) { bhajans.map { it.id }.toSet() }
                        AddBhajanSheet(
                            savedIds = savedIds,
                            activeProgress = activeProgress,
                            lastError = lastDownloadError,
                            onFetchMetadata = { id -> downloader.fetchMetadataForId(id) },
                            onDownloadSong = { downloader.enqueueDownload(it) },
                            onDownloadMany = { downloader.enqueueMany(it) },
                            onImportFromPhone = { importLauncher.launch(arrayOf("audio/*")) },
                            onClearError = { downloader.clearError() },
                            onDismiss = { showAdd = false }
                        )
                    }

                    if (showTimer) {
                        SleepTimerSheet(
                            remainingSec = sleepRemainingSec,
                            atEndOfTrack = sleepAtEndOfTrack,
                            onSelectMinutes = { player.setSleepTimerMinutes(it) },
                            onSelectEndOfTrack = { player.setSleepAtEndOfTrack(true) },
                            onDismiss = { showTimer = false }
                        )
                    }

                    if (showBell) {
                        MorningBellSheet(
                            language = prefs.language,
                            enabled = prefs.morningBellEnabled,
                            hour = prefs.morningBellHour,
                            minute = prefs.morningBellMinute,
                            onUpdate = { enabled, h, m ->
                                store.updatePrefs {
                                    it.copy(
                                        morningBellEnabled = enabled,
                                        morningBellHour = h,
                                        morningBellMinute = m
                                    )
                                }
                                if (enabled) {
                                    MorningBellScheduler.schedule(this@MainActivity, h, m)
                                } else {
                                    MorningBellScheduler.cancel(this@MainActivity)
                                }
                            },
                            onDismiss = { showBell = false }
                        )
                    }

                    menuBhajan?.let { target ->
                        val idx = bhajans.indexOfFirst { it.id == target.id }
                        BhajanMenuSheet(
                            bhajan = target,
                            canMoveUp = idx > 0,
                            canMoveDown = idx in 0 until bhajans.lastIndex,
                            onToggleFavorite = { store.toggleFavorite(target.id) },
                            onMoveUp = { store.move(target.id, -1) },
                            onMoveDown = { store.move(target.id, 1) },
                            onRename = { store.rename(target.id, it) },
                            onDelete = {
                                player.onBhajanDeleted(target.id)
                                store.delete(target.id)
                            },
                            onDismiss = { menuBhajan = null }
                        )
                    }
                }
            }
        }
    }
}
