package com.commutecheck.app.domain

/**
 * First-run permission order on a fresh phone:
 * foreground location, then notifications, then background ("Allow all the time").
 * Background is never requested while foreground location is still missing.
 */
enum class PermissionStep {
    REQUEST_FOREGROUND,
    FOREGROUND_SETTINGS,
    REQUEST_NOTIFICATIONS,
    NOTIFICATION_SETTINGS,
    EXPLAIN_BACKGROUND,
    REQUEST_BACKGROUND,
    BACKGROUND_SETTINGS,
    DONE
}

data class PermissionInputs(
    val foregroundGranted: Boolean,
    val notificationsRequired: Boolean,
    val notificationsGranted: Boolean,
    val backgroundGranted: Boolean,
    val foregroundAsked: Boolean,
    val notificationsAsked: Boolean,
    val backgroundAsked: Boolean,
    val foregroundCanAskAgain: Boolean,
    val notificationsCanAskAgain: Boolean,
    val backgroundCanAskAgain: Boolean,
    val backgroundExplanationAccepted: Boolean
)

fun nextPermissionStep(input: PermissionInputs): PermissionStep {
    if (!input.foregroundGranted) {
        return if (input.foregroundAsked && !input.foregroundCanAskAgain) {
            PermissionStep.FOREGROUND_SETTINGS
        } else {
            PermissionStep.REQUEST_FOREGROUND
        }
    }
    if (input.notificationsRequired && !input.notificationsGranted) {
        return if (input.notificationsAsked && !input.notificationsCanAskAgain) {
            PermissionStep.NOTIFICATION_SETTINGS
        } else {
            PermissionStep.REQUEST_NOTIFICATIONS
        }
    }
    if (!input.backgroundGranted) {
        if (!input.backgroundExplanationAccepted) return PermissionStep.EXPLAIN_BACKGROUND
        return if (input.backgroundAsked && !input.backgroundCanAskAgain) {
            PermissionStep.BACKGROUND_SETTINGS
        } else {
            PermissionStep.REQUEST_BACKGROUND
        }
    }
    return PermissionStep.DONE
}

/**
 * The home banner must not offer background location until foreground is granted.
 * Requesting it earlier is ignored by the system.
 */
fun shouldOfferBackgroundLocation(
    appEnabled: Boolean,
    configured: Boolean,
    foregroundGranted: Boolean,
    backgroundGranted: Boolean
): Boolean = appEnabled && configured && foregroundGranted && !backgroundGranted
