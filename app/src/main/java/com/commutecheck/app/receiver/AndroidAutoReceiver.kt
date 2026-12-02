package com.commutecheck.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.domain.BroadcastTrust
import com.commutecheck.app.domain.CarPresence
import com.commutecheck.app.domain.CommuteTrigger
import com.commutecheck.app.service.CarConnectionWatchWorker
import com.commutecheck.app.service.CommuteCheckService

/**
 * Starts a commute check when the phone actually joins a car session.
 *
 * Every power connect arms a CarConnectionWatchWorker, which waits out the
 * projection handshake that arrives seconds after USB enumeration and only
 * triggers when the car host provider confirms a real connection. USB power
 * remains a last-resort opt-in for plain chargers, with debounce and a shared
 * cooldown so a charger plug-in does not fire a check every time.
 */
class AndroidAutoReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "AndroidAutoReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = PreferencesManager(context)

        if (!prefs.isAppEnabled()) {
            Log.d(TAG, "App is disabled, ignoring ${intent.action}")
            return
        }

        if (!prefs.isConfigured()) {
            Log.d(TAG, "App not configured (places or watches missing)")
            return
        }

        if (!BroadcastTrust.shouldStartCheck(intent.action, CarPresence.isCarConnected(context)) &&
            intent.action != Intent.ACTION_POWER_DISCONNECTED
        ) {
            Log.d(TAG, "Ignoring untrusted ${intent.action}")
            return
        }

        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> {
                // Arm the handshake watch before any opt-in gates — the
                // projection handshake lands seconds after this broadcast,
                // and the worker no-ops for plain chargers anyway.
                CarConnectionWatchWorker.enqueue(context)

                if (!prefs.isUsbTriggerEnabled()) {
                    Log.d(TAG, "USB power ignored — last-resort opt-in is off")
                    return
                }
                if (!isUsbPower(context)) {
                    Log.d(TAG, "Non-USB power connected, ignoring")
                    return
                }
                if (CarPresence.isCarConnected(context)) {
                    Log.d(TAG, "USB power while already in a car session — car path owns the trigger")
                    return
                }
                Log.i(TAG, "USB power connected — debounce then last-resort check")
                val pending = goAsync()
                CommuteTrigger.requestCheckAfterDebounce(
                    context,
                    CommuteTrigger.REASON_USB_POWER
                ) {
                    try {
                        isUsbPower(context) && prefs.isUsbTriggerEnabled() &&
                            !CarPresence.isCarConnected(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                Log.i(TAG, "Power disconnected — stopping commute check service")
                if (!CarPresence.isCarConnected(context)) {
                    prefs.setCarSeenConnected(false)
                }
                stopCommuteCheck(context)
            }
        }
    }

    private fun isUsbPower(context: Context): Boolean {
        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        return plugged == BatteryManager.BATTERY_PLUGGED_USB
    }

    private fun stopCommuteCheck(context: Context) {
        val serviceIntent = Intent(context, CommuteCheckService::class.java)
        context.stopService(serviceIntent)
    }
}
