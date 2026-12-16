package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.SliderZone
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h5000dp-mdpi")
class StudioNumericInputUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.updateCollapsibleSections {
            CollapsibleSectionsState(
                studioSamplingCollapsed = false,
                studioAdvancedCollapsed = false,
            )
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun logIntSliderRowSupportsMultiDigitEntryAndClearing() {
        var stepsValue by mutableIntStateOf(30)
        var sliderPos by mutableFloatStateOf(0.5f)

        composeTestRule.setContent {
            HordecraftTheme {
                Box {
                    LogIntSliderRow(
                        label = "Steps",
                        value = stepsValue,
                        sliderPosition = sliderPos,
                        onSliderChange = { pos -> sliderPos = pos },
                        onManualChange = { v -> stepsValue = v },
                        minVal = 1,
                        maxVal = 100,
                        zone = SliderZone.NORMAL,
                        enabled = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val stepsNode = composeTestRule.onNodeWithTag("steps_input")
        stepsNode.assertIsDisplayed().assertTextEquals("30")

        // Clearing to blank should not be immediately clobbered by recomposition
        stepsNode.performTextClearance()
        composeTestRule.waitForIdle()
        stepsNode.assertTextEquals("")

        // Typing multi-digit "45" keystroke by keystroke
        stepsNode.performTextInput("4")
        composeTestRule.waitForIdle()
        assertEquals(4, stepsValue)
        stepsNode.assertTextEquals("4")

        stepsNode.performTextInput("5")
        composeTestRule.waitForIdle()
        assertEquals(45, stepsValue)
        stepsNode.assertTextEquals("45")

        // External update (e.g. from slider) syncs when not editing
        stepsValue = 18
        composeTestRule.waitForIdle()
        stepsNode.assertTextEquals("18")
    }

    @Test
    fun logFloatSliderRowSupportsDecimalEntryWithoutClobbering() {
        var cfgValue by mutableFloatStateOf(7.0f)
        var sliderPos by mutableFloatStateOf(0.5f)

        composeTestRule.setContent {
            HordecraftTheme {
                Box {
                    LogFloatSliderRow(
                        label = "CFG Scale",
                        value = cfgValue,
                        sliderPosition = sliderPos,
                        onSliderChange = { pos -> sliderPos = pos },
                        onManualChange = { v -> cfgValue = v },
                        decimals = 1,
                        zone = SliderZone.NORMAL,
                        enabled = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val cfgNode = composeTestRule.onNodeWithTag("cfg_scale_input")
        cfgNode.assertIsDisplayed().assertTextEquals("7.0")

        // Clearing to blank
        cfgNode.performTextClearance()
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("")

        // Typing decimal "12.5" keystroke by keystroke
        cfgNode.performTextInput("1")
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("1")

        cfgNode.performTextInput("2")
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("12")

        cfgNode.performTextInput(".")
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("12.")

        cfgNode.performTextInput("5")
        composeTestRule.waitForIdle()
        assertEquals(12.5f, cfgValue, 1e-4f)
        cfgNode.assertTextEquals("12.5")

        // IME Done formats
        cfgNode.performImeAction()
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("12.5")

        // External update syncs
        cfgValue = 8.0f
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("8.0")
    }

    @Test
    fun logFloatSliderRowCfgScaleHandlesTypingSmallValuesWithoutClampClobber() {
        // Simulates ViewModel clamp behavior (e.g. coerceIn(1f, 30f)) during CFG scale typing
        var cfgValue by mutableFloatStateOf(7.0f)

        composeTestRule.setContent {
            HordecraftTheme {
                Box {
                    LogFloatSliderRow(
                        label = "CFG Scale",
                        value = cfgValue,
                        sliderPosition = 0.5f,
                        onSliderChange = {},
                        onManualChange = { raw ->
                            // ViewModel clamps values into 1f..30f
                            cfgValue = raw.coerceIn(1f, 30f)
                        },
                        decimals = 1,
                        zone = SliderZone.NORMAL,
                        enabled = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val cfgNode = composeTestRule.onNodeWithTag("cfg_scale_input")
        cfgNode.assertIsDisplayed().assertTextEquals("7.0")

        // Clear and type "0", then ".", then "8"
        // Even though 0.0f < 1f is clamped to 1f by the parent, the local text must not clobber to "1.0" mid-keystroke!
        cfgNode.performTextClearance()
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("")

        cfgNode.performTextInput("0")
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("0")

        cfgNode.performTextInput(".")
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("0.")

        cfgNode.performTextInput("8")
        composeTestRule.waitForIdle()
        cfgNode.assertTextEquals("0.8")

        // Once IME Done is pressed, value commits and clamps to 1.0
        cfgNode.performImeAction()
        composeTestRule.waitForIdle()
        assertEquals(1.0f, cfgValue, 1e-4f)
        cfgNode.assertTextEquals("1.0")
    }

    @Test
    fun linearIntSliderRowSupportsMultiDigitEntryAndClearing() {
        var clipSkipValue by mutableIntStateOf(1)

        composeTestRule.setContent {
            HordecraftTheme {
                Box {
                    LinearIntSliderRow(
                        label = "Clip Skip",
                        value = clipSkipValue,
                        minVal = 1,
                        maxVal = 12,
                        onValueChange = { v -> clipSkipValue = v },
                        zone = SliderZone.NORMAL,
                        enabled = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val clipNode = composeTestRule.onNodeWithTag("clip_skip_input")
        clipNode.assertIsDisplayed().assertTextEquals("1")

        // Clearing to blank
        clipNode.performTextClearance()
        composeTestRule.waitForIdle()
        clipNode.assertTextEquals("")

        // Typing multi-digit "11"
        clipNode.performTextInput("1")
        composeTestRule.waitForIdle()
        clipNode.assertTextEquals("1")

        clipNode.performTextInput("1")
        composeTestRule.waitForIdle()
        assertEquals(11, clipSkipValue)
        clipNode.assertTextEquals("11")

        // External update syncs
        clipSkipValue = 3
        composeTestRule.waitForIdle()
        clipNode.assertTextEquals("3")
    }

    @Test
    fun studioScreenIntegrationNumericInputsPersistChanges() {
        val vm = MainViewModel(app)

        composeTestRule.setContent {
            val studioState by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studioState,
                    settings = AppSettings(),
                    history = emptyList(),
                    jobs = emptyList(),
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Generate count input in action bar
        val countInput = composeTestRule.onNodeWithTag("generate_count_input")
        countInput.performScrollTo().assertIsDisplayed()
        countInput.performTextClearance()
        composeTestRule.waitForIdle()
        countInput.performTextInput("4")
        composeTestRule.waitForIdle()
        assertEquals(4, vm.studio.value.imageCount)

        // 2. Sampling section: Steps
        val stepsInput = composeTestRule.onNodeWithTag("steps_input")
        stepsInput.performScrollTo().assertIsDisplayed()
        stepsInput.performTextClearance()
        composeTestRule.waitForIdle()
        stepsInput.performTextInput("3")
        stepsInput.performTextInput("8")
        composeTestRule.waitForIdle()
        assertEquals(38, vm.studio.value.steps)

        // 3. Sampling section: CFG (multi-digit decimal typing)
        val cfgInput = composeTestRule.onNodeWithTag("cfg_scale_input")
        cfgInput.performScrollTo().assertIsDisplayed()
        cfgInput.performTextClearance()
        composeTestRule.waitForIdle()
        cfgInput.performTextInput("1")
        cfgInput.performTextInput("4")
        cfgInput.performTextInput(".")
        cfgInput.performTextInput("5")
        composeTestRule.waitForIdle()
        assertEquals(14.5f, vm.studio.value.cfg, 1e-4f)

        // 4. Clip Skip (in advanced section)
        val clipSkipInput = composeTestRule.onNodeWithTag("clip_skip_input")
        clipSkipInput.performScrollTo().assertIsDisplayed()
        clipSkipInput.performTextClearance()
        composeTestRule.waitForIdle()
        clipSkipInput.performTextInput("2")
        composeTestRule.waitForIdle()
        assertEquals(2, vm.studio.value.clipSkip)
    }
}
