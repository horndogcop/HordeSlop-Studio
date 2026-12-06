package net.hordeslop.studio.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.ui.screens.ModelPickerDialog
import net.hordeslop.studio.ui.screens.StylesPickerDialog
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h760dp-mdpi")
class PickerNarrowWidthTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

    @Test
    fun twoColumnOptionIsUnavailableAndForcedSingleColumnOnNarrowScreens() {
        composeTestRule.setContent {
            HordecraftTheme {
                StylesPickerDialog(
                    styles = listOf(
                        HordeStyle(id = "none", name = "Raw Prompt", source = "None"),
                        HordeStyle(id = "s1", name = "Cinematic", source = "Styles API", inApi = true),
                    ),
                    selectedStyleIds = listOf("none"),
                    multiStyleEnabled = false,
                    onToggleMultiStyle = {},
                    onSelect = {},
                    onDismiss = {},
                    filterState = StylesPickerFilterState(twoColumns = true),
                    onFilterStateChange = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("styles_two_columns_checkbox").assertDoesNotExist()
        composeTestRule.onNodeWithTag("styles_picker_grid_1col").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_picker_grid_2col").assertDoesNotExist()
    }

    @Test
    fun modelsTwoColumnOptionIsUnavailableOnNarrowScreens() {
        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(
                        HordeModel(
                            name = "Juggernaut XL",
                            baseline = "SDXL",
                            workers = 10,
                            queued = 0,
                            etaSeconds = 5,
                            defaultSteps = 30,
                            defaultSampler = "k_euler",
                            defaultScheduler = "normal",
                            defaultClipSkip = 1,
                            suggestedMinSteps = 20,
                            suggestedMaxSteps = 45,
                            suggestedMinCfg = 4f,
                            suggestedMaxCfg = 9f,
                            suggestedWidth = 1024,
                            suggestedHeight = 1024,
                        ),
                    ),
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
                    onDismiss = {},
                    filterState = ModelsPickerFilterState(twoColumns = true),
                    onFilterStateChange = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_two_columns_checkbox").assertDoesNotExist()
        composeTestRule.onNodeWithTag("models_picker_grid_1col").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_picker_grid_2col").assertDoesNotExist()
    }
}
