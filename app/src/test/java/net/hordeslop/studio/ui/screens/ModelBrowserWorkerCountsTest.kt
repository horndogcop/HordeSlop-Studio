package net.hordeslop.studio.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeModelAvailability
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
class ModelBrowserWorkerCountsTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val sampleModels = listOf(
        HordeModel(
            name = "Juggernaut XL",
            baseline = "Standard SDXL",
            workers = 8,
            etaSeconds = 12,
            availabilityKnown = true,
        ),
        HordeModel(
            name = "DreamShaper 8",
            baseline = "SD 1.5",
            workers = 1,
            etaSeconds = 25,
            availabilityKnown = true,
        ),
        HordeModel(
            name = "Rare Offline Model",
            baseline = "SDXL",
            workers = 0,
            etaSeconds = 0,
            availabilityKnown = true,
        ),
    )

    @Test
    fun formatBrowserSummaryHandlesActiveStaleZeroAndUnknown() {
        assertEquals(
            "9 workers · 2/3 models active",
            HordeModelAvailability.formatBrowserSummary(sampleModels),
        )
        assertEquals(
            "9 workers (cached) · 2/3 models active",
            HordeModelAvailability.formatBrowserSummary(sampleModels, isStale = true),
        )
        assertEquals(
            "0 workers · 0/0 models active",
            HordeModelAvailability.formatBrowserSummary(emptyList()),
        )
        assertEquals(
            "1 model · availability unknown",
            HordeModelAvailability.formatBrowserSummary(
                listOf(HordeModel(name = "Unknown", baseline = "SD 1.5", workers = 0, availabilityKnown = false)),
            ),
        )
    }

    @Test
    fun oneColumnBrowserShowsSummaryAndDedicatedWorkerBadgesForRealAndPseudoModels() {
        composeTestRule.setContent {
            HordecraftTheme {
                ModelBrowserContent(
                    models = sampleModels,
                    showModelPreviews = false,
                    filterState = ModelsPickerFilterState(filterPseudo = true, twoColumns = false),
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_browser_worker_summary")
            .assertIsDisplayed()
            .assertTextContains("9 workers · 2/3 models active")

        composeTestRule.onNodeWithTag("models_picker_grid_1col")
            .performScrollToNode(hasTestTag("pseudo_model_card_${PseudoModel.RANDOM_MODEL.styleId}"))
        composeTestRule.onNodeWithTag(
            "pseudo_model_worker_badge_${PseudoModel.RANDOM_MODEL.styleId}",
            useUnmergedTree = true,
        )
            .assertIsDisplayed()
            .assertTextContains("9 workers · 2/3 active")

        composeTestRule.onNodeWithTag("models_picker_grid_1col")
            .performScrollToNode(hasTestTag("model_card_Juggernaut XL"))
        composeTestRule.onNodeWithTag("model_worker_badge_Juggernaut XL", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("8 workers")

        composeTestRule.onNodeWithTag("models_picker_grid_1col")
            .performScrollToNode(hasTestTag("model_card_DreamShaper 8"))
        composeTestRule.onNodeWithTag("model_worker_badge_DreamShaper 8", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("1 worker")

        composeTestRule.onNodeWithTag("models_picker_grid_1col")
            .performScrollToNode(hasTestTag("model_card_Rare Offline Model"))
        composeTestRule.onNodeWithTag("model_worker_badge_Rare Offline Model", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("0 workers · Offline")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun twoColumnBrowserShowsDedicatedWorkerBadgesClearly() {
        composeTestRule.setContent {
            HordecraftTheme {
                ModelBrowserContent(
                    models = sampleModels,
                    showModelPreviews = false,
                    filterState = ModelsPickerFilterState(filterPseudo = false, twoColumns = true),
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_picker_grid_2col")
            .performScrollToNode(hasTestTag("model_card_Juggernaut XL"))
        composeTestRule.onNodeWithTag("model_worker_badge_Juggernaut XL", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("8 workers")

        composeTestRule.onNodeWithTag("models_picker_grid_2col")
            .performScrollToNode(hasTestTag("model_card_Rare Offline Model"))
        composeTestRule.onNodeWithTag("model_worker_badge_Rare Offline Model", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("0 workers · Offline")
    }
}
