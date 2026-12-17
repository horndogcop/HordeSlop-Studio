package net.hordeslop.studio.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h1600dp-mdpi")
class HordeCommonComponentsTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun hordeToastBannerAutoDismissesAndSetsPoliteLiveRegion() {
        var message by mutableStateOf<String?>("Saved profile")

        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.setContent {
                HordecraftTheme {
                    HordeToastBanner(
                        message = message,
                        onClear = { message = null },
                        autoDismissMillis = 2_400L,
                        modifier = Modifier.testTag("toast_banner"),
                    )
                }
            }

            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.waitForIdle()

            val bannerNode = composeTestRule.onNodeWithTag("toast_banner").assertIsDisplayed().fetchSemanticsNode()
            assertEquals(LiveRegionMode.Polite, bannerNode.config[SemanticsProperties.LiveRegion])
            composeTestRule.onNodeWithText("Saved profile").assertIsDisplayed()

            composeTestRule.mainClock.advanceTimeBy(1_500L)
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Saved profile").assertIsDisplayed()

            composeTestRule.mainClock.advanceTimeBy(1_000L)
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("toast_banner").assertDoesNotExist()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun hordeToastBannerBlankIsHiddenAndModalDismissButtonClears() {
        var message by mutableStateOf<String?>("   ")

        composeTestRule.setContent {
            HordecraftTheme {
                HordeToastBanner(
                    message = message,
                    onClear = { message = null },
                    autoDismissMillis = null,
                    showDismissButton = true,
                    modifier = Modifier.testTag("inline_toast_banner"),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inline_toast_banner").assertDoesNotExist()

        composeTestRule.runOnIdle {
            message = "Insufficient kudos"
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inline_toast_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Insufficient kudos").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Dismiss notification").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inline_toast_banner").assertDoesNotExist()
    }

    @Test
    fun confirmDeleteDialogRendersContentAndInvokesCallbacks() {
        var confirmed = 0
        var dismissed = 0

        composeTestRule.setContent {
            HordecraftTheme {
                ConfirmDeleteDialog(
                    title = "Delete Worker?",
                    message = "Remove offline worker?",
                    dialogTestTag = "confirm_delete_dialog",
                    confirmButtonTestTag = "confirm_delete_ok",
                    dismissButtonTestTag = "confirm_delete_cancel",
                    onConfirm = { confirmed++ },
                    onDismiss = { dismissed++ },
                ) {
                    Text("Also delete local files")
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete Worker?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remove offline worker?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Also delete local files").assertIsDisplayed()

        composeTestRule.onNodeWithTag("confirm_delete_cancel").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, dismissed)
        assertEquals(0, confirmed)

        composeTestRule.onNodeWithTag("confirm_delete_ok").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, confirmed)
    }

    @Test
    fun hordeCheckboxRowEnforcesMinTouchTargetCheckboxRoleAndToggle() {
        var checked by mutableStateOf(false)
        var disabledChecked by mutableStateOf(true)

        composeTestRule.setContent {
            HordecraftTheme {
                Column {
                    HordeCheckboxRow(
                        label = "Trusted Workers Only",
                        checked = checked,
                        onCheckedChange = { checked = it },
                        testTag = "checkbox_row_enabled",
                    )
                    HordeCheckboxRow(
                        label = "Locked Option",
                        checked = disabledChecked,
                        onCheckedChange = { disabledChecked = it },
                        enabled = false,
                        testTag = "checkbox_row_disabled",
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val minTouchPx = with(composeTestRule.density) { 48.dp.toPx() }
        val enabledNode = composeTestRule.onNodeWithTag("checkbox_row_enabled")
            .assertIsDisplayed()
            .assertIsOff()
            .fetchSemanticsNode()
        assertEquals(Role.Checkbox, enabledNode.config[SemanticsProperties.Role])
        assertTrue(enabledNode.boundsInRoot.height >= minTouchPx - 0.5f)

        composeTestRule.onNodeWithTag("checkbox_row_enabled").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("checkbox_row_enabled").assertIsOn()
        assertTrue(checked)

        val disabledNode = composeTestRule.onNodeWithTag("checkbox_row_disabled")
            .assertIsNotEnabled()
            .assertIsOn()
            .fetchSemanticsNode()
        assertTrue(disabledNode.boundsInRoot.height >= minTouchPx - 0.5f)
        assertTrue(disabledChecked)
    }

    @Test
    fun collapsibleSectionHeaderSupportsBothLayoutsAndMinTouchTarget() {
        var collapsedAdjacent by mutableStateOf(true)
        var collapsedEnd by mutableStateOf(false)

        composeTestRule.setContent {
            HordecraftTheme {
                Column {
                    CollapsibleSectionHeader(
                        title = "Prompt",
                        collapsed = collapsedAdjacent,
                        onToggle = { collapsedAdjacent = !collapsedAdjacent },
                        headerTestTag = "header_adjacent",
                        trailing = { Text("Extra") },
                    )
                    CollapsibleSectionHeader(
                        title = "Planned",
                        collapsed = collapsedEnd,
                        onToggle = { collapsedEnd = !collapsedEnd },
                        headerTestTag = "header_end",
                        iconAtEnd = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val minTouchPx = with(composeTestRule.density) { 48.dp.toPx() }
        val adjNode = composeTestRule.onNodeWithTag("header_adjacent").assertIsDisplayed().fetchSemanticsNode()
        val endNode = composeTestRule.onNodeWithTag("header_end").assertIsDisplayed().fetchSemanticsNode()
        assertEquals(Role.Button, adjNode.config[SemanticsProperties.Role])
        assertEquals(Role.Button, endNode.config[SemanticsProperties.Role])
        assertTrue(adjNode.boundsInRoot.height >= minTouchPx - 0.5f)
        assertTrue(endNode.boundsInRoot.height >= minTouchPx - 0.5f)

        composeTestRule.onNodeWithText("Extra").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Expand Prompt", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Collapse Planned", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("header_adjacent").performClick()
        composeTestRule.onNodeWithTag("header_end").performClick()
        composeTestRule.waitForIdle()

        assertFalse(collapsedAdjacent)
        assertTrue(collapsedEnd)
        composeTestRule.onNodeWithContentDescription("Collapse Prompt", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Expand Planned", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun responsiveTwoColumnGridAdaptsBetweenSingleAndTwoColumns() {
        var containerWidth by mutableStateOf(360.dp)

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(containerWidth)) {
                    ResponsiveTwoColumnGrid(
                        items = listOf(
                            { Text("Item 0", modifier = Modifier.testTag("grid_item_0")) },
                            { Text("Item 1", modifier = Modifier.testTag("grid_item_1")) },
                            { Text("Item 2", modifier = Modifier.testTag("grid_item_2")) },
                        ),
                        gridTestTag = "two_col_grid",
                        twoColumnBreakpoint = 600.dp,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("two_col_grid").assertDoesNotExist()
        val narrow0 = composeTestRule.onNodeWithTag("grid_item_0").fetchSemanticsNode().boundsInRoot
        val narrow1 = composeTestRule.onNodeWithTag("grid_item_1").fetchSemanticsNode().boundsInRoot
        val narrow2 = composeTestRule.onNodeWithTag("grid_item_2").fetchSemanticsNode().boundsInRoot
        assertTrue(narrow0.bottom <= narrow1.top + 1f)
        assertTrue(narrow1.bottom <= narrow2.top + 1f)

        composeTestRule.runOnIdle {
            containerWidth = 720.dp
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("two_col_grid").assertIsDisplayed()
        val wide0 = composeTestRule.onNodeWithTag("grid_item_0").fetchSemanticsNode().boundsInRoot
        val wide1 = composeTestRule.onNodeWithTag("grid_item_1").fetchSemanticsNode().boundsInRoot
        val wide2 = composeTestRule.onNodeWithTag("grid_item_2").fetchSemanticsNode().boundsInRoot
        assertTrue(abs(wide0.top - wide1.top) <= 2f)
        assertTrue(wide0.right <= wide1.left + 1f)
        assertTrue(wide2.top >= wide0.bottom - 1f)
    }
}
