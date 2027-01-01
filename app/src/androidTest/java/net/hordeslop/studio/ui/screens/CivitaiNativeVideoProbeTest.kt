package net.hordeslop.studio.ui.screens

import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.up
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import net.hordeslop.studio.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Local-resource proof only; no claim about a live Civitai stream or a physical tablet. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class CivitaiNativeVideoProbeTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(CivitaiVideoProbeActivity::class.java)
    @get:Rule
    val composeRule = createComposeRule()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun nativePreviewRendersAdvancesAndRetainsUserPause() {
        val device = UiDevice.getInstance(instrumentation)
        val firstFrame = AtomicBoolean(false)
        val firstView = awaitView()
        val firstPlayer = requireNotNull(firstView.player)
        val frameListener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrame.set(true)
            }
        }
        onMain { firstPlayer.addListener(frameListener) }
        await(30_000) { firstFrame.get() && read { firstPlayer.playbackState == Player.STATE_READY } }
        val start = read { firstPlayer.currentPosition }
        await(15_000) { read { firstPlayer.isPlaying && firstPlayer.currentPosition > start + 700 } }
        val end = read { firstPlayer.currentPosition }
        val texture = requireNotNull(firstView.videoSurfaceView) as android.view.TextureView
        val frame = texture.bitmap ?: error("TextureView reported no decoded bitmap")
        val distinctPixels = HashSet<Int>()
        for (x in 0 until frame.width step 16) {
            for (y in 0 until frame.height step 16) distinctPixels += frame.getPixel(x, y)
        }
        assertTrue("First decoded frame had no image variation", distinctPixels.size > 4)
        println("CIVITAIVideoProbe renderedFrame=${firstFrame.get()} startMs=$start endMs=$end pixels=${distinctPixels.size}")
        saveProbeScreenshot(device, "native-playing.png")

        device.click(device.displayWidth / 2, device.displayHeight / 2)
        await(10_000) { read { firstView.isControllerFullyVisible } }
        await(10_000) {
            var clicked = false
            onMain {
                val pause = firstView.findViewById<View>(androidx.media3.ui.R.id.exo_pause)
                if (pause?.isShown == true) clicked = pause.performClick()
            }
            clicked && read { !firstPlayer.playWhenReady }
        }
        val pausedPosition = read { firstPlayer.currentPosition }
        assertFalse("The native controller did not pause Media3", read { firstPlayer.isPlaying })
        saveProbeScreenshot(device, "native-paused.png")

        activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        Thread.sleep(500)
        assertFalse("Background/resume overrode the user's native pause", read { firstPlayer.playWhenReady })
        assertFalse("Background/resume restarted native playback", read { firstPlayer.isPlaying })
        assertEquals("Paused position moved during suspension", pausedPosition, read { firstPlayer.currentPosition })
        println("CIVITAIVideoProbe userPausePreserved=true pausedMs=$pausedPosition")

        composeRule.onAllNodesWithTag("preview_detail_pager", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithTag("preview_detail_pager", useUnmergedTree = true).performTouchInput {
            val first = centerRight - Offset(140f, 0f)
            val second = centerRight - Offset(20f, 0f)
            down(0, first)
            down(1, second)
            moveTo(0, first - Offset(35f, 0f))
            moveTo(1, second + Offset(35f, 0f))
            moveTo(0, first - Offset(70f, 0f))
            moveTo(1, second + Offset(70f, 0f))
            up(0)
            up(1)
        }
        await(10_000) { read { texture.scaleX > 1.1f } }
        assertEquals("Two-finger zoom distorted the aspect ratio", read { texture.scaleX }, read { texture.scaleY })
        assertFalse("Pinch unexpectedly resumed the user's paused video", read { firstPlayer.playWhenReady })
        saveProbeScreenshot(device, "native-two-finger-zoom.png")
        println("CIVITAIVideoProbe twoFingerScale=${read { texture.scaleX }} fittedSurface=${texture.width}x${texture.height}")

        device.findObject(By.desc("Next preview")).click()
        val secondView = awaitNextView(firstView)
        val secondPlayer = requireNotNull(secondView.player)
        assertTrue("Item change did not replace the old active player", secondPlayer !== firstPlayer)
        assertTrue("Item change did not reset zoom", read { secondView.videoSurfaceView?.scaleX == 1f })
        await(30_000) { read { secondPlayer.isPlaying && secondPlayer.currentPosition > 0 } }
        assertFalse("Previous-page surface was retained", read { texture.isAttachedToWindow })
        onMain { firstPlayer.removeListener(frameListener) }
        println("CIVITAIVideoProbe itemChangeReset=true previousSurfaceAttached=false")
    }

    private fun awaitView(): PlayerView {
        var result: PlayerView? = null
        await(30_000) {
            var candidate: PlayerView? = null
            activityRule.scenario.onActivity {
                candidate = it.findViewById(R.id.civitai_preview_player_view)
            }
            if (candidate != null && read { candidate!!.isShown && candidate!!.player != null }) result = candidate
            result != null
        }
        return requireNotNull(result)
    }

    private fun awaitNextView(old: PlayerView): PlayerView {
        var result: PlayerView? = null
        await(30_000) {
            var candidate: PlayerView? = null
            activityRule.scenario.onActivity {
                candidate = it.findViewById(R.id.civitai_preview_player_view)
            }
            if (candidate != null && read { candidate !== old && candidate!!.isShown && candidate!!.player != null }) {
                result = candidate
            }
            result != null
        }
        return requireNotNull(result)
    }

    private fun <T> read(block: () -> T): T {
        var result: T? = null
        instrumentation.runOnMainSync { result = block() }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun await(timeoutMs: Long, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            Thread.sleep(200)
        }
        error("Timed out after ${timeoutMs}ms waiting for native playback condition")
    }

    private fun saveProbeScreenshot(device: UiDevice, name: String) {
        val directory = instrumentation.targetContext.getExternalFilesDir("video-probe") ?: error("No probe directory")
        assertTrue("Unable to save $name", device.takeScreenshot(File(directory, name)))
    }
}
