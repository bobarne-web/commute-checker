package com.commutecheck.app.auto

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator

class CommuteCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        // Debug/sideload (DHU, Unknown sources) needs an open host path.
        // Release builds accept only the official Android Auto / AAOS hosts.
        return if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session {
        return CommuteSession()
    }
}

class CommuteSession : Session() {

    override fun onCreateScreen(intent: Intent): Screen {
        return try {
            CommuteScreen(carContext)
        } catch (error: Exception) {
            Log.e(CAR_LOG_TAG, "onCreateScreen failed", error)
            CommuteFailureScreen(carContext, error)
        }
    }
}

/** Shown when the real screen cannot be built, so the host is not left with a generic error. */
class CommuteFailureScreen(
    carContext: CarContext,
    private val error: Throwable
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        return carFailureTemplate(error)
    }
}

internal const val CAR_LOG_TAG = "CommuteCar"

internal fun carFailureTemplate(error: Throwable): Template {
    val detail = error.message?.take(180)?.ifBlank { null } ?: error.javaClass.simpleName
    return MessageTemplate.Builder(detail)
        .setTitle("Commute Checker")
        .setHeaderAction(Action.APP_ICON)
        .build()
}
