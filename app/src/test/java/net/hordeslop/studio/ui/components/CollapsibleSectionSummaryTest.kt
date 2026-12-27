package net.hordeslop.studio.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.SummaryIndicator
import net.hordeslop.studio.domain.SummaryIndicatorTone
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h1600dp-mdpi")
class CollapsibleSectionSummaryTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun displaysFullSummaryWhenCollapsedAndHidesWhenExpanded() {
        val indicators = listOf(
            SummaryIndicator("GFP 0.6", SummaryIndicatorTone.ENABLED, compactText = "GFP"),
            SummaryIndicator("4xNomos2_realplksr_dysample", SummaryIndicatorTone.ENABLED, compactText = "Upscale"),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(600.dp)) {
                    CollapsibleSectionHeader(
                        title = "Post-Processing",
                        collapsed = true,
                        onToggle = {},
                        headerTestTag = "pp_header",
                        iconAtEnd = true,
                        collapsedSummary = indicators,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pp_header_summary", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("GFP 0.6 · 4xNomos2_realplksr_dysample", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun hidesSummaryWhenExpanded() {
        val indicators = listOf(
            SummaryIndicator("Trusted", SummaryIndicatorTone.ENABLED),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(600.dp)) {
                    CollapsibleSectionHeader(
                        title = "Horde Settings",
                        collapsed = false,
                        onToggle = {},
                        headerTestTag = "hs_header",
                        iconAtEnd = true,
                        collapsedSummary = indicators,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hs_header_summary", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun fallsBackToCompactLabelAndThenIconOnNarrowWidths() {
        val indicators = listOf(
            SummaryIndicator("GFP 0.6", SummaryIndicatorTone.ENABLED, compactText = "GFP"),
            SummaryIndicator("4xNomos2_realplksr_dysample", SummaryIndicatorTone.ENABLED, compactText = "Upscale"),
        )

        // Very narrow width should show icon with full semantic contentDescription instead of clipping text.
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(180.dp)) {
                    CollapsibleSectionHeader(
                        title = "Post-Processing",
                        collapsed = true,
                        onToggle = {},
                        headerTestTag = "pp_narrow",
                        iconAtEnd = true,
                        collapsedSummary = indicators,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pp_narrow_summary", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("GFP 0.6, 4xNomos2_realplksr_dysample", useUnmergedTree = true)
            .assertIsDisplayed()
    }
}
