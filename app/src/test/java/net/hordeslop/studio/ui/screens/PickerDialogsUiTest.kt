package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import kotlin.math.abs
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h900dp-mdpi")
class PickerDialogsUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleStyles = listOf(
        HordeStyle(id = "none", name = "Raw Prompt", source = "None"),
        HordeStyle(
            id = "api_cinematic",
            name = "Cinematic Photo",
            source = "Styles API",
            model = "Juggernaut XL",
            categories = listOf("photography"),
            inApi = true,
        ),
        HordeStyle(
            id = "repo_watercolor",
            name = "Watercolor Wash",
            source = "Styles repo",
            model = "Deliberate",
            categories = listOf("painting"),
            inRepo = true,
        ),
        PseudoModels.toStyle(PseudoModel.SDXL_ANIME),
    )

    @Test
    fun stylesPickerDefaultsUncheckedShowsAllAndPersistsFiltersAcrossReopen() {
        var open by mutableStateOf(true)
        var persistedFilters by mutableStateOf(StylesPickerFilterState())
        var persistedTwoColumns by mutableStateOf(false)

        composeTestRule.setContent {
            HordecraftTheme {
                androidx.compose.foundation.layout.Box {
                    if (open) {
                        StylesPickerDialog(
                            styles = sampleStyles,
                            selectedStyleIds = listOf("none"),
                            multiStyleEnabled = false,
                            onToggleMultiStyle = {},
                            onSelect = {},
                            onDismiss = { open = false },
                            filterState = persistedFilters,
                            onFilterStateChange = { persistedFilters = it },
                            twoColumns = persistedTwoColumns,
                            onToggleTwoColumns = { persistedTwoColumns = it },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Default: no filters checked, yet all styles visible
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_API_FILTER).assertIsOff()
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_REPO_FILTER).assertIsOff()
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_PSEUDO_FILTER).assertIsOff()
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_RESET_FILTERS).assertIsNotEnabled()
        composeTestRule.onNodeWithTag("style_picker_card_api_cinematic").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_picker_card_repo_watercolor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_picker_card_${PseudoModel.SDXL_ANIME.styleId}").assertIsDisplayed()

        // Single tap checks Styles API only and immediately filters out Repo & Pseudo styles
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_API_FILTER).performClick()
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_SEARCH).performTextInput("Cinematic")
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_CATEGORY_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("photography").performClick()
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_TWO_COLUMNS).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_picker_card_api_cinematic").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithText("Watercolor Wash").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithText("SDXL Anime").fetchSemanticsNodes().size)

        // Close via Done and reopen dialog -> filters and 2-column option revert to last open state
        composeTestRule.onNodeWithText("Done").performClick()
        composeTestRule.runOnUiThread { open = true }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_API_FILTER).assertIsOn()
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_TWO_COLUMNS).assertIsOn()
        composeTestRule.onNodeWithText("photography").assertIsDisplayed()
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_RESET_FILTERS).assertIsEnabled()
        assertEquals("Cinematic", persistedFilters.query)
        assertTrue(persistedTwoColumns)

        // Clicking X clears search only while keeping API + Category filter
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_CLEAR_SEARCH).performClick()
        composeTestRule.waitForIdle()
        assertEquals("", persistedFilters.query)
        assertTrue(persistedFilters.showApiStyles)
        assertEquals("photography", persistedFilters.selectedCategory)

        // Clicking Reset next to Multistyle resets ALL filters back to defaults
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_RESET_FILTERS).performClick()
        composeTestRule.waitForIdle()
        assertEquals(StylesPickerFilterState(), persistedFilters)
        composeTestRule.onNodeWithTag("style_picker_card_repo_watercolor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_picker_card_${PseudoModel.SDXL_ANIME.styleId}").assertIsDisplayed()
    }

    @Test
    fun categoryDropdownAlignsVerticallyWithFilterCheckboxesAndTwoColumnsPlacesCardsSideBySide() {
        var twoColumns by mutableStateOf(false)

        composeTestRule.setContent {
            HordecraftTheme {
                StylesPickerDialog(
                    styles = sampleStyles,
                    selectedStyleIds = listOf("none"),
                    multiStyleEnabled = false,
                    onToggleMultiStyle = {},
                    onSelect = {},
                    onDismiss = {},
                    twoColumns = twoColumns,
                    onToggleTwoColumns = { twoColumns = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        val pseudoBounds = composeTestRule
            .onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_PSEUDO_FILTER)
            .getUnclippedBoundsInRoot()
        val categoryBounds = composeTestRule
            .onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_CATEGORY_BUTTON)
            .getUnclippedBoundsInRoot()

        val pseudoCenterY = (pseudoBounds.top.value + pseudoBounds.bottom.value) / 2f
        val categoryCenterY = (categoryBounds.top.value + categoryBounds.bottom.value) / 2f
        assertTrue(
            "Expected Category button ($categoryCenterY) to be vertically centered with filter checkboxes ($pseudoCenterY)",
            abs(categoryCenterY - pseudoCenterY) <= 2f,
        )

        // 1 column: api_cinematic is stacked vertically above repo_watercolor
        val oneColFirst = composeTestRule.onNodeWithTag("style_picker_card_api_cinematic").getUnclippedBoundsInRoot()
        val oneColSecond = composeTestRule.onNodeWithTag("style_picker_card_repo_watercolor").getUnclippedBoundsInRoot()
        assertTrue(oneColSecond.top > oneColFirst.bottom)

        // Toggle 2 columns -> api_cinematic and repo_watercolor sit side by side on the same row
        composeTestRule.onNodeWithTag(PickerDialogTestTags.STYLES_PICKER_TWO_COLUMNS).performClick()
        composeTestRule.waitForIdle()

        val twoColFirst = composeTestRule.onNodeWithTag("style_picker_card_api_cinematic").getUnclippedBoundsInRoot()
        val twoColSecond = composeTestRule.onNodeWithTag("style_picker_card_repo_watercolor").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected 2-column style cards to share top edge (${twoColFirst.top} vs ${twoColSecond.top})",
            abs(twoColFirst.top.value - twoColSecond.top.value) <= 2f,
        )
        assertTrue(twoColSecond.left > twoColFirst.right)
    }

    @Test
    fun modelPickerSupportsSearchClearResetPersistenceAndTwoColumns() {
        var open by mutableStateOf(true)
        var persistedFilters by mutableStateOf(ModelsPickerFilterState())
        var persistedTwoColumns by mutableStateOf(false)

        composeTestRule.setContent {
            HordecraftTheme {
                androidx.compose.foundation.layout.Box {
                    if (open) {
                        ModelPickerDialog(
                            models = HordeConstants.FALLBACK_SEED_MODELS,
                            selectedModels = listOf("Juggernaut XL"),
                            multiModelEnabled = false,
                            dispatchMode = MultiModelDispatchMode.COMBINED,
                            showModelPreviews = false,
                            currentSteps = 30,
                            currentSampler = "k_euler",
                            currentScheduler = "normal",
                            currentClipSkip = 1,
                            onToggleMultiModel = {},
                            onToggleModel = {},
                            onChangeDispatchMode = {},
                            onTogglePreviews = {},
                            onSaveDefaults = {},
                            onResetDefaults = {},
                            onApplyModel = {},
                            onDismiss = { open = false },
                            filterState = persistedFilters,
                            onFilterStateChange = { persistedFilters = it },
                            twoColumns = persistedTwoColumns,
                            onToggleTwoColumns = { persistedTwoColumns = it },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Search and switch to 2 columns
        composeTestRule.onNodeWithTag(PickerDialogTestTags.MODEL_PICKER_SEARCH).performTextInput("SDXL")
        composeTestRule.onNodeWithTag(PickerDialogTestTags.MODEL_PICKER_TWO_COLUMNS).performClick()
        composeTestRule.waitForIdle()

        // Close via Done & reopen restores both search query and 2-column state
        composeTestRule.onNodeWithText("Done").performClick()
        composeTestRule.runOnUiThread { open = true }
        composeTestRule.waitForIdle()

        assertEquals("SDXL", persistedFilters.query)
        assertTrue(persistedTwoColumns)
        composeTestRule.onNodeWithTag(PickerDialogTestTags.MODEL_PICKER_TWO_COLUMNS).assertIsOn()

        // Clear search button clears query
        composeTestRule.onNodeWithTag(PickerDialogTestTags.MODEL_PICKER_CLEAR_SEARCH).performClick()
        composeTestRule.waitForIdle()
        assertEquals("", persistedFilters.query)

        // Two-column layout places first two pseudo-models side-by-side
        val card1 = composeTestRule.onNodeWithTag("model_picker_card_${PseudoModel.LET_HORDE_DECIDE.styleId}").getUnclippedBoundsInRoot()
        val card2 = composeTestRule.onNodeWithTag("model_picker_card_${PseudoModel.RANDOM_MODEL.styleId}").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected 2-column model cards to share top edge (${card1.top} vs ${card2.top})",
            abs(card1.top.value - card2.top.value) <= 2f,
        )
        assertTrue(card2.left > card1.right)

        // Reset button next to Multimodel resets search query
        composeTestRule.onNodeWithTag(PickerDialogTestTags.MODEL_PICKER_SEARCH).performTextInput("MeinaMix")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(PickerDialogTestTags.MODEL_PICKER_RESET_FILTERS).performClick()
        composeTestRule.waitForIdle()
        assertEquals("", persistedFilters.query)
        composeTestRule.onNodeWithTag("model_picker_card_Juggernaut XL").assertIsDisplayed()
    }
}
