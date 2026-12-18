package net.hordeslop.studio.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.R
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.BackgroundCollectorPolicy
import net.hordeslop.studio.domain.runCatchingCancellable
import net.hordeslop.studio.ui.components.buildIntentForDestination

class OutsideCollectorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var collectorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ForegroundServiceStarter.startForegroundCompat(
                service = this,
                notificationId = NOTIF_ID_COLLECTOR,
                notification = buildCollectorNotification("Stopping background collector..."),
                foregroundServiceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
            isRunning = false
            collectorJob?.cancel()
            appContainer().backgroundCollectorEnabled.value = false
            scope.launch {
                runCatchingCancellable { appContainer().settingsStore.setBackgroundCollectorLastEnabled(false) }
                ServiceCompat.stopForeground(this@OutsideCollectorService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val notif = buildCollectorNotification("Watching for outside-client requests every 30s")
        val startedForeground = ForegroundServiceStarter.startForegroundCompat(
            service = this,
            notificationId = NOTIF_ID_COLLECTOR,
            notification = notif,
            foregroundServiceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        if (!startedForeground) {
            isRunning = false
            stopSelf()
            return START_NOT_STICKY
        }
        isRunning = true
        appContainer().backgroundCollectorEnabled.value = true
        ensureCollectorLoop()
        return START_STICKY
    }

    private fun ensureCollectorLoop() {
        if (collectorJob?.isActive == true) return
        val container = appContainer()
        val repo = container.repository

        collectorJob = scope.launch {
            while (isActive) {
                if (!container.backgroundCollectorEnabled.value) {
                    isRunning = false
                    ServiceCompat.stopForeground(this@OutsideCollectorService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }

                val backoffMs = container.hordeRateLimiter.governor.getFindUserBackoffRemainingMs()
                if (backoffMs > 0L) {
                    delay(BackgroundCollectorPolicy.POLL_INTERVAL_MS.coerceAtLeast(backoffMs))
                    continue
                }

                val summary = runCatchingCancellable { repo.collectOutsideClientResults() }.getOrNull()
                if (summary != null) {
                    val res = summary.fetchResult
                    if (!res.rateLimited) {
                        container.sharedStudioState.update { state ->
                            state.copy(
                                liveRemoteGenerations = res.items,
                                liveRemoteTextIds = res.textRequestIds,
                                liveRemoteAlchemyIds = res.alchemyRequestIds,
                                liveRemoteAuthMode = res.authMode,
                                liveRemoteError = res.errorMessage,
                                liveRemoteLastUpdatedMillis = System.currentTimeMillis(),
                            )
                        }

                        if (summary.adoptedCount > 0) {
                            HordeJobService.startPolling(this@OutsideCollectorService)
                            postDiscoveryNotification(summary.adoptedCount)
                        }

                        val statusText = BackgroundCollectorPolicy.formatNotificationStatus(
                            authMode = res.authMode,
                            totalRemote = res.items.size,
                            adoptedCount = summary.adoptedCount,
                            errorMessage = res.errorMessage,
                        )
                        updateCollectorNotification(statusText)
                    }
                } else {
                    updateCollectorNotification("Outside check failed · retrying in 30s")
                }

                delay(BackgroundCollectorPolicy.POLL_INTERVAL_MS)
            }
        }
    }

    private fun appContainer() = (application as HordecraftApp).container

    private fun buildCollectorNotification(text: String): Notification {
        val openIntent = buildIntentForDestination(this, ActivityDestination.USER)
        val pendingOpen = PendingIntent.getActivity(
            this,
            200,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = Intent(this, OutsideCollectorService::class.java).setAction(ACTION_STOP)
        val pendingStop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(
                this,
                201,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        } else {
            PendingIntent.getService(
                this,
                201,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        return NotificationCompat.Builder(this, NotificationChannels.CHANNEL_OUTSIDE)
            .setSmallIcon(R.drawable.ic_launcher_robot)
            .setContentTitle("Background Collector (30s)")
            .setContentText(text)
            .setContentIntent(pendingOpen)
            .addAction(0, "Stop", pendingStop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateCollectorNotification(text: String) {
        if (!NotificationPermissionHelper.canPostNotifications(this)) return
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID_COLLECTOR, buildCollectorNotification(text))
        }
    }

    private fun postDiscoveryNotification(adoptedCount: Int) {
        if (!NotificationPermissionHelper.canPostNotifications(this)) return
        runCatching {
            val openIntent = buildIntentForDestination(this, ActivityDestination.IMAGE_GEN)
            val pendingOpen = PendingIntent.getActivity(
                this,
                202,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_OUTSIDE)
                .setSmallIcon(R.drawable.ic_launcher_robot)
                .setContentTitle("Collected outside request(s)")
                .setContentText("Picked up $adoptedCount outside-client generation(s) into Queue")
                .setContentIntent(pendingOpen)
                .setAutoCancel(true)
                .build()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID_COLLECTOR_EVENT, notif)
        }
    }

    override fun onDestroy() {
        isRunning = false
        collectorJob?.cancel()
        scope.cancel()
        runCatching {
            appContainer().backgroundCollectorEnabled.value = false
        }
        super.onDestroy()
    }

    companion object {
        const val NOTIF_ID_COLLECTOR = 4002
        const val NOTIF_ID_COLLECTOR_EVENT = 4003
        const val ACTION_START = "net.hordeslop.studio.action.START_OUTSIDE_COLLECTOR"
        const val ACTION_STOP = "net.hordeslop.studio.action.STOP_OUTSIDE_COLLECTOR"

        @Volatile
        var isRunning: Boolean = false
            internal set

        fun start(context: Context, requireForeground: Boolean = true): Boolean {
            val intent = Intent(context, OutsideCollectorService::class.java).setAction(ACTION_START)
            return ForegroundServiceStarter.startForegroundServiceSafely(
                context = context,
                intent = intent,
                requireForeground = requireForeground,
            )
        }

        fun stop(context: Context) {
            isRunning = false
            context.stopService(Intent(context, OutsideCollectorService::class.java))
        }
    }
}
