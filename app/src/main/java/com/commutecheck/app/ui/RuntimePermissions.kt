package com.commutecheck.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.commutecheck.app.R
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.domain.PermissionInputs
import com.commutecheck.app.domain.PermissionStep
import com.commutecheck.app.domain.nextPermissionStep

/**
 * Asks for foreground location, then notifications, then background location.
 * A denial that can no longer show the system dialog opens app settings.
 */
class RuntimePermissions(
    private val activity: AppCompatActivity,
    private val onChanged: () -> Unit = {}
) {
    // The activity field initializer runs before attachBaseContext, so the base
    // context is still null. Preferences must wait until a real callback or onResume.
    private val prefs by lazy { PreferencesManager(activity) }
    private var inFlight = false
    private var explanationVisible = false
    private var allowBackground = false

    private val foregroundLauncher = activity.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        inFlight = false
        prefs.setForegroundPermissionAsked()
        onChanged()
        autoAdvance(includeBackground = allowBackground)
    }

    private val notificationLauncher = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        inFlight = false
        prefs.setNotificationPermissionAsked()
        onChanged()
        autoAdvance(includeBackground = allowBackground)
    }

    private val backgroundLauncher = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        inFlight = false
        prefs.setBackgroundPermissionAsked()
        onChanged()
    }

    fun hasForegroundLocation(): Boolean {
        return ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                activity,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasBackgroundLocation(): Boolean {
        return ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun currentStep(): PermissionStep = nextPermissionStep(inputs())

    /**
     * Continue the chain. Background explanation is included only when the
     * caller is ready for that dialog (home screen, or the end of setup).
     */
    fun autoAdvance(includeBackground: Boolean) {
        allowBackground = includeBackground
        if (inFlight || activity.isFinishing) return
        when (val step = currentStep()) {
            PermissionStep.REQUEST_FOREGROUND -> launchForeground()
            PermissionStep.FOREGROUND_SETTINGS -> {
                if (!prefs.isForegroundSettingsPromptShown()) {
                    prefs.setForegroundSettingsPromptShown()
                    showSettingsDialog(
                        activity.getString(R.string.permission_location_settings_title),
                        activity.getString(R.string.permission_location_settings_body)
                    )
                }
            }
            PermissionStep.REQUEST_NOTIFICATIONS -> launchNotifications()
            PermissionStep.NOTIFICATION_SETTINGS -> {
                if (!prefs.isNotificationSettingsPromptShown()) {
                    prefs.setNotificationSettingsPromptShown()
                    showSettingsDialog(
                        activity.getString(R.string.permission_notification_settings_title),
                        activity.getString(R.string.permission_notification_settings_body)
                    )
                }
            }
            PermissionStep.EXPLAIN_BACKGROUND -> {
                if (includeBackground &&
                    !prefs.isBackgroundExplanationDismissed() &&
                    !explanationVisible
                ) {
                    explanationVisible = true
                    showBackgroundRationale()
                }
            }
            PermissionStep.REQUEST_BACKGROUND -> {
                if (includeBackground) launchBackground()
            }
            PermissionStep.BACKGROUND_SETTINGS -> {
                if (includeBackground && !prefs.isBackgroundSettingsPromptShown()) {
                    prefs.setBackgroundSettingsPromptShown()
                    showSettingsDialog(
                        activity.getString(R.string.permission_background_settings_title),
                        activity.getString(R.string.permission_background_settings_body)
                    )
                }
            }
            PermissionStep.DONE -> Unit
        }
    }

    fun onBackgroundBannerClick() {
        if (!hasForegroundLocation()) {
            autoAdvance(includeBackground = false)
            return
        }
        when (currentStep()) {
            PermissionStep.EXPLAIN_BACKGROUND -> showBackgroundRationale()
            PermissionStep.REQUEST_BACKGROUND -> launchBackground()
            PermissionStep.BACKGROUND_SETTINGS -> openAppSettings()
            PermissionStep.REQUEST_FOREGROUND,
            PermissionStep.FOREGROUND_SETTINGS -> autoAdvance(includeBackground = false)
            else -> showBackgroundRationale()
        }
    }

    fun isQuiet(): Boolean {
        if (inFlight || explanationVisible) return false
        return when (currentStep()) {
            PermissionStep.DONE,
            PermissionStep.BACKGROUND_SETTINGS,
            PermissionStep.FOREGROUND_SETTINGS,
            PermissionStep.NOTIFICATION_SETTINGS -> true
            PermissionStep.EXPLAIN_BACKGROUND -> prefs.isBackgroundExplanationDismissed()
            else -> false
        }
    }

    private fun launchForeground() {
        inFlight = true
        foregroundLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun launchNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        inFlight = true
        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun launchBackground() {
        if (!hasForegroundLocation()) return
        prefs.setBackgroundExplanationAccepted()
        inFlight = true
        backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }

    private fun showBackgroundRationale() {
        val message = if (prefs.isUsbTriggerEnabled()) {
            activity.getString(R.string.background_location_message_usb)
        } else {
            activity.getString(R.string.background_location_message_car)
        }
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.background_location_title))
            .setMessage(message)
            .setPositiveButton(activity.getString(R.string.background_location_allow)) { _, _ ->
                explanationVisible = false
                prefs.setBackgroundExplanationAccepted()
                if (currentStep() == PermissionStep.BACKGROUND_SETTINGS) {
                    openAppSettings()
                } else {
                    launchBackground()
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                explanationVisible = false
                prefs.setBackgroundExplanationDismissed()
                onChanged()
            }
            .setOnCancelListener {
                explanationVisible = false
                prefs.setBackgroundExplanationDismissed()
            }
            .show()
    }

    private fun showSettingsDialog(title: String, body: String) {
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton(activity.getString(R.string.open_settings)) { _, _ ->
                openAppSettings()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", activity.packageName, null)
        }
        activity.startActivity(intent)
    }

    private fun inputs(): PermissionInputs {
        val notificationsRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val notificationsGranted = !notificationsRequired ||
            ContextCompat.checkSelfPermission(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        return PermissionInputs(
            foregroundGranted = hasForegroundLocation(),
            notificationsRequired = notificationsRequired,
            notificationsGranted = notificationsGranted,
            backgroundGranted = hasBackgroundLocation(),
            foregroundAsked = prefs.isForegroundPermissionAsked(),
            notificationsAsked = prefs.isNotificationPermissionAsked(),
            backgroundAsked = prefs.isBackgroundPermissionAsked(),
            foregroundCanAskAgain = canAskAgain(Manifest.permission.ACCESS_FINE_LOCATION),
            notificationsCanAskAgain = if (notificationsRequired) {
                canAskAgain(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                true
            },
            backgroundCanAskAgain = canAskAgain(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
            backgroundExplanationAccepted = prefs.isBackgroundExplanationAccepted()
        )
    }

    private fun canAskAgain(permission: String): Boolean {
        return ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }

    companion object {
        fun maybePromptBatteryAndAuto(activity: AppCompatActivity, prefs: PreferencesManager) {
            if (prefs.isDriveSetupNoteShown()) return
            prefs.setDriveSetupNoteShown()
            val power = activity.getSystemService(PowerManager::class.java)
            val unrestricted = power?.isIgnoringBatteryOptimizations(activity.packageName) == true
            val dialog = AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.drive_setup_title))
                .setMessage(activity.getString(R.string.drive_setup_body))
                .setNegativeButton(android.R.string.ok, null)
            if (!unrestricted) {
                dialog.setPositiveButton(activity.getString(R.string.battery_unrestricted)) { _, _ ->
                    requestUnrestrictedBattery(activity)
                }
            }
            dialog.show()
        }

        private fun requestUnrestrictedBattery(activity: AppCompatActivity) {
            val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${activity.packageName}")
            }
            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            try {
                activity.startActivity(direct)
            } catch (_: Exception) {
                try {
                    activity.startActivity(fallback)
                } catch (_: Exception) {
                    // The note already told the user where to look in system settings.
                }
            }
        }
    }
}
