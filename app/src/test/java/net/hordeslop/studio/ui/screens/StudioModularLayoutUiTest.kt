package net.hordeslop.studio.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Looper
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.PromptExpandMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.components.HordeModeScaffold
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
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
class StudioModularLayoutUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.updateCollapsibleSections {
            CollapsibleSectionsState(
                studioAdvancedCollapsed = false,
                studioPostProcessingCollapsed = false,
            )
        }
        app.container.settingsStore.setPromptExpandMode(PromptExpandMode.WHEN_FOCUSED)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun topBarShowsImageGenerationWhileNavLabelRemainsImage() {
        composeTestRule.setContent {
            HordecraftTheme {
                HordeModeScaffold(
                    currentDestination = ActivityDestination.IMAGE_GEN,
                    settings = AppSettings(),
                    userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                    activeJobs = emptyList(),
                    queuePaused = false,
                    onDismissOnboarding = {},
                ) {
                    Text("Studio body")
                }
            }
        }

        composeTestRule.onNodeWithText("Image Generation").assertIsDisplayed()
        composeTestRule.onNodeWithText("Image").assertIsDisplayed()
    }

    @Test
    fun wideScreenLayoutPairsPickersSamplerAndPostProcessingAndRemovesCurlButton() {
        val vm = MainViewModel(app)
        var usePony by mutableStateOf(false)
        val ponyModel = HordeModel(name = "Pony Diffusion V6 XL", baseline = "pony", workers = 10)
        composeTestRule.setContent {
            val studio by vm.studio.collectAsStateWithLifecycle()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val history by vm.history.collectAsStateWithLifecycle()
            val jobs by vm.studioJobs.collectAsStateWithLifecycle()
            val displayStudio = if (usePony) {
                studio.copy(
                    models = listOf(ponyModel),
                    selectedModels = listOf(ponyModel.name),
                )
            } else {
                studio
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

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            !vm.collapsibleSections.value.studioPostProcessingCollapsed
        }

        composeTestRule.onNodeWithTag("studio_wide_pickers_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_wide_sampler_pair_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_wide_post_processing_row").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_wide_post_processing_face_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_wide_post_processing_upscale_row").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Face Fixer") and hasAnyAncestor(hasTestTag("studio_wide_post_processing_face_row")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Face Fixer Strength") and hasAnyAncestor(hasTestTag("studio_wide_post_processing_face_row")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Upscaler") and hasAnyAncestor(hasTestTag("studio_wide_post_processing_upscale_row")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Strip Background") and hasAnyAncestor(hasTestTag("studio_wide_post_processing_upscale_row")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Copy API request as curl").assertCountEquals(0)

        // Pony baseline swaps Clip Skip beside Sampler inside studio_wide_sampler_pair_row
        usePony = true
        shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.onNode(
            hasText("Clip Skip") and hasAnyAncestor(hasTestTag("studio_wide_sampler_pair_row")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun inspectJsonModalSplitsCloseIntoCancelApplyAndSyncsEdits() {
        val vm = MainViewModel(app)
        composeTestRule.setContent {
            val studio by vm.studio.collectAsStateWithLifecycle()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val history by vm.history.collectAsStateWithLifecycle()
            val jobs by vm.studioJobs.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studio,
                    settings = settings,
                    history = history,
                    jobs = jobs,
                )
            }
        }
        shadowOf(Looper.getMainLooper()).idle()

        // Cycle tri-state expand toggle inside positive prompt box
        composeTestRule.onNodeWithTag("studio_prompt_expand_mode_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            vm.settings.value.promptExpandMode == PromptExpandMode.ALWAYS && vm.settings.value.promptExpandTipShown
        }
        assertEquals(PromptExpandMode.ALWAYS, vm.settings.value.promptExpandMode)
        assertTrue(vm.settings.value.promptExpandTipShown)

        // Open Request JSON inspect modal from GenerateActionBar
        composeTestRule.onNodeWithTag("studio_view_json_button").performClick()
        shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.onNodeWithTag("raw_request_review_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("raw_json_close_button").assertIsDisplayed()

        // Edit JSON and verify Close splits into Cancel + Apply
        composeTestRule.onNodeWithTag("raw_json_editor_input").performTextReplacement(
            """{
              "prompt": "neon alleyway ### ugly, blurry",
              "models": ["Juggernaut XL"],
              "nsfw": false,
              "params": {
                "steps": 40,
                "width": 768,
                "height": 1024,
                "scheduler": "simple"
              }
            }""",
        )
        shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.onNodeWithTag("raw_json_cancel_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("raw_json_apply_button").assertIsDisplayed().performClick()
        shadowOf(Looper.getMainLooper()).idle()

        val updated = vm.studio.value
        assertEquals("neon alleyway", updated.prompt)
        assertEquals("ugly, blurry", updated.negativePrompt)
        assertEquals(40, updated.steps)
        assertEquals(768, updated.manualWidth)
        assertEquals(1024, updated.manualHeight)
        assertEquals("simple", updated.scheduler)
        assertTrue("cfg_scale" in updated.omittedRequestFields)
        composeTestRule.onNodeWithTag("studio_prompt_input").assertTextContains("neon alleyway")
        composeTestRule.onNodeWithTag("studio_negative_prompt_input").assertTextContains("ugly, blurry")
    }

    @Test
    fun negativePromptUsesInlineActionsAndAutoGrowingExpandModes() {
        val vm = MainViewModel(app)
        composeTestRule.setContent {
            val studio by vm.studio.collectAsStateWithLifecycle()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val history by vm.history.collectAsStateWithLifecycle()
            val jobs by vm.studioJobs.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studio,
                    settings = settings,
                    history = history,
                    jobs = jobs,
                )
            }
        }
        shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.onNodeWithTag("studio_negative_prompt_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_negative_prompt_inline_actions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_negative_prompt_expand_mode_button").assertIsDisplayed()

        // Inline action strip sits directly below the negative prompt text area inside the bordered box
        val negBounds = composeTestRule.onNodeWithTag("studio_negative_prompt_input").fetchSemanticsNode().boundsInRoot
        val actionsBounds = composeTestRule.onNodeWithTag("studio_negative_prompt_inline_actions").fetchSemanticsNode().boundsInRoot
        assertTrue(actionsBounds.top >= negBounds.bottom - 1f)

        // Populate 6 lines and verify ALWAYS expand height exceeds NEVER collapsed height
        val multiLineNeg = "line1\nline2\nline3\nline4\nline5\nline6"
        vm.updateNegativePrompt(multiLineNeg)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(PromptExpandMode.WHEN_FOCUSED, vm.settings.value.promptExpandMode)

        // Focus the real input and verify WHEN_FOCUSED grows beyond its collapsed three-line limit.
        val whenFocusedCollapsedHeight = composeTestRule.onNodeWithTag("studio_negative_prompt_input")
            .fetchSemanticsNode().boundsInRoot.height
        composeTestRule.onNodeWithTag("studio_negative_prompt_input")
            .performClick()
            .assertIsFocused()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.onNodeWithTag("studio_negative_prompt_input")
                .fetchSemanticsNode().boundsInRoot.height > whenFocusedCollapsedHeight
        }
        val whenFocusedExpandedHeight = composeTestRule.onNodeWithTag("studio_negative_prompt_input")
            .fetchSemanticsNode().boundsInRoot.height
        assertTrue(
            "Expected focus to expand negative prompt ($whenFocusedExpandedHeight) > collapsed ($whenFocusedCollapsedHeight)",
            whenFocusedExpandedHeight > whenFocusedCollapsedHeight,
        )

        // WHEN_FOCUSED -> ALWAYS
        composeTestRule.onNodeWithTag("studio_negative_prompt_expand_mode_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            vm.settings.value.promptExpandMode == PromptExpandMode.ALWAYS && vm.settings.value.promptExpandTipShown
        }
        val expandedHeight = composeTestRule.onNodeWithTag("studio_negative_prompt_input").fetchSemanticsNode().boundsInRoot.height

        // ALWAYS -> NEVER
        composeTestRule.onNodeWithTag("studio_negative_prompt_expand_mode_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            vm.settings.value.promptExpandMode == PromptExpandMode.NEVER
        }
        val collapsedHeight = composeTestRule.onNodeWithTag("studio_negative_prompt_input").fetchSemanticsNode().boundsInRoot.height
        assertTrue("Expected expanded negative prompt ($expandedHeight) > collapsed ($collapsedHeight)", expandedHeight > collapsedHeight)

        // Verify Copy, Clear, Paste inline actions
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("init", ""))
        composeTestRule.onNodeWithTag("studio_negative_prompt_copy_button").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(multiLineNeg, clipboard.primaryClip?.getItemAt(0)?.text?.toString())

        composeTestRule.onNodeWithTag("studio_negative_prompt_clear_button").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("", vm.studio.value.negativePrompt)

        clipboard.setPrimaryClip(ClipData.newPlainText("pasted", "blurry, deformed"))
        composeTestRule.onNodeWithTag("studio_negative_prompt_paste_button").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("blurry, deformed", vm.studio.value.negativePrompt)
    }

    @Test
    fun sectionsUsePaddedCardContainersAndPreserveCollapsedSummaryTextAndIcons() {
        runBlocking {
            app.container.updateCollapsibleSections {
                CollapsibleSectionsState(
                    studioPromptCollapsed = false,
                    studioModelsCollapsed = false,
                    studioSamplingCollapsed = false,
                    studioAdvancedCollapsed = true,
                    studioPostProcessingCollapsed = true,
                    studioHordeSettingsCollapsed = true,
                    studioLorasCollapsed = true,
                )
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        val vm = MainViewModel(app)

        var expectedOuterPadPx = 0f
        var expectedCardGapPx = 0f
        composeTestRule.setContent {
            val density = LocalDensity.current
            expectedOuterPadPx = with(density) { 10.dp.toPx() }
            expectedCardGapPx = with(density) { 8.dp.toPx() }
            val studio by vm.studio.collectAsStateWithLifecycle()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val history by vm.history.collectAsStateWithLifecycle()
            val jobs by vm.studioJobs.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studio.copy(
                        faceFixer = "GFPGAN",
                        faceFixerStrength = 0.6f,
                        trustedWorkers = true,
                        loras = listOf(
                            AttachedLora(
                                id = "123",
                                modelId = 123L,
                                name = "Detailer",
                                versionName = "v1",
                                modelVersionId = 456L,
                                strengthModel = 0.8f,
                                strengthClip = 0.8f,
                            ),
                        ),
                    ),
                    settings = settings,
                    history = history,
                    jobs = jobs,
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            vm.collapsibleSections.value.studioPostProcessingCollapsed &&
                vm.collapsibleSections.value.studioHordeSettingsCollapsed &&
                vm.collapsibleSections.value.studioLorasCollapsed
        }

        val promptCardBounds = composeTestRule.onNodeWithTag("studio_section_prompt").fetchSemanticsNode().boundsInRoot
        val modelsCardBounds = composeTestRule.onNodeWithTag("studio_section_models").fetchSemanticsNode().boundsInRoot
        val samplingCardBounds = composeTestRule.onNodeWithTag("studio_section_sampling").fetchSemanticsNode().boundsInRoot
        val promptHeaderBounds = composeTestRule.onNodeWithTag("studio_header_prompt").fetchSemanticsNode().boundsInRoot

        assertTrue("Prompt card should keep outer 10dp left inset (${promptCardBounds.left})", promptCardBounds.left >= expectedOuterPadPx - 1f)
        assertTrue("Prompt header should keep inner 10dp card padding", promptHeaderBounds.left >= promptCardBounds.left + expectedOuterPadPx - 1f)
        assertTrue("Models card should be separated from Prompt card by ~8dp gap", modelsCardBounds.top >= promptCardBounds.bottom + expectedCardGapPx - 1f)
        assertTrue("Sampling card should be separated from Models card by ~8dp gap", samplingCardBounds.top >= modelsCardBounds.bottom + expectedCardGapPx - 1f)

        // Collapsed summary indicators (text + icon accessibility) remain intact inside card containers
        composeTestRule.onNodeWithTag("studio_header_post_processing_summary", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("GFP 0.6", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_header_horde_settings_summary", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Trusted", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_section_loras").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("LoRAs & Embeddings (1/5 · 0/5)", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("studio_header_post_processing_summary", useUnmergedTree = true).assertCountEquals(1)
        composeTestRule.onNodeWithContentDescription("Collapse Prompt", useUnmergedTree = true).assertIsDisplayed()
    }
}
