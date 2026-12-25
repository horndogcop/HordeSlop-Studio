package net.hordeslop.studio.service

import android.app.ActivityManager
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import androidx.core.app.ServiceCompat
import net.hordeslop.studio.HordecraftApp

object ForegroundServiceStarter {
    private const val TAG = "ForegroundServiceStarter"

    fun isAppInForeground(context: Context): Boolean {
        val app = context.applicationContext as? HordecraftApp
        if (app != null && app.hasStartedActivity()) {
            return true
        }
        return isProcessForegroundEligible(context)
    }

    internal fun isProcessForegroundEligible(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val myPid = Process.myPid()
        val process = am.runningAppProcesses?.firstOrNull { it.pid == myPid }
            ?: am.runningAppProcesses?.firstOrNull { it.processName == context.packageName }
            ?: return false
        return process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
    }

    fun startForegroundServiceSafely(
        context: Context,
        intent: Intent,
        requireForeground: Boolean = false,
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            requireForeground &&
            !isAppInForeground(context)
        ) {
            Log.w(TAG, "Skipping foreground service start from background: ${intent.component?.shortClassName ?: intent.action}")
            return false
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            true
        } catch (e: Throwable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                Log.w(TAG, "Foreground service start blocked from background: ${intent.action}", e)
                false
            } else if (e is IllegalStateException || e is SecurityException) {
                Log.w(TAG, "Failed to start foreground service: ${intent.action}", e)
                false
            } else {
                throw e
            }
        }
    }

    fun stopForegroundAndSelf(service: Service) {
        ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
        service.stopSelf()
    }

    fun startForegroundCompat(
        service: Service,
        notificationId: Int,
        notification: Notification,
        foregroundServiceType: Int,
    ): Boolean =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                service.startForeground(notificationId, notification, foregroundServiceType)
            } else {
                service.startForeground(notificationId, notification)
            }
            true
        } catch (e: Throwable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                Log.w(TAG, "startForeground blocked from background for ${service::class.java.simpleName}", e)
                false
            } else if (e is IllegalStateException || e is SecurityException) {
                Log.w(TAG, "startForeground failed for ${service::class.java.simpleName}", e)
                false
            } else {
                throw e
            }
        }
}
