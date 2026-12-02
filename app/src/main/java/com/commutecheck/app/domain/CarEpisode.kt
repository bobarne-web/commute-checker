package com.commutecheck.app.domain

/**
 * One commute check per car-connection episode.
 *
 * The wired path (watch worker, live receiver, in-process monitor) and the
 * 15-minute periodic worker share [previouslySeen]. A check requested while
 * connected marks the episode seen, so the next periodic run is not a second
 * rising edge. The flag clears only when the car is actually gone.
 */
object CarEpisode {

    fun shouldFirePeriodic(
        connected: Boolean,
        previouslySeen: Boolean,
        enabled: Boolean,
        configured: Boolean
    ): Boolean = connected && !previouslySeen && enabled && configured
}
