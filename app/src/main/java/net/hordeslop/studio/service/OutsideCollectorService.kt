package net.hordeslop.studio.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicInteger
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
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.BackgroundCollectorPolicy
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.WeightedPollingScheduler
import net.hordeslop.studio.domain.runCatchingCancellable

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
                ForegroundServiceStarter.stopForegroundAndSelf(this@OutsideCollectorService)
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
                    ForegroundServiceStarter.stopForegroundAndSelf(this@OutsideCollectorService)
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

                        val hasTrackedRemote = summary.adoptedCount > 0 || res.items.any { it.isTrackedLocally }
                        val pollingStarted = if (hasTrackedRemote) {
                            HordeJobService.startPolling(this@OutsideCollectorService)
                        } else {
                            true
                        }
                        if (summary.adoptedCount > 0) {
                            postDiscoveryNotification(summary.adoptedCount)
                        }
                        if (!pollingStarted) {
                            // Android 12+ blocks starting HordeJobService from background; delegate
                            // one scheduler-governed poll per tick to this active foreground service.
                            val nowForCheck = SystemClock.elapsedRealtime()
                            val nowWallMs = System.currentTimeMillis()
                            if (container.hordeRateLimiter.governor.getCheckSchedulerBackoffRemainingMs(nowForCheck) == 0L) {
                                val runnableServerJobs = runCatchingCancellable {
                                    repo.getTrackedJobsForPolling()
                                }.getOrDefault(emptyList()).filter { entity ->
                                    !entity.dismissed &&
                                        entity.requestId.isNotBlank() &&
                                        entity.status != JobStatus.LOCAL_QUEUED.name &&
                                        JobStatus.fromStorage(entity.status).isRunnable
                                }
                                if (runnableServerJobs.isNotEmpty()) {
                                    val scheduler = repo.pollingScheduler
                                    val candidates = runnableServerJobs.map { entity ->
                                        scheduler.buildCandidate(
                                            jobId = entity.id,
                                            submittedAtMs = WeightedPollingScheduler.toMonotonicSubmittedAtMs(
                                                createdAtWallMs = entity.createdAtMillis,
                                                nowMonoMs = nowForCheck,
                                                nowWallMs = nowWallMs,
                                            ),
                                            lastWaitTimeS = entity.waitTimeSeconds.takeIf { it > 0 },
                                            processingCount = entity.processing,
                                        )
                                    }
                                    val picked = WeightedPollingScheduler.selectNextCandidate(candidates, nowForCheck)
                                    val pickedEntity = picked?.let { sel ->
                                        runnableServerJobs.firstOrNull { it.id == sel.candidate.jobId }
                                    }
                                    if (pickedEntity != null) {
                                        scheduler.recordChecked(pickedEntity.id, nowForCheck)
                                        val notif = runCatchingCancellable { repo.pollWeightedJob(pickedEntity) }.getOrNull()
                                        if (notif != null) {
                                            postResultNotification(notif.title, notif.body)
                                        }
                                    }
                                }
                            }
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
        val pendingOpen = ServiceNotificationHelper.destinationPendingIntent(
            context = this,
            requestCode = 200,
            destination = ActivityDestination.USER,
        )
        val stopIntent = Intent(this, OutsideCollectorService::class.java).setAction(ACTION_STOP)
        val pendingStop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(
                this,
                201,
                stopIntent,
                ServiceNotificationHelper.DEFAULT_PENDING_INTENT_FLAGS,
            )
        } else {
            PendingIntent.getService(
                this,
                201,
                stopIntent,
                ServiceNotificationHelper.DEFAULT_PENDING_INTENT_FLAGS,
            )
        }
        return ServiceNotificationHelper.buildNotification(
            context = this,
            channelId = NotificationChannels.CHANNEL_OUTSIDE,
            title = "Background Collector (30s)",
            text = text,
            contentIntent = pendingOpen,
            ongoing = true,
            onlyAlertOnce = true,
        ) {
            addAction(0, "Stop", pendingStop)
        }
    }

    private fun updateCollectorNotification(text: String) {
        ServiceNotificationHelper.notifyIfPermitted(this, NOTIF_ID_COLLECTOR) {
            buildCollectorNotification(text)
        }
    }

    private fun postDiscoveryNotification(adoptedCount: Int) {
        ServiceNotificationHelper.notifyIfPermitted(this, NOTIF_ID_COLLECTOR_EVENT) {
            val pendingOpen = ServiceNotificationHelper.destinationPendingIntent(
                context = this,
                requestCode = 202,
                destination = ActivityDestination.IMAGE_GEN,
            )
            ServiceNotificationHelper.buildNotification(
                context = this,
                channelId = NotificationChannels.CHANNEL_OUTSIDE,
                title = "Collected outside request(s)",
                text = "Picked up $adoptedCount outside-client generation(s) into Queue",
                contentIntent = pendingOpen,
                autoCancel = true,
            )
        }
    }

    private fun postResultNotification(title: String, body: String) {
        val notifId = resultNotificationId.getAndUpdate { current ->
            if (current >= 4999) NOTIF_ID_RESULT_BASE else current + 1
        }
        ServiceNotificationHelper.notifyIfPermitted(this, notifId) {
            val pendingGallery = ServiceNotificationHelper.destinationPendingIntent(
                context = this,
                requestCode = 203,
                destination = ActivityDestination.GALLERY,
            )
            ServiceNotificationHelper.buildNotification(
                context = this,
                channelId = NotificationChannels.CHANNEL_RESULTS,
                title = title,
                text = body,
                contentIntent = pendingGallery,
                autoCancel = true,
            )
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
        private const val NOTIF_ID_RESULT_BASE = 4100
        const val ACTION_START = "net.hordeslop.studio.action.START_OUTSIDE_COLLECTOR"
        const val ACTION_STOP = "net.hordeslop.studio.action.STOP_OUTSIDE_COLLECTOR"

        private val resultNotificationId = AtomicInteger(NOTIF_ID_RESULT_BASE)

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
