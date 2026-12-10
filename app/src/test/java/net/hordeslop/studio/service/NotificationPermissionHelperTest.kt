package net.hordeslop.studio.service

import android.Manifest
import android.app.Application
import android.os.Build
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class NotificationPermissionHelperTest {

    private val context: Application
        get() = ApplicationProvider.getApplicationContext()

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun isPermissionRequired_onAndroid13_returnsTrue() {
        assertTrue(NotificationPermissionHelper.isPermissionRequired())
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S_V2])
    fun isPermissionRequired_onAndroid12_returnsFalse() {
        assertFalse(NotificationPermissionHelper.isPermissionRequired())
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S_V2])
    fun hasRuntimePermission_onAndroid12_alwaysReturnsTrue() {
        assertTrue(NotificationPermissionHelper.hasRuntimePermission(context))
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun hasRuntimePermission_onAndroid13_reflectsGrantedState() {
        val shadowApp = shadowOf(context)
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(NotificationPermissionHelper.hasRuntimePermission(context))

        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(NotificationPermissionHelper.hasRuntimePermission(context))
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun canPostNotifications_onAndroid13_requiresBothPermissionAndEnabled() {
        val shadowApp = shadowOf(context)
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(NotificationPermissionHelper.canPostNotifications(context))

        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(NotificationPermissionHelper.canPostNotifications(context))
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun createNotificationSettingsIntent_returnsCorrectActionAndPackage() {
        val intent = NotificationPermissionHelper.createNotificationSettingsIntent(context)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.action)
        assertEquals(context.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }
}
