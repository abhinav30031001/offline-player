package com.maabhajan.app.data.local

import android.content.Context
import androidx.annotation.Keep
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.maabhajan.app.data.model.AppLanguage
import com.maabhajan.app.data.model.AppPrefs
import com.maabhajan.app.data.model.Bhajan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Single atomic offline catalog for all saved bhajans and user preferences.
 * Zero network calls. Zero database overhead.
 */
class BhajanLibraryStore(
    private val baseDir: File
) {
    constructor(context: Context) : this(context.filesDir)

    private val gson = Gson()
    private val lock = Any()
    private val libraryFile = File(baseDir, "library.json")
    val audioDir: File = File(baseDir, "bhajans").apply { mkdirs() }
    val thumbDir: File = File(baseDir, "thumbs").apply { mkdirs() }

    @Keep
    private data class CatalogEnvelope(
        @SerializedName("version") val version: Int = 1,
        @SerializedName("bhajans") val bhajans: List<Bhajan> = emptyList(),
        @SerializedName("prefs") val prefs: AppPrefs = AppPrefs()
    )

    private val _bhajans = MutableStateFlow<List<Bhajan>>(emptyList())
    val bhajans: StateFlow<List<Bhajan>> = _bhajans.asStateFlow()

    private val _prefs = MutableStateFlow(AppPrefs())
    private var loadSucceeded = false
    val prefs: StateFlow<AppPrefs> = _prefs.asStateFlow()

    init {
        loadFromDisk()
    }

    private fun loadFromDisk() = synchronized(lock) {
        if (!libraryFile.exists()) {
            _bhajans.value = emptyList()
            _prefs.value = AppPrefs()
            loadSucceeded = true
            return@synchronized
        }
        try {
            val raw = SafeAtomicFile.readBytes(libraryFile).toString(Charsets.UTF_8)
            val env = gson.fromJson(raw, CatalogEnvelope::class.java)
            _bhajans.value = (env?.bhajans ?: emptyList()).sortedBy { it.orderIndex }
            _prefs.value = env?.prefs ?: AppPrefs()
            loadSucceeded = true
        } catch (_: Exception) {
            runCatching {
                val backup = File(baseDir, "library.corrupt.bak")
                if (libraryFile.exists() && !backup.exists()) {
                    libraryFile.copyTo(backup, overwrite = false)
                }
            }
            _bhajans.value = emptyList()
            _prefs.value = AppPrefs()
        }
    }

    private fun persistLocked(items: List<Bhajan>, prefs: AppPrefs) {
        if (!loadSucceeded) return
        val env = CatalogEnvelope(version = 1, bhajans = items, prefs = prefs)
        SafeAtomicFile.writeBytes(libraryFile, gson.toJson(env).toByteArray(Charsets.UTF_8))
    }

    fun addOrReplace(bhajan: Bhajan) = synchronized(lock) {
        val current = _bhajans.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == bhajan.id }
        if (existingIdx >= 0) {
            current[existingIdx] = bhajan.copy(orderIndex = current[existingIdx].orderIndex)
        } else {
            val nextIdx = (current.maxOfOrNull { it.orderIndex } ?: -1) + 1
            current.add(bhajan.copy(orderIndex = nextIdx))
        }
        val sorted = current.sortedBy { it.orderIndex }
        _bhajans.value = sorted
        persistLocked(sorted, _prefs.value)
    }

    fun toggleFavorite(id: String) = synchronized(lock) {
        val updated = _bhajans.value.map {
            if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it
        }
        _bhajans.value = updated
        persistLocked(updated, _prefs.value)
    }

    fun rename(id: String, newTitle: String) = synchronized(lock) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return@synchronized
        val updated = _bhajans.value.map {
            if (it.id == id) it.copy(title = clean) else it
        }
        _bhajans.value = updated
        persistLocked(updated, _prefs.value)
    }

    fun move(id: String, delta: Int) = synchronized(lock) {
        val list = _bhajans.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        val target = idx + delta
        if (idx < 0 || target !in list.indices) return@synchronized
        val item = list.removeAt(idx)
        list.add(target, item)
        val reindexed = list.mapIndexed { i, b -> b.copy(orderIndex = i) }
        _bhajans.value = reindexed
        persistLocked(reindexed, _prefs.value)
    }

    fun delete(id: String) = synchronized(lock) {
        val removed = _bhajans.value.firstOrNull { it.id == id } ?: return@synchronized
        deleteIfInside(removed.localPath, audioDir)
        removed.localThumbPath?.let { deleteIfInside(it, thumbDir) }
        val remaining = _bhajans.value
            .filterNot { it.id == id }
            .mapIndexed { i, b -> b.copy(orderIndex = i) }
        _bhajans.value = remaining
        persistLocked(remaining, _prefs.value)
    }

    fun search(query: String, favoritesOnly: Boolean = false): List<Bhajan> {
        val base = if (favoritesOnly) _bhajans.value.filter { it.isFavorite } else _bhajans.value
        val q = query.trim()
        if (q.isEmpty()) return base
        return base.filter { it.title.contains(q, ignoreCase = true) }
    }

    private fun deleteIfInside(path: String, allowedDir: File) {
        if (path.isBlank()) return
        runCatching {
            val target = File(path).canonicalFile
            val base = allowedDir.canonicalFile
            if (target.path.startsWith(base.path + File.separator) && target.isFile) {
                target.delete()
            }
        }
    }

    /**
     * Safely removes leftover .part temp files.
     * Never deletes real audio/thumbnail files on startup if the catalog failed to parse
     * or came back empty while library.json exists (protects user data across R8 updates).
     */
    fun cleanupOrphans(protectedPaths: Set<String> = emptySet()) = synchronized(lock) {
        runCatching {
            audioDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".part")) f.delete()
            }
            thumbDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".part")) f.delete()
            }
        }
        if (!loadSucceeded) return@synchronized
        if (_bhajans.value.isEmpty() && libraryFile.exists() && libraryFile.length() > 64L) {
            return@synchronized
        }
        val activeAudio = (_bhajans.value.mapNotNull { runCatching { File(it.localPath).canonicalPath }.getOrNull() } + protectedPaths).toSet()
        val activeThumbs = _bhajans.value.mapNotNull { it.localThumbPath?.let { p -> runCatching { File(p).canonicalPath }.getOrNull() } }.toSet()
        runCatching {
            audioDir.listFiles()?.forEach { f ->
                if (f.isFile && f.canonicalPath !in activeAudio) f.delete()
            }
            thumbDir.listFiles()?.forEach { f ->
                if (f.isFile && f.canonicalPath !in activeThumbs) f.delete()
            }
        }
    }

    fun totalSizeBytes(): Long = _bhajans.value.sumOf { it.sizeBytes }

    fun updatePrefs(transform: (AppPrefs) -> AppPrefs) = synchronized(lock) {
        val next = transform(_prefs.value)
        _prefs.value = next
        persistLocked(_bhajans.value, next)
    }

    fun toggleLanguage() = updatePrefs {
        it.copy(language = if (it.language == AppLanguage.HINDI) AppLanguage.ENGLISH else AppLanguage.HINDI)
    }

    fun cycleFontScale() = updatePrefs {
        it.copy(fontScale = it.nextFontScale())
    }
}
