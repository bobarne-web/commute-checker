package com.commutecheck.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.domain.BroadcastTrust
import com.commutecheck.app.domain.CarPresence
import com.commutecheck.app.domain.CommuteTrigger

/**
 * Wakes a check when Android Auto broadcasts a connection change.
 * The action is not a protected system broadcast, so a spoofed intent does
 * nothing unless the car host provider reports a real connection.
 */
class CarConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = PreferencesManager(context)
        if (!prefs.isAppEnabled() || !prefs.isConfigured()) return
        val connected = CarPresence.isCarConnected(context)
        if (!BroadcastTrust.shouldStartCheck(intent.action, connected)) {
            Log.d(TAG, "Ignoring ${intent.action} — car provider is not connected")
            return
        }
        Log.i(TAG, "Car connection confirmed")
        CommuteTrigger.requestCheck(context, CommuteTrigger.REASON_CAR_CONNECTION)
    }

    companion object {
        private const val TAG = "CarConnectionReceiver"
    }
}
