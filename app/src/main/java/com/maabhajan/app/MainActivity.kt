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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
import com.maabhajan.app.ui.theme.CreamBorder
import com.maabhajan.app.ui.theme.CreamCard
import com.maabhajan.app.ui.theme.MaaBhajanTheme
import com.maabhajan.app.ui.theme.MaroonDeep
import com.maabhajan.app.ui.theme.SaffronPrimary
import com.maabhajan.app.ui.theme.TextPrimary
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onStart() {
        super.onStart()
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
            val playerError by player.playerError.collectAsState()

            var showTimer by remember { mutableStateOf(false) }
            var showAdd by remember { mutableStateOf(false) }
            var showBell by remember { mutableStateOf(false) }
            var showShrinkDialog by remember { mutableStateOf(false) }
            var menuBhajan by remember { mutableStateOf<Bhajan?>(null) }

            var availableUpdate by remember { mutableStateOf<AppUpdater.UpdateInfo?>(null) }
            var updateDismissed by remember { mutableStateOf(false) }
            var isUpdating by remember { mutableStateOf(false) }
            var updateProgress by remember { mutableIntStateOf(0) }
            var updateStatusError by remember { mutableStateOf<String?>(null) }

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

            // Strictly offline-first: only checks for updates when the user opens Add sheet
            LaunchedEffect(showAdd) {
                if (showAdd && availableUpdate == null) {
                    updateStatusError = null
                    when (val res = AppUpdater.checkForUpdate(this@MainActivity)) {
                        is AppUpdater.CheckResult.Available -> {
                            availableUpdate = res.info
                            updateDismissed = false
                        }
                        is AppUpdater.CheckResult.UpToDate -> {
                            updateStatusError = null
                        }
                        is AppUpdater.CheckResult.Error -> {
                            updateStatusError = res.message
                        }
                    }
                }
            }

            LaunchedEffect(playerError) {
                val err = playerError ?: return@LaunchedEffect
                Toast.makeText(this@MainActivity, err, Toast.LENGTH_LONG).show()
                player.clearPlayerError()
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
                    Box(modifier = Modifier.fillMaxSize()) {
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
                            onPlayBhajan = { target, queue -> player.playBhajan(target, queue) },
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
                            onOpenMenu = { menuBhajan = it },
                            onOptimizeStorage = { showShrinkDialog = true }
                        )

                        // Floating update pill notification (only visible when a newer release exists)
                        val updateInfo = availableUpdate
                        if (updateInfo != null && !updateDismissed) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CreamCard,
                                border = BorderStroke(1.dp, CreamBorder),
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .fillMaxWidth()
                                    .zIndex(10f)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SystemUpdate,
                                            contentDescription = null,
                                            tint = SaffronPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = if (isUpdating) {
                                                "Updating v${updateInfo.versionName}… $updateProgress%"
                                            } else {
                                                "Update v${updateInfo.versionName} available"
                                            },
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!isUpdating) {
                                            Button(
                                                onClick = {
                                                    isUpdating = true
                                                    updateProgress = 0
                                                    app.updateScope.launch {
                                                        val result = AppUpdater.downloadAndVerify(
                                                            context = this@MainActivity,
                                                            info = updateInfo,
                                                            onProgress = { updateProgress = it }
                                                        )
                                                        isUpdating = false
                                                        result.onSuccess { apk ->
                                                            when (val install = AppUpdater.launchInstall(this@MainActivity, apk)) {
                                                                is AppUpdater.InstallResult.Launched -> Unit
                                                                is AppUpdater.InstallResult.PermissionSettingsOpened ->
                                                                    Toast.makeText(
                                                                        this@MainActivity,
                                                                        "Allow unknown app installs, then tap Update again",
                                                                        Toast.LENGTH_LONG
                                                                    ).show()
                                                                is AppUpdater.InstallResult.Error ->
                                                                    Toast.makeText(
                                                                        this@MainActivity,
                                                                        install.message,
                                                                        Toast.LENGTH_LONG
                                                                    ).show()
                                                            }
                                                        }.onFailure { err ->
                                                            Toast.makeText(
                                                                this@MainActivity,
                                                                err.message ?: "Update failed",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                    }
                                                },
                                                shape = RoundedCornerShape(50),
                                                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                                            ) {
                                                Text("Update", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                            IconButton(
                                                onClick = { updateDismissed = true },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Dismiss",
                                                    tint = MaroonDeep,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (isUpdating) {
                                        LinearProgressIndicator(
                                            progress = { updateProgress / 100f },
                                            color = SaffronPrimary,
                                            trackColor = CreamBorder,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        if (showShrinkDialog) {
                            val eligible = remember(bhajans) { downloader.shrinkEligible(bhajans) }
                            val isHindi = prefs.language == com.maabhajan.app.data.model.AppLanguage.HINDI
                            AlertDialog(
                                onDismissRequest = { showShrinkDialog = false },
                                containerColor = CreamCard,
                                title = {
                                    Text(
                                        if (isHindi) "स्टोरेज कम करें" else "Shrink Storage",
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                },
                                text = {
                                    Text(
                                        if (eligible.isEmpty()) {
                                            if (isHindi) "सभी भजन पहले से ही कॉम्पैक्ट हैं।"
                                            else "All downloaded bhajans are already compact!"
                                        } else {
                                            if (isHindi) "${eligible.size} बड़े भजन (~160 kbps) को छोटा (~70 kbps) किया जाएगा। नाम, पसंदीदा और क्रम सुरक्षित रहेंगे।"
                                            else "Re-download ${eligible.size} large bhajan(s) as compact Opus (~70 kbps, 60% smaller). Titles, favorites, and order stay untouched."
                                        },
                                        color = TextPrimary
                                    )
                                },
                                confirmButton = {
                                    if (eligible.isNotEmpty()) {
                                        Button(
                                            onClick = {
                                                downloader.shrinkLargeBhajans(bhajans)
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    if (isHindi) "${eligible.size} भजन छोटे हो रहे हैं..." else "Shrinking ${eligible.size} bhajan(s) in background...",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                showShrinkDialog = false
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                                        ) {
                                            Text(if (isHindi) "छोटा करें" else "Shrink Now", color = Color.White)
                                        }
                                    } else {
                                        TextButton(onClick = { showShrinkDialog = false }) {
                                            Text(if (isHindi) "ठीक है" else "OK")
                                        }
                                    }
                                },
                                dismissButton = {
                                    if (eligible.isNotEmpty()) {
                                        TextButton(onClick = { showShrinkDialog = false }) {
                                            Text(if (isHindi) "रद्द करें" else "Cancel")
                                        }
                                    }
                                }
                            )
                        }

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
                                availableUpdate = availableUpdate,
                                isUpdating = isUpdating,
                                updateProgress = updateProgress,
                                updateStatusError = updateStatusError,
                                onStartUpdate = { updateInfo ->
                                    isUpdating = true
                                    updateProgress = 0
                                    app.updateScope.launch {
                                        val result = AppUpdater.downloadAndVerify(
                                            context = this@MainActivity,
                                            info = updateInfo,
                                            onProgress = { updateProgress = it }
                                        )
                                        isUpdating = false
                                        result.onSuccess { apk ->
                                            when (val install = AppUpdater.launchInstall(this@MainActivity, apk)) {
                                                is AppUpdater.InstallResult.Launched -> Unit
                                                is AppUpdater.InstallResult.PermissionSettingsOpened ->
                                                    Toast.makeText(
                                                        this@MainActivity,
                                                        "Allow unknown app installs, then tap Update again",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                is AppUpdater.InstallResult.Error ->
                                                    Toast.makeText(
                                                        this@MainActivity,
                                                        install.message,
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                            }
                                        }.onFailure { err ->
                                            Toast.makeText(
                                                this@MainActivity,
                                                err.message ?: "Update failed",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                },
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
                                onMoveUp = { store.move(target.id, -1); player.syncQueueOrder(store.bhajans.value.map { it.id }) },
                                onMoveDown = { store.move(target.id, 1); player.syncQueueOrder(store.bhajans.value.map { it.id }) },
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
}
