package com.commutecheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommuteBackupTest {

    @Test
    fun exportRoundTrip_keepsPlacesWatchesHistoryAndSettings() {
        val snapshot = CommuteSnapshot(
            places = listOf(
                Place(
                    id = "home",
                    name = "Home",
                    latitude = 39.32,
                    longitude = -120.18,
                    radiusMeters = 500f,
                    address = "1 Main St"
                )
            ),
            watches = listOf(
                Watch(
                    id = "to-work",
                    name = "To Work",
                    destinationPlaceId = "work"
                )
            ),
            routeHistory = listOf(
                RouteHistoryEntry(
                    durationSeconds = 1700,
                    durationInTrafficSeconds = 1740,
                    delayMinutes = 1,
                    originPlaceName = "Home",
                    destinationName = "To Work",
                    destinationPlaceId = "work",
                    timestampMs = 1_700_000_000_000L,
                    originPlaceId = "home"
                )
            ),
            appEnabled = false,
            delayThresholdMinutes = 5,
            usbTriggerEnabled = true
        )

        val json = CommuteBackup.toJson(snapshot)
        assertFalse(json.contains("apiKey", ignoreCase = true))
        assertFalse(json.contains("api_key", ignoreCase = true))
        assertFalse(json.contains("maps_api_key"))

        val restored = CommuteBackup.fromJson(json).getOrThrow()
        assertEquals(snapshot.places, restored.places)
        assertEquals(snapshot.watches, restored.watches)
        assertEquals(snapshot.routeHistory, restored.routeHistory)
        assertEquals(false, restored.appEnabled)
        assertEquals(5, restored.delayThresholdMinutes)
        assertTrue(restored.usbTriggerEnabled)
    }

    @Test
    fun importRejectsAnEmbeddedApiKeyAndUnknownVersions() {
        val withKey = """
            {"version":1,"apiKey":"secret","places":[],"watches":[],"routeHistory":[]}
        """.trimIndent()
        assertTrue(CommuteBackup.fromJson(withKey).isFailure)
        assertTrue(CommuteBackup.fromJson("""{"version":99}""").isFailure)
        assertTrue(CommuteBackup.fromJson("not json").isFailure)
    }
}
