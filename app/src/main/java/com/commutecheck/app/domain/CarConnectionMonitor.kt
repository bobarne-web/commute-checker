package com.commutecheck.app.domain

import android.content.Context
import android.util.Log
import androidx.car.app.connection.CarConnection
import androidx.lifecycle.Observer
import com.commutecheck.app.data.PreferencesManager

/**
 * Observes [CarConnection] while the process is alive so a projection/native
 * attach can start a check without waiting for USB power.
 */
object CarConnectionMonitor {

    private const val TAG = "CarConnectionMonitor"

    private var started = false
    private var lastType: Int? = null

    private val observer = Observer<Int> { type ->
        val previous = lastType
        lastType = type
        Log.i(TAG, "Car connection type=$type (was $previous)")
        val context = activeContext
        if (type == CarConnection.CONNECTION_TYPE_PROJECTION ||
            type == CarConnection.CONNECTION_TYPE_NATIVE
        ) {
            val becameConnected = previous == null ||
                previous == CarConnection.CONNECTION_TYPE_NOT_CONNECTED
            if (becameConnected && context != null) {
                CommuteTrigger.requestCheck(context, CommuteTrigger.REASON_CAR_CONNECTION)
            }
        } else if (context != null) {
            PreferencesManager(context).setCarSeenConnected(false)
        }
    }

    @Volatile
    private var activeContext: Context? = null

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        activeContext = app
        try {
            CarConnection(app).type.observeForever(observer)
        } catch (error: Exception) {
            Log.e(TAG, "Car connection observer failed", error)
        }
    }
}
