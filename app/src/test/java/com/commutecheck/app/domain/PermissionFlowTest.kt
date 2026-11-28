package com.commutecheck.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionFlowTest {

    @Test
    fun freshInstall_asksForForegroundLocationFirst() {
        assertEquals(PermissionStep.REQUEST_FOREGROUND, nextPermissionStep(fresh()))
    }

    @Test
    fun notificationsComeAfterForeground_notBefore() {
        val beforeLocation = fresh()
        assertEquals(PermissionStep.REQUEST_FOREGROUND, nextPermissionStep(beforeLocation))

        val afterLocation = beforeLocation.copy(foregroundGranted = true, foregroundAsked = true)
        assertEquals(PermissionStep.REQUEST_NOTIFICATIONS, nextPermissionStep(afterLocation))
    }

    @Test
    fun backgroundIsExplainedOnlyAfterForegroundAndNotifications() {
        val ready = fresh().copy(
            foregroundGranted = true,
            foregroundAsked = true,
            notificationsGranted = true,
            notificationsAsked = true
        )
        assertEquals(PermissionStep.EXPLAIN_BACKGROUND, nextPermissionStep(ready))
        assertEquals(
            PermissionStep.REQUEST_BACKGROUND,
            nextPermissionStep(ready.copy(backgroundExplanationAccepted = true))
        )
    }

    @Test
    fun permanentDenialOpensSettings_andDoesNotSkipAhead() {
        val deniedLocation = fresh().copy(foregroundAsked = true, foregroundCanAskAgain = false)
        assertEquals(PermissionStep.FOREGROUND_SETTINGS, nextPermissionStep(deniedLocation))

        val deniedNotifications = fresh().copy(
            foregroundGranted = true,
            foregroundAsked = true,
            notificationsAsked = true,
            notificationsCanAskAgain = false
        )
        assertEquals(PermissionStep.NOTIFICATION_SETTINGS, nextPermissionStep(deniedNotifications))
        assertFalse(
            shouldOfferBackgroundLocation(
                appEnabled = true,
                configured = true,
                foregroundGranted = false,
                backgroundGranted = false
            )
        )
    }

    @Test
    fun backgroundBannerRequiresForegroundLocation() {
        assertFalse(
            shouldOfferBackgroundLocation(
                appEnabled = true,
                configured = true,
                foregroundGranted = false,
                backgroundGranted = false
            )
        )
        assertTrue(
            shouldOfferBackgroundLocation(
                appEnabled = true,
                configured = true,
                foregroundGranted = true,
                backgroundGranted = false
            )
        )
        assertFalse(
            shouldOfferBackgroundLocation(
                appEnabled = true,
                configured = true,
                foregroundGranted = true,
                backgroundGranted = true
            )
        )
    }

    @Test
    fun notificationsAreSkippedWhenThePlatformDoesNotRequireThem() {
        val legacy = fresh().copy(
            foregroundGranted = true,
            notificationsRequired = false,
            notificationsGranted = true
        )
        assertEquals(PermissionStep.EXPLAIN_BACKGROUND, nextPermissionStep(legacy))
    }

    private fun fresh() = PermissionInputs(
        foregroundGranted = false,
        notificationsRequired = true,
        notificationsGranted = false,
        backgroundGranted = false,
        foregroundAsked = false,
        notificationsAsked = false,
        backgroundAsked = false,
        foregroundCanAskAgain = false,
        notificationsCanAskAgain = false,
        backgroundCanAskAgain = false,
        backgroundExplanationAccepted = false
    )
}
