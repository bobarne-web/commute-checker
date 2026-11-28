package com.commutecheck.app.service

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.commutecheck.app.domain.CommuteEngine
import com.commutecheck.app.notification.NotificationHelper

/**
 * Background fallback when Android 12+ refuses a foreground service start
 * from a cached process. JobScheduler can still run this worker.
 */
class CommuteCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val helper = NotificationHelper(applicationContext)
        return try {
            when (val result = CommuteEngine(applicationContext).runChecks()) {
                is CommuteEngine.EngineResult.Success -> {
                    if (result.results.isEmpty()) {
                        helper.showSkippedNotification("No commute checks scheduled for right now")
                    } else {
                        helper.showResultsNotification(result.currentPlaceName, result.results)
                    }
                    Result.success()
                }
                is CommuteEngine.EngineResult.Failure -> {
                    helper.showErrorNotification(result.message)
                    Result.success()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Background commute check failed", e)
            helper.showErrorNotification(e.message ?: "Commute check failed")
            Result.success()
        }
    }

    companion object {
        private const val TAG = "CommuteCheckWorker"
        private const val UNIQUE_NAME = "commute_check"

        fun enqueue(context: Context) {
            val manager = WorkManager.getInstance(context)
            val expedited = OneTimeWorkRequestBuilder<CommuteCheckWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            try {
                manager.enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, expedited)
            } catch (e: Exception) {
                Log.w(TAG, "Expedited work rejected, scheduling a normal check", e)
                val normal = OneTimeWorkRequestBuilder<CommuteCheckWorker>().build()
                manager.enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, normal)
            }
        }
    }
}
