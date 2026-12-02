package com.commutecheck.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.domain.BroadcastTrust
import com.commutecheck.app.domain.CarPresence
import com.commutecheck.app.domain.CommuteTrigger
import com.commutecheck.app.service.CarConnectionWatchWorker

/**
 * Wakes a check when Android Auto broadcasts a connection change.
 * The action is not a protected system broadcast, so a spoofed intent does
 * nothing unless the car host provider reports a real connection.
 *
 * Note: the host sends this broadcast implicitly, which a manifest-declared
 * receiver can only get while the process is already running. The wake-up
 * path for a stopped app is AndroidAutoReceiver -> CarConnectionWatchWorker;
 * this receiver covers live-process updates and rare explicit sends.
 */
class CarConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = PreferencesManager(context)
        if (!prefs.isAppEnabled() || !prefs.isConfigured()) return
        val connected = CarPresence.isCarConnected(context)
        if (!BroadcastTrust.shouldStartCheck(intent.action, connected)) {
            // The host only sends this while projection state is changing, so
            // a "not connected" read may just mean the handshake is in flight.
            // Arm the watch and let the window decide; it no-ops on spoofs.
            Log.d(TAG, "Provider not yet connected — arming watch for ${intent.action}")
            CarConnectionWatchWorker.enqueue(context)
            return
        }
        Log.i(TAG, "Car connection confirmed")
        CommuteTrigger.requestCheck(context, CommuteTrigger.REASON_CAR_CONNECTION)
    }

    companion object {
        private const val TAG = "CarConnectionReceiver"
    }
}
