package net.hordeslop.studio.ui

import android.os.Looper
import android.view.Choreographer
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.robolectric.Shadows.shadowOf
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

/**
 * Workaround for Robolectric/Compose `AppNotIdleException` (robolectric/robolectric#7055,
 * stripe/stripe-android#13535, arthurschaab-bit/Noiseprotocol_Android#280):
 * Robolectric calls `ShadowPausedLooper.resetLoopers()` between tests, discarding pending
 * Main-Looper / Choreographer callbacks while the singleton `AndroidUiDispatcher.Main` still
 * keeps `scheduledTrampolineDispatch` / `scheduledFrameDispatch` set to `true`.
 */
class ComposeCleanupRule : TestWatcher() {
    override fun starting(description: Description) {
        drainAndResetDispatcher()
    }

    override fun finished(description: Description) {
        drainAndResetDispatcher()
        super.finished(description)
    }

    private fun drainAndResetDispatcher() {
        runCatching {
            if (Looper.getMainLooper().thread !== Thread.currentThread()) return
            val dispatcherClass = Class.forName("androidx.compose.ui.platform.AndroidUiDispatcher")
            val companion = dispatcherClass.getDeclaredField("Companion").get(null)
            val mainContext = companion.javaClass.getDeclaredMethod("getMain").invoke(companion) as CoroutineContext
            val dispatcher = mainContext[ContinuationInterceptor] ?: return

            val trampolineField = dispatcherClass.getDeclaredField("scheduledTrampolineDispatch").apply {
                isAccessible = true
            }
            val frameField = dispatcherClass.getDeclaredField("scheduledFrameDispatch").apply {
                isAccessible = true
            }
            val callback = dispatcherClass.getDeclaredField("dispatchCallback").apply {
                isAccessible = true
            }.get(dispatcher)

            if (trampolineField.getBoolean(dispatcher) || frameField.getBoolean(dispatcher)) {
                runCatching { (callback as? Runnable)?.run() }
                runCatching { (callback as? Choreographer.FrameCallback)?.doFrame(0L) }
                runCatching { shadowOf(Looper.getMainLooper()).idle() }
            }

            if (trampolineField.getBoolean(dispatcher)) {
                trampolineField.setBoolean(dispatcher, false)
            }
            if (frameField.getBoolean(dispatcher)) {
                frameField.setBoolean(dispatcher, false)
            }
        }
    }
}
