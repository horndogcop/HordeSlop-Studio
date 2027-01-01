package net.hordeslop.studio.ui.components

/**
 * Small platform-independent package around a video driver. Callbacks from discarded drivers are
 * ignored so a late prepare/error cannot restart a previous page or a pre-retry stream.
 */
internal enum class CivitaiVideoPlaybackStatus {
    IDLE,
    LOADING,
    READY,
    ERROR,
    RELEASED,
}

internal data class CivitaiVideoPlaybackState(
    val status: CivitaiVideoPlaybackStatus = CivitaiVideoPlaybackStatus.IDLE,
    val errorMessage: String? = null,
) {
    val isPrepared: Boolean get() = status == CivitaiVideoPlaybackStatus.READY
    val isLoading: Boolean get() = status == CivitaiVideoPlaybackStatus.LOADING
}

internal interface CivitaiVideoPlaybackDriver {
    fun prepare(videoUrl: String)
    fun play()
    fun pause()
    fun release()
    val isPlaying: Boolean
}

internal interface CivitaiVideoPlaybackCallback {
    fun onPrepared()
    fun onError(errorCode: Int, errorCodeName: String)
    fun onPlaybackRequested(requested: Boolean) {}
}

internal class CivitaiVideoPlaybackCoordinator(
    private val driverFactory: (CivitaiVideoPlaybackCallback) -> CivitaiVideoPlaybackDriver,
) {
    var state: CivitaiVideoPlaybackState = CivitaiVideoPlaybackState()
        private set

    var onStateChanged: ((CivitaiVideoPlaybackState) -> Unit)? = null

    var driver: CivitaiVideoPlaybackDriver? = null
        private set

    private var activeUrl: String? = null
    private var generation = 0
    private var isActivePage = true
    private var isForeground = true
    private var isReleased = false
    private var isInitialPrepare = true
    private var playbackRequested = true

    fun load(videoUrl: String) {
        activeUrl = videoUrl
        isReleased = false
        playbackRequested = true
        replaceDriver(videoUrl)
    }

    fun retry() {
        if (isReleased) return
        val url = activeUrl ?: return
        playbackRequested = true
        replaceDriver(url)
    }

    fun setActivePage(active: Boolean) {
        isActivePage = active
        updatePlaybackIntent()
    }

    fun setForeground(foreground: Boolean) {
        isForeground = foreground
        updatePlaybackIntent()
    }

    fun setPlaybackRequested(requested: Boolean) {
        playbackRequested = requested
    }

    private fun updatePlaybackIntent() {
        val currentDriver = driver ?: return
        if (isActivePage && isForeground && state.isPrepared && playbackRequested &&
            !isReleased && (isInitialPrepare || !currentDriver.isPlaying)
        ) {
            isInitialPrepare = false
            runDriverCommand(currentDriver) { play() }
        } else if ((!isActivePage || !isForeground) && currentDriver.isPlaying) {
            runCatching { currentDriver.pause() }
        }
    }

    fun release() {
        isReleased = true
        releaseDriver()
        updateState(CivitaiVideoPlaybackState(CivitaiVideoPlaybackStatus.RELEASED))
    }

    private fun replaceDriver(videoUrl: String) {
        playbackRequested = true
        isInitialPrepare = true
        releaseDriver()
        val nextGeneration = generation
        updateState(CivitaiVideoPlaybackState(CivitaiVideoPlaybackStatus.LOADING))
        try {
            val nextDriver = driverFactory(
                object : CivitaiVideoPlaybackCallback {
                    override fun onPrepared() {
                        if (isReleased || nextGeneration != generation) return
                        updateState(CivitaiVideoPlaybackState(CivitaiVideoPlaybackStatus.READY))
                        updatePlaybackIntent()
                    }

                    override fun onError(errorCode: Int, errorCodeName: String) {
                        if (nextGeneration != generation) return
                        fail(errorCode, errorCodeName)
                    }
                    override fun onPlaybackRequested(requested: Boolean) {
                        if (isReleased || nextGeneration != generation) return
                        setPlaybackRequested(requested)
                    }
                },
            )
            driver = nextDriver
            nextDriver.prepare(videoUrl)
        } catch (_: RuntimeException) {
            fail(ERROR_CODE_UNSPECIFIED, "PREPARE_FAILED")
        }
    }

    private fun runDriverCommand(
        target: CivitaiVideoPlaybackDriver,
        command: CivitaiVideoPlaybackDriver.() -> Unit,
    ) {
        try {
            target.command()
        } catch (_: RuntimeException) {
            fail(ERROR_CODE_UNSPECIFIED, "PLAYBACK_COMMAND_FAILED")
        }
    }

    private fun fail(errorCode: Int, errorCodeName: String) {
        if (isReleased) return
        releaseDriver()
        val safeName = errorCodeName
            .filter { it.isLetterOrDigit() || it == '_' }
            .take(80)
            .ifBlank { "UNKNOWN_PLAYBACK_ERROR" }
        updateState(
            CivitaiVideoPlaybackState(
                status = CivitaiVideoPlaybackStatus.ERROR,
                errorMessage = "This video format or stream could not be played on this device. " +
                    "Playback error $errorCode ($safeName). Retry, or open the Civitai page for an external player.",
            ),
        )
    }

    private fun releaseDriver() {
        generation += 1
        val oldDriver = driver
        driver = null
        if (oldDriver != null) runCatching { oldDriver.release() }
    }

    private fun updateState(next: CivitaiVideoPlaybackState) {
        state = next
        onStateChanged?.invoke(next)
    }

    private companion object {
        const val ERROR_CODE_UNSPECIFIED = 1000
    }
}
