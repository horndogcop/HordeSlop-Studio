package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkerInspectionPolishTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun parseBridgeAgent_handlesThreePartsUrlsTwoPartsAndBlank() {
        val full = parseBridgeAgent("AI Horde Worker:5.2.1:https://github.com/Haidra-Org/horde-worker-reGen")
        assertEquals("AI Horde Worker v5.2.1", full.primary)
        assertEquals("https://github.com/Haidra-Org/horde-worker-reGen", full.extra)

        val prefixedVersion = parseBridgeAgent("CustomBridge:v1.0.0:https://example.com")
        assertEquals("CustomBridge v1.0.0", prefixedVersion.primary)
        assertEquals("https://example.com", prefixedVersion.extra)

        val twoPart = parseBridgeAgent("MinimalBridge:2.4")
        assertEquals("MinimalBridge v2.4", twoPart.primary)
        assertNull(twoPart.extra)

        val blank = parseBridgeAgent("   ")
        assertEquals("Unknown", blank.primary)
        assertNull(blank.extra)
    }

    @Test
    fun workerCapabilityPills_mapsHumanReadableLabelsAndOmitsNulls() {
        val worker = HordeWorker(
            id = "w-caps",
            name = "Caps Worker",
            img2img = true,
            painting = false,
            postProcessing = true,
            lora = true,
            controlnet = false,
            extendedControlnet = null,
            sdxlControlnet = true,
            acceptsChatJobs = true,
            acceptsPromptJobs = false,
        )
        val pills = workerCapabilityPills(worker)
        assertEquals(
            listOf(
                "Image-to-Image" to true,
                "Inpainting" to false,
                "Post-Processing" to true,
                "LoRA" to true,
                "ControlNet" to false,
                "SDXL ControlNet" to true,
                "Chat Generation" to true,
                "Prompt Enhancement" to false,
            ),
            pills,
        )
    }

    @Test
    fun filterWorkerModels_filtersCaseInsensitively() {
        val models = listOf("Juggernaut XL", "Deliberate", "Pony Diffusion V6 XL")
        assertEquals(models, filterWorkerModels(models, "  "))
        assertEquals(listOf("Juggernaut XL", "Pony Diffusion V6 XL"), filterWorkerModels(models, "xl"))
        assertEquals(emptyList<String>(), filterWorkerModels(models, "nonexistent"))
    }

    @Test
    fun workerInspectionSubView_rendersHumanCapabilitiesAdaptiveBridgeCollapsibleSectionsAndSearch() {
        val worker = HordeWorker(
            id = "w-inspect-1",
            name = "Inspect Worker",
            owner = "tester#1234",
            bridgeAgent = "AI Horde Worker:5.2.1:https://github.com/Haidra-Org/horde-worker-reGen",
            online = true,
            img2img = true,
            painting = true,
            lora = false,
            models = listOf("Juggernaut XL", "Deliberate", "Pony Diffusion V6 XL"),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 800.dp)) {
                    WorkerInspectionSubView(
                        worker = worker,
                        toastMessage = null,
                        onDismissToast = {},
                        onBack = {},
                        onRefresh = {},
                        onEdit = {},
                        onToggleMaintenance = {},
                        onDelete = {},
                        onPostMessage = { _, _ -> },
                        onDeleteMessage = {},
                        onCopyText = { _, _ -> },
                    )
                }
            }
        }

        // Tabular metadata & human-readable capabilities
        composeTestRule.onNodeWithTag("worker_metadata_table").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_capabilities_section").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Image-to-Image: Yes").assertIsDisplayed()
        composeTestRule.onNodeWithText("Inpainting: Yes").assertIsDisplayed()
        composeTestRule.onNodeWithText("LoRA: No").assertIsDisplayed()
        composeTestRule.onNodeWithText("img2img=true").assertDoesNotExist()

        // Adaptive bridge agent hides extra URL initially on narrow viewport and reveals on tap
        composeTestRule.onNodeWithTag("worker_bridge_agent_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_bridge_agent_extra", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_bridge_agent_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_bridge_agent_extra", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

        // Performance section starts expanded and collapses cleanly
        composeTestRule.onNodeWithTag("worker_performance_content").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_performance_header").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("worker_performance_content").assertDoesNotExist()

        // Loaded models search filters and clears
        composeTestRule.onNodeWithTag("worker_loaded_models_search").performScrollTo().performTextInput("Pony")
        composeTestRule.onNodeWithTag("worker_loaded_model_Pony Diffusion V6 XL").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_loaded_model_Deliberate").assertDoesNotExist()

        composeTestRule.onNodeWithTag("worker_loaded_models_search_clear").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("worker_loaded_model_Deliberate").performScrollTo().assertIsDisplayed()

        // Collapsing Loaded Models hides search and items
        composeTestRule.onNodeWithTag("worker_loaded_models_header").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("worker_loaded_models_search").assertDoesNotExist()
    }
}
