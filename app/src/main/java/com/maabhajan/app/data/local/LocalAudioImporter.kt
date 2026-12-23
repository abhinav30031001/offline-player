package com.maabhajan.app.data.local

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.maabhajan.app.data.model.Bhajan
import com.maabhajan.app.data.model.BhajanSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * 100% offline multi-file SAF importer for migrating Mom's existing bhajans
 * (MP3/M4A/OGG/WEBM/WAV) into app-private storage with duration & title extraction.
 */
object LocalAudioImporter {

    private const val MAX_IMPORT_BYTES = 250L * 1024L * 1024L

    suspend fun importUris(
        context: Context,
        uris: List<Uri>,
        libraryStore: BhajanLibraryStore
    ): Int = withContext(Dispatchers.IO) {
        var importedCount = 0
        for (uri in uris) {
            runCatching {
                val (rawName, sizeHint) = queryDisplayNameAndSize(context, uri)
                if (sizeHint > MAX_IMPORT_BYTES) return@runCatching
                val minFree = (if (sizeHint > 0L) sizeHint else 10L * 1024L * 1024L) + 20L * 1024L * 1024L
                if (libraryStore.audioDir.usableSpace < minFree) return@runCatching
                val ext = rawName.substringAfterLast('.', "mp3")
                    .lowercase(Locale.US)
                    .takeIf { it in setOf("mp3", "m4a", "aac", "ogg", "opus", "webm", "wav", "flac") }
                    ?: "mp3"

                val id = stableIdFor(rawName, sizeHint, if (sizeHint <= 0L) uri.toString() else "")
                val dest = File(libraryStore.audioDir, "$id.$ext")
                val part = File(libraryStore.audioDir, "$id.$ext.part")

                if (libraryStore.bhajans.value.any { it.id == id } && dest.exists()) {
                    return@runCatching // Skip duplicate already in library
                }

                try {
                    var copiedBytes = 0L
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(part).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                copiedBytes += read
                                if (copiedBytes > MAX_IMPORT_BYTES) {
                                    return@runCatching
                                }
                                output.write(buffer, 0, read)
                            }
                            output.fd.sync()
                        }
                    } ?: return@runCatching

                    if (dest.exists()) dest.delete()
                    if (!part.renameTo(dest)) {
                        part.copyTo(dest, overwrite = true)
                        part.delete()
                    }
                } finally {
                    if (part.exists()) runCatching { part.delete() }
                }

                val durationSec = extractDurationSeconds(dest)
                val cleanTitle = rawName.substringBeforeLast('.').trim().ifEmpty { "Bhajan" }
                libraryStore.addOrReplace(
                    Bhajan(
                        id = id,
                        title = cleanTitle,
                        durationSec = durationSec,
                        sizeBytes = dest.length(),
                        localPath = dest.absolutePath,
                        source = BhajanSource.IMPORTED
                    )
                )
                importedCount++
            }
        }
        importedCount
    }

    private fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = "bhajan.mp3"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) name = c.getString(nameIdx)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
                }
            }
        }
        return name to size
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

    private fun stableIdFor(name: String, size: Long, salt: String = ""): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$name|$size|$salt".toByteArray(Charsets.UTF_8))
        return "imp_" + digest.take(6).joinToString("") { "%02x".format(it) }
    }
}
