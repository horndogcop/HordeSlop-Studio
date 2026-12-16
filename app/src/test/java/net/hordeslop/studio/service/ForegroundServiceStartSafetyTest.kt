package net.hordeslop.studio.service

import android.app.ActivityManager
import android.app.ForegroundServiceStartNotAllowedException
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.ui.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S])
class ForegroundServiceStartSafetyTest {

    private class RecordingContextWrapper(base: Context) : ContextWrapper(base) {
        val foregroundStarts = mutableListOf<Intent>()
        val backgroundStarts = mutableListOf<Intent>()
        var throwOnForegroundStart: Throwable? = null

        override fun startForegroundService(service: Intent): ComponentName? {
            throwOnForegroundStart?.let { throw it }
            foregroundStarts += service
            return service.component ?: ComponentName(this, HordeJobService::class.java)
        }

        override fun startService(service: Intent): ComponentName? {
            backgroundStarts += service
            return service.component ?: ComponentName(this, HordeJobService::class.java)
        }
    }

    @After
    fun tearDown() {
        OutsideCollectorService.isRunning = false
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        app.container.setBackgroundCollectorEnabled(false)
        OutsideCollectorService.stop(app)
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        shadowOf(am).setProcesses(emptyList())
    }

    @Test
    fun hordeJobServiceCommands_useStartForegroundServiceInsteadOfStartServiceOnAndroidOPlus() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val wrapper = RecordingContextWrapper(app)

        assertTrue(HordeJobService.startPolling(wrapper))
        assertTrue(HordeJobService.sendPause(wrapper))
        assertTrue(HordeJobService.sendResume(wrapper))
        assertTrue(HordeJobService.cancelJob(wrapper, "job-42"))

        assertTrue(wrapper.backgroundStarts.isEmpty())
        assertEquals(
            listOf(
                HordeJobService.ACTION_START_OR_POLL,
                HordeJobService.ACTION_PAUSE,
                HordeJobService.ACTION_RESUME,
                HordeJobService.ACTION_CANCEL_JOB,
            ),
            wrapper.foregroundStarts.map { it.action },
        )
        assertEquals("job-42", wrapper.foregroundStarts.last().getStringExtra(HordeJobService.EXTRA_JOB_ID))
    }

    @Test
    fun outsideCollectorServiceStart_skipsBackgroundStartWhenNotForegroundOnAndroid12Plus() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        shadowOf(am).setProcesses(
            listOf(
                ActivityManager.RunningAppProcessInfo().apply {
                    pid = Process.myPid()
                    processName = app.packageName
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
                },
            ),
        )
        val wrapper = RecordingContextWrapper(app)

        val started = OutsideCollectorService.start(wrapper, requireForeground = true)

        assertFalse(started)
        assertTrue(wrapper.foregroundStarts.isEmpty())
        assertTrue(wrapper.backgroundStarts.isEmpty())
    }

    @Test
    fun outsideCollectorServiceStart_succeedsWhenProcessIsInForeground() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        shadowOf(am).setProcesses(
            listOf(
                ActivityManager.RunningAppProcessInfo().apply {
                    pid = Process.myPid()
                    processName = app.packageName
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
                },
            ),
        )
        val wrapper = RecordingContextWrapper(app)

        val started = OutsideCollectorService.start(wrapper, requireForeground = true)

        assertTrue(started)
        assertEquals(1, wrapper.foregroundStarts.size)
        assertEquals(OutsideCollectorService.ACTION_START, wrapper.foregroundStarts.first().action)
    }

    @Test
    fun startForegroundServiceSafely_catchesForegroundServiceStartNotAllowedException() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val wrapper = RecordingContextWrapper(app).apply {
            throwOnForegroundStart = ForegroundServiceStartNotAllowedException("Not allowed in background")
        }

        val started = ForegroundServiceStarter.startForegroundServiceSafely(
            context = wrapper,
            intent = Intent(app, HordeJobService::class.java).setAction(HordeJobService.ACTION_START_OR_POLL),
            requireForeground = false,
        )

        assertFalse(started)
    }

    @Test
    fun hordeJobServiceOnStartCommand_promotesToForegroundForAllActions() {
        val actions = listOf(
            HordeJobService.ACTION_START_OR_POLL,
            HordeJobService.ACTION_PAUSE,
            HordeJobService.ACTION_RESUME,
            HordeJobService.ACTION_CANCEL_JOB,
        )
        for (action in actions) {
            val intent = Intent(
                ApplicationProvider.getApplicationContext(),
                HordeJobService::class.java,
            ).setAction(action).apply {
                if (action == HordeJobService.ACTION_CANCEL_JOB) {
                    putExtra(HordeJobService.EXTRA_JOB_ID, "job-99")
                }
            }
            val controller = Robolectric.buildService(HordeJobService::class.java, intent).create()
            controller.startCommand(0, 1)
            val serviceShadow = shadowOf(controller.get())
            assertEquals(
                "Expected startForeground for action $action",
                HordeJobService.NOTIF_ID_ONGOING,
                serviceShadow.lastForegroundNotificationId,
            )
            assertNotNull(serviceShadow.lastForegroundNotification)
            controller.destroy()
        }
    }

    @Test
    fun outsideCollectorServiceOnStartCommand_promotesToForegroundAndHandlesStop() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val startIntent = Intent(app, OutsideCollectorService::class.java)
            .setAction(OutsideCollectorService.ACTION_START)
        val controller = Robolectric.buildService(OutsideCollectorService::class.java, startIntent).create()
        controller.startCommand(0, 1)

        val shadow = shadowOf(controller.get())
        assertEquals(OutsideCollectorService.NOTIF_ID_COLLECTOR, shadow.lastForegroundNotificationId)
        assertNotNull(shadow.lastForegroundNotification)
        assertTrue(OutsideCollectorService.isRunning)

        val stopIntent = Intent(app, OutsideCollectorService::class.java)
            .setAction(OutsideCollectorService.ACTION_STOP)
        val stopController = Robolectric.buildService(OutsideCollectorService::class.java, stopIntent).create()
        stopController.startCommand(0, 2)
        assertFalse(OutsideCollectorService.isRunning)
        assertFalse(app.container.backgroundCollectorEnabled.value)

        controller.destroy()
        stopController.destroy()
    }

    @Test
    fun setBackgroundCollectorEnabled_showsErrorAndDisablesWhenServiceStartFails() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        shadowOf(am).setProcesses(
            listOf(
                ActivityManager.RunningAppProcessInfo().apply {
                    pid = Process.myPid()
                    processName = app.packageName
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
                },
            ),
        )
        val vm = MainViewModel(app)
        vm.setBackgroundCollectorEnabled(true)

        assertFalse(app.container.backgroundCollectorEnabled.value)
        val toast = vm.studio.value.toastMessage.orEmpty()
        assertTrue("Expected failure/permission warning toast, got: $toast", toast.contains("Failed to start background collector"))
        assertFalse("Must not display success toast on failure", toast.contains("enabled"))
    }

    @Test
    fun setBackgroundCollectorEnabled_showsSuccessToastWhenServiceStarts() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        shadowOf(am).setProcesses(
            listOf(
                ActivityManager.RunningAppProcessInfo().apply {
                    pid = Process.myPid()
                    processName = app.packageName
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
                },
            ),
        )
        val vm = MainViewModel(app)
        vm.setBackgroundCollectorEnabled(true)

        assertTrue(app.container.backgroundCollectorEnabled.value)
        assertEquals("Background collector enabled (polling every 30s)", vm.studio.value.toastMessage)
    }
}
