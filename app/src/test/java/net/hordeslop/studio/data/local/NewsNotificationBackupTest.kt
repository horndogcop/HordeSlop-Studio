package net.hordeslop.studio.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsNotificationBackupTest {

    @Test
    fun newsNotificationsEnabledRoundTripsAndLastNotifiedIdStaysDeviceBound() {
        val exportedSource = AppSettings(
            newsNotificationsEnabled = true,
            lastNotifiedNewsItemId = "sha256-exported-notified-id",
            dismissedNewsItemId = "sha256-exported-dismissed-id",
        )

        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = exportedSource,
        )
        val encoded = DatabaseBackupCodec.encodeJson(bundle)

        assertTrue(encoded.contains("newsNotificationsEnabled"))
        assertFalse(encoded.contains("lastNotifiedNewsItemId"))
        assertFalse(encoded.contains("sha256-exported-notified-id"))

        val decoded = DatabaseBackupCodec.decodeJson(encoded)
        val currentDevice = AppSettings(
            newsNotificationsEnabled = false,
            lastNotifiedNewsItemId = "sha256-local-notified-id",
            dismissedNewsItemId = "sha256-local-dismissed-id",
        )
        val replaceBase = AppSettings(
            dismissedNewsItemId = currentDevice.dismissedNewsItemId,
            lastNotifiedNewsItemId = currentDevice.lastNotifiedNewsItemId,
        )

        val merged = DatabaseBackupCodec.mergeSettings(decoded.appSettings!!, replaceBase)

        assertTrue(merged.newsNotificationsEnabled)
        assertEquals("sha256-local-notified-id", merged.lastNotifiedNewsItemId)
        assertEquals("sha256-local-dismissed-id", merged.dismissedNewsItemId)
    }

    @Test
    fun newsNotificationsDefaultsToFalseInLegacyBackupWithoutField() {
        val decoded = DatabaseBackupCodec.mergeSettings(
            dto = AppSettingsBackupDto(),
            current = AppSettings(
                newsNotificationsEnabled = true,
                lastNotifiedNewsItemId = "local-id",
            ),
        )
        assertFalse(decoded.newsNotificationsEnabled)
        assertEquals("local-id", decoded.lastNotifiedNewsItemId)
    }
}
