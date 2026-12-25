package net.hordeslop.studio.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import net.hordeslop.studio.R
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.ui.components.buildIntentForDestination

/**
 * Shared notification and activity [PendingIntent] construction helpers used across
 * foreground services and background workers.
 */
object ServiceNotificationHelper {
    const val DEFAULT_PENDING_INTENT_FLAGS: Int =
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun activityPendingIntent(
        context: Context,
        requestCode: Int,
        intent: Intent,
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        DEFAULT_PENDING_INTENT_FLAGS,
    )

    fun destinationPendingIntent(
        context: Context,
        requestCode: Int,
        destination: ActivityDestination,
    ): PendingIntent = activityPendingIntent(
        context = context,
        requestCode = requestCode,
        intent = buildIntentForDestination(context, destination),
    )

    fun buildNotification(
        context: Context,
        channelId: String,
        title: String,
        text: String,
        contentIntent: PendingIntent,
        ongoing: Boolean = false,
        onlyAlertOnce: Boolean = false,
        autoCancel: Boolean = false,
        priority: Int? = null,
        bigText: Boolean = false,
        configure: (NotificationCompat.Builder.() -> Unit)? = null,
    ): Notification {
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_slime_pencil)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(onlyAlertOnce)
            .setAutoCancel(autoCancel)
        if (bigText) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(text))
        }
        if (priority != null) {
            builder.setPriority(priority)
        }
        configure?.invoke(builder)
        return builder.build()
    }

    fun notifyIfPermitted(
        context: Context,
        notificationId: Int,
        ensureChannels: Boolean = false,
        notificationProvider: () -> Notification,
    ): Boolean {
        if (!NotificationPermissionHelper.canPostNotifications(context)) return false
        if (ensureChannels) {
            NotificationChannels.createAll(context)
        }
        return runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(notificationId, notificationProvider())
            true
        }.getOrDefault(false)
    }
}
