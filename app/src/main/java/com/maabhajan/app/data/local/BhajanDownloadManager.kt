package com.maabhajan.app.data.local

import android.content.Context
import android.media.MediaMetadataRetriever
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Fast, parallel audio-only offline download manager.
 * - Uses chunked HTTP Range requests (2 MB chunks) to avoid YouTube single-GET throttling.
 * - Supports multiple simultaneous downloads (up to 3 concurrent via Semaphore).
 * - Writes atomically to filesDir/bhajans/<id>.<ext> via .part temp files.
 */
class BhajanDownloadManager(
    private val context: Context,
    private val libraryStore: BhajanLibraryStore
) {
    var onTrackFileReplaced: ((Bhajan, File?) -> Unit)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val concurrencyLimit = Semaphore(MAX_CONCURRENT_DOWNLOADS)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val downloadClient by lazy {
        SecureHttp.newBuilder(PolicyScope.STREAM)
            .connectTimeout(15L, TimeUnit.SECONDS)
            .readTimeout(30L, TimeUnit.SECONDS)
            .callTimeout(0L, TimeUnit.SECONDS)
            .build()
    }

    private val apiClient by lazy {
        SecureHttp.newBuilder(PolicyScope.API)
            .connectTimeout(10L, TimeUnit.SECONDS)
            .readTimeout(15L, TimeUnit.SECONDS)
            .build()
    }

    private val imageClient by lazy {
        SecureHttp.newBuilder(PolicyScope.IMAGE)
            .connectTimeout(10L, TimeUnit.SECONDS)
            .readTimeout(15L, TimeUnit.SECONDS)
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

    fun isDownloading(videoId: String): Boolean = activeJobs.containsKey(videoId)

    fun cancel(videoId: String) {
        activeJobs.remove(videoId)?.cancel()
        _activeProgress.update { it - videoId }
    }

    /** Finds YouTube-downloaded bhajans whose bitrate exceeds 100 kbps. */
    fun shrinkEligible(list: List<Bhajan>): List<Bhajan> {
        return list.filter { b ->
            b.source == BhajanSource.DOWNLOADED &&
                b.durationSec > 0L &&
                ((b.sizeBytes * 8L) / b.durationSec) > 100_000L
        }
    }

    /**
     * Re-downloads large YouTube bhajans in compact Opus (~50-70 kbps) and swaps
     * the file only if strictly smaller — keeping exact title, favorite, order & thumbnail.
     */
    fun shrinkLargeBhajans(existingList: List<Bhajan>) {
        val targets = shrinkEligible(existingList)
        targets.forEach { existing ->
            if (isDownloading(existing.id)) return@forEach
            _activeProgress.update { it + (existing.id to 0) }
            _lastError.value = null
            val job = scope.launch {
                var activePart: File? = null
                try {
                    concurrencyLimit.withPermit {
                        val resolved = YouTubeExtractor.resolveAudioStream(existing.id, forceFresh = true, progressiveOnly = true)
                            ?: throw IOException("Could not resolve compact audio for ${existing.title}")
                        if (resolved.url.contains(".m3u8", ignoreCase = true) ||
                            resolved.format.contains("HLS", ignoreCase = true)
                        ) {
                            throw IOException("HLS returned for ${existing.title}; skipped")
                        }
                        val ext = if (resolved.format.contains("opus", ignoreCase = true) ||
                            resolved.format.contains("webm", ignoreCase = true)
                        ) "webm" else "m4a"
                        val partFile = File(libraryStore.audioDir, "${existing.id}.shrink.$ext.part")
                        val finalFile = File(libraryStore.audioDir, "${existing.id}.$ext")
                        activePart = partFile
                        if (partFile.exists()) partFile.delete()

                        val verifiedUrl = UrlPolicy.verifyOrThrow(resolved.url, PolicyScope.STREAM)
                        val totalSize = probeContentLength(verifiedUrl, resolved.userAgent)
                        val requiredSpace = (if (totalSize > 0L) totalSize else 15L * 1024L * 1024L) + MIN_FREE_BUFFER_BYTES
                        if (libraryStore.audioDir.usableSpace < requiredSpace) {
                            throw IOException("Not enough free storage to shrink ${existing.title}")
                        }
                        if (totalSize > 0L) {
                            downloadChunked(verifiedUrl, resolved.userAgent, totalSize, partFile, existing.id)
                        } else {
                            downloadSingleStream(verifiedUrl, resolved.userAgent, partFile, existing.id)
                        }

                        // Only replace if actually smaller!
                        if (partFile.length() in 1 until existing.sizeBytes) {
                            val oldFile = existing.localPath.takeIf { it.isNotBlank() }?.let { File(it) }
                            if (finalFile.exists() && finalFile.canonicalPath != oldFile?.canonicalPath) {
                                finalFile.delete()
                            }
                            if (!partFile.renameTo(finalFile)) {
                                partFile.copyTo(finalFile, overwrite = true)
                                partFile.delete()
                            }
                            val updated = existing.copy(
                                sizeBytes = finalFile.length(),
                                localPath = finalFile.absolutePath
                            )
                            libraryStore.addOrReplace(updated)
                            val differentOld = oldFile?.takeIf {
                                runCatching { it.canonicalPath != finalFile.canonicalPath }.getOrDefault(false)
                            }
                            val callback = onTrackFileReplaced
                            if (callback != null) {
                                withContext(Dispatchers.Main) { callback(updated, differentOld) }
                            } else if (differentOld != null) {
                                runCatching {
                                    if (differentOld.canonicalFile.path.startsWith(libraryStore.audioDir.canonicalFile.path + File.separator)) {
                                        differentOld.delete()
                                    }
                                }
                            }
                        } else {
                            partFile.delete()
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _lastError.value = e.message ?: "Shrink failed"
                } finally {
                    activePart?.let { if (it.exists()) runCatching { it.delete() } }
                    activeJobs.remove(existing.id)
                    _activeProgress.update { it - existing.id }
                }
            }
            activeJobs[existing.id] = job
        }
    }

    fun enqueueMany(songs: List<Song>) {
        songs.forEach { enqueueDownload(it) }
    }

    /** Fetches real Hindi/English title and thumbnail for pasted YouTube links. */
    suspend fun fetchMetadataForId(videoId: String): Song = withContext(Dispatchers.IO) {
        val fallbackThumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        try {
            val url = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json"
            val verified = UrlPolicy.verifyOrThrow(url, PolicyScope.API)
            val req = Request.Builder().url(verified).build()
            apiClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Song(id = videoId, title = "Bhajan ($videoId)", artist = "YouTube", thumbnailUrl = fallbackThumb)
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val title = json.optString("title", "").trim().ifEmpty { "Bhajan ($videoId)" }
                val author = json.optString("author_name", "").trim().ifEmpty { "YouTube" }
                val thumb = json.optString("thumbnail_url", "").trim().ifEmpty { fallbackThumb }
                Song(id = videoId, title = title, artist = author, thumbnailUrl = thumb)
            }
        } catch (_: Exception) {
            Song(id = videoId, title = "Bhajan ($videoId)", artist = "YouTube", thumbnailUrl = fallbackThumb)
        }
    }

    fun enqueueDownload(song: Song) {
        if (isDownloading(song.id)) return
        _activeProgress.update { it + (song.id to 0) }
        _lastError.value = null

        val job = scope.launch {
            var activePart: File? = null
            try {
                concurrencyLimit.withPermit {
                    if (_activeProgress.value.size > 1) {
                        kotlinx.coroutines.delay(kotlin.random.Random.nextLong(1_200L, 2_600L))
                    }
                    val resolved = YouTubeExtractor.resolveAudioStream(song.id, progressiveOnly = true)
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
                    val totalSize = probeContentLength(verifiedUrl, resolved.userAgent)
                    val requiredSpace = (if (totalSize > 0L) totalSize else 15L * 1024L * 1024L) + MIN_FREE_BUFFER_BYTES
                    if (libraryStore.audioDir.usableSpace < requiredSpace) {
                        throw IOException("Not enough free phone storage to save this bhajan")
                    }

                    if (totalSize > 0L) {
                        downloadChunked(
                            url = verifiedUrl,
                            userAgent = resolved.userAgent,
                            totalSize = totalSize,
                            dest = partFile,
                            songId = song.id
                        )
                    } else {
                        downloadSingleStream(
                            url = verifiedUrl,
                            userAgent = resolved.userAgent,
                            dest = partFile,
                            songId = song.id
                        )
                    }

                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }

                    val localThumb = downloadThumbnailIfAvailable(song.id, song.thumbnailUrl)
                    val durationSec = if (song.durationSeconds > 0L) {
                        song.durationSeconds
                    } else {
                        extractDurationSeconds(finalFile)
                    }

                    val previousPath = libraryStore.bhajans.value.firstOrNull { it.id == song.id }?.localPath
                    val savedBhajan = Bhajan(
                        id = song.id,
                        title = song.title.trim().ifEmpty { "Bhajan" },
                        durationSec = durationSec,
                        sizeBytes = finalFile.length(),
                        localPath = finalFile.absolutePath,
                        localThumbPath = localThumb,
                        source = BhajanSource.DOWNLOADED
                    )
                    libraryStore.addOrReplace(savedBhajan)
                    if (!previousPath.isNullOrBlank()) {
                        val oldFile = File(previousPath)
                        val differentOld = oldFile.takeIf {
                            runCatching { it.canonicalPath != finalFile.canonicalPath }.getOrDefault(false)
                        }
                        if (differentOld != null) {
                            val callback = onTrackFileReplaced
                            if (callback != null) {
                                withContext(Dispatchers.Main) { callback(savedBhajan, differentOld) }
                            } else {
                                runCatching {
                                    if (differentOld.canonicalFile.path.startsWith(libraryStore.audioDir.canonicalFile.path + File.separator)) {
                                        differentOld.delete()
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _lastError.value = e.message ?: "Download failed"
            } finally {
                activePart?.let { if (it.exists()) runCatching { it.delete() } }
                activeJobs.remove(song.id)
                _activeProgress.update { it - song.id }
            }
        }
        activeJobs[song.id] = job
    }

    private fun probeContentLength(url: String, userAgent: String): Long {
        val fromQuery = Regex("[?&]clen=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()
        if (fromQuery != null && fromQuery > 0L) return fromQuery

        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Range", "bytes=0-0")
                .build()
            downloadClient.newCall(req).execute().use { resp ->
                val cr = resp.header("Content-Range") ?: return@use -1L
                cr.substringAfter('/', "").toLongOrNull() ?: -1L
            }
        }.getOrDefault(-1L)
    }

    private fun downloadChunked(
        url: String,
        userAgent: String,
        totalSize: Long,
        dest: File,
        songId: String
    ) {
        if (totalSize > MAX_AUDIO_BYTES) {
            throw IOException("Audio exceeds 250 MB safety limit")
        }
        var downloaded = 0L
        var lastPct = 0
        var stopLoop = false
        FileOutputStream(dest).use { output ->
            val buffer = ByteArray(IO_BUFFER_BYTES)
            while (downloaded < totalSize && !stopLoop) {
                val end = (downloaded + CHUNK_SIZE_BYTES - 1L).coerceAtMost(totalSize - 1L)
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", userAgent)
                    .header("Range", "bytes=$downloaded-$end")
                    .build()
                downloadClient.newCall(req).execute().use { resp ->
                    if (resp.code != 206 && resp.code != 200) {
                        throw IOException("Download failed (HTTP ${resp.code})")
                    }
                    val body = resp.body ?: throw IOException("Empty audio chunk")
                    var chunkRead = 0L
                    body.byteStream().use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            chunkRead += read
                            downloaded += read
                            val pct = ((downloaded * 100L) / totalSize).toInt().coerceIn(0, 99)
                            if (pct != lastPct) {
                                lastPct = pct
                                _activeProgress.update { it + (songId to pct) }
                            }
                        }
                    }
                    if (chunkRead == 0L) {
                        throw IOException("Download stalled before completing")
                    }
                    // If server ignored Range and sent full 200 body, stop loop
                    if (resp.code == 200) stopLoop = true
                }
            }
            output.fd.sync()
        }
        if (downloaded != totalSize) {
            throw IOException("Download incomplete ($downloaded/$totalSize bytes)")
        }
    }

    private fun downloadSingleStream(
        url: String,
        userAgent: String,
        dest: File,
        songId: String
    ) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()
        var totalRead = 0L
        var lastPct = 0
        downloadClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Download failed (HTTP ${resp.code})")
            val body = resp.body ?: throw IOException("Empty audio response")
            val contentLength = body.contentLength()
            body.byteStream().use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(IO_BUFFER_BYTES)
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
                                _activeProgress.update { it + (songId to pct) }
                            }
                        }
                    }
                    output.fd.sync()
                }
            }
            if (contentLength > 0L && totalRead != contentLength) {
                throw IOException("Download incomplete ($totalRead/$contentLength bytes)")
            }
        }
    }

    private fun extractDurationSeconds(file: File): Long {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            (ms / 1000L).coerceAtLeast(0L)
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { mmr.release() }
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
        private const val MAX_CONCURRENT_DOWNLOADS = 1
        private const val CHUNK_SIZE_BYTES = 2L * 1024L * 1024L // 2 MB Range chunks bypass YT throttling
        private const val IO_BUFFER_BYTES = 64 * 1024 // 64 KB buffer
        private const val MAX_AUDIO_BYTES = 250L * 1024L * 1024L
        private const val MIN_FREE_BUFFER_BYTES = 20L * 1024L * 1024L
    }
}
