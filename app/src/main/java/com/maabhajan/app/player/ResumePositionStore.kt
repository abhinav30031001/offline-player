package com.maabhajan.app.player

import android.content.Context

/**
 * Remembers the last played bhajan and exact timestamp so long 1-hour chants
 * resume seamlessly where Mom paused them.
 */
class ResumePositionStore(context: Context) {
    private val prefs = context.getSharedPreferences("resume_state", Context.MODE_PRIVATE)

    fun save(bhajanId: String, positionMs: Long) {
        prefs.edit()
            .putString(KEY_LAST_ID, bhajanId)
            .putLong(KEY_LAST_POS, positionMs.coerceAtLeast(0L))
            .apply()
    }

    fun lastBhajanId(): String? = prefs.getString(KEY_LAST_ID, null)
    fun lastPositionMs(): Long = prefs.getLong(KEY_LAST_POS, 0L)

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_LAST_ID = "last_bhajan_id"
        private const val KEY_LAST_POS = "last_pos_ms"
    }
}
