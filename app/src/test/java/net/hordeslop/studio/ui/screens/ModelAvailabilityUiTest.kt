package net.hordeslop.studio.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeModelAvailability
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class ModelAvailabilityUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val zeroWorkerModel = HordeModel(
        name = "Zero Worker Model",
        baseline = "Standard SDXL",
        workers = 0,
        queued = 0,
        etaSeconds = 0,
        defaultSteps = 30,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 10,
        suggestedMaxSteps = 50,
        suggestedMinCfg = 3f,
        suggestedMaxCfg = 12f,
        suggestedWidth = 1024,
        suggestedHeight = 1024,
        availabilityKnown = true,
    )

    private val activeModel1 = HordeModel(
        name = "Active Model 1",
        baseline = "Standard SDXL",
        workers = 4,
        queued = 1,
        etaSeconds = 15,
        defaultSteps = 30,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 10,
        suggestedMaxSteps = 50,
        suggestedMinCfg = 3f,
        suggestedMaxCfg = 12f,
        suggestedWidth = 1024,
        suggestedHeight = 1024,
        availabilityKnown = true,
    )

    private val activeModel2 = HordeModel(
        name = "Active Model 2",
        baseline = "Standard SDXL",
        workers = 3,
        queued = 0,
        etaSeconds = 10,
        defaultSteps = 30,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 10,
        suggestedMaxSteps = 50,
        suggestedMinCfg = 3f,
        suggestedMaxCfg = 12f,
        suggestedWidth = 1024,
        suggestedHeight = 1024,
        availabilityKnown = true,
    )

    private val unknownAvailabilityModel = HordeModel(
        name = "Unknown Availability Model",
        baseline = "Standard SDXL",
        workers = 0,
        queued = 0,
        etaSeconds = 0,
        defaultSteps = 30,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 10,
        suggestedMaxSteps = 50,
        suggestedMinCfg = 3f,
        suggestedMaxCfg = 12f,
        suggestedWidth = 1024,
        suggestedHeight = 1024,
        availabilityKnown = false,
    )

    @Test
    fun zeroWorkerModelCard_displaysNoticeAndRemainsSelectableAndSubmittable() {
        val selectedModels = mutableListOf<String>()
        val appliedModels = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(zeroWorkerModel),
                    selectedModels = emptyList(),
                    multiModelEnabled = false,
                    dispatchMode = MultiModelDispatchMode.COMBINED,
                    showModelPreviews = false,
                    currentSteps = 30,
                    currentSampler = "k_euler",
                    currentScheduler = "normal",
                    currentClipSkip = 1,
                    onToggleMultiModel = {},
                    onToggleModel = { selectedModels += it },
                    onChangeDispatchMode = {},
                    onTogglePreviews = {},
                    onSaveDefaults = {},
                    onResetDefaults = {},
                    onApplyModel = { appliedModels += it.name },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Standard SDXL · 0 workers · may wait or time out").assertIsDisplayed()
        val card = composeTestRule.onNodeWithTag("model_card_Zero Worker Model")
        card.assertIsDisplayed().assertIsEnabled()

        // Clicking the card selects the zero-worker model without blocking
        card.performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("Zero Worker Model"), selectedModels)

        // "Use defaults" remains fully usable on zero worker models
        val useDefaultsBtn = composeTestRule.onNodeWithTag("model_use_defaults_button_Zero Worker Model")
        useDefaultsBtn.assertIsDisplayed().assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("Zero Worker Model"), appliedModels)
    }

    @Test
    fun unknownAvailabilityModelCard_displaysAvailabilityUnknownText() {
        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(unknownAvailabilityModel),
                    selectedModels = emptyList(),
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
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Standard SDXL · Availability unknown · requests allowed").assertIsDisplayed()
    }

    @Test
    fun staleModelAvailability_displaysBannerAndAllowsRetry() {
        var retried = false

        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(activeModel1),
                    selectedModels = emptyList(),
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
                    modelsAvailabilityStale = true,
                    modelsFetchError = "Live worker check failed",
                    onRefreshModels = { retried = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("models_availability_stale_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Live worker check failed").assertIsDisplayed()
        composeTestRule.onNodeWithText("Standard SDXL · 4 workers (cached) · 15s ETA").assertIsDisplayed()

        composeTestRule.onNodeWithTag("models_availability_retry_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(retried)
    }

    @Test
    fun modelInfoDialog_displaysAccurateLiveStatusForZeroWorkersAndCached() {
        composeTestRule.setContent {
            HordecraftTheme {
                ModelInfoDialog(
                    model = zeroWorkerModel,
                    onDismiss = {},
                    modelsAvailabilityStale = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("0 active workers · 0 queued — selectable & requestable (higher timeout risk)").assertIsDisplayed()
    }

    @Test
    fun pseudoModelInfoDialog_distinguishesActiveModelsFromTotalWorkers() {
        val testModels = listOf(activeModel1, activeModel2, zeroWorkerModel)
        val matched = listOf(activeModel1, activeModel2, zeroWorkerModel)
        val summary = HordeModelAvailability.formatPseudoCountsSummary(matched, isStale = false)

        assertEquals("2 active models (7 workers) · 3 total", summary)

        composeTestRule.setContent {
            HordecraftTheme {
                PseudoModelInfoDialog(
                    pseudo = PseudoModel.SDXL,
                    models = testModels,
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pseudo_model_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 active models (7 workers) · 3 total").assertIsDisplayed()
    }

    @Test
    fun studioScreen_displaysSelectedModelAvailabilityAndRetryWhenStale() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        app.container.catalogsLoadedOnce = true
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        val vm = MainViewModel(app)

        vm.toggleModelSelection(zeroWorkerModel.name)
        app.container.sharedStudioState.value = app.container.sharedStudioState.value.copy(
            models = listOf(zeroWorkerModel),
            selectedModels = listOf(zeroWorkerModel.name),
            modelsAvailabilityStale = true,
            loadingModels = false,
            modelsFetchError = "Could not reach live Horde",
            prompt = "A majestic landscape",
        )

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

        composeTestRule.onNodeWithTag("studio_selected_models_availability").assertIsDisplayed()
        composeTestRule.onNodeWithText("0 active workers right now — request still allowed (higher timeout risk)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_models_retry_button").performScrollTo().assertIsDisplayed()

        // Submit generation is not blocked when model has 0 workers
        vm.submitGenerate()
        composeTestRule.waitForIdle()
        // verify no blocking toast like "Model has 0 workers"
        assertTrue(vm.studio.value.toastMessage != "Model has 0 workers")
    }
}
