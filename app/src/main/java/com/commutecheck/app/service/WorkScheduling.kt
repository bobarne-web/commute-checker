package com.commutecheck.app.service

import android.util.Log

/**
 * WorkManager.getInstance throws IllegalStateException when its startup
 * provider has not run. Application.onCreate and broadcast receivers must
 * survive that.
 */
internal object WorkScheduling {

    fun tryRun(tag: String, block: () -> Unit) {
        try {
            block()
        } catch (error: Exception) {
            Log.w(tag, "WorkManager call failed", error)
        }
    }
}
