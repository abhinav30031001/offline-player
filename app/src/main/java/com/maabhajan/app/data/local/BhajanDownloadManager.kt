package com.maabhajan.app.data.local

import android.content.Context
import com.maabhajan.app.data.model.Bhajan
import com.maabhajan.app.data.model.BhajanSource
import com.maabhajan.app.data.model.Song
import com.maabhajan.app.data.network.PolicyScope
import com.maabhajan.app.data.network.SecureHttp
import com.maabhajan.app.data.network.UrlPolicy
import com.maabhajan.app.data.network.YouTubeExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Audio-only offline download manager powered by YT Music's hardened extraction stack.
 * Writes atomically to filesDir/bhajans/<id>.<ext> via .part temp files.
 */
class BhajanDownloadManager(
    private val context: Context,
    private val libraryStore: BhajanLibraryStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val downloadClient by lazy {
        SecureHttp.newBuilder(PolicyScope.STREAM)
            .connectTimeout(20L, TimeUnit.SECONDS)
            .readTimeout(60L, TimeUnit.SECONDS)
            .callTimeout(0L, TimeUnit.SECONDS) // Allow long 1-hour chants
            .build()
    }

    private val imageClient by lazy {
        SecureHttp.newBuilder(PolicyScope.IMAGE)
            .connectTimeout(15L, TimeUnit.SECONDS)
            .readTimeout(20L, TimeUnit.SECONDS)
            .callTimeout(30L, TimeUnit.SECONDS)
            .build()
    }

    // Map of videoId -> progress percent (0..100)
    private val _activeProgress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val activeProgress: StateFlow<Map<String, Int>> = _activeProgress.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun clearError() {
        _lastError.value = null
    }

    fun isDownloading(videoId: String): Boolean = _activeProgress.value.containsKey(videoId)

    fun enqueueDownload(song: Song) {
        if (isDownloading(song.id)) return
        _activeProgress.update { it + (song.id to 0) }
        _lastError.value = null

        scope.launch {
            var activePart: File? = null
            try {
                val resolved = YouTubeExtractor.resolveAudioStream(song.id)
                    ?: throw IOException("Could not resolve audio stream for ${song.title}")
                if (resolved.url.contains(".m3u8", ignoreCase = true) ||
                    resolved.format.contains("HLS", ignoreCase = true)
                ) {
                    throw IOException("Audio stream returned HLS playlist; retry in a moment")
                }

                val ext = when {
                    resolved.format.contains("opus", ignoreCase = true) ||
                        resolved.format.contains("webm", ignoreCase = true) -> "webm"
                    else -> "m4a"
                }
                val partFile = File(libraryStore.audioDir, "${song.id}.$ext.part")
                val finalFile = File(libraryStore.audioDir, "${song.id}.$ext")
                activePart = partFile
                if (partFile.exists()) partFile.delete()

                val verifiedUrl = UrlPolicy.verifyOrThrow(resolved.url, PolicyScope.STREAM)
                val req = Request.Builder()
                    .url(verifiedUrl)
                    .header("User-Agent", resolved.userAgent)
                    .build()

                var totalRead = 0L
                var lastPct = 0
                downloadClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IOException("Download failed (HTTP ${resp.code})")
                    }
                    val body = resp.body ?: throw IOException("Empty audio response")
                    val contentLength = body.contentLength()
                    val requiredSpace = (if (contentLength > 0L) contentLength else 15L * 1024L * 1024L) + MIN_FREE_BUFFER_BYTES
                    if (libraryStore.audioDir.usableSpace < requiredSpace) {
                        throw IOException("Not enough free phone storage to save this bhajan")
                    }
                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                totalRead += read
                                if (totalRead > MAX_AUDIO_BYTES) {
                                    throw IOException("Audio exceeds 250 MB safety limit")
                                }
                                if (contentLength > 0L) {
                                    val pct = ((totalRead * 100L) / contentLength).toInt().coerceIn(0, 99)
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        _activeProgress.update { it + (song.id to pct) }
                                    }
                                }
                            }
                            output.fd.sync()
                        }
                    }
                    if (contentLength > 0L && totalRead != contentLength) {
                        throw IOException("Download incomplete (${totalRead}/${contentLength} bytes)")
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                val localThumb = downloadThumbnailIfAvailable(song.id, song.thumbnailUrl)
                val bhajan = Bhajan(
                    id = song.id,
                    title = song.title.trim().ifEmpty { "Bhajan" },
                    durationSec = song.durationSeconds.toLong().coerceAtLeast(0L),
                    sizeBytes = finalFile.length(),
                    localPath = finalFile.absolutePath,
                    localThumbPath = localThumb,
                    source = BhajanSource.DOWNLOADED
                )
                libraryStore.addOrReplace(bhajan)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _lastError.value = e.message ?: "Download failed"
            } finally {
                activePart?.let { if (it.exists()) runCatching { it.delete() } }
                _activeProgress.update { it - song.id }
            }
        }
    }

    private fun downloadThumbnailIfAvailable(videoId: String, thumbUrl: String): String? {
        if (thumbUrl.isBlank()) return null
        if (!UrlPolicy.isAllowed(thumbUrl, PolicyScope.IMAGE)) return null
        return runCatching {
            val out = File(libraryStore.thumbDir, "$videoId.jpg")
            val req = Request.Builder().url(thumbUrl).build()
            imageClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.size > 2 * 1024 * 1024) return null
                out.writeBytes(bytes)
                out.absolutePath
            }
        }.getOrNull()
    }

    companion object {
        private const val MAX_AUDIO_BYTES = 250L * 1024L * 1024L
        private const val MIN_FREE_BUFFER_BYTES = 20L * 1024L * 1024L
    }
}
