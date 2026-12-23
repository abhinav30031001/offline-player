package com.maabhajan.app.player

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.maabhajan.app.data.local.BhajanLibraryStore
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
 * Zero network calls, instant seek, gapless Repeat 1, and Sleep Timer with 3s fade-out.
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
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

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

    init {
        player.repeatMode = if (_repeatOne.value) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                _isPlaying.value = playing
                if (playing) startProgressTicker() else { progressJob?.cancel(); saveResumePoint() }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    _durationMs.value = player.duration.coerceAtLeast(0L)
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
                _durationMs.value = player.duration.coerceAtLeast(0L)
                if (_sleepAtEndOfTrack.value && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    _sleepAtEndOfTrack.value = false
                    player.pause()
                }
            }
        })
        restoreLastPlayed()
    }

    private fun restoreLastPlayed() {
        val list = libraryStore.bhajans.value
        if (list.isEmpty()) return
        val lastId = resumeStore.lastBhajanId()
        val target = list.firstOrNull { it.id == lastId } ?: list.first()
        val startPos = if (target.id == lastId) resumeStore.lastPositionMs() else 0L
        prepareLocal(target, startPosMs = startPos, autoPlay = false)
    }

    fun playBhajan(bhajan: Bhajan, queue: List<Bhajan> = libraryStore.bhajans.value) {
        val playable = queue.filter { it.localPath.isNotBlank() && File(it.localPath).exists() }
        if (playable.isEmpty()) return
        val startIdx = playable.indexOfFirst { it.id == bhajan.id }.coerceAtLeast(0)
        val items = playable.map { toMediaItem(it) }
        player.setMediaItems(items, startIdx, 0L)
        player.volume = 1f
        player.prepare()
        player.play()
        _currentBhajan.value = playable[startIdx]
        resumeStore.save(playable[startIdx].id, 0L)
    }

    private fun prepareLocal(bhajan: Bhajan, startPosMs: Long, autoPlay: Boolean) {
        if (bhajan.localPath.isBlank() || !File(bhajan.localPath).exists()) return
        player.setMediaItem(toMediaItem(bhajan), startPosMs)
        player.volume = 1f
        player.prepare()
        player.playWhenReady = autoPlay
        _currentBhajan.value = bhajan
        _positionMs.value = startPosMs
    }

    private fun toMediaItem(bhajan: Bhajan): MediaItem {
        val uri = Uri.fromFile(File(bhajan.localPath))
        val metadata = MediaMetadata.Builder()
            .setTitle(bhajan.title)
            .build()
        return MediaItem.Builder()
            .setMediaId(bhajan.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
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
            player.volume = 1f
            player.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        val dur = player.duration.coerceAtLeast(0L)
        val next = (player.currentPosition + deltaMs).coerceIn(0L, dur)
        player.seekTo(next)
        _positionMs.value = next
        saveResumePoint()
    }

    fun seekTo(positionMs: Long) {
        val dur = player.duration.coerceAtLeast(0L)
        val target = positionMs.coerceIn(0L, dur)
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
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        }
    }

    fun toggleRepeatOne() {
        val next = !_repeatOne.value
        _repeatOne.value = next
        player.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
        libraryStore.updatePrefs { it.copy(repeatOne = next) }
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
                _durationMs.value = player.duration.coerceAtLeast(0L)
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
        if (loudnessEnhancer != null) return
        runCatching {
            loudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                setTargetGain(250) // Gentle +2.5 dB boost for consistent devotional loudness
                enabled = true
            }
        }
    }

    fun onBhajanDeleted(id: String) {
        if (_currentBhajan.value?.id == id) {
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
        player.release()
    }
}
