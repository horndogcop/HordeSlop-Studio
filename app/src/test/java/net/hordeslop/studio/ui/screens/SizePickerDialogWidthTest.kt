package net.hordeslop.studio.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.ui.ComposeCleanupRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h900dp-mdpi")
class SizePickerDialogWidthTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

    @Test
    fun wideScreenConstrainsSizePickerModalToCompactWidth() {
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

        composeTestRule.waitForIdle()
        val dialogBounds = composeTestRule.onNodeWithTag("size_picker_dialog").fetchSemanticsNode().boundsInRoot
        val widthDp = with(composeTestRule.density) { dialogBounds.width.toDp() }
        assertTrue(
            "Expected narrow modal width (~380.dp) on wide screen, got $widthDp",
            widthDp >= 280.dp && widthDp <= 381.dp,
        )

        composeTestRule.onNodeWithTag("size_picker_width_field").assertIsDisplayed()
        composeTestRule.onNodeWithTag("size_picker_height_field").assertIsDisplayed()
        composeTestRule.onNodeWithText("Apply").performClick()
        assertEquals(1024 to 1024, applied)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w412dp-h900dp-mdpi")
    fun phoneScreenUsesProportionalNarrowWidthWithinBounds() {
        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = 1024,
                    height = 1024,
                    onApply = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        val dialogBounds = composeTestRule.onNodeWithTag("size_picker_dialog").fetchSemanticsNode().boundsInRoot
        val widthDp = with(composeTestRule.density) { dialogBounds.width.toDp() }
        assertTrue(
            "Expected modal width within [280.dp, 380.dp] on 412dp phone, got $widthDp",
            widthDp >= 280.dp && widthDp <= 380.5.dp,
        )
        composeTestRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeTestRule.onNodeWithText("Apply").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w260dp-h900dp-mdpi")
    fun ultraNarrowScreenClampsSafelyBelowAvailableWidth() {
        composeTestRule.setContent {
            HordecraftTheme {
                SizePickerDialog(
                    width = 1024,
                    height = 1024,
                    onApply = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        val dialogBounds = composeTestRule.onNodeWithTag("size_picker_dialog").fetchSemanticsNode().boundsInRoot
        val widthDp = with(composeTestRule.density) { dialogBounds.width.toDp() }
        assertTrue(
            "Expected modal width safely clamped to <= 260.dp on 260dp screen, got $widthDp",
            widthDp <= 260.dp && widthDp >= 180.dp,
        )
        composeTestRule.onNodeWithText("Apply").assertIsDisplayed()
    }
}
