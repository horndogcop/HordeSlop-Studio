package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import net.hordeslop.studio.domain.DimensionLockPolicy
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h900dp-mdpi")
class SizePickerDialogAspectRatioLockTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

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
        val mpLockBounds = composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").performScrollTo().fetchSemanticsNode().boundsInRoot
        val firstMpBounds = composeTestRule.onNodeWithText("0.25 MP").performScrollTo().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Target resolution lock button must appear at the beginning of the target resolutions list",
            mpLockBounds.right <= firstMpBounds.left + 1f &&
                kotlin.math.abs(mpLockBounds.top - firstMpBounds.top) <= 4f,
        )

        // Lock buttons render icon-only without Lock / Locked text
        composeTestRule.onNodeWithText("Lock").assertDoesNotExist()
        composeTestRule.onNodeWithText("Locked").assertDoesNotExist()

        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").assertIsOff()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").assertIsOff()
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
                        lockedAspectRatio = uiState.lockedAspectRatio,
                        onLockedAspectRatioChange = { ratio ->
                            uiState = uiState.copy(lockedAspectRatio = ratio)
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

        // Decrement height: 960 -> 896 -> 576 x 896
        composeTestRule.onNodeWithTag("size_picker_height_minus").performClick()
        composeTestRule.waitForIdle()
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
        assertNull(uiState.lockedAspectRatio)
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
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom").performScrollTo().assertIsNotEnabled()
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
    fun targetResolutionZeroPointSixMpUsesSizeMathEngineWithoutOverrideAndCleanLabels() {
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
        composeTestRule.onNodeWithText("64px snapped: 640 × 896 · 5:7 · 0.57 MP").performScrollTo().assertIsDisplayed()

        // Locking 3:4 uses SizeMathEngine.computeSizeForLockedAspectRatioAndMp directly (no 704x896 override)
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("3:4").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("0.6 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 576 × 768 · 3:4 · 0.44 MP").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Apply").performClick()
        assertEquals(576 to 768, applied)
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

    @Test
    fun customAspectRatioHighlightsWhenUnlockedTracksChangesAndFreezesWhenSelected() {
        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = 512,
                    height = 768,
                    onApply = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        // Unlocked: custom chip is highlighted alongside matching incoming preset (2:3)
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 2:3")
        composeTestRule.onNodeWithText("2:3").performScrollTo().assertIsSelected()

        // Changing width while unlocked updates custom aspect ratio and keeps it highlighted
        composeTestRule.onNodeWithTag("size_picker_width_plus").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 3:4")
        composeTestRule.onNodeWithText("2:3").performScrollTo().assertIsNotSelected()
        composeTestRule.onNodeWithText("3:4").performScrollTo().assertIsSelected()

        // Step back to 512 x 768 (2:3), then click Custom chip to lock to current ratio
        composeTestRule.onNodeWithTag("size_picker_width_minus").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").assertIsOn()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom").assertIsSelected().assertTextEquals("Custom 2:3")

        // Stepping width (576 x 896 = 9:14) keeps selected Custom frozen at 2:3
        composeTestRule.onNodeWithTag("size_picker_width_plus").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 576 × 896 · 9:14 · 0.52 MP").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 2:3")

        // Selecting 16:9 while locked keeps 16:9 locked despite imperfect 7:4 snapped dimensions (1344 x 768)
        composeTestRule.onNodeWithText("1 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1 MP").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("16:9").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 1344 × 768 · 7:4 · 1.03 MP").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("16:9").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsNotSelected()
            .assertTextEquals("Custom 7:4")

        // Switching to 0.25 MP uses selected 16:9 (704 x 384)
        composeTestRule.onNodeWithText("0.25 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 704 × 384 · 11:6 · 0.27 MP").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("16:9").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsNotSelected()
            .assertTextEquals("Custom 11:6")

        // Clicking Custom chip while 16:9 is locked switches lock to current custom ratio (11:6)
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("16:9").performScrollTo().assertIsNotSelected()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 11:6")

        // Unlocking keeps Custom highlighted
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").assertIsOff()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom").performScrollTo().assertIsSelected()
    }

    @Test
    fun targetResolutionSupportsLockingSelectedPresetCustomChipAndReopenPersistence() {
        var showDialog by mutableStateOf(true)
        var uiState by mutableStateOf(StudioUiState(width = 1024, height = 1024, manualWidth = 1024, manualHeight = 1024))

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
                        targetResolutionLocked = uiState.targetResolutionLocked,
                        onTargetResolutionLockedChange = { locked ->
                            uiState = uiState.copy(targetResolutionLocked = locked)
                        },
                        lockedAspectRatio = uiState.lockedAspectRatio,
                        onLockedAspectRatioChange = { ratio ->
                            uiState = uiState.copy(lockedAspectRatio = ratio)
                        },
                        lockedTargetMp = uiState.lockedTargetMp,
                        onLockedTargetMpChange = { mp ->
                            uiState = uiState.copy(lockedTargetMp = mp)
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

        // Unlocked target resolution highlights custom MP
        composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").performScrollTo().assertIsOff()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 1.05 MP")
        composeTestRule.onNodeWithText("1 MP").performScrollTo().assertIsNotSelected()

        // Lock target resolution and select 1 MP
        composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(uiState.targetResolutionLocked)
        composeTestRule.onNodeWithText("1 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1 MP").performScrollTo().assertIsSelected()
        assertEquals(1.0, uiState.lockedTargetMp ?: -1.0, 1e-6)

        // Switching aspect ratio to 2:3 resolves near 1 MP (832 x 1216 = 1.01 MP) while keeping 1 MP selected
        composeTestRule.onNodeWithText("2:3").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 832 × 1216 · 13:19 · 1.01 MP").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1 MP").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsNotSelected()
            .assertTextEquals("Custom 1.01 MP")

        // With AR unlocked and target resolution locked at 1 MP, stepping width adjusts height to preserve 1 MP
        composeTestRule.onNodeWithTag("size_picker_width_plus").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 896 × 1088 · 14:17 · 0.97 MP").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1 MP").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsNotSelected()
            .assertTextEquals("Custom 0.97 MP")

        composeTestRule.onNodeWithText("Apply").performClick()
        composeTestRule.waitForIdle()
        assertEquals(896, uiState.width)
        assertEquals(1088, uiState.height)
        assertTrue(uiState.targetResolutionLocked)

        // Reopen: 1 MP stays locked and selected despite imperfect 0.97 MP dimensions
        showDialog = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").performScrollTo().assertIsOn()
        composeTestRule.onNodeWithText("1 MP").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsNotSelected()
            .assertTextEquals("Custom 0.97 MP")

        // Clicking Custom MP chip locks to current 0.97 MP and freezes custom label on subsequent edits
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1 MP").performScrollTo().assertIsNotSelected()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 0.97 MP")

        composeTestRule.onNodeWithTag("size_picker_width_plus").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 960 × 1024 · 15:16 · 0.98 MP").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 0.97 MP")

        // Unlocking target resolution reverts to highlighted custom chip tracking live MP
        composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertFalse(uiState.targetResolutionLocked)
        assertNull(uiState.lockedTargetMp)
        composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").assertIsOff()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 0.98 MP")
    }

    @Test
    fun unlockedPresetSelectionHighlightsChosenAspectRatioAndMpAndLocksSelectedValues() {
        var uiState by mutableStateOf(StudioUiState(width = 1024, height = 1024, manualWidth = 1024, manualHeight = 1024))

        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = uiState.width,
                    height = uiState.height,
                    aspectRatioLocked = uiState.aspectRatioLocked,
                    onAspectRatioLockedChange = { locked ->
                        uiState = uiState.copy(aspectRatioLocked = locked)
                    },
                    targetResolutionLocked = uiState.targetResolutionLocked,
                    onTargetResolutionLockedChange = { locked ->
                        uiState = uiState.copy(targetResolutionLocked = locked)
                    },
                    lockedAspectRatio = uiState.lockedAspectRatio,
                    onLockedAspectRatioChange = { ratio ->
                        uiState = uiState.copy(lockedAspectRatio = ratio)
                    },
                    lockedTargetMp = uiState.lockedTargetMp,
                    onLockedTargetMpChange = { mp ->
                        uiState = uiState.copy(lockedTargetMp = mp)
                    },
                    onApply = { w, h ->
                        uiState = uiState.copy(width = w, height = h, manualWidth = w, manualHeight = h)
                    },
                    onDismiss = {},
                )
            }
        }

        // Initial unlocked state highlights matching 1:1 and Custom chips
        composeTestRule.onNodeWithText("1:1").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom").performScrollTo().assertIsSelected()

        // Selecting 16:9 while unlocked highlights 16:9 and keeps Custom highlighted with snapped ratio
        composeTestRule.onNodeWithText("16:9").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("16:9").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("1:1").performScrollTo().assertIsNotSelected()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 7:4")

        // Selecting 1.5 MP while unlocked highlights 1.5 MP, keeps 16:9 highlighted, and resolves 16:9 @ 1.5 MP (1664 x 896)
        composeTestRule.onNodeWithText("1.5 MP").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("64px snapped: 1664 × 896 · 13:7 · 1.49 MP").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("16:9").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("1.5 MP").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 1.49 MP")

        // Locking after unlocked selection locks to chosen 16:9 and 1.5 MP (not snapped 13:7 / 1.49 MP)
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(16 to 9, uiState.lockedAspectRatio)
        composeTestRule.onNodeWithText("16:9").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsNotSelected()
            .assertTextEquals("Custom 13:7")

        composeTestRule.onNodeWithTag("size_picker_target_resolution_lock").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1.5, uiState.lockedTargetMp ?: -1.0, 1e-6)
        composeTestRule.onNodeWithText("1.5 MP").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithTag("size_picker_target_resolution_custom")
            .performScrollTo()
            .assertIsNotSelected()
            .assertTextEquals("Custom 1.49 MP")

        // Unlocking AR and swapping clears 16:9 highlight while keeping 1.5 MP locked and highlighted
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_lock").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("size_picker_swap_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("16:9").performScrollTo().assertIsNotSelected()
        composeTestRule.onNodeWithTag("size_picker_aspect_ratio_custom")
            .performScrollTo()
            .assertIsSelected()
            .assertTextEquals("Custom 7:13")
        composeTestRule.onNodeWithText("1.5 MP").performScrollTo().assertIsSelected()
    }
}
