package com.maabhajan.app.player

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.maabhajan.app.R
import com.maabhajan.app.data.local.BhajanLibraryStore
import com.maabhajan.app.data.model.AppLanguage
import com.maabhajan.app.data.model.Bhajan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * 100% offline ExoPlayer controller. Only plays local files from app-private storage.
 * Zero network calls, instant seek, gapless Repeat 1, live queue sync, and Sleep Timer with 3s fade-out.
 */
class BhajanPlayerManager(
    private val context: Context,
    private val libraryStore: BhajanLibraryStore,
    private val resumeStore: ResumePositionStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .build()

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var consecutiveErrors = 0

    private val _currentBhajan = MutableStateFlow<Bhajan?>(null)
    val currentBhajan: StateFlow<Bhajan?> = _currentBhajan.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _repeatOne = MutableStateFlow(libraryStore.prefs.value.repeatOne)
    val repeatOne: StateFlow<Boolean> = _repeatOne.asStateFlow()

    private val _sleepRemainingSec = MutableStateFlow<Int?>(null)
    val sleepRemainingSec: StateFlow<Int?> = _sleepRemainingSec.asStateFlow()

    private val _sleepAtEndOfTrack = MutableStateFlow(false)
    val sleepAtEndOfTrack: StateFlow<Boolean> = _sleepAtEndOfTrack.asStateFlow()

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError.asStateFlow()

    var onRepeatModeChanged: ((Boolean) -> Unit)? = null

    fun clearPlayerError() {
        _playerError.value = null
    }

    init {
        player.repeatMode = if (_repeatOne.value) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                _isPlaying.value = playing
                if (playing) {
                    consecutiveErrors = 0
                    startProgressTicker()
                } else {
                    progressJob?.cancel()
                    saveResumePoint()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    val dur = resolveDurationMs()
                    _durationMs.value = dur
                    attachLoudnessEnhancer()
                } else if (state == Player.STATE_ENDED && _sleepAtEndOfTrack.value) {
                    _sleepAtEndOfTrack.value = false
                    player.pause()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val id = mediaItem?.mediaId ?: return
                val match = libraryStore.bhajans.value.firstOrNull { it.id == id }
                _currentBhajan.value = match
                _durationMs.value = resolveDurationMs(match)
                if (_sleepAtEndOfTrack.value &&
                    (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
                ) {
                    _sleepAtEndOfTrack.value = false
                    player.pause()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val title = _currentBhajan.value?.title ?: "bhajan"
                _playerError.value = "Could not play \"$title\" (${error.errorCodeName})"
                consecutiveErrors++
                if (consecutiveErrors < 2 && player.mediaItemCount > 1 && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                } else {
                    player.stop()
                    _isPlaying.value = false
                }
            }
        })

        // Keep Now Playing metadata live on rename, favorite toggle, or storage shrink
        scope.launch {
            libraryStore.bhajans.collect { list ->
                val activeId = _currentBhajan.value?.id ?: return@collect
                val fresh = list.firstOrNull { it.id == activeId }
                if (fresh != null && fresh != _currentBhajan.value) {
                    _currentBhajan.value = fresh
                    if (player.duration == C.TIME_UNSET && fresh.durationSec > 0L) {
                        _durationMs.value = fresh.durationSec * 1000L
                    }
                }
            }
        }

        restoreLastPlayed()
    }

    private fun resolveDurationMs(bhajan: Bhajan? = _currentBhajan.value): Long {
        val raw = player.duration
        if (raw != C.TIME_UNSET && raw > 0L) return raw
        val fallbackSec = bhajan?.durationSec ?: 0L
        return if (fallbackSec > 0L) fallbackSec * 1000L else 0L
    }

    private fun restoreLastPlayed() {
        val playable = libraryStore.bhajans.value.filter { it.localPath.isNotBlank() && File(it.localPath).exists() }
        if (playable.isEmpty()) return
        val lastId = resumeStore.lastBhajanId()
        val startIdx = playable.indexOfFirst { it.id == lastId }.coerceAtLeast(0)
        val target = playable[startIdx]
        val startPos = if (target.id == lastId) resumeStore.lastPositionMs().coerceAtLeast(0L) else 0L
        val items = playable.map { toMediaItem(it) }
        player.setMediaItems(items, startIdx, startPos)
        player.volume = 1f
        player.prepare()
        player.playWhenReady = false
        _currentBhajan.value = target
        _positionMs.value = startPos
        _durationMs.value = resolveDurationMs(target)
    }

    fun playBhajan(bhajan: Bhajan, queue: List<Bhajan> = libraryStore.bhajans.value) {
        val playable = queue.filter { it.localPath.isNotBlank() && File(it.localPath).exists() }
        if (playable.isEmpty()) return
        val startIdx = playable.indexOfFirst { it.id == bhajan.id }.coerceAtLeast(0)
        val items = playable.map { toMediaItem(it) }
        consecutiveErrors = 0
        _playerError.value = null
        player.setMediaItems(items, startIdx, 0L)
        player.volume = 1f
        player.prepare()
        player.play()
        _currentBhajan.value = playable[startIdx]
        _positionMs.value = 0L
        _durationMs.value = resolveDurationMs(playable[startIdx])
        resumeStore.save(playable[startIdx].id, 0L)
    }

    private val defaultArtworkBytes: ByteArray? by lazy {
        runCatching {
            context.resources.openRawResource(R.drawable.bhajan_logo_art).use { it.readBytes() }
        }.getOrNull()
    }

    private fun resolveArtworkBytes(bhajan: Bhajan): ByteArray? {
        val thumbPath = bhajan.localThumbPath
        if (!thumbPath.isNullOrBlank()) {
            val f = File(thumbPath)
            if (f.isFile && f.length() in 1L..(2L * 1024L * 1024L)) {
                runCatching { return f.readBytes() }
            }
        }
        return defaultArtworkBytes
    }

    private fun toMediaItem(bhajan: Bhajan): MediaItem {
        val uri = Uri.fromFile(File(bhajan.localPath))
        val isHindi = libraryStore.prefs.value.language == AppLanguage.HINDI
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(bhajan.title)
            .setArtist(if (isHindi) "अनीता माँ के भजन" else "Anita Maa's Bhajans")
            .setAlbumTitle(if (isHindi) "ऑफ़लाइन भजन" else "Offline Bhajan")
        resolveArtworkBytes(bhajan)?.let { bytes ->
            metaBuilder.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        return MediaItem.Builder()
            .setMediaId(bhajan.id)
            .setUri(uri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.mediaItemCount == 0) {
                libraryStore.bhajans.value.firstOrNull()?.let { playBhajan(it) }
                return
            }
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.volume = 1f
            player.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        val dur = resolveDurationMs()
        val rawTarget = (player.currentPosition + deltaMs).coerceAtLeast(0L)
        val next = if (dur > 0L) rawTarget.coerceAtMost(dur) else rawTarget
        player.seekTo(next)
        _positionMs.value = next
        saveResumePoint()
    }

    fun seekTo(positionMs: Long) {
        val dur = resolveDurationMs()
        val rawTarget = positionMs.coerceAtLeast(0L)
        val target = if (dur > 0L) rawTarget.coerceAtMost(dur) else rawTarget
        player.seekTo(target)
        _positionMs.value = target
        saveResumePoint()
    }

    fun next() {
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        }
    }

    fun previous() {
        if (player.currentPosition > 4_000L) {
            player.seekTo(0L)
            _positionMs.value = 0L
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        }
    }

    fun toggleRepeatOne() {
        val next = !_repeatOne.value
        _repeatOne.value = next
        player.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
        libraryStore.updatePrefs { it.copy(repeatOne = next) }
        onRepeatModeChanged?.invoke(next)
    }

    /** Keeps ExoPlayer's live queue aligned after moving a bhajan up/down in the list. */
    fun syncQueueOrder(orderedIds: List<String>) {
        if (player.mediaItemCount <= 1) return
        val orderMap = orderedIds.withIndex().associate { (idx, id) -> id to idx }
        val currentIds = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        // Only reorder if the queue contains the same set of IDs (e.g. All Bhajans view)
        if (currentIds.size != orderedIds.size || currentIds.toSet() != orderMap.keys) return
        val desired = currentIds.sortedBy { orderMap[it] ?: Int.MAX_VALUE }
        val working = currentIds.toMutableList()
        for (targetIdx in desired.indices) {
            val wantedId = desired[targetIdx]
            val curIdx = working.indexOf(wantedId)
            if (curIdx > targetIdx) {
                player.moveMediaItem(curIdx, targetIdx)
                val moved = working.removeAt(curIdx)
                working.add(targetIdx, moved)
            }
        }
    }

    /**
     * Seamlessly replaces a MediaItem's underlying file (e.g. after Shrink Storage)
     * so ExoPlayer never reads from a deleted old file.
     */
    fun onTrackFileReplaced(updated: Bhajan, deleteOldFile: File?) {
        val wasCurrent = _currentBhajan.value?.id == updated.id
        val wasPlayWhenReady = player.playWhenReady
        val savedPos = player.currentPosition.coerceAtLeast(0L)
        for (i in 0 until player.mediaItemCount) {
            if (player.getMediaItemAt(i).mediaId == updated.id) {
                player.replaceMediaItem(i, toMediaItem(updated))
                if (wasCurrent && i == player.currentMediaItemIndex) {
                    val newDur = resolveDurationMs(updated)
                    val safePos = if (newDur > 0L) savedPos.coerceAtMost(newDur) else savedPos
                    player.prepare()
                    player.seekTo(safePos)
                    player.playWhenReady = wasPlayWhenReady
                    _currentBhajan.value = updated
                    _positionMs.value = safePos
                    _durationMs.value = newDur
                }
                break
            }
        }
        if (deleteOldFile != null) {
            runCatching {
                val base = libraryStore.audioDir.canonicalFile.path + File.separator
                val target = deleteOldFile.canonicalFile
                if (target.path.startsWith(base) && target.path != File(updated.localPath).canonicalPath) {
                    target.delete()
                }
            }
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        _sleepAtEndOfTrack.value = false
        if (minutes == null || minutes <= 0) {
            _sleepRemainingSec.value = null
            player.volume = 1f
            return
        }
        sleepTimerJob = scope.launch {
            var remaining = minutes * 60
            _sleepRemainingSec.value = remaining
            while (remaining > 0) {
                delay(1_000L)
                if (!player.isPlaying) continue
                remaining -= 1
                _sleepRemainingSec.value = remaining
                if (remaining in 1..3) {
                    player.volume = remaining / 3f
                }
            }
            player.pause()
            player.volume = 1f
            _sleepRemainingSec.value = null
            saveResumePoint()
        }
    }

    fun setSleepAtEndOfTrack(enabled: Boolean) {
        sleepTimerJob?.cancel()
        _sleepRemainingSec.value = null
        _sleepAtEndOfTrack.value = enabled
        player.volume = 1f
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var ticks = 0
            while (player.isPlaying) {
                _positionMs.value = player.currentPosition.coerceAtLeast(0L)
                _durationMs.value = resolveDurationMs()
                ticks++
                if (ticks % 10 == 0) saveResumePoint()
                delay(500L)
            }
        }
    }

    private fun saveResumePoint() {
        val id = _currentBhajan.value?.id ?: return
        resumeStore.save(id, player.currentPosition)
    }

    private fun attachLoudnessEnhancer() {
        val sessionId = player.audioSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        if (loudnessEnhancer != null && attachedSessionId == sessionId) return
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        runCatching {
            loudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                setTargetGain(250) // Gentle +2.5 dB boost for consistent devotional loudness
                enabled = true
            }
            attachedSessionId = sessionId
        }
    }

    fun onBhajanDeleted(id: String) {
        if (_currentBhajan.value?.id == id) {
            sleepTimerJob?.cancel()
            _sleepRemainingSec.value = null
            _sleepAtEndOfTrack.value = false
            player.stop()
            player.clearMediaItems()
            _currentBhajan.value = null
            _positionMs.value = 0L
            _durationMs.value = 0L
            resumeStore.clear()
            return
        }
        for (i in 0 until player.mediaItemCount) {
            if (player.getMediaItemAt(i).mediaId == id) {
                player.removeMediaItem(i)
                break
            }
        }
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        saveResumePoint()
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        player.release()
    }
}
