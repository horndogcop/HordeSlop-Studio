package net.hordeslop.studio.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.ImageMetadataExtractor
import net.hordeslop.studio.ui.screens.ImageMetadataViewerModal
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h5000dp-mdpi")
class ImageMetadataViewerModalUiTest {
    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

    @Test
    fun parametersSectionIsCollapsedToPromptByDefaultAndExpandsHumanReadableStyleLorasAndAllParams() {
        val hordeJson = """
            {
              "generator": "HordeSlop Studio",
              "prompt": "sunlit temple, dramatic lighting ### blurry, bad hands",
              "style": "cinematic-v2",
              "studio_style": {
                "id": "cinematic-v2",
                "name": "Cinematic Lighting",
                "raw_prompt": "sunlit temple"
              },
              "models": ["Juggernaut XL"],
              "nsfw": true,
              "censor_nsfw": false,
              "params": {
                "n": 2,
                "steps": 30,
                "cfg_scale": 6.5,
                "clip_skip": 2,
                "sampler_name": "k_dpmpp_2m",
                "scheduler": "karras",
                "width": 832,
                "height": 1216,
                "seed": "555444",
                "hires_fix": true,
                "post_processing": ["GFPGAN"],
                "loras": [
                  {
                    "name": "9901",
                    "is_version": true,
                    "model": 0.85,
                    "clip": 0.75,
                    "inject_trigger": "temple_glow"
                  }
                ],
                "tis": [
                  {
                    "name": "7701",
                    "strength": 1.0,
                    "inject_ti": "negprompt"
                  }
                ]
              }
            }
        """.trimIndent()
        val metadata = ImageMetadataExtractor.interpretFields("WebP", mapOf("UserComment" to hordeJson))
        val copiedSummaries = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                ImageMetadataViewerModal(
                    uri = null,
                    metadata = metadata,
                    isLoading = false,
                    onUseInStudio = {},
                    onImportToGallery = { _, _ -> },
                    onCopyText = { label, text ->
                        if (label == "Metadata Summary") copiedSummaries += text
                    },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default collapsed state: Prompt & collapsed Parameters header shown; parameter details hidden
        composeTestRule.onNodeWithText("sunlit temple, dramatic lighting").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_metadata_parameters_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithText("Expand").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cinematic Lighting (ID: cinematic-v2)").assertDoesNotExist()
        composeTestRule.onNodeWithText("9901", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("555444").assertDoesNotExist()
        composeTestRule.onNodeWithText("GFPGAN").assertDoesNotExist()

        // Expand Parameters -> displays style, LoRAs, TIs, and all sent parameters cleanly without JSON
        composeTestRule.onNodeWithTag("gallery_metadata_parameters_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Collapse").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cinematic Lighting (ID: cinematic-v2)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Juggernaut XL").assertIsDisplayed()
        composeTestRule.onNodeWithText("832 × 1216").assertIsDisplayed()
        composeTestRule.onNodeWithText("555444").assertIsDisplayed()
        composeTestRule.onNodeWithText("GFPGAN").assertIsDisplayed()
        composeTestRule.onNodeWithText("9901 — Model 0.85, CLIP 0.75 · Version ID · Trigger: temple_glow", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("7701 — Strength 1 · Inject: Negative Prompt", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("\"loras\"", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("{\"name\"", substring = true).assertDoesNotExist()

        // Copy summary also formats human-readable parameters without raw JSON
        composeTestRule.onNodeWithTag("gallery_metadata_copy_summary_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, copiedSummaries.size)
        val summary = copiedSummaries.single()
        assertTrue(summary.contains("Style: Cinematic Lighting (ID: cinematic-v2)"))
        assertTrue(summary.contains("9901 — Model 0.85, CLIP 0.75"))
        assertFalse(summary.contains("{"))
        assertFalse(summary.contains("["))
    }

    @Test
    fun galleryParametersCollapsedStateFollowsViewModelDefaultAndToggle() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        val vm = MainViewModel(app)
        assertFalse(vm.collapsibleSections.value.galleryParametersExpanded)

        val metadata = ImageMetadataExtractor.interpretFields(
            "WebP",
            mapOf("UserComment" to """{"prompt":"minimal cat","models":["Deliberate"],"params":{"steps":20}}"""),
        )
        composeTestRule.setContent {
            val sections by vm.collapsibleSections.collectAsStateWithLifecycle()
            HordecraftTheme {
                ImageMetadataViewerModal(
                    uri = null,
                    metadata = metadata,
                    isLoading = false,
                    parametersExpanded = sections.galleryParametersExpanded,
                    onToggleParametersExpanded = {
                        vm.updateCollapsibleSections {
                            it.copy(galleryParametersExpanded = !it.galleryParametersExpanded)
                        }
                    },
                    onUseInStudio = {},
                    onImportToGallery = { _, _ -> },
                    onCopyText = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Deliberate").assertDoesNotExist()

        composeTestRule.onNodeWithTag("gallery_metadata_parameters_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.collapsibleSections.value.galleryParametersExpanded)
        composeTestRule.onNodeWithText("Deliberate").assertIsDisplayed()
    }
}
