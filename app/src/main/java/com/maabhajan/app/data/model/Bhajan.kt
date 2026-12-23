package com.maabhajan.app.data.model

enum class BhajanSource {
    DOWNLOADED,
    IMPORTED
}

data class Bhajan(
    val id: String,
    val title: String,
    val durationSec: Long = 0L,
    val sizeBytes: Long = 0L,
    val localPath: String = "",
    val localThumbPath: String? = null,
    val isFavorite: Boolean = false,
    val orderIndex: Int = 0,
    val source: BhajanSource = BhajanSource.DOWNLOADED,
    val addedAtMs: Long = System.currentTimeMillis()
)
