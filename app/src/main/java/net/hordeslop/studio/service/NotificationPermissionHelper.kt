package net.hordeslop.studio.service

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Helper utility to manage runtime notification permissions (POST_NOTIFICATIONS)
 * introduced in Android 13 (API 33, TIRAMISU), check global notification status,
 * and direct users to system notification settings when permissions are denied.
 */
object NotificationPermissionHelper {

    /**
     * Runtime POST_NOTIFICATIONS permission was introduced in Android 13 (TIRAMISU, API 33).
     */
    fun isPermissionRequired(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }

    /**
     * Checks whether the runtime POST_NOTIFICATIONS permission has been granted by the user.
     * Always returns true on Android 12 (API 32) and lower since POST_NOTIFICATIONS was not a runtime permission.
     */
    fun hasRuntimePermission(context: Context): Boolean {
        if (!isPermissionRequired()) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Checks whether notifications are enabled for this application overall (across app and notification manager).
     */
    fun areNotificationsEnabled(context: Context): Boolean {
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Returns true if the app has both the runtime permission (on API 33+) and notifications are enabled overall.
     */
    fun canPostNotifications(context: Context): Boolean {
        return hasRuntimePermission(context) && areNotificationsEnabled(context)
    }

    /**
     * Builds an intent directed to the app's notification settings screen.
     */
    fun createNotificationSettingsIntent(context: Context): Intent {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return intent
    }

    /**
     * Attempts to open the application's notification settings screen, falling back to application details settings if needed.
     */
    fun openNotificationSettings(context: Context) {
        runCatching {
            context.startActivity(createNotificationSettingsIntent(context))
        }.onFailure {
            runCatching {
                val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(fallbackIntent)
            }
        }
    }
}
