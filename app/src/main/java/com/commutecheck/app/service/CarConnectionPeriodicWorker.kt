package com.commutecheck.app.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.domain.CarPresence
import com.commutecheck.app.domain.CommuteTrigger
import java.util.concurrent.TimeUnit

/**
 * Safety net for wireless Android Auto. A wireless session produces no
 * POWER_CONNECTED event at all, so nothing else wakes the app when
 * projection starts. This worker polls the car host provider on the minimum
 * WorkManager period and only fires on the rising edge
 * (not connected -> connected), tracked in prefs, so it triggers once per
 * connection episode instead of every interval while driving.
 */
class CarConnectionPeriodicWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val UNIQUE_NAME = "car_connection_periodic"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<CarConnectionPeriodicWorker>(
                15, TimeUnit.MINUTES
            ).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }

    override suspend fun doWork(): Result {
        val prefs = PreferencesManager(applicationContext)
        val connected = CarPresence.isCarConnected(applicationContext)
        val was = prefs.wasCarConnected()
        if (connected && !was && prefs.isAppEnabled() && prefs.isConfigured()) {
            CommuteTrigger.requestCheck(applicationContext, CommuteTrigger.REASON_CAR_CONNECTION)
        }
        prefs.setCarSeenConnected(connected)
        return Result.success()
    }
}
