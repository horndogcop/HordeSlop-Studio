package net.hordeslop.studio.service

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.NewsImportance
import net.hordeslop.studio.domain.NewsItem
import net.hordeslop.studio.domain.NewsSource
import android.content.Intent
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.ui.activities.MainActivity
import net.hordeslop.studio.ui.components.EXTRA_SINGLE_ACTIVITY_DEST
import net.hordeslop.studio.ui.screens.EXTRA_OPEN_NEWS_MODAL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NewsCheckWorkerLogicTest {

    private val context: Application
        get() = ApplicationProvider.getApplicationContext()

    private fun sampleItem(
        id: String = "item-1",
        source: NewsSource = NewsSource.HORDE_SLOP_STUDIO,
        title: String = "Release notes",
        body: String = "Read [the guide](https://example.com/guide) for details.",
        importance: NewsImportance = NewsImportance.INFORMATION,
    ): NewsItem = NewsItem(
        id = id,
        source = source,
        title = title,
        body = body,
        datePublishedRaw = "2026-12-23",
        sortEpochDay = 20_810L,
        importanceLabel = importance.displayLabel,
        importance = importance,
    )

    @Test
    fun evaluateSkipsWhenDisabledOrMissingPermissionOrNoItems() {
        val item = sampleItem()
        assertEquals(
            NewsNotificationDecision.Disabled,
            NewsNotificationLogic.evaluate(
                enabled = false,
                canPostNotifications = true,
                latestItem = item,
                lastNotifiedItemId = "",
            ),
        )
        assertEquals(
            NewsNotificationDecision.PermissionMissing,
            NewsNotificationLogic.evaluate(
                enabled = true,
                canPostNotifications = false,
                latestItem = item,
                lastNotifiedItemId = "",
            ),
        )
        assertEquals(
            NewsNotificationDecision.NoItems,
            NewsNotificationLogic.evaluate(
                enabled = true,
                canPostNotifications = true,
                latestItem = null,
                lastNotifiedItemId = "",
            ),
        )
    }

    @Test
    fun evaluateDeduplicatesMatchingOrBlankId() {
        val item = sampleItem(id = "seed-id-123")
        assertEquals(
            NewsNotificationDecision.AlreadyNotified("seed-id-123"),
            NewsNotificationLogic.evaluate(
                enabled = true,
                canPostNotifications = true,
                latestItem = item,
                lastNotifiedItemId = "seed-id-123",
            ),
        )
        assertEquals(
            NewsNotificationDecision.AlreadyNotified(""),
            NewsNotificationLogic.evaluate(
                enabled = true,
                canPostNotifications = true,
                latestItem = sampleItem(id = "   "),
                lastNotifiedItemId = "other",
            ),
        )
    }

    @Test
    fun evaluateNotifiesOnNewItemAndFormatsMarkdownAndCrisisTitle() {
        val normal = sampleItem(id = "new-1")
        val normalDecision = NewsNotificationLogic.evaluate(
            enabled = true,
            canPostNotifications = true,
            latestItem = normal,
            lastNotifiedItemId = "old-0",
        )
        assertTrue(normalDecision is NewsNotificationDecision.Notify)
        normalDecision as NewsNotificationDecision.Notify
        assertEquals("HordeSlop Studio: Release notes", normalDecision.title)
        assertEquals("Read the guide for details.", normalDecision.body)

        val crisis = sampleItem(
            id = "crisis-2",
            source = NewsSource.AI_HORDE,
            title = "Worker outage",
            body = "Investigating elevated latency.",
            importance = NewsImportance.CRISIS,
        )
        val crisisDecision = NewsNotificationLogic.evaluate(
            enabled = true,
            canPostNotifications = true,
            latestItem = crisis,
            lastNotifiedItemId = "new-1",
        )
        assertTrue(crisisDecision is NewsNotificationDecision.Notify)
        crisisDecision as NewsNotificationDecision.Notify
        assertEquals("Urgent · AI Horde: Worker outage", crisisDecision.title)
        assertEquals("Investigating elevated latency.", crisisDecision.body)
    }

    @Test
    fun buildOpenNewsIntentTargetsMainActivityWithOpenNewsModalExtra() {
        val intent = NewsNotificationLogic.buildOpenNewsIntent(context)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(ActivityDestination.MAIN.routeKey, intent.getStringExtra(EXTRA_SINGLE_ACTIVITY_DEST))
        assertTrue(intent.getBooleanExtra(EXTRA_OPEN_NEWS_MODAL, false))
        val expectedFlags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        assertEquals(expectedFlags, intent.flags and expectedFlags)
    }

    @Test
    fun newsNotificationChannelIsRegisteredAndListedInConstants() {
        NotificationChannels.createAll(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = nm.getNotificationChannel(NotificationChannels.CHANNEL_NEWS)
        assertNotNull(channel)
        assertEquals("News & Announcements", channel!!.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
        assertEquals(
            "Alerts when new AI Horde or HordeSlop Studio announcements are published.",
            channel.description,
        )

        val spec = HordeConstants.NOTIFICATION_CHANNELS.firstOrNull {
            it.id == NotificationChannels.CHANNEL_NEWS
        }
        assertNotNull(spec)
        assertEquals("News & Announcements", spec!!.name)
        assertTrue(spec.activeInMvp)
    }
}
