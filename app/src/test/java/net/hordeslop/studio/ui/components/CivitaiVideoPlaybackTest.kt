package net.hordeslop.studio.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CivitaiVideoPlaybackTest {

    @Test
    fun activePreparedPlaybackPausesInBackgroundOrOnInactivePageAndResumes() {
        val drivers = mutableListOf<FakeDriver>()
        val coordinator = CivitaiVideoPlaybackCoordinator { callbacks ->
            FakeDriver(callbacks).also(drivers::add)
        }
        coordinator.load(RAW_VIDEO_URL)
        assertEquals(RAW_VIDEO_URL, drivers.single().preparedUrl)
        assertTrue(drivers.single().playCalls == 0)

        drivers.single().callbacks.onPrepared()
        assertTrue(coordinator.state.isPrepared)
        assertEquals(1, drivers.single().playCalls)

        coordinator.setForeground(false)
        assertEquals(1, drivers.single().pauseCalls)
        coordinator.setForeground(true)
        assertEquals(2, drivers.single().playCalls)

        coordinator.setActivePage(false)
        assertEquals(2, drivers.single().pauseCalls)
        coordinator.setActivePage(true)
        assertEquals(3, drivers.single().playCalls)
        drivers.single().playFromNativeController()
        assertEquals(3, drivers.single().playCalls)
        coordinator.release()
        assertEquals(1, drivers.single().releaseCalls)

        drivers.single().callbacks.onPrepared()
        assertEquals(3, drivers.single().playCalls)
        assertEquals(CivitaiVideoPlaybackStatus.RELEASED, coordinator.state.status)
    }

    @Test
    fun explicitNativePauseSurvivesReadyAndBackgroundResume() {
        val drivers = mutableListOf<FakeDriver>()
        val coordinator = CivitaiVideoPlaybackCoordinator { FakeDriver(it).also(drivers::add) }
        coordinator.load("probe")
        drivers.single().callbacks.onPrepared()
        drivers.single().pauseFromNativeController()
        assertEquals(1, drivers.single().playCalls)

        // Buffering -> READY must not override the user's pause.
        drivers.single().callbacks.onPrepared()
        assertEquals(1, drivers.single().playCalls)
        coordinator.setForeground(false)
        coordinator.setForeground(true)
        coordinator.setActivePage(false)
        coordinator.setActivePage(true)
        assertEquals(1, drivers.single().playCalls)
        assertEquals(0, drivers.last().pauseCalls)
        coordinator.release()
        assertEquals(1, drivers.single().releaseCalls)
    }

    @Test
    fun preparedWhileBackgroundDoesNotAutoplayUntilForeground() {
        val drivers = mutableListOf<FakeDriver>()
        val coordinator = CivitaiVideoPlaybackCoordinator { callbacks ->
            FakeDriver(callbacks).also(drivers::add)
        }
        coordinator.load(RAW_VIDEO_URL)
        coordinator.setForeground(false)
        drivers.single().callbacks.onPrepared()
        assertTrue(coordinator.state.isPrepared)
        assertEquals(0, drivers.single().playCalls)

        coordinator.setForeground(true)
        assertEquals(1, drivers.single().playCalls)
    }

    @Test
    fun errorRetainsSafeDiagnosticsRetryRecreatesDriverAndLateCallbacksAreIgnored() {
        val drivers = mutableListOf<FakeDriver>()
        val coordinator = CivitaiVideoPlaybackCoordinator { callbacks ->
            FakeDriver(callbacks).also(drivers::add)
        }
        coordinator.load(RAW_VIDEO_URL)
        val first = drivers.single()
        first.callbacks.onError(2004, "ERROR_CODE_IO_BAD_HTTP_STATUS")

        assertEquals(CivitaiVideoPlaybackStatus.ERROR, coordinator.state.status)
        assertEquals(1, first.releaseCalls)
        assertNull(coordinator.driver)
        val error = coordinator.state.errorMessage.orEmpty()
        assertTrue(error.contains("2004"))
        assertTrue(error.contains("ERROR_CODE_IO_BAD_HTTP_STATUS"))
        assertFalse(error.contains("token="))

        coordinator.retry()
        assertEquals(2, drivers.size)
        assertEquals(RAW_VIDEO_URL, drivers[1].preparedUrl)
        first.callbacks.onPrepared()
        assertEquals(CivitaiVideoPlaybackStatus.LOADING, coordinator.state.status)
        assertEquals(0, drivers[1].playCalls)

        drivers[1].callbacks.onPrepared()
        assertTrue(coordinator.state.isPrepared)
        assertEquals(1, drivers[1].playCalls)
        coordinator.release()
        val second = drivers[1]
        coordinator.retry()
        assertEquals(2, drivers.size)
        assertEquals(1, second.releaseCalls)
    }

    @Test
    fun prepareFailureAndCommandFailureBecomeVisibleErrorsNotPermanentLoading() {
        val drivers = mutableListOf<FakeDriver>()
        var failPrepare = true
        val coordinator = CivitaiVideoPlaybackCoordinator { callbacks ->
            FakeDriver(callbacks, failPrepare).also(drivers::add)
        }
        coordinator.load("")
        assertEquals(CivitaiVideoPlaybackStatus.ERROR, coordinator.state.status)

        failPrepare = false
        coordinator.retry()
        drivers.last().callbacks.onPrepared()
        drivers.last().failPlay = true
        coordinator.setActivePage(false)
        coordinator.setActivePage(true)
        assertEquals(CivitaiVideoPlaybackStatus.ERROR, coordinator.state.status)
        assertEquals(1, drivers.last().releaseCalls)
        coordinator.release()
    }

    @Test
    fun playbackCommandsAreNotRepeatedWithoutIntentOrActivityChanges() {
        val drivers = mutableListOf<FakeDriver>()
        val coordinator = CivitaiVideoPlaybackCoordinator { callbacks ->
            FakeDriver(callbacks).also(drivers::add)
        }
        coordinator.load("probe")
        val driver = drivers.single()
        driver.callbacks.onPrepared()
        driver.callbacks.onPrepared()
        coordinator.setForeground(true)
        assertEquals(1, driver.playCalls)
        coordinator.release()
        assertEquals(1, driver.releaseCalls)
    }

    private class FakeDriver(
        val callbacks: CivitaiVideoPlaybackCallback,
        private val failPrepare: Boolean = false,
    ) : CivitaiVideoPlaybackDriver {
        var preparedUrl: String? = null
        var playCalls = 0
        var pauseCalls = 0
        var releaseCalls = 0
        var failPlay = false
        override var isPlaying = false
            private set

        override fun prepare(videoUrl: String) {
            if (failPrepare) throw IllegalArgumentException("Invalid stream")
            preparedUrl = videoUrl
        }

        override fun play() {
            if (failPlay) throw IllegalStateException("Decoder failed")
            playCalls++
            isPlaying = true
            callbacks.onPlaybackRequested(true)
        }

        override fun pause() {
            pauseCalls++
            isPlaying = false
        }

        fun pauseFromNativeController() {
            isPlaying = false
            callbacks.onPlaybackRequested(false)
        }

        fun playFromNativeController() {
            isPlaying = true
            callbacks.onPlaybackRequested(true)
        }

        override fun release() {
            releaseCalls++
        }
    }

    private companion object {
        const val RAW_VIDEO_URL = "https://image.civitai.com/account/id/original=true/clip.mp4?token=secret"
    }
}
