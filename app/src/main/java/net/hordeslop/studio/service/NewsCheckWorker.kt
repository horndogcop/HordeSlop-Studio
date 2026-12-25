package net.hordeslop.studio.service

import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.NewsImportance
import net.hordeslop.studio.domain.NewsItem
import net.hordeslop.studio.domain.NewsMarkdownParser
import net.hordeslop.studio.domain.NewsTextSegment
import net.hordeslop.studio.domain.runCatchingCancellable
import net.hordeslop.studio.ui.activities.MainActivity
import net.hordeslop.studio.ui.screens.EXTRA_OPEN_NEWS_MODAL

sealed interface NewsNotificationDecision {
    data object Disabled : NewsNotificationDecision
    data object PermissionMissing : NewsNotificationDecision
    data object NoItems : NewsNotificationDecision
    data class AlreadyNotified(val itemId: String) : NewsNotificationDecision
    data class Notify(
        val item: NewsItem,
        val title: String,
        val body: String,
    ) : NewsNotificationDecision
}

object NewsNotificationLogic {
    private const val FALLBACK_TITLE = "Announcement"
    private const val FALLBACK_BODY = "Tap to view the latest announcement."
    private const val MAX_BODY_CHARS = 240

    fun evaluate(
        enabled: Boolean,
        canPostNotifications: Boolean,
        latestItem: NewsItem?,
        lastNotifiedItemId: String,
    ): NewsNotificationDecision {
        if (!enabled) return NewsNotificationDecision.Disabled
        if (!canPostNotifications) return NewsNotificationDecision.PermissionMissing
        val item = latestItem ?: return NewsNotificationDecision.NoItems
        val itemId = item.id.trim()
        if (itemId.isEmpty() || itemId == lastNotifiedItemId.trim()) {
            return NewsNotificationDecision.AlreadyNotified(itemId)
        }
        return NewsNotificationDecision.Notify(
            item = item,
            title = formatTitle(item),
            body = formatBody(item.body),
        )
    }

    fun formatTitle(item: NewsItem): String {
        val rawTitle = item.title.trim().ifEmpty { FALLBACK_TITLE }
        return if (item.importance == NewsImportance.CRISIS) {
            "Urgent · ${item.source.displayLabel}: $rawTitle"
        } else {
            "${item.source.displayLabel}: $rawTitle"
        }
    }

    fun formatBody(rawMarkdown: String): String {
        val plain = NewsMarkdownParser.parse(rawMarkdown)
            .joinToString(separator = "") { segment ->
                when (segment) {
                    is NewsTextSegment.PlainText -> segment.text
                    is NewsTextSegment.Link -> segment.label
                }
            }
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (plain.isEmpty()) return FALLBACK_BODY
        return if (plain.length <= MAX_BODY_CHARS) {
            plain
        } else {
            plain.take(MAX_BODY_CHARS - 1).trimEnd() + "…"
        }
    }

    fun buildOpenNewsIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_NEWS_MODAL, true)
        }
}

class NewsCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? HordecraftApp ?: return Result.success()
        val settings = app.container.settingsStore.settings.first()
        if (!settings.newsNotificationsEnabled) return Result.success()
        if (!NotificationPermissionHelper.canPostNotifications(applicationContext)) {
            return Result.success()
        }

        val fetchResult = runCatchingCancellable {
            app.container.newsRepository.fetchMergedNews(force = false)
        }.getOrElse {
            return Result.retry()
        }
        if (fetchResult.items.isEmpty() && fetchResult.sourceErrors.isNotEmpty()) {
            return Result.retry()
        }

        val decision = NewsNotificationLogic.evaluate(
            enabled = settings.newsNotificationsEnabled,
            canPostNotifications = NotificationPermissionHelper.canPostNotifications(applicationContext),
            latestItem = fetchResult.items.firstOrNull(),
            lastNotifiedItemId = settings.lastNotifiedNewsItemId,
        )
        if (decision is NewsNotificationDecision.Notify) {
            val posted = postNotification(applicationContext, decision)
            if (posted) {
                app.container.setLastNotifiedNewsItemIdAwait(decision.item.id)
            }
        }
        return Result.success()
    }

    private fun postNotification(
        context: Context,
        decision: NewsNotificationDecision.Notify,
    ): Boolean = ServiceNotificationHelper.notifyIfPermitted(
        context = context,
        notificationId = NOTIF_ID_NEWS,
        ensureChannels = true,
    ) {
        val pendingOpen = ServiceNotificationHelper.activityPendingIntent(
            context = context,
            requestCode = PENDING_INTENT_REQUEST_CODE,
            intent = NewsNotificationLogic.buildOpenNewsIntent(context),
        )
        val priority = if (decision.item.importance == NewsImportance.CRISIS) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }
        ServiceNotificationHelper.buildNotification(
            context = context,
            channelId = NotificationChannels.CHANNEL_NEWS,
            title = decision.title,
            text = decision.body,
            contentIntent = pendingOpen,
            autoCancel = true,
            priority = priority,
            bigText = true,
        )
    }

    companion object {
        const val UNIQUE_WORK_NAME = "hordeslop_news_check"
        const val CHECK_INTERVAL_HOURS = 6L
        const val NOTIF_ID_NEWS = 4004
        private const val PENDING_INTENT_REQUEST_CODE = 204

        fun syncSchedule(context: Context, enabled: Boolean) {
            if (enabled) schedule(context) else cancel(context)
        }

        fun schedule(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = PeriodicWorkRequestBuilder<NewsCheckWorker>(
                    CHECK_INTERVAL_HOURS,
                    TimeUnit.HOURS,
                )
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }
}
