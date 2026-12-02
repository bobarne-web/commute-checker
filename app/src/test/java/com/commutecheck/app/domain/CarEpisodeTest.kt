package com.commutecheck.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarEpisodeTest {

    @Test
    fun risingEdge_firesOnce() {
        assertTrue(CarEpisode.shouldFirePeriodic(connected = true, previouslySeen = false, enabled = true, configured = true))
        assertFalse(CarEpisode.shouldFirePeriodic(connected = true, previouslySeen = true, enabled = true, configured = true))
    }

    @Test
    fun risingEdge_doesNotFireWhenDisabledOrUnconfiguredOrDisconnected() {
        assertFalse(CarEpisode.shouldFirePeriodic(true, false, enabled = false, configured = true))
        assertFalse(CarEpisode.shouldFirePeriodic(true, false, enabled = true, configured = false))
        assertFalse(CarEpisode.shouldFirePeriodic(false, false, enabled = true, configured = true))
    }
}
