package com.maabhajan.app.data.network

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject

/**
 * Storage-saver audio format picker tuned for devotional bhajans on phone speakers.
 * Prefers YouTube's native compact Opus streams (~50-70 kbps, 60-70% smaller than 160 kbps)
 * with zero on-device re-encoding or quality loss for vocals.
 *
 * Priority: itag 250 (~70 kbps Opus) > itag 249 (~50 kbps Opus) > itag 139 (~48 kbps HE-AAC)
 *           > itag 140 (~128 kbps AAC) > itag 251 (~160 kbps Opus).
 */
object AudioFormatPicker {

    @Volatile
    var preferAac: Boolean = false

    fun longOf(f: JsonObject, key: String): Long {
        val el: JsonElement = f.get(key) ?: return 0L
        if (!el.isJsonPrimitive) return 0L
        return runCatching { el.asLong }.getOrNull() ?: el.asString.toLongOrNull() ?: 0L
    }

    private fun mimeOf(f: JsonObject): String? =
        f.get("mimeType")?.takeIf { it.isJsonPrimitive }?.asString

    private fun urlOf(f: JsonObject): String? =
        f.get("url")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

    /** True when the format is the plain, original, non-DRC, default-language audio. */
    fun isPreferredVariant(f: JsonObject): Boolean {
        val isDrc = f.get("isDrc")?.takeIf { it.isJsonPrimitive }?.runCatching { asBoolean }?.getOrNull() == true
        if (isDrc) return false
        val xtags = f.get("xtags")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        if (xtags.contains("drc=1")) return false
        val track = f.get("audioTrack")?.takeIf { it.isJsonObject }?.asJsonObject
        if (track != null) {
            val isDefault = track.get("audioIsDefault")?.takeIf { it.isJsonPrimitive }
                ?.runCatching { asBoolean }?.getOrNull()
            if (isDefault == false) return false
        }
        return true
    }

    fun score(f: JsonObject, preferAacNow: Boolean = preferAac): Long {
        val itag = longOf(f, "itag").toInt()
        val mime = mimeOf(f).orEmpty()
        val isOpus = mime.contains("opus", ignoreCase = true)
        val avg = longOf(f, "averageBitrate")
        val rate = if (avg > 0L) avg else longOf(f, "bitrate")

        if (preferAacNow) {
            return when (itag) {
                139 -> 3_000_000_000L
                140 -> 2_500_000_000L
                else -> if (!isOpus) 1_500_000_000L - kotlin.math.abs(rate - 64_000L) else rate
            }
        }

        return when (itag) {
            250 -> 3_000_000_000L // ~70 kbps Opus (best size/quality balance for bhajans)
            249 -> 2_700_000_000L // ~50 kbps Opus (max saver)
            139 -> 2_400_000_000L // ~48 kbps HE-AAC
            251 -> 1_800_000_000L // ~160 kbps Opus fallback
            140 -> 1_600_000_000L // ~128 kbps AAC fallback
            else -> {
                val codecBonus = if (isOpus) 1_000_000_000L else 500_000_000L
                codecBonus - kotlin.math.abs(rate - 70_000L)
            }
        }
    }

    fun pick(
        formats: JsonArray,
        preferAacNow: Boolean = preferAac,
        urlAllowed: (String) -> Boolean = { true }
    ): JsonObject? {
        val audio = formats.mapNotNull { el ->
            val f = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val mime = mimeOf(f) ?: return@mapNotNull null
            if (!mime.startsWith("audio/")) return@mapNotNull null
            val url = urlOf(f) ?: return@mapNotNull null
            if (!urlAllowed(url)) return@mapNotNull null
            f
        }
        val preferred = audio.filter { isPreferredVariant(it) }
        val pool = if (preferred.isNotEmpty()) preferred else audio
        return pool.maxByOrNull { score(it, preferAacNow) }
    }
}
