package com.commutecheck.app.domain

/**
 * Which broadcasts may start work. Protected system actions cannot be sent by
 * other apps. The car-connection action is not protected, so it only counts
 * when the car host provider reports a real connection.
 */
object BroadcastTrust {

    const val ACTION_BOOT_COMPLETED = "android.intent.action.BOOT_COMPLETED"
    const val ACTION_POWER_CONNECTED = "android.intent.action.POWER_CONNECTED"
    const val ACTION_POWER_DISCONNECTED = "android.intent.action.POWER_DISCONNECTED"
    const val ACTION_ENTER_CAR_MODE = "android.app.action.ENTER_CAR_MODE"
    const val ACTION_CAR_CONNECTION_UPDATED =
        "androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"

    fun isProtectedSystemAction(action: String?): Boolean {
        return action == ACTION_BOOT_COMPLETED ||
            action == ACTION_POWER_CONNECTED ||
            action == ACTION_POWER_DISCONNECTED ||
            action == ACTION_ENTER_CAR_MODE
    }

    fun shouldStartCheck(action: String?, carConnected: Boolean): Boolean {
        return when (action) {
            ACTION_POWER_CONNECTED -> true
            ACTION_ENTER_CAR_MODE,
            ACTION_CAR_CONNECTION_UPDATED -> carConnected
            else -> false
        }
    }
}
