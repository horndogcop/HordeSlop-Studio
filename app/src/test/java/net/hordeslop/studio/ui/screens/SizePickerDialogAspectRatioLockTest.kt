package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import net.hordeslop.studio.domain.DimensionLockPolicy
import net.hordeslop.studio.ui.ComposeCleanupRule
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h900dp-mdpi")
class SizePickerDialogAspectRatioLockTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

    @Test
    fun unlockedStepperChangesSingleDimensionIndependently() {
        var applied: Pair<Int, Int>? = null
        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = 512,
                    height = 768,
                    onApply = { w, h -> applied = w to h },
                    onDismiss = {},
                )
            }
        }

        val lockBounds = composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").fetchSemanticsNode().boundsInRoot
        val firstRatioBounds = composeTestRule.onNodeWithText("1:1").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Lock button must appear at the beginning of the aspect ratios list",
            lockBounds.right <= firstRatioBounds.left + 1f &&
                kotlin.math.abs(lockBounds.top - firstRatioBounds.top) <= 4f,
        )
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").assertIsOff()
        composeTestRule.onNodeWithTag("size_picker_width_plus").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Apply").performClick()
        assertEquals(576 to 768, applied)
    }

    @Test
    fun lockedAspectRatioAdjustsPartnerDimensionUsingOriginalRatioAndPersistsCheckboxStateAcrossReopen() {
        var showDialog by mutableStateOf(true)
        var uiState by mutableStateOf(StudioUiState(width = 512, height = 768, manualWidth = 512, manualHeight = 768))

        composeTestRule.setContent {
            HordecraftTheme {
                if (showDialog) {
                    SizePickerDialog(
                        width = uiState.width,
                        height = uiState.height,
                        aspectRatioLocked = uiState.aspectRatioLocked,
                        onAspectRatioLockedChange = { locked ->
                            uiState = uiState.copy(aspectRatioLocked = locked)
                        },
                        onApply = { w, h ->
                            uiState = uiState.copy(width = w, height = h, manualWidth = w, manualHeight = h)
                            showDialog = false
                        },
                        onDismiss = { showDialog = false },
                    )
                }
            }
        }

        // Lock aspect ratio at 512 x 768 (2:3)
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performClick()
        composeTestRule.waitForIdle()
        assertTrue(uiState.aspectRatioLocked)
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").assertIsOn()

        // First +64 on width: 512 -> 576, closest height for 2:3 is 896
        composeTestRule.onNodeWithTag("size_picker_width_plus").performClick()
        composeTestRule.waitForIdle()
        // Second +64 on width: 576 -> 640, original 2:3 ratio yields exact 960
        composeTestRule.onNodeWithTag("size_picker_width_plus").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Apply").performClick()
        composeTestRule.waitForIdle()
        assertEquals(640, uiState.width)
        assertEquals(960, uiState.height)
        assertTrue(uiState.aspectRatioLocked)

        // Reopen modal: aspect ratio lock checkbox remains checked
        showDialog = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performScrollTo().assertIsDisplayed().assertIsOn()

        // Decrement height: 960 -> 896 -> 768
        composeTestRule.onNodeWithTag("size_picker_height_minus").performClick()
        composeTestRule.waitForIdle()
        // Wait: 896 at 2:3 => width = 576 or 640 (576/896=0.6428 vs 640/896=0.7143; 576 is closer!)
        composeTestRule.onNodeWithText("Apply").performClick()
        composeTestRule.waitForIdle()
        assertEquals(576, uiState.width)
        assertEquals(896, uiState.height)

        // Unlock explicitly
        showDialog = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performClick()
        composeTestRule.waitForIdle()
        assertFalse(uiState.aspectRatioLocked)
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").assertIsOff()
    }

    @Test
    fun hardLockedDimensionDisablesItsStepperButtonsAndAspectRatioLock() {
        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = 512,
                    height = 768,
                    widthPolicy = DimensionLockPolicy.HARD_LOCKED,
                    heightPolicy = DimensionLockPolicy.UNSET,
                    onApply = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("size_picker_width_minus").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("size_picker_width_plus").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("size_picker_height_minus").assertIsEnabled()
        composeTestRule.onNodeWithTag("size_picker_height_plus").assertIsEnabled()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").assertIsNotEnabled()
    }

    @Test
    fun lockedAspectRatioAppliesToTargetResolutionsIncludingCustomAnd768Presets() {
        var applied: Pair<Int, Int>? = null
        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = 512,
                    height = 768,
                    onApply = { w, h -> applied = w to h },
                    onDismiss = {},
                )
            }
        }

        // Lock 2:3 ratio (512 x 768)
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performClick()
        composeTestRule.waitForIdle()

        // Selecting 0.25 MP preserves exact 2:3 (384 x 576 instead of 384 x 640)
        composeTestRule.onNodeWithText("0.25 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 384 × 576 · 2:3 · 0.22 MP").performScrollTo().assertIsDisplayed()

        // Selecting 1 MP preserves exact 2:3 (768 x 1152 instead of 832 x 1216)
        composeTestRule.onNodeWithText("1 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 768 × 1152 · 2:3 · 0.88 MP").performScrollTo().assertIsDisplayed()

        // Selecting 0.6 MP preserves 2:3 and resolves to 640 x 960
        composeTestRule.onNodeWithText("0.6 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 640 × 960 · 2:3 · 0.61 MP").performScrollTo().assertIsDisplayed()

        // Switching to 16:9 while locked and selecting 0.6 MP preserves 16:9 (1024 x 576)
        composeTestRule.onNodeWithText("1 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("16:9").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("0.6 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 1024 × 576 · 16:9 · 0.59 MP").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Apply").performClick()
        assertEquals(1024 to 576, applied)
    }

    @Test
    fun targetResolutionZeroPointSixMpUses704x896ForThreeToFourAndCleanLabels() {
        var applied: Pair<Int, Int>? = null
        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = 1024,
                    height = 1024,
                    onApply = { w, h -> applied = w to h },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithText("0.6 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        // All standard aspect ratio chips remain displayed without dimension labels
        composeTestRule.onNodeWithText("1:1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("16:9").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("3:4").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 704 × 896 · 11:14 · 0.63 MP").performScrollTo().assertIsDisplayed()

        // Locking 3:4 at 1 MP preserves 704x896 when switching back to 0.6 MP
        composeTestRule.onNodeWithText("1 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("3:4").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 960 × 1280 · 3:4 · 1.23 MP").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("0.6 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 704 × 896 · 11:14 · 0.63 MP").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Apply").performClick()
        assertEquals(704 to 896, applied)
    }

    @Test
    fun targetResolutionZeroPointSixMpUses640x960ForTwoToThree() {
        var applied: Pair<Int, Int>? = null
        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = 1024,
                    height = 1024,
                    onApply = { w, h -> applied = w to h },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithText("0.6 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2:3").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 640 × 960 · 2:3 · 0.61 MP").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Apply").performClick()
        assertEquals(640 to 960, applied)
    }
}
