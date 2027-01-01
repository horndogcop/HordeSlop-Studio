package net.hordeslop.studio.ui.screens

import android.os.Build
import android.view.TextureView
import android.view.inspector.WindowInspector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import net.hordeslop.studio.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Local-resource proof only; no claim about a live Civitai stream or a physical tablet. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class CivitaiNativeVideoProbeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<CivitaiVideoProbeActivity>()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun nativePreviewRendersAdvancesAndRetainsUserPause() {
        val device = UiDevice.getInstance(instrumentation)
        val firstView = awaitView()
        val firstPlayer = requireNotNull(firstView.player)
        await(30_000) {
            read { firstPlayer.playbackState == Player.STATE_READY && firstPlayer.isPlaying }
        }
        val start = read { firstPlayer.currentPosition }
        await(15_000) { read { firstPlayer.isPlaying && firstPlayer.currentPosition > start + 700 } }
        val end = read { firstPlayer.currentPosition }
        val texture = requireNotNull(firstView.videoSurfaceView) as TextureView
        val frame = texture.bitmap ?: error("TextureView reported no decoded bitmap")
        val distinctPixels = HashSet<Int>()
        for (x in 0 until frame.width step 16) {
            for (y in 0 until frame.height step 16) distinctPixels += frame.getPixel(x, y)
        }
        assertTrue("First decoded frame had no image variation", distinctPixels.size > 4)
        println("CIVITAIVideoProbe renderedFrame=true startMs=$start endMs=$end pixels=${distinctPixels.size}")
        saveProbeScreenshot(device, "native-playing.png")

        val viewCoords = IntArray(2)
        read { firstView.getLocationOnScreen(viewCoords) }
        device.click(
            viewCoords[0] + read { firstView.width } / 2,
            viewCoords[1] + read { firstView.height } / 2,
        )
        await(10_000) { read { firstView.isControllerFullyVisible } }
        val pauseResId = "${instrumentation.targetContext.packageName}:id/exo_pause"
        val pause = device.findObject(By.res(pauseResId))
            ?: error("Native pause button is not accessible after the surface tap")
        pause.click()
        await(10_000) { read { !firstPlayer.playWhenReady } }
        val pausedPosition = read { firstPlayer.currentPosition }
        assertFalse("The native controller did not pause Media3", read { firstPlayer.isPlaying })
        saveProbeScreenshot(device, "native-paused.png")

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        Thread.sleep(500)
        assertFalse("Background/resume overrode the user's native pause", read { firstPlayer.playWhenReady })
        assertFalse("Background/resume restarted native playback", read { firstPlayer.isPlaying })
        assertTrue("Paused position moved during suspension", kotlin.math.abs(pausedPosition - read { firstPlayer.currentPosition }) <= 200)
        println("CIVITAIVideoProbe userPausePreserved=true pausedMs=$pausedPosition")

        composeRule.onAllNodesWithTag("preview_detail_pager", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithTag("preview_detail_pager", useUnmergedTree = true).performTouchInput {
            val first = center - Offset(60f, 0f)
            val second = center + Offset(60f, 0f)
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
        assertEquals("Two-finger zoom distorted the aspect ratio", read { texture.scaleX }, read { texture.scaleY }, 0.001f)
        assertFalse("Pinch unexpectedly resumed the user's paused video", read { firstPlayer.playWhenReady })
        saveProbeScreenshot(device, "native-two-finger-zoom.png")
        println("CIVITAIVideoProbe twoFingerScale=${read { texture.scaleX }} fittedSurface=${texture.width}x${texture.height}")

        composeRule.onNodeWithTag("preview_detail_next", useUnmergedTree = true).performClick()
        val secondView = awaitView(exclude = firstView)
        val secondPlayer = requireNotNull(secondView.player)
        assertTrue("Item change did not replace the old active player", secondPlayer !== firstPlayer)
        assertTrue("Item change did not reset zoom", read { secondView.videoSurfaceView?.scaleX == 1f })
        await(30_000) { read { secondPlayer.isPlaying && secondPlayer.currentPosition > 0 } }
        assertFalse("Previous-page surface was retained", read { texture.isAttachedToWindow })
        println("CIVITAIVideoProbe itemChangeReset=true previousSurfaceAttached=false")
    }

    private fun awaitView(exclude: PlayerView? = null): PlayerView {
        var result: PlayerView? = null
        await(30_000) {
            val candidate = findPlayerView(exclude)
            if (candidate != null) result = candidate
            result != null
        }
        return requireNotNull(result)
    }

    private fun findPlayerView(exclude: PlayerView?): PlayerView? = read {
        val roots = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WindowInspector.getGlobalWindowViews()
        } else {
            listOf(composeRule.activity.window.decorView)
        }
        // Compose Dialog renders inside its own window rather than the Activity decor view.
        roots.asReversed().firstNotNullOfOrNull { root ->
            val candidate = root.findViewById<PlayerView>(R.id.civitai_preview_player_view)
            candidate?.takeIf { it !== exclude && it.isShown && it.player != null }
        }
    }

    private fun <T> read(block: () -> T): T {
        var result: T? = null
        instrumentation.runOnMainSync { result = block() }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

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
