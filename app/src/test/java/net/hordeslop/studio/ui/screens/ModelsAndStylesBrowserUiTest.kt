package net.hordeslop.studio.ui.screens

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlin.math.abs
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.components.HordeModeScaffold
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
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class ModelsAndStylesBrowserUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val sampleModel = HordeModel(
        name = "SDXL 1.0 Base",
        baseline = "stable_diffusion_xl",
        workers = 12,
        queued = 4,
        etaSeconds = 25,
        defaultSteps = 30,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 20,
        suggestedMaxSteps = 50,
        suggestedMinCfg = 4f,
        suggestedMaxCfg = 9f,
        suggestedWidth = 1024,
        suggestedHeight = 1024,
        showcaseText = "Official SDXL base model",
        description = "Full detailed description of the SDXL 1.0 Base model from the reference repo.",
        modelStyle = "generalist",
        tags = listOf("sdxl", "base"),
    )

    private val rawStyle = HordeStyle(
        id = "none",
        name = "Raw Prompt",
        source = "None",
    )

    private val sampleStyle = HordeStyle(
        id = "cyberpunk_style",
        name = "Cyberpunk City",
        source = "Styles API",
        model = "SDXL 1.0 Base",
        promptTemplate = "{p}, neon cyberpunk aesthetic",
        negativeTemplate = "{np}, low quality",
        categories = listOf("Sci-Fi", "Cyberpunk"),
        creator = "HordeUser",
        steps = 32,
        cfg = 7.5f,
        inApi = true,
    )

    @Test
    fun modelBrowserFullscreenHidesGenerationOptionsAndShowsInfoOnTap() {
        composeTestRule.setContent {
            HordecraftTheme {
                ModelBrowserContent(
                    models = listOf(sampleModel),
                    selectedModels = listOf("SDXL 1.0 Base"),
                    multiModelEnabled = true,
                    dispatchMode = MultiModelDispatchMode.COMBINED,
                    showModelPreviews = false,
                    currentSteps = 25,
                    currentSampler = "k_euler",
                    currentScheduler = "normal",
                    currentClipSkip = 1,
                    selectable = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("models_fullscreen_browser").assertIsDisplayed()
        composeTestRule.onNodeWithText("SDXL 1.0 Base").assertIsDisplayed()
        composeTestRule.onNodeWithText("Multimodel").assertDoesNotExist()
        composeTestRule.onNodeWithText("Use defaults").assertDoesNotExist()
        composeTestRule.onNodeWithText(PseudoModel.LET_HORDE_DECIDE.displayName).assertDoesNotExist()
        composeTestRule.onNodeWithTag("models_category_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").assertIsDisplayed().assertIsOff()
        composeTestRule.onNodeWithTag("model_select_control_SDXL 1.0 Base").assertDoesNotExist()

        // Toggling Pseudo-models shows pseudo-models without hiding regular models and without selection chrome
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").assertIsOn()
        composeTestRule.onNodeWithText("SDXL 1.0 Base").assertIsDisplayed()
        composeTestRule.onNodeWithText(PseudoModel.LET_HORDE_DECIDE.displayName).assertIsDisplayed()
        composeTestRule.onNodeWithTag("pseudo_model_select_control_${PseudoModel.LET_HORDE_DECIDE.styleId}").assertDoesNotExist()

        composeTestRule.onNodeWithText(PseudoModel.LET_HORDE_DECIDE.displayName).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pseudo_model_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Selection Behavior").assertIsDisplayed()
        composeTestRule.onNodeWithText("Omits models from the request and keeps all your current settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pseudo_model_info_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pseudo_model_info_dialog").assertDoesNotExist()

        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").assertIsOff()
        composeTestRule.onNodeWithText(PseudoModel.LET_HORDE_DECIDE.displayName).assertDoesNotExist()
        composeTestRule.onNodeWithText("SDXL 1.0 Base").assertIsDisplayed()

        composeTestRule.onNodeWithText("SDXL 1.0 Base").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("model_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Full detailed description of the SDXL 1.0 Base model from the reference repo.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Baseline").assertIsDisplayed()
        composeTestRule.onNodeWithText("stable_diffusion_xl").assertIsDisplayed()
        composeTestRule.onNodeWithText("sdxl, base").assertIsDisplayed()

        composeTestRule.onNodeWithTag("model_info_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_dialog").assertDoesNotExist()
    }

    @Test
    fun modelPickerModalSelectsOnCardTapAndOpensInfoOnNameTap() {
        val toggledModels = mutableListOf<String>()
        val appliedModels = mutableListOf<String>()
        val savedModels = mutableListOf<String>()
        val resetModels = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(sampleModel),
                    selectedModels = emptyList(),
                    multiModelEnabled = false,
                    dispatchMode = MultiModelDispatchMode.COMBINED,
                    showModelPreviews = false,
                    currentSteps = 30,
                    currentSampler = "k_euler",
                    currentScheduler = "normal",
                    currentClipSkip = 1,
                    onToggleMultiModel = {},
                    onToggleModel = { toggledModels += it },
                    onChangeDispatchMode = {},
                    onTogglePreviews = {},
                    onSaveDefaults = { savedModels += it },
                    onResetDefaults = { resetModels += it },
                    onApplyModel = { appliedModels += it.name },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Multimodel").assertIsDisplayed()
        composeTestRule.onNodeWithText("Use defaults").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_category_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").assertIsDisplayed().assertIsOff()
        composeTestRule.onNodeWithText(PseudoModel.LET_HORDE_DECIDE.displayName).assertDoesNotExist()
        composeTestRule.onNodeWithTag("model_select_control_SDXL 1.0 Base").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Inspect SDXL 1.0 Base").assertIsDisplayed()
        val nameBounds = composeTestRule.onNodeWithTag("model_name_button_SDXL 1.0 Base").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Expected >= 48dp touch height, was ${nameBounds.height}", nameBounds.height >= 48f)

        // Toggling Pseudo-models reveals pseudo-models alongside regular models
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SDXL 1.0 Base").assertIsDisplayed()
        composeTestRule.onNodeWithText(PseudoModel.LET_HORDE_DECIDE.displayName).assertIsDisplayed()
        composeTestRule.onNodeWithTag("pseudo_model_select_control_${PseudoModel.LET_HORDE_DECIDE.styleId}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()

        // Tapping the card selects/toggles the model without opening model info
        composeTestRule.onNodeWithTag("model_card_SDXL 1.0 Base").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_dialog").assertDoesNotExist()
        assertEquals(listOf("SDXL 1.0 Base"), toggledModels)

        // Tapping specifically on the model name opens model info without toggling selection
        composeTestRule.onNodeWithTag("model_name_button_SDXL 1.0 Base").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_dialog").assertIsDisplayed()
        assertEquals(listOf("SDXL 1.0 Base"), toggledModels)

        composeTestRule.onNodeWithTag("model_info_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_dialog").assertDoesNotExist()

        // Tapping the selection control toggles selection once without double-triggering
        composeTestRule.onNodeWithTag("model_select_control_SDXL 1.0 Base").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("SDXL 1.0 Base", "SDXL 1.0 Base"), toggledModels)

        // Inline card actions invoke only their callbacks without toggling selection or opening info
        composeTestRule.onNodeWithText("Use defaults").performClick()
        composeTestRule.onNodeWithText("Save (30 / k_euler)").performClick()
        composeTestRule.onNodeWithTag("model_reset_defaults_button_SDXL 1.0 Base").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("SDXL 1.0 Base"), appliedModels)
        assertEquals(listOf("SDXL 1.0 Base"), savedModels)
        assertEquals(listOf("SDXL 1.0 Base"), resetModels)
        assertEquals(2, toggledModels.size)
        composeTestRule.onNodeWithTag("model_info_dialog").assertDoesNotExist()
    }

    @Test
    fun selectingPseudoModelInPickerResolvesRealModelsInMultiModelWithoutLockingStudio() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val vm = MainViewModel(app)
        val expectedSdxlModels = PseudoModels.resolveGroupModels(PseudoModel.SDXL, vm.studio.value.models)

        composeTestRule.setContent {
            val studioState = vm.studio.collectAsStateWithLifecycle().value
            HordecraftTheme {
                ModelPickerDialog(
                    models = studioState.models,
                    selectedModels = studioState.selectedModels,
                    multiModelEnabled = studioState.multiModelEnabled,
                    dispatchMode = studioState.dispatchMode,
                    showModelPreviews = false,
                    currentSteps = studioState.steps,
                    currentSampler = studioState.sampler,
                    currentScheduler = studioState.scheduler,
                    currentClipSkip = studioState.clipSkip,
                    onToggleMultiModel = vm::setMultiModelEnabled,
                    onToggleModel = vm::toggleModelSelection,
                    onChangeDispatchMode = vm::updateDispatchMode,
                    onTogglePreviews = {},
                    onSaveDefaults = {},
                    onResetDefaults = {},
                    onApplyModel = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(PseudoModel.SDXL.displayName).performClick()
        composeTestRule.waitForIdle()

        val afterSelect = vm.studio.value
        assertTrue(afterSelect.multiModelEnabled)
        assertEquals(MultiModelDispatchMode.COMBINED, afterSelect.dispatchMode)
        assertEquals(expectedSdxlModels, afterSelect.selectedModels)
        composeTestRule.onNodeWithText("Multimodel").assertIsDisplayed().assertIsOn()

        val expectedRandomModels = PseudoModels.resolveGroupModels(PseudoModel.RANDOM_MODEL, vm.studio.value.models)
        assertTrue(expectedRandomModels.size > 1)
        composeTestRule.onNodeWithText(PseudoModel.RANDOM_MODEL.displayName).performClick()
        composeTestRule.waitForIdle()

        val afterRandom = vm.studio.value
        assertTrue(afterRandom.multiModelEnabled)
        assertEquals(MultiModelDispatchMode.COMBINED, afterRandom.dispatchMode)
        assertEquals(expectedRandomModels, afterRandom.selectedModels)
        composeTestRule.onNodeWithText(MultiModelDispatchMode.COMBINED.label).assertIsDisplayed()
    }

    @Test
    fun studioScreenKeepsControlsEditableAfterSelectingPseudoModel() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        val vm = MainViewModel(app)
        vm.toggleModelSelection(PseudoModel.ILLUSTRIOUS.displayName)

        composeTestRule.setContent {
            val studioState = vm.studio.collectAsStateWithLifecycle().value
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

        composeTestRule.onNodeWithTag("studio_header_loras").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Add LoRA").assertIsDisplayed().assertIsEnabled()
        composeTestRule.onNodeWithText("Add Embedding").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun styleBrowserFullscreenHidesGenerationOptionsAndShowsInfoOnTap() {
        composeTestRule.setContent {
            HordecraftTheme {
                StylesBrowserContent(
                    styles = listOf(rawStyle, sampleStyle) + PseudoModels.allAsStyles(),
                    selectedStyleIds = listOf("cyberpunk_style"),
                    multiStyleEnabled = true,
                    selectable = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("styles_fullscreen_browser").assertIsDisplayed()
        composeTestRule.onNodeWithText("Styles (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cyberpunk City").assertIsDisplayed()
        composeTestRule.onNodeWithText("Multistyle").assertDoesNotExist()
        composeTestRule.onNodeWithText("Raw Prompt").assertDoesNotExist()
        composeTestRule.onNodeWithText(PseudoModel.LET_HORDE_DECIDE.displayName).assertDoesNotExist()
        composeTestRule.onNodeWithTag("styles_filter_api_checkbox").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_filter_repo_checkbox").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_category_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_select_control_cyberpunk_style").assertDoesNotExist()

        composeTestRule.onNodeWithText("Cyberpunk City").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Prompt Template").assertIsDisplayed()
        composeTestRule.onNodeWithText("{p}, neon cyberpunk aesthetic").assertIsDisplayed()
        composeTestRule.onNodeWithText("HordeUser").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sci-Fi, Cyberpunk").assertIsDisplayed()

        composeTestRule.onNodeWithTag("style_info_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertDoesNotExist()
    }

    @Test
    fun stylesPickerModalSelectsOnCardTapAndOpensInfoOnNameTap() {
        val selected = mutableListOf<HordeStyle>()

        composeTestRule.setContent {
            HordecraftTheme {
                StylesPickerDialog(
                    styles = listOf(rawStyle, sampleStyle) + PseudoModels.allAsStyles(),
                    selectedStyleIds = listOf("none"),
                    multiStyleEnabled = false,
                    onToggleMultiStyle = {},
                    onSelect = { selected += it },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Select Style (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Multistyle").assertIsDisplayed()
        composeTestRule.onNodeWithText("Raw Prompt").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_filter_api_checkbox").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_filter_repo_checkbox").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_category_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithText(PseudoModel.LET_HORDE_DECIDE.displayName).assertDoesNotExist()
        composeTestRule.onNodeWithTag("style_select_control_cyberpunk_style").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_name_button_none").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Inspect Cyberpunk City").assertIsDisplayed()
        val nameBounds = composeTestRule.onNodeWithTag("style_name_button_cyberpunk_style").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Expected >= 48dp touch height, was ${nameBounds.height}", nameBounds.height >= 48f)

        // Tapping a style card selects the style without opening style info
        composeTestRule.onNodeWithTag("style_card_cyberpunk_style").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertDoesNotExist()
        assertEquals(listOf("cyberpunk_style"), selected.map { it.id })

        // Tapping specifically the style name opens style info without selecting again
        composeTestRule.onNodeWithTag("style_name_button_cyberpunk_style").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertIsDisplayed()
        assertEquals(listOf("cyberpunk_style"), selected.map { it.id })

        composeTestRule.onNodeWithTag("style_info_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertDoesNotExist()

        // Tapping the selection control selects once without double-triggering
        composeTestRule.onNodeWithTag("style_select_control_cyberpunk_style").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("cyberpunk_style", "cyberpunk_style"), selected.map { it.id })

        // Tapping "Raw Prompt" ("none") selects it cleanly and does not open an empty info dialog
        composeTestRule.onNodeWithText("Raw Prompt").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertDoesNotExist()
        assertEquals(listOf("cyberpunk_style", "cyberpunk_style", "none"), selected.map { it.id })
    }

    @Test
    fun stylesBrowserKeepsDuplicateNamedStylesIndependentWithoutLeakingTagsOrPreviews() {
        val apiStyleOne = HordeStyle(
            id = "api-dup-1",
            name = "SharedStyle",
            source = "Styles API",
            categories = listOf("AlphaTag"),
            previewImageUrl = "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-Styles/main/previews/a.webp",
            previewImageUrls = listOf("https://raw.githubusercontent.com/Haidra-Org/AI-Horde-Styles/main/previews/a.webp"),
            promptTemplate = "{p}, style one",
            inApi = true,
        )
        val apiStyleTwo = HordeStyle(
            id = "api-dup-2",
            name = "SharedStyle",
            source = "Styles API",
            categories = listOf("BetaTag"),
            promptTemplate = "{p}, style two",
            inApi = true,
        )
        val secondaryRepoStyle = HordeStyle(
            id = "repo_1234abcd::SharedStyle",
            name = "SharedStyle",
            source = "Styles repo",
            categories = listOf("RepoCat"),
            promptTemplate = "{p}, secondary repo style",
            inRepo = true,
            repositoryUrl = "https://raw.githubusercontent.com/horndogcop/AI-Horde-Styles/other/styles.json",
        )
        val selected = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                StylesBrowserContent(
                    styles = listOf(rawStyle, apiStyleOne, apiStyleTwo, secondaryRepoStyle),
                    onSelect = { selected += it.id },
                    selectable = true,
                    repositoryNameForStyle = { style ->
                        if (style.inRepo) "Fork B" else null
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_select_control_api-dup-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_select_control_api-dup-2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_select_control_repo_1234abcd::SharedStyle").assertIsDisplayed()

        // Subtitle/tags stay isolated to each style card.
        composeTestRule.onNodeWithText("AlphaTag").assertIsDisplayed()
        composeTestRule.onNodeWithText("BetaTag").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fork B · RepoCat").assertIsDisplayed()

        // Tapping the subtitle area selects the style without opening info
        composeTestRule.onNodeWithText("BetaTag").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertDoesNotExist()
        assertEquals(listOf("api-dup-2"), selected)

        // Opening info on the second API style via its name button shows only its own prompt & tags
        composeTestRule.onNodeWithTag("style_name_button_api-dup-2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("{p}, style two").assertIsDisplayed()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("style_info_dialog")) and hasTextExactly("BetaTag"),
        ).assertIsDisplayed()
        assertEquals(listOf("api-dup-2"), selected)
        composeTestRule.onNodeWithTag("style_info_close_button").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun modelSelectableBrowserContentSupportsCardToggleAndNameDetails() {
        val toggledModels = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(720.dp).height(640.dp)) {
                    ModelBrowserContent(
                        models = listOf(sampleModel),
                        selectedModels = listOf("SDXL 1.0 Base"),
                        multiModelEnabled = true,
                        onToggleModel = { toggledModels += it },
                        selectable = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("model_card_SDXL 1.0 Base").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_dialog").assertDoesNotExist()
        assertEquals(listOf("SDXL 1.0 Base"), toggledModels)

        composeTestRule.onNodeWithTag("model_name_button_SDXL 1.0 Base").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_dialog").assertIsDisplayed()
        assertEquals(listOf("SDXL 1.0 Base"), toggledModels)
        composeTestRule.onNodeWithTag("model_info_close_button").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun stylesSelectableBrowserContentSupportsCardToggleAndNameDetails() {
        val selectedStyles = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(720.dp).height(640.dp)) {
                    StylesBrowserContent(
                        styles = listOf(rawStyle, sampleStyle),
                        selectedStyleIds = listOf("cyberpunk_style"),
                        multiStyleEnabled = true,
                        onSelect = { selectedStyles += it.id },
                        selectable = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_card_cyberpunk_style").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertDoesNotExist()
        assertEquals(listOf("cyberpunk_style"), selectedStyles)

        composeTestRule.onNodeWithTag("style_name_button_cyberpunk_style").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertIsDisplayed()
        assertEquals(listOf("cyberpunk_style"), selectedStyles)
    }

    @Test
    fun mainHubWideScreenDisplaysMoreToolsAndCollapsedDisabledPlannedSection() {
        val opened = mutableListOf<ActivityDestination>()

        composeTestRule.setContent {
            HordecraftTheme {
                MainHubScreen(
                    userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                    activeJobs = emptyList(),
                    savedImageCount = 0,
                    apiBaseUrl = "https://aihorde.net/api/v2",
                    onOpenDestination = { opened += it },
                )
            }
        }
        composeTestRule.waitForIdle()

        val modelsNode = composeTestRule.onNodeWithText("Models").assertIsDisplayed().fetchSemanticsNode()
        val stylesNode = composeTestRule.onNodeWithText("Styles").assertIsDisplayed().fetchSemanticsNode()
        val workersNode = composeTestRule.onNodeWithText("Workers").assertIsDisplayed().fetchSemanticsNode()

        // 2x2 configuration in More Tools: Models + Styles in row 1, Workers below
        assertTrue(abs(modelsNode.boundsInRoot.center.y - stylesNode.boundsInRoot.center.y) <= 12f)
        assertTrue(modelsNode.boundsInRoot.center.x < stylesNode.boundsInRoot.center.x)
        assertTrue(workersNode.boundsInRoot.center.y > modelsNode.boundsInRoot.center.y)

        // Planned section starts collapsed by default
        composeTestRule.onNodeWithTag("main_hub_planned_header").assertIsDisplayed()
        composeTestRule.onNodeWithText("Planned").assertIsDisplayed()
        composeTestRule.onNodeWithTag("main_hub_planned_body").assertDoesNotExist()
        composeTestRule.onNodeWithText("Text Styles").assertDoesNotExist()
        composeTestRule.onNodeWithText("Text").assertDoesNotExist()
        composeTestRule.onNodeWithText("Alchemist").assertDoesNotExist()

        // Expanding Planned reveals disabled, non-clickable cards
        composeTestRule.onNodeWithTag("main_hub_planned_header").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("main_hub_planned_body").assertIsDisplayed()

        val textStylesNode = composeTestRule.onNodeWithText("Text Styles").assertIsDisplayed().fetchSemanticsNode()
        val textNode = composeTestRule.onNodeWithText("Text").assertIsDisplayed().fetchSemanticsNode()
        val alchemistNode = composeTestRule.onNodeWithText("Alchemist").assertIsDisplayed().fetchSemanticsNode()

        assertTrue(abs(textStylesNode.boundsInRoot.center.y - textNode.boundsInRoot.center.y) <= 12f)
        assertTrue(textStylesNode.boundsInRoot.center.x < textNode.boundsInRoot.center.x)
        assertTrue(alchemistNode.boundsInRoot.center.y > textStylesNode.boundsInRoot.center.y)

        composeTestRule.onNodeWithTag("main_hub_planned_text_styles").assertHasNoClickAction()
        composeTestRule.onNodeWithTag("main_hub_planned_text").assertHasNoClickAction()
        composeTestRule.onNodeWithTag("main_hub_planned_alchemist").assertHasNoClickAction()

        composeTestRule.onNodeWithText("Models").performClick()
        composeTestRule.onNodeWithText("Styles").performClick()
        composeTestRule.onNodeWithText("Workers").performClick()
        composeTestRule.onNodeWithTag("main_hub_planned_text_styles").performClick()
        composeTestRule.onNodeWithTag("main_hub_planned_text").performClick()
        composeTestRule.onNodeWithTag("main_hub_planned_alchemist").performClick()
        assertEquals(
            listOf(
                ActivityDestination.MODELS,
                ActivityDestination.STYLES,
                ActivityDestination.WORKERS,
            ),
            opened,
        )
    }

    @Test
    fun modelCardRendersPreviewBackgroundWhenPreviewsEnabled() {
        val modelWithPreviews = sampleModel.copy(
            previewImageUrls = listOf("https://example.com/model_preview_1.webp"),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                ModelBrowserContent(
                    models = listOf(modelWithPreviews),
                    showModelPreviews = true,
                    selectable = true,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("model_card_preview_bg_SDXL 1.0 Base", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("SDXL 1.0 Base").assertIsDisplayed()
    }

    @Test
    fun styleCardRendersPreviewBackgroundWhenPreviewsEnabled() {
        val styleWithPreviews = sampleStyle.copy(
            previewImageUrls = listOf("https://example.com/style_preview_1.webp"),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                StylesBrowserContent(
                    styles = listOf(styleWithPreviews),
                    selectable = true,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_card_preview_bg_cyberpunk_style", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cyberpunk City").assertIsDisplayed()
    }

    @Test
    fun modelInfoDialogShowsAllPreviewsAndClickOpensEnlargedDialog() {
        val modelWithPreviews = sampleModel.copy(
            previewImageUrls = listOf(
                "https://example.com/model_p1.webp",
                "https://example.com/model_p2.webp",
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                ModelInfoDialog(
                    model = modelWithPreviews,
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("model_previews_horizontal_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_preview_thumbnail_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_preview_thumbnail_1").assertIsDisplayed()

        // Tap thumbnail opens enlarged preview dialog
        composeTestRule.onNodeWithTag("model_preview_thumbnail_0").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("enlarged_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("enlarged_preview_image", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("enlarged_preview_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("enlarged_preview_dialog").assertDoesNotExist()
    }

    @Test
    fun styleInfoDialogShowsAllPreviewsAndClickOpensEnlargedDialog() {
        val styleWithPreviews = sampleStyle.copy(
            previewImageUrls = listOf(
                "https://example.com/style_s1.webp",
                "https://example.com/style_s2.webp",
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                StyleInfoDialog(
                    style = styleWithPreviews,
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_previews_horizontal_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_preview_thumbnail_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_preview_thumbnail_1").assertIsDisplayed()

        // Tap thumbnail opens enlarged preview dialog
        composeTestRule.onNodeWithTag("style_preview_thumbnail_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("enlarged_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("enlarged_preview_image", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("enlarged_preview_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("enlarged_preview_dialog").assertDoesNotExist()
    }

    @Test
    fun responsiveSearchAndFiltersLayoutWideScreenSharesLine() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(700.dp)) {
                    ResponsiveSearchAndFilters(
                        searchField = {
                            Text("Search Field", modifier = Modifier.testTag("test_search_field"))
                        },
                        filterControls = {
                            Text("Filter Controls", modifier = Modifier.testTag("test_filter_controls"))
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val wideSearchNode = composeTestRule.onNodeWithTag("test_search_field").assertIsDisplayed().fetchSemanticsNode()
        val wideFilterNode = composeTestRule.onNodeWithTag("test_filter_controls").assertIsDisplayed().fetchSemanticsNode()
        assertTrue(
            "On wide screens, search and filters should be on the same horizontal line",
            abs(wideSearchNode.boundsInRoot.center.y - wideFilterNode.boundsInRoot.center.y) <= 12f,
        )
    }

    @Test
    fun responsiveSearchAndFiltersLayoutNarrowScreenFiltersAbove() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp)) {
                    ResponsiveSearchAndFilters(
                        searchField = {
                            Text("Search Field", modifier = Modifier.testTag("test_search_field"))
                        },
                        filterControls = {
                            Text("Filter Controls", modifier = Modifier.testTag("test_filter_controls"))
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val narrowSearchNode = composeTestRule.onNodeWithTag("test_search_field").assertIsDisplayed().fetchSemanticsNode()
        val narrowFilterNode = composeTestRule.onNodeWithTag("test_filter_controls").assertIsDisplayed().fetchSemanticsNode()
        assertTrue(
            "On narrow screens, filters must be on a line above the search field",
            narrowFilterNode.boundsInRoot.center.y < narrowSearchNode.boundsInRoot.center.y,
        )
    }

    @Test
    fun navigationDrawerMenuIncludesModelsAndStylesItems() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    HordeModeScaffold(
                        currentDestination = ActivityDestination.MAIN,
                        settings = AppSettings(navLayout = NavLayoutMode.MENU, onboardingCompleted = true),
                        userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                        activeJobs = emptyList(),
                        queuePaused = false,
                        onDismissOnboarding = {},
                    ) {
                        Text("Scaffold Content")
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("top_bar_menu_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        val expectedDrawerDestinations = listOf(
            ActivityDestination.MAIN,
            ActivityDestination.IMAGE_GEN,
            ActivityDestination.GALLERY,
            ActivityDestination.USER,
            ActivityDestination.SETTINGS,
            ActivityDestination.MODELS,
            ActivityDestination.STYLES,
            ActivityDestination.WORKERS,
            ActivityDestination.USER_LOOKUP,
        )
        expectedDrawerDestinations.forEach { dest ->
            composeTestRule.onNodeWithTag("nav_drawer_item_${dest.routeKey}").assertIsDisplayed()
        }
        val renderedDrawerItems = composeTestRule.onAllNodes(
            SemanticsMatcher("nav drawer item") { node ->
                node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("nav_drawer_item_") == true
            },
        ).fetchSemanticsNodes()
        assertEquals(expectedDrawerDestinations.size, renderedDrawerItems.size)
    }

    @Test
    fun stylesBrowserHeaderRendersControlsInlineWithTitleAndIconReset() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(720.dp).height(640.dp)) {
                    StylesBrowserContent(
                        styles = listOf(rawStyle, sampleStyle),
                        selectable = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val titleBounds = composeTestRule.onNodeWithTag("styles_browser_title").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val multistyleBounds = composeTestRule.onNodeWithTag("styles_multistyle_checkbox").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val columnsBounds = composeTestRule.onNodeWithTag("styles_columns_dropdown").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val resetBounds = composeTestRule.onNodeWithTag("styles_reset_filters_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        // The legacy "2 columns" checkbox is replaced with the shared column-count dropdown.
        composeTestRule.onNodeWithText("2 columns").assertDoesNotExist()
        composeTestRule.onNodeWithText("Cols: 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reset").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Reset all filters").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_reset_filters_button").assertIsNotEnabled()

        assertTrue(
            "Expected Multistyle inline with title (${titleBounds.center.y} vs ${multistyleBounds.center.y})",
            abs(titleBounds.center.y - multistyleBounds.center.y) <= 12f,
        )
        assertTrue(
            "Expected Columns below the title row",
            columnsBounds.top > titleBounds.bottom,
        )
        assertTrue(
            "Expected Reset icon inline with title (${titleBounds.center.y} vs ${resetBounds.center.y})",
            abs(titleBounds.center.y - resetBounds.center.y) <= 12f,
        )
        assertTrue(titleBounds.right <= multistyleBounds.left)
        assertTrue(columnsBounds.right <= resetBounds.left)

        // Enabling a filter activates the icon Reset button and clicking resets it
        composeTestRule.onNodeWithTag("styles_filter_api_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("styles_reset_filters_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("styles_reset_filters_button").assertIsNotEnabled()
    }

    @Test
    fun stylesBrowserHeaderCompactWidthKeepsTitleAndControlsInline() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    StylesBrowserContent(
                        styles = listOf(rawStyle, sampleStyle),
                        selectable = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val titleBounds = composeTestRule.onNodeWithTag("styles_browser_title").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val multistyleBounds = composeTestRule.onNodeWithTag("styles_multistyle_checkbox").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val resetBounds = composeTestRule.onNodeWithTag("styles_reset_filters_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Expected compact Multistyle inline with title (${titleBounds.center.y} vs ${multistyleBounds.center.y})",
            abs(titleBounds.center.y - multistyleBounds.center.y) <= 12f,
        )
        assertTrue(
            "Expected compact Reset icon inline with title (${titleBounds.center.y} vs ${resetBounds.center.y})",
            abs(titleBounds.center.y - resetBounds.center.y) <= 12f,
        )
        assertTrue(titleBounds.right <= multistyleBounds.left)
        assertTrue(multistyleBounds.right <= resetBounds.left)
    }

    @Test
    fun stylesPickerDialogAndFullscreenBrowserShareCompactInlineHeader() {
        composeTestRule.setContent {
            HordecraftTheme {
                StylesPickerDialog(
                    styles = listOf(rawStyle, sampleStyle),
                    selectedStyleIds = listOf("none"),
                    multiStyleEnabled = false,
                    onToggleMultiStyle = {},
                    onSelect = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        val modalTitle = composeTestRule.onNodeWithTag("styles_browser_title").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val modalMultistyle = composeTestRule.onNodeWithTag("styles_multistyle_checkbox").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val modalColumns = composeTestRule.onNodeWithTag("styles_columns_dropdown").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val modalReset = composeTestRule.onNodeWithTag("styles_reset_filters_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        composeTestRule.onNodeWithText("Cols: 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 columns").assertDoesNotExist()
        composeTestRule.onNodeWithText("Reset").assertDoesNotExist()
        assertTrue(abs(modalTitle.center.y - modalMultistyle.center.y) <= 12f)
        assertTrue(modalTitle.bottom < modalColumns.top)
        assertTrue(abs(modalTitle.center.y - modalReset.center.y) <= 12f)
    }

    @Test
    fun modelPickerPinsNonSdModelsBelowPseudoModelsWhenEnabledAndPreservesSearchFilter() {
        val models = listOf(
            sampleModel.copy(name = "Juggernaut XL", baseline = "Standard SDXL", workers = 50),
            sampleModel.copy(name = "Moss-Image-Base", baseline = "MOSS-Image", workers = 5),
            sampleModel.copy(name = "Flux.1 Schnell", baseline = "Flux.1", workers = 20),
            sampleModel.copy(name = "Deliberate", baseline = "SD 1.5", workers = 30),
        )
        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = models,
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
                    pinNonSdModels = true,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()

        val pseudoBottom = composeTestRule.onNodeWithTag("pseudo_model_card_${PseudoModel.NOOBAI.styleId}").fetchSemanticsNode().boundsInRoot.bottom
        val fluxTop = composeTestRule.onNodeWithTag("model_card_Flux.1 Schnell").fetchSemanticsNode().boundsInRoot.top
        val mossTop = composeTestRule.onNodeWithTag("model_card_Moss-Image-Base").fetchSemanticsNode().boundsInRoot.top
        val sdxlTop = composeTestRule.onNodeWithTag("model_card_Juggernaut XL").fetchSemanticsNode().boundsInRoot.top
        val sd15Top = composeTestRule.onNodeWithTag("model_card_Deliberate").fetchSemanticsNode().boundsInRoot.top

        assertTrue("Expected non-SD models below pseudo-models", pseudoBottom <= fluxTop + 1f)
        assertTrue("Expected Flux (20w) before Moss (5w)", fluxTop < mossTop)
        assertTrue("Expected non-SD models pinned above SD models", mossTop < sdxlTop)
        assertTrue("Expected SDXL (50w) before SD 1.5 (30w)", sdxlTop < sd15Top)

        // Category filter still isolates Standard SDXL only
        composeTestRule.onNodeWithTag("models_category_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_category_dropdown_item_Standard SDXL").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_card_Juggernaut XL").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_card_Flux.1 Schnell").assertDoesNotExist()
    }

    @Test
    fun studioScreenHidesClipSkipForNonClipSkipModelsAndShowsWhenMixedWithSdxl() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        app.container.updateCollapsibleSections { CollapsibleSectionsState(studioAdvancedCollapsed = false) }
        val vm = MainViewModel(app)
        val testModels = listOf(
            sampleModel.copy(name = "Juggernaut XL", baseline = "Standard SDXL", defaultClipSkip = 1),
            sampleModel.copy(name = "Flux.1 Schnell", baseline = "Flux.1", defaultClipSkip = 1),
            sampleModel.copy(name = "Z-Image-Turbo", baseline = "Z-Image Turbo", defaultClipSkip = 1),
        )
        var selectedModels by mutableStateOf(listOf("Flux.1 Schnell"))

        composeTestRule.setContent {
            val baseStudio by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = baseStudio.copy(
                        models = testModels,
                        selectedModels = selectedModels,
                        clipSkip = 2,
                        clipSkipInAdvanced = false,
                    ),
                    settings = AppSettings(),
                    history = emptyList(),
                    jobs = emptyList(),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clip_skip_input").assertDoesNotExist()

        // Mix with Juggernaut XL -> Clip Skip control is shown again
        selectedModels = listOf("Flux.1 Schnell", "Juggernaut XL")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clip_skip_input").performScrollTo().assertIsDisplayed()

        // Single Z-Image-Turbo model -> Clip Skip control hidden again
        selectedModels = listOf("Z-Image-Turbo")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clip_skip_input").assertDoesNotExist()
    }

    @Test
    fun studioScreenAutoClosesModelPickerOnSingleSelectionAndKeepsOpenInMultiModel() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        app.container.updateModelsPickerFilter { ModelsPickerFilterState() }
        val vm = MainViewModel(app)
        val initialModel = vm.studio.value.selectedModels.first()
        val alternateModelObj = vm.studio.value.models.first { it.name != initialModel }
        val alternateModel = alternateModelObj.name
        assertFalse(vm.studio.value.multiModelEnabled)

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

        // 1. Single-model mode: selecting a model card updates selection and closes ModelPickerDialog
        composeTestRule.onNodeWithTag("studio_models_picker_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertIsDisplayed()

        composeTestRule.onNodeWithTag("model_card_$alternateModel").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertDoesNotExist()
        assertFalse(vm.studio.value.multiModelEnabled)
        assertEquals(listOf(alternateModel), vm.studio.value.selectedModels)

        // 2. Multi-model mode: toggling models keeps ModelPickerDialog open
        composeTestRule.onNodeWithTag("studio_models_picker_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Multimodel").performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.studio.value.multiModelEnabled)

        composeTestRule.onNodeWithTag("model_card_$initialModel").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertIsDisplayed()
        assertEquals(listOf(alternateModel, initialModel), vm.studio.value.selectedModels)

        // Clicking "Use defaults" continues to apply defaults and close the modal
        vm.updateSteps(42)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_use_defaults_button_$alternateModel").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertDoesNotExist()
        assertEquals(alternateModelObj.defaultSteps, vm.studio.value.steps)

        // 3. Single-model mode + pseudo-model selection also closes ModelPickerDialog automatically
        vm.setMultiModelEnabled(false)
        composeTestRule.waitForIdle()
        assertFalse(vm.studio.value.multiModelEnabled)

        composeTestRule.onNodeWithTag("studio_models_picker_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pseudo_model_card_${PseudoModel.LET_HORDE_DECIDE.styleId}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertDoesNotExist()
        assertEquals(listOf(PseudoModel.LET_HORDE_DECIDE.displayName), vm.studio.value.selectedModels)

        // Selecting a group pseudo-model when multi-model was disabled prior to click also closes modal
        composeTestRule.onNodeWithTag("studio_models_picker_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pseudo_model_card_${PseudoModel.RANDOM_MODEL.styleId}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertDoesNotExist()
        assertTrue(vm.studio.value.multiModelEnabled)
    }

    @Test
    fun modelBrowserPagedModeNavigatesPagesTogglesAndResetsOnFilterChange() {
        val manyModels = (1..25).map { idx ->
            sampleModel.copy(
                name = "Model %02d".format(idx),
                workers = 26 - idx,
            )
        }
        composeTestRule.setContent {
            HordecraftTheme {
                ModelBrowserContent(
                    models = manyModels,
                    showModelPreviews = false,
                    selectable = false,
                    defaultPagedMode = true,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("models_pagination_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Page 1 of 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("1–20 of 25").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_page_first").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("models_page_prev").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("models_page_next").assertIsEnabled()
        composeTestRule.onNodeWithTag("models_page_last").assertIsEnabled()
        composeTestRule.onNodeWithText("Model 01").assertIsDisplayed()
        composeTestRule.onNodeWithText("Model 21").assertDoesNotExist()

        composeTestRule.onNodeWithTag("models_page_next").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Page 2 of 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("21–25 of 25").assertIsDisplayed()
        composeTestRule.onNodeWithText("Model 21").assertIsDisplayed()
        composeTestRule.onNodeWithText("Model 01").assertDoesNotExist()
        composeTestRule.onNodeWithTag("models_page_next").assertIsNotEnabled()

        // Search change resets back to page 1
        composeTestRule.onNodeWithTag("models_search_input").performTextReplacement("Model 0")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Page 1 of 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Model 01").assertIsDisplayed()

        // Toggle back to scroll hides pagination bar
        composeTestRule.onNodeWithTag("models_paged_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_pagination_bar").assertDoesNotExist()
    }

    @Test
    fun stylesBrowserPagedModeNavigatesPagesTogglesAndResetsOnFilterChange() {
        val manyStyles = (1..25).map { idx ->
            sampleStyle.copy(
                id = "style_%02d".format(idx),
                name = "Style %02d".format(idx),
            )
        }
        composeTestRule.setContent {
            HordecraftTheme {
                StylesBrowserContent(
                    styles = manyStyles,
                    selectable = false,
                    defaultPagedMode = true,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("styles_pagination_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Page 1 of 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("1–20 of 25").assertIsDisplayed()
        composeTestRule.onNodeWithText("Style 01").assertIsDisplayed()
        composeTestRule.onNodeWithText("Style 21").assertDoesNotExist()

        composeTestRule.onNodeWithTag("styles_page_last").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Page 2 of 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("21–25 of 25").assertIsDisplayed()
        composeTestRule.onNodeWithText("Style 21").assertIsDisplayed()

        composeTestRule.onNodeWithTag("styles_page_first").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Page 1 of 2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("styles_page_next").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Page 2 of 2").assertIsDisplayed()

        // Search change resets back to page 1
        composeTestRule.onNodeWithTag("styles_search_input").performTextReplacement("Style 0")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Page 1 of 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Style 01").assertIsDisplayed()

        // Toggle back to scroll hides pagination bar
        composeTestRule.onNodeWithTag("styles_paged_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("styles_pagination_bar").assertDoesNotExist()
    }

    @Test
    fun styleInfoDialogCreatorLinkTriggersLookup() {
        var inspectedCreator: String? = null
        val styleWithIdCreator = sampleStyle.copy(creator = "creator#101")

        composeTestRule.setContent {
            HordecraftTheme {
                StyleInfoDialog(
                    style = styleWithIdCreator,
                    onDismiss = {},
                    onInspectCreator = { inspectedCreator = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_creator_lookup_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals("creator#101", inspectedCreator)
    }

    @Test
    fun styleInfoDialogPlainCreatorNameIsNotClickable() {
        var inspectedCreator: String? = null
        val styleWithoutId = sampleStyle.copy(creator = "HordeUser")

        composeTestRule.setContent {
            HordecraftTheme {
                StyleInfoDialog(
                    style = styleWithoutId,
                    onDismiss = {},
                    onInspectCreator = { inspectedCreator = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_creator_lookup_button").assertDoesNotExist()
        composeTestRule.onNodeWithText("HordeUser").performScrollTo().assertHasNoClickAction()
        assertEquals(null, inspectedCreator)
    }

    @Test
    fun stylesBrowserCardCreatorChipTriggersLookup() {
        var inspectedCreator: String? = null
        val styleWithIdCreator = sampleStyle.copy(creator = "creator#101")

        composeTestRule.setContent {
            HordecraftTheme {
                StylesBrowserContent(
                    styles = listOf(styleWithIdCreator),
                    selectable = false,
                    onInspectCreator = { inspectedCreator = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("style_card_creator_cyberpunk_style")
            .assertIsDisplayed()
            .performClick()
        assertEquals("creator#101", inspectedCreator)
    }
}
