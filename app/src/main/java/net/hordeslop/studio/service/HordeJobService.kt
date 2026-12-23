package net.hordeslop.studio.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.R
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.WeightedPollingScheduler
import net.hordeslop.studio.domain.runCatchingCancellable
import net.hordeslop.studio.ui.components.buildIntentForDestination

class HordeJobService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val initialText = when (action) {
            ACTION_PAUSE -> "Queue paused"
            ACTION_RESUME -> "Resuming queue..."
            ACTION_CANCEL_JOB -> "Cancelling request..."
            else -> "Checking queue..."
        }
        val startedForeground = ForegroundServiceStarter.startForegroundCompat(
            service = this,
            notificationId = NOTIF_ID_ONGOING,
            notification = buildProgressNotification(initialText),
            foregroundServiceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        if (!startedForeground) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_PAUSE -> {
                scope.launch {
                    appContainer().repository.pauseQueue()
                    updateProgressNotification("Queue paused")
                    ensurePollingLoop()
                }
            }
            ACTION_RESUME -> {
                scope.launch {
                    appContainer().repository.resumeQueue()
                    ensurePollingLoop()
                }
            }
            ACTION_CANCEL_JOB -> {
                val jobId = intent.getStringExtra(EXTRA_JOB_ID)
                scope.launch {
                    if (!jobId.isNullOrBlank()) {
                        runCatchingCancellable { appContainer().repository.cancelJobWithPartialRecovery(jobId) }
                    }
                    ensurePollingLoop()
                }
            }
            else -> {
                ensurePollingLoop()
            }
        }
        return START_STICKY
    }

    private fun ensurePollingLoop() {
        if (pollingJob?.isActive == true) return
        val container = appContainer()
        val repo = container.repository
        val scheduler = repo.pollingScheduler
        val governor = container.hordeRateLimiter.governor

        pollingJob = scope.launch {
            var lastReconcileMonoMs = 0L
            while (isActive) {
                runCatchingCancellable { repo.cleanupDismissedLocalOrTerminalJobs() }

                val allTracked = runCatchingCancellable { repo.getTrackedJobsForPolling() }.getOrDefault(emptyList())
                scheduler.pruneMissingJobs(allTracked.mapTo(HashSet()) { it.id })

                val visiblePending = allTracked.filter { !it.dismissed }
                val activeRunnable = visiblePending.filter {
                    JobStatus.fromStorage(it.status).isRunnable
                }
                if (visiblePending.isEmpty()) {
                    // One final sync pass for any dismissed server jobs before shutting down service
                    val dismissedServerJobs = allTracked.filter {
                        it.dismissed && it.requestId.isNotBlank() && it.status != JobStatus.LOCAL_QUEUED.name
                    }
                    if (dismissedServerJobs.isNotEmpty()) {
                        runCatchingCancellable { repo.syncDismissedJobs() }
                            .getOrDefault(emptyList())
                            .forEach { notif -> postResultNotification(notif.title, notif.body) }
                    }
                    ServiceCompat.stopForeground(this@HordeJobService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }
                if (activeRunnable.isEmpty()) {
                    updateProgressNotification("Paused (${visiblePending.size} waiting)")
                    val dismissedPollable = allTracked.filter {
                        it.dismissed && it.requestId.isNotBlank() && it.status != JobStatus.LOCAL_QUEUED.name
                    }
                    if (dismissedPollable.isNotEmpty()) {
                        runCatchingCancellable { repo.syncDismissedJobs() }
                            .getOrDefault(emptyList())
                            .forEach { notif -> postResultNotification(notif.title, notif.body) }
                    }
                    delay(2_500L)
                    continue
                }

                val budget = container.hordeRateLimiter.currentBudget
                val (localJobs, visibleServerJobs) = activeRunnable.partition {
                    it.status == JobStatus.LOCAL_QUEUED.name
                }
                val dismissedPollable = allTracked.filter {
                    it.dismissed && it.requestId.isNotBlank() && it.status != JobStatus.LOCAL_QUEUED.name
                }
                val allServerPollable = visibleServerJobs + dismissedPollable

                val progressText = if (localJobs.isNotEmpty() && visibleServerJobs.isNotEmpty()) {
                    "${visibleServerJobs.size} active · ${localJobs.size} queued locally"
                } else {
                    "${activeRunnable.size} active request(s)"
                }
                updateProgressNotification(progressText)

                // 1. Periodic /find_user batch reconciliation + Lane 2 immediate harvest for finished jobs
                val nowBeforeReconcile = SystemClock.elapsedRealtime()
                val reconcileIntervalMs = if (visibleServerJobs.size > 1) {
                    budget.reconcileActiveIntervalMs
                } else {
                    budget.reconcileIdleIntervalMs
                }
                if (allServerPollable.isNotEmpty() &&
                    governor.getFindUserBackoffRemainingMs(nowBeforeReconcile) == 0L &&
                    (lastReconcileMonoMs == 0L || nowBeforeReconcile - lastReconcileMonoMs >= reconcileIntervalMs)
                ) {
                    lastReconcileMonoMs = nowBeforeReconcile
                    runCatchingCancellable {
                        repo.reconcileActiveJobsWithFindUser(allServerPollable)
                    }.getOrDefault(emptyList()).forEach { notif ->
                        postResultNotification(notif.title, notif.body)
                    }
                }

                // 2. Single deterministic weighted poll (/generate/check/:id) at most once per tick
                val nowForCheck = SystemClock.elapsedRealtime()
                val nowWallMs = System.currentTimeMillis()
                if (allServerPollable.isNotEmpty() && governor.getCheckSchedulerBackoffRemainingMs(nowForCheck) == 0L) {
                    val candidates = allServerPollable.map { entity ->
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
                    if (picked != null) {
                        val pickedEntity = allServerPollable.firstOrNull { it.id == picked.candidate.jobId }
                        if (pickedEntity != null) {
                            scheduler.recordChecked(pickedEntity.id, nowForCheck)
                            val notif = runCatchingCancellable {
                                repo.pollWeightedJob(pickedEntity)
                            }.getOrNull()
                            if (notif != null) {
                                postResultNotification(notif.title, notif.body)
                            }
                        }
                    }
                }

                // 3. Dispatch eligible LOCAL_QUEUED job (respecting 429 submit backoff & concurrency cap)
                val nowForSubmit = SystemClock.elapsedRealtime()
                if (localJobs.isNotEmpty() && governor.isSubmitBucketPaused(nowForSubmit) == 0L) {
                    for (job in localJobs) {
                        if (!isActive) break
                        if (!scheduler.canDispatchLocalJob(job.id, nowForSubmit)) continue
                        if (!runCatchingCancellable { repo.hasAvailableDispatchSlot() }.getOrDefault(true)) break
                        val notif = runCatchingCancellable { repo.dispatchLocalQueuedJob(job) }.getOrNull()
                        if (notif != null) {
                            postResultNotification(notif.title, notif.body)
                        }
                    }
                }

                delay(budget.checkTickIntervalMs)
            }
        }
    }

    private fun appContainer() = (application as HordecraftApp).container

    private fun buildProgressNotification(text: String): Notification {
        val openIntent = buildIntentForDestination(this, ActivityDestination.IMAGE_GEN)
        val pendingOpen = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, NotificationChannels.CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notif_slime_pencil)
            .setContentTitle("HordeSlop Studio")
            .setContentText(text)
            .setContentIntent(pendingOpen)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateProgressNotification(text: String) {
        if (!NotificationPermissionHelper.canPostNotifications(this)) return
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID_ONGOING, buildProgressNotification(text))
        }
    }

    private fun postResultNotification(title: String, body: String) {
        if (!NotificationPermissionHelper.canPostNotifications(this)) return
        runCatching {
            val galleryIntent = buildIntentForDestination(this, ActivityDestination.GALLERY)
            val pendingGallery = PendingIntent.getActivity(
                this,
                101,
                galleryIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_RESULTS)
                .setSmallIcon(R.drawable.ic_notif_slime_pencil)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pendingGallery)
                .setAutoCancel(true)
                .build()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify((System.currentTimeMillis() % 100_000).toInt(), notif)
        }
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIF_ID_ONGOING = 4001
        const val ACTION_START_OR_POLL = "net.hordeslop.studio.action.START_POLL"
        const val ACTION_PAUSE = "net.hordeslop.studio.action.PAUSE"
        const val ACTION_RESUME = "net.hordeslop.studio.action.RESUME"
        const val ACTION_CANCEL_JOB = "net.hordeslop.studio.action.CANCEL_JOB"
        const val EXTRA_JOB_ID = "extra_job_id"

        fun startPolling(context: Context): Boolean {
            val intent = Intent(context, HordeJobService::class.java).setAction(ACTION_START_OR_POLL)
            return ForegroundServiceStarter.startForegroundServiceSafely(context, intent)
        }

        fun sendPause(context: Context): Boolean {
            val intent = Intent(context, HordeJobService::class.java).setAction(ACTION_PAUSE)
            return ForegroundServiceStarter.startForegroundServiceSafely(context, intent)
        }

        fun sendResume(context: Context): Boolean {
            val intent = Intent(context, HordeJobService::class.java).setAction(ACTION_RESUME)
            return ForegroundServiceStarter.startForegroundServiceSafely(context, intent)
        }

        fun cancelJob(context: Context, jobId: String): Boolean {
            val intent = Intent(context, HordeJobService::class.java)
                .setAction(ACTION_CANCEL_JOB)
                .putExtra(EXTRA_JOB_ID, jobId)
            return ForegroundServiceStarter.startForegroundServiceSafely(context, intent)
        }
    }
}
