package com.commutecheck.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.commutecheck.app.notification.NotificationHelper
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.domain.BroadcastTrust
import com.commutecheck.app.domain.CarPresence
import com.commutecheck.app.domain.CommuteTrigger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Watches for the Android Auto projection handshake after a power event.
 *
 * POWER_CONNECTED arrives at USB enumeration — seconds before the host
 * finishes projecting — so a single-shot [CarPresence] query saw "not
 * connected" and dropped the event. The car host's CAR_CONNECTION_UPDATED
 * broadcast is also implicit, which a manifest receiver can never receive
 * while the app is stopped; a *runtime* receiver inside a running worker can.
 *
 * While armed, this worker re-checks on every CAR_CONNECTION_UPDATED and on a
 * short poll, then hands off to the normal trigger path once projection (or
 * native car mode) is confirmed. Plain chargers never reach the check, so
 * this does not need the USB-trigger opt-in.
 */
class CarConnectionWatchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "CarConnectionWatch"
        private const val UNIQUE_NAME = "car_connection_watch"

        /** How long to keep watching for the projection handshake. */
        const val WATCH_WINDOW_MS = 120_000L

        /** Settle delay after projection is first observed. */
        const val SETTLE_MS = 4_000L

        /** Fallback poll interval while waiting for broadcasts. */
        const val POLL_MS = 5_000L

        private const val WATCH_NOTIFICATION_ID = 1004

        /**
         * Arm the watch. REPLACE re-arms the window on a re-plug; the worker
         * no-ops unless a real car connection appears.
         *
         * Expedited work is API 31+ only. Below that, WorkManager runs it as a
         * foreground service and throws if [getForegroundInfo] is missing.
         * API 31+ uses a job and does not need that service.
         */
        fun enqueue(context: Context) {
            WorkScheduling.tryRun(TAG) {
                val builder = OneTimeWorkRequestBuilder<CarConnectionWatchWorker>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }
                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    UNIQUE_NAME,
                    ExistingWorkPolicy.REPLACE,
                    builder.build()
                )
            }
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = NotificationHelper(applicationContext)
            .createServiceNotification("Waiting for Android Auto")
        return ForegroundInfo(WATCH_NOTIFICATION_ID, notification)
    }

    override suspend fun doWork(): Result {
        val prefs = PreferencesManager(applicationContext)
        if (!prefs.isAppEnabled() || !prefs.isConfigured()) {
            Log.d(TAG, "App disabled or not configured — watch skipped")
            return Result.success()
        }

        if (CarPresence.isCarConnected(applicationContext)) {
            Log.i(TAG, "Car connection already up — requesting check")
            CommuteTrigger.requestCheck(applicationContext, CommuteTrigger.REASON_CAR_CONNECTION)
            return Result.success()
        }

        val connected = CompletableDeferred<Unit>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (!connected.isCompleted && CarPresence.isCarConnected(applicationContext)) {
                    connected.complete(Unit)
                }
            }
        }
        // Sent by the car host app, so this must be exported (required on
        // Android 14+). Runtime receivers get implicit broadcasts fine.
        var registered = false
        try {
            ContextCompat.registerReceiver(
                applicationContext,
                receiver,
                IntentFilter(BroadcastTrust.ACTION_CAR_CONNECTION_UPDATED),
                ContextCompat.RECEIVER_EXPORTED
            )
            registered = true
        } catch (error: Exception) {
            Log.w(TAG, "Car receiver not registered; polling only", error)
        }

        try {
            withTimeoutOrNull(WATCH_WINDOW_MS) {
                while (!CarPresence.isCarConnected(applicationContext)) {
                    val woken = withTimeoutOrNull(POLL_MS) { connected.await() }
                    if (woken != null) break
                }
            }
        } finally {
            if (registered) {
                try {
                    applicationContext.unregisterReceiver(receiver)
                } catch (error: Exception) {
                    Log.w(TAG, "Car receiver already unregistered", error)
                }
            }
        }

        if (CarPresence.isCarConnected(applicationContext)) {
            delay(SETTLE_MS)
            if (CarPresence.isCarConnected(applicationContext)) {
                Log.i(TAG, "Car connection confirmed during watch window")
                CommuteTrigger.requestCheck(applicationContext, CommuteTrigger.REASON_CAR_CONNECTION)
            } else {
                Log.d(TAG, "Projection dropped during settle — not treating as a car")
            }
        } else {
            Log.d(TAG, "Watch window elapsed with no car connection")
        }
        return Result.success()
    }
}
