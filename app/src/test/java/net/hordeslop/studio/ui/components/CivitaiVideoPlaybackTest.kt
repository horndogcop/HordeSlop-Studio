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
        coordinator.release()
        assertEquals(1, drivers.single().releaseCalls)

        drivers.single().callbacks.onPrepared()
        assertEquals(3, drivers.single().playCalls)
        assertEquals(CivitaiVideoPlaybackStatus.RELEASED, coordinator.state.status)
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

        override fun prepare(videoUrl: String) {
            if (failPrepare) throw IllegalArgumentException("Invalid stream")
            preparedUrl = videoUrl
        }

        override fun play() {
            if (failPlay) throw IllegalStateException("Decoder failed")
            playCalls++
        }

        override fun pause() {
            pauseCalls++
        }

        override fun release() {
            releaseCalls++
        }
    }

    private companion object {
        const val RAW_VIDEO_URL = "https://image.civitai.com/account/id/original=true/clip.mp4?token=secret"
    }
}
