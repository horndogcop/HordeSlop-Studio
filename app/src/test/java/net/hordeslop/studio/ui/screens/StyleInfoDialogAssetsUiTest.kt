package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import net.hordeslop.studio.data.remote.StylesRepositoryNames
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.HordeStyleLoraParam
import net.hordeslop.studio.domain.HordeStyleTiParam
import net.hordeslop.studio.domain.TiInjectMode
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class StyleInfoDialogAssetsUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun styleInfoDialogRendersRawTemplateVerbatimAsSingleTemplateRow() {
        val style = HordeStyle(
            id = "raw-first",
            name = "Raw First",
            source = "Styles API",
            promptTemplate = "{p}, split positive",
            negativeTemplate = "{np}, split negative",
            rawPromptTemplate = "{p}, full raw###{np}, raw negative",
            inApi = true,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                StyleInfoDialog(style = style, onDismiss = {})
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Prompt Template").assertIsDisplayed()
        composeTestRule.onNodeWithText("{p}, full raw###{np}, raw negative").assertIsDisplayed()
        composeTestRule.onNodeWithText("Negative Prompt Template").assertDoesNotExist()
        composeTestRule.onNodeWithText("Raw Prompt Template").assertDoesNotExist()
        composeTestRule.onNodeWithText("{p}, split positive").assertDoesNotExist()
    }

    @Test
    fun styleInfoDialogFallsBackToPromptTemplateAndHidesWhenBothBlank() {
        var activeStyle by mutableStateOf(
            HordeStyle(
                id = "fallback",
                name = "Fallback Style",
                source = "Styles API",
                promptTemplate = "{p}, fallback only",
                negativeTemplate = "{np}, ignored split",
                rawPromptTemplate = "   ",
                inApi = true,
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                StyleInfoDialog(style = activeStyle, onDismiss = {})
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Prompt Template").assertIsDisplayed()
        composeTestRule.onNodeWithText("{p}, fallback only").assertIsDisplayed()
        composeTestRule.onNodeWithText("Negative Prompt Template").assertDoesNotExist()
        composeTestRule.onNodeWithText("Raw Prompt Template").assertDoesNotExist()

        composeTestRule.runOnIdle {
            activeStyle = activeStyle.copy(promptTemplate = " ", rawPromptTemplate = null)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Prompt Template").assertDoesNotExist()
    }

    @Test
    fun styleInfoDialogShowsResolvedAndUnresolvedAssetsAndOpensReadOnlyModalsWithoutMutation() {
        val knownLora = AttachedLora(
            id = "known_lora",
            modelId = 1001L,
            modelVersionId = 5001L,
            name = "Neon Glow",
            versionName = "v1.0",
            baseModel = "SDXL 1.0",
            trainedWords = listOf("neon_glow"),
            description = "Adds neon glow",
            versions = listOf(CivitaiVersion(id = 5001L, name = "v1.0", baseModel = "SDXL 1.0")),
        )
        val knownTi = AttachedTi(
            id = "known_ti",
            modelId = 2002L,
            modelVersionId = 8002L,
            name = "CleanHands",
            versionLabel = "v1",
            baseModel = "SD 1.5",
            description = "Fixes hands",
            injectTi = TiInjectMode.NEGPROMPT,
        )
        val style = HordeStyle(
            id = "asset-style",
            name = "Asset Style",
            source = "Styles API",
            steps = 30,
            creator = "creator#42",
            inApi = true,
            loras = listOf(
                HordeStyleLoraParam(name = "5001", isVersion = true, modelStrength = 0.8f, clipStrength = 0.6f),
                HordeStyleLoraParam(name = "name_only_lora", isVersion = false, modelStrength = 0.5f),
                HordeStyleLoraParam(name = "5001", isVersion = true, modelStrength = 0.4f),
            ),
            tis = listOf(
                HordeStyleTiParam(name = "2002", strength = 0.9f, injectTi = "negprompt"),
                HordeStyleTiParam(name = "0", strength = 1.0f),
            ),
        )

        var inspectedLora by mutableStateOf<AttachedLora?>(null)
        var inspectedTi by mutableStateOf<AttachedTi?>(null)
        var creatorClicked: String? = null

        composeTestRule.setContent {
            HordecraftTheme {
                StyleInfoDialog(
                    style = style,
                    onDismiss = {},
                    onInspectCreator = { creatorClicked = it },
                    attachedLoras = listOf(knownLora),
                    catalogTis = listOf(knownTi),
                    onInspectLora = { inspectedLora = it },
                    onInspectTi = { inspectedTi = it },
                )
                StyleAssetInspectionHost(
                    inspectedLora = inspectedLora,
                    inspectedTi = inspectedTi,
                    onUpdateLora = { inspectedLora = it },
                    onUpdateTi = { inspectedTi = it },
                    onDismissLora = { inspectedLora = null },
                    onDismissTi = { inspectedTi = null },
                    selectedModels = listOf("Deliberate"),
                    initialPreviewDisplayMode = GalleryNsfwDisplayMode.SHOW_ALL,
                    civitaiLinkPreference = CivitaiLinkOpenPreference.BROWSER,
                    onSetCivitaiLinkPreference = {},
                    onHydrateLora = { it },
                    onHydrateTi = { it },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Scalar params remain alongside LoRAs and TIs
        composeTestRule.onNodeWithText("Style Parameters").assertIsDisplayed()
        composeTestRule.onNodeWithText("Steps: 30").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_lora_item_0").performScrollTo().assertHasClickAction()
        composeTestRule.onNodeWithTag("style_lora_item_1").performScrollTo().assertHasNoClickAction()
        // Duplicate resolved LoRA preserved at index 2
        composeTestRule.onNodeWithTag("style_lora_item_2").performScrollTo().assertHasClickAction()
        composeTestRule.onNodeWithTag("style_ti_item_0").performScrollTo().assertHasClickAction()
        composeTestRule.onNodeWithTag("style_ti_item_1").performScrollTo().assertHasNoClickAction()

        // Creator lookup stays intact
        composeTestRule.onNodeWithTag("style_creator_lookup_button").performScrollTo().performClick()
        assertEquals("creator#42", creatorClicked)

        // Open LoRA in read-only mode
        composeTestRule.onNodeWithTag("style_lora_item_0").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertNotNull(inspectedLora)
        composeTestRule.onNodeWithTag("lora_detail_close_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lora_detail_confirm_button").assertDoesNotExist()
        composeTestRule.onNodeWithText("Trigger Words").assertIsDisplayed()
        composeTestRule.onNodeWithText("neon_glow").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lora_detail_close_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(inspectedLora == null)

        // Open TI in read-only mode
        composeTestRule.onNodeWithTag("style_ti_item_0").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertNotNull(inspectedTi)
        composeTestRule.onNodeWithTag("ti_detail_close_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ti_detail_confirm_button").assertDoesNotExist()
        composeTestRule.onNodeWithText("Injection").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ti_detail_close_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(inspectedTi == null)
    }

    @Test
    fun styleInfoDialogRepositorySubtitleDisambiguatesOnlyMultipleConfiguredRepos() {
        val repoA = "https://example.com/team-a/styles.json"
        val repoB = "https://example.com/team-b/styles.json"
        val aliases = mapOf(
            repoA to "Team Alpha",
            repoB to "Team Beta",
        )
        val secondaryStyle = HordeStyle(
            id = "repo_b::styled",
            name = "Styled B",
            source = "Styles repo",
            inRepo = true,
            repositoryUrl = repoB,
        )

        val singleRepoLabel = StylesRepositoryNames.labelForStyle(secondaryStyle, listOf(repoB), aliases)
        val multiRepoLabel = StylesRepositoryNames.labelForStyle(secondaryStyle, listOf(repoA, repoB), aliases)
        var shownLabel by mutableStateOf(singleRepoLabel)

        composeTestRule.setContent {
            HordecraftTheme {
                StyleInfoDialog(
                    style = secondaryStyle,
                    repositoryName = shownLabel,
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Source").assertDoesNotExist()
        composeTestRule.onNodeWithText("Repository").assertDoesNotExist()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("style_info_dialog")) and hasTextExactly("Team Beta"),
        ).assertDoesNotExist()

        composeTestRule.runOnIdle { shownLabel = multiRepoLabel }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("style_info_dialog")) and hasTextExactly("Team Beta"),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Source").assertDoesNotExist()
        composeTestRule.onNodeWithText("Styles repo").assertDoesNotExist()
    }
}
