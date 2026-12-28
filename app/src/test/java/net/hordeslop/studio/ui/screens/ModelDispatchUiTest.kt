package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.ModelSelectionDispatchMode
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.UserModelPreset
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class ModelDispatchUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    private val ponyModel = HordeModel(
        name = "Pony Diffusion V6 XL",
        baseline = "pony",
        workers = 10,
        defaultSteps = 28,
        defaultSampler = "k_euler_a",
        defaultScheduler = "karras",
        defaultClipSkip = 2,
    )

    private val sdxlModel = HordeModel(
        name = "Juggernaut XL",
        baseline = "stable_diffusion_xl",
        workers = 12,
        defaultSteps = 30,
        defaultSampler = "k_dpmpp_2m",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
    )

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.settingsStore.setModelSelectionDispatchMode(ModelSelectionDispatchMode.HORDE_CHOSEN)
        app.container.settingsStore.deleteCategoryPreset(ModelBaselineKind.PONY)
        app.container.settingsStore.deleteModelPreset(ponyModel.name)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun viewModelResetsManualOverridesOnModelOrStyleSwitchAndAppliesSavedPreset() = runBlocking {
        val vm = MainViewModel(app)
        shadowOf(Looper.getMainLooper()).idle()

        // Manual edit sets dirty flag
        vm.updateSteps(42)
        assertTrue(vm.studio.value.hasManualGenerationOverrides)

        // Switching model clears manual overrides flag
        vm.toggleModelSelection("Juggernaut XL")
        assertFalse(vm.studio.value.hasManualGenerationOverrides)

        // Editing CFG marks overrides dirty again, and style change clears it
        vm.updateCfg(8.5f)
        assertTrue(vm.studio.value.hasManualGenerationOverrides)
        vm.selectStyle(HordeStyle(id = "style_1", name = "Cinematic", source = "Custom"))
        assertFalse(vm.studio.value.hasManualGenerationOverrides)

        // Saved category preset is honored by applyPrimaryModelDefaults
        app.container.settingsStore.upsertCategoryPreset(
            ModelBaselineKind.PONY,
            UserModelPreset(
                steps = 37,
                cfg = 5.5f,
                sampler = "k_dpmpp_sde",
                scheduler = "karras",
                clipSkip = 2,
                width = 832,
                height = 1216,
            ),
        )
        withTimeout(3_000L) {
            vm.settings.first { it.categoryPresets.containsKey(ModelBaselineKind.PONY) }
        }
        shadowOf(Looper.getMainLooper()).idle()
        vm.applyPrimaryModelDefaults(ponyModel)
        assertEquals(37, vm.studio.value.steps)
        assertEquals(5.5f, vm.studio.value.cfg, 0.001f)
        assertEquals(832, vm.studio.value.manualWidth)
        assertEquals(1216, vm.studio.value.manualHeight)
        assertFalse(vm.studio.value.hasManualGenerationOverrides)
    }

    @Test
    fun modelPickerShowsAppChosenHintAndPresetBadges() {
        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(ponyModel, sdxlModel),
                    selectedModels = listOf(ponyModel.name, sdxlModel.name),
                    multiModelEnabled = true,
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
                    modelPresets = mapOf(
                        ponyModel.name to UserModelPreset(
                            steps = 35,
                            cfg = 6.0f,
                            sampler = "k_euler_a",
                            scheduler = "karras",
                            clipSkip = 2,
                        ),
                    ),
                    categoryPresets = mapOf(
                        ModelBaselineKind.STANDARD_SDXL to UserModelPreset(
                            steps = 25,
                            cfg = 7.0f,
                            sampler = "k_dpmpp_2m",
                            scheduler = "normal",
                            clipSkip = 1,
                        ),
                    ),
                    modelSelectionDispatchMode = ModelSelectionDispatchMode.APP_CHOSEN,
                )
            }
        }

        composeTestRule.onNodeWithTag("multi_model_app_chosen_hint").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_preset_badge_${ponyModel.name}", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_preset_badge_${sdxlModel.name}", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
