package net.hordeslop.studio.domain

import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.service.NotificationChannels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundCollectorTest {

    @Test
    fun autoModeDefaultsToNoAndParsesAllKeys() {
        assertEquals(BackgroundCollectorAutoMode.NO, AppSettings().backgroundCollectorAutoMode)
        assertFalse(AppSettings().backgroundCollectorLastEnabled)
        assertEquals(BackgroundCollectorAutoMode.NO, BackgroundCollectorAutoMode.fromKey(null))
        assertEquals(BackgroundCollectorAutoMode.NO, BackgroundCollectorAutoMode.fromKey("unknown"))
        assertEquals(BackgroundCollectorAutoMode.YES, BackgroundCollectorAutoMode.fromKey("yes"))
        assertEquals(BackgroundCollectorAutoMode.NO, BackgroundCollectorAutoMode.fromKey("no"))
        assertEquals(BackgroundCollectorAutoMode.REMEMBER_LAST, BackgroundCollectorAutoMode.fromKey("last"))
    }

    @Test
    fun resolveStartupEnabledHandlesTriStateModes() {
        assertFalse(
            BackgroundCollectorPolicy.resolveStartupEnabled(
                autoMode = BackgroundCollectorAutoMode.NO,
                lastEnabled = false,
            ),
        )
        assertFalse(
            BackgroundCollectorPolicy.resolveStartupEnabled(
                autoMode = BackgroundCollectorAutoMode.NO,
                lastEnabled = true,
            ),
        )
        assertTrue(
            BackgroundCollectorPolicy.resolveStartupEnabled(
                autoMode = BackgroundCollectorAutoMode.YES,
                lastEnabled = false,
            ),
        )
        assertTrue(
            BackgroundCollectorPolicy.resolveStartupEnabled(
                autoMode = BackgroundCollectorAutoMode.YES,
                lastEnabled = true,
            ),
        )
        assertFalse(
            BackgroundCollectorPolicy.resolveStartupEnabled(
                autoMode = BackgroundCollectorAutoMode.REMEMBER_LAST,
                lastEnabled = false,
            ),
        )
        assertTrue(
            BackgroundCollectorPolicy.resolveStartupEnabled(
                autoMode = BackgroundCollectorAutoMode.REMEMBER_LAST,
                lastEnabled = true,
            ),
        )
    }

    @Test
    fun pollIntervalIsThirtySecondsAndOutsideChannelIsActive() {
        assertEquals(30_000L, BackgroundCollectorPolicy.POLL_INTERVAL_MS)
        val outsideSpec = HordeConstants.NOTIFICATION_CHANNELS.first {
            it.id == NotificationChannels.CHANNEL_OUTSIDE
        }
        assertTrue(outsideSpec.activeInMvp)
    }

    @Test
    fun filterNewlyDiscoveredOutsideItemsSkipsTrackedAndDuplicates() {
        val fetched = listOf(
            LiveRemoteGeneration(requestId = "req-1", isTrackedLocally = true),
            LiveRemoteGeneration(requestId = "req-2", isTrackedLocally = false),
            LiveRemoteGeneration(requestId = "req-3", isTrackedLocally = false),
            LiveRemoteGeneration(requestId = "   ", isTrackedLocally = false),
        )
        val discovered = BackgroundCollectorPolicy.filterNewlyDiscoveredOutsideItems(
            fetchedItems = fetched,
            existingJobIds = setOf("req-2"),
        )
        assertEquals(listOf("req-3"), discovered.map { it.requestId })
    }

    @Test
    fun formatNotificationStatusCoversAllStates() {
        assertTrue(
            BackgroundCollectorPolicy.formatNotificationStatus(
                authMode = AuthMode.ANONYMOUS,
                totalRemote = 0,
                adoptedCount = 0,
            ).contains("Personal API key"),
        )
        assertTrue(
            BackgroundCollectorPolicy.formatNotificationStatus(
                authMode = AuthMode.USER_KEY,
                totalRemote = 1,
                adoptedCount = 1,
            ).contains("Collected 1"),
        )
        assertTrue(
            BackgroundCollectorPolicy.formatNotificationStatus(
                authMode = AuthMode.USER_KEY,
                totalRemote = 0,
                adoptedCount = 0,
            ).contains("30s"),
        )
    }

    @Test
    fun databaseBackupRoundTripsBackgroundCollectorAutoMode() {
        val original = AppSettings(
            backgroundCollectorAutoMode = BackgroundCollectorAutoMode.REMEMBER_LAST,
            backgroundCollectorLastEnabled = true,
        )
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = original,
            exportedAtMillis = 1234L,
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        val merged = DatabaseBackupCodec.mergeSettings(
            decoded.appSettings!!,
            AppSettings(backgroundCollectorLastEnabled = false),
        )
        assertEquals(BackgroundCollectorAutoMode.REMEMBER_LAST, merged.backgroundCollectorAutoMode)
        assertFalse(merged.backgroundCollectorLastEnabled)
    }
}
