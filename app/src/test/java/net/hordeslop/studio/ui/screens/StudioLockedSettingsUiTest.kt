package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class StudioLockedSettingsUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.updateCollapsibleSections {
            CollapsibleSectionsState(
                studioModelsCollapsed = false,
                studioSamplingCollapsed = false,
                studioAdvancedCollapsed = false,
                studioPostProcessingCollapsed = false,
                studioHordeSettingsCollapsed = false,
            )
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun hardLockedFieldsRelocateBelowHordeSettingsAndRestoreWhenCleared() {
        val vm = MainViewModel(app)
        val ponyModel = HordeModel(name = "Pony Diffusion V6 XL", baseline = "pony", workers = 8)
        val lockedStyle = HordeStyle(
            id = "locked_demo",
            name = "Strict Studio Style",
            source = "API",
            model = ponyModel.name,
            steps = 28,
            cfg = 6.5f,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            clipSkip = 2,
            width = 768,
            height = 1024,
            lockedFields = setOf(
                StyleFieldLock.MODEL,
                StyleFieldLock.WIDTH,
                StyleFieldLock.HEIGHT,
                StyleFieldLock.STEPS,
                StyleFieldLock.CFG,
                StyleFieldLock.CLIP_SKIP,
                StyleFieldLock.SAMPLER,
                StyleFieldLock.SCHEDULER,
            ),
        )
        var styleActive by mutableStateOf(false)

        composeTestRule.setContent {
            val studio by vm.studio.collectAsStateWithLifecycle()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val history by vm.history.collectAsStateWithLifecycle()
            val jobs by vm.studioJobs.collectAsStateWithLifecycle()
            val displayStudio = if (styleActive) {
                studio.copy(
                    models = listOf(ponyModel),
                    selectedModels = listOf(ponyModel.name),
                    styles = studio.styles + lockedStyle,
                    selectedStyleId = lockedStyle.id,
                    selectedStyleIds = listOf(lockedStyle.id),
                    steps = 28,
                    cfg = 6.5f,
                    sampler = "k_dpmpp_2m",
                    scheduler = "karras",
                    clipSkip = 2,
                    manualWidth = 768,
                    manualHeight = 1024,
                )
            } else {
                studio.copy(
                    models = listOf(ponyModel),
                    selectedModels = listOf(ponyModel.name),
                    selectedStyleId = "none",
                    selectedStyleIds = listOf("none"),
                )
            }
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = displayStudio,
                    settings = settings,
                    history = history,
                    jobs = jobs,
                )
            }
        }
        shadowOf(Looper.getMainLooper()).idle()

        // No hard-locked fields -> Locked Settings section is omitted and pickers are editable
        composeTestRule.onAllNodesWithTag("studio_section_locked_settings").assertCountEquals(0)
        composeTestRule.onNodeWithTag("studio_models_picker_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_size_picker_button").assertIsDisplayed()

        // Activate style with hard-locked fields
        styleActive = true
        shadowOf(Looper.getMainLooper()).idle()

        // Locked controls are removed from editable sections
        composeTestRule.onAllNodesWithTag("studio_models_picker_button").assertCountEquals(0)
        composeTestRule.onAllNodesWithTag("studio_size_picker_button").assertCountEquals(0)
        composeTestRule.onAllNodesWithTag("studio_wide_sampler_pair_row").assertCountEquals(0)

        // Read-only Locked Settings section appears below Horde Settings with all locked entries
        composeTestRule.onNodeWithTag("studio_section_locked_settings").performScrollTo().assertIsDisplayed()
        for (key in listOf("model", "size", "steps", "cfg", "clip_skip", "sampler", "scheduler")) {
            composeTestRule.onNodeWithTag("studio_locked_field_$key").performScrollTo().assertIsDisplayed()
        }
        composeTestRule.onNode(
            hasText("Style: Strict Studio Style") and hasAnyAncestor(hasTestTag("studio_locked_field_steps")),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        // Header toggles collapsed state cleanly
        composeTestRule.onNodeWithTag("studio_header_locked_settings").performScrollTo().performClick()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.onAllNodesWithTag("studio_locked_field_steps").assertCountEquals(0)

        // Clear locked style -> section disappears and editable controls return
        styleActive = false
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.onAllNodesWithTag("studio_section_locked_settings").assertCountEquals(0)
        composeTestRule.onNodeWithTag("studio_models_picker_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_size_picker_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_wide_sampler_pair_row").performScrollTo().assertIsDisplayed()
    }
}
