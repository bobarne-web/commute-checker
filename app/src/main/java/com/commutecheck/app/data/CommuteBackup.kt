package com.commutecheck.app.data

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Portable copy of places, watches, typical-time history, and settings.
 * The Maps API key is never part of this document.
 */
data class CommuteSnapshot(
    val version: Int = CommuteBackup.VERSION,
    val places: List<Place> = emptyList(),
    val watches: List<Watch> = emptyList(),
    val routeHistory: List<RouteHistoryEntry> = emptyList(),
    val appEnabled: Boolean = true,
    val delayThresholdMinutes: Int = PreferencesManager.DEFAULT_DELAY_THRESHOLD_MIN,
    val usbTriggerEnabled: Boolean = false
)

object CommuteBackup {

    const val VERSION = 1
    private val gson = Gson()

    fun toJson(snapshot: CommuteSnapshot): String {
        return gson.toJson(snapshot.copy(version = VERSION))
    }

    fun fromJson(json: String): Result<CommuteSnapshot> {
        return try {
            val root = JsonParser.parseString(json).asJsonObject
            val version = root.get("version")?.asInt
            if (version == null || version != VERSION) {
                return Result.failure(IllegalArgumentException("Unsupported backup version"))
            }
            if (containsApiKey(root)) {
                return Result.failure(IllegalArgumentException("Backup must not include an API key"))
            }
            val snapshot = gson.fromJson(root, CommuteSnapshot::class.java)
                ?: return Result.failure(IllegalArgumentException("Empty backup"))
            Result.success(snapshot.copy(version = VERSION))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun containsApiKey(root: JsonObject): Boolean {
        val names = root.keySet()
        return names.any { key ->
            val normalized = key.lowercase()
            normalized.contains("apikey") ||
                normalized.contains("api_key") ||
                normalized == "maps_api_key"
        }
    }
}
