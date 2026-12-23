package net.hordeslop.studio.data.local

import net.hordeslop.studio.domain.NavLayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NewsDismissalBackupTest {

    @Test
    fun dismissedNewsItemIdIsExcludedFromBackupExportAndPreservedOnReplaceImport() {
        val exportedSource = AppSettings(
            navLayout = NavLayoutMode.MENU,
            dismissedNewsItemId = "sha256-exported-id",
            aiNoticeDismissed = true,
            notificationPromptShown = true,
        )
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = exportedSource,
        )
        val encoded = DatabaseBackupCodec.encodeJson(bundle)
        assertFalse(encoded.contains("dismissedNewsItemId"))
        assertFalse(encoded.contains("sha256-exported-id"))

        val decoded = DatabaseBackupCodec.decodeJson(encoded)
        val currentDevice = AppSettings(
            dismissedNewsItemId = "sha256-local-device-id",
            aiNoticeDismissed = true,
            notificationPromptShown = true,
        )
        val replaceBase = AppSettings(
            aiNoticeDismissed = currentDevice.aiNoticeDismissed,
            notificationPromptShown = currentDevice.notificationPromptShown,
            dismissedNewsItemId = currentDevice.dismissedNewsItemId,
        )
        val merged = DatabaseBackupCodec.mergeSettings(decoded.appSettings!!, replaceBase)

        assertEquals(NavLayoutMode.MENU, merged.navLayout)
        assertEquals("sha256-local-device-id", merged.dismissedNewsItemId)
        assertEquals(true, merged.aiNoticeDismissed)
        assertEquals(true, merged.notificationPromptShown)
    }
}
