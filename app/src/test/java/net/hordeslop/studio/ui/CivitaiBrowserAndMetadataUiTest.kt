package net.hordeslop.studio.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AssetFavoriteEntity
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiImageMetadataParser
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CivitaiMetadataFetchResult
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.TriStateNsfwFilter
import net.hordeslop.studio.ui.screens.CivitaiLinkChooserDialog
import net.hordeslop.studio.ui.screens.CivitaiPreviewDetailDialog
import net.hordeslop.studio.ui.screens.CivitaiSearchDialog
import net.hordeslop.studio.ui.screens.CivitaiTabFilterState
import net.hordeslop.studio.ui.screens.LoraDetailDialog
import net.hordeslop.studio.ui.screens.LoraTriggerControls
import net.hordeslop.studio.ui.screens.PreviewDetailTarget
import net.hordeslop.studio.ui.screens.StudioScreen
import net.hordeslop.studio.ui.screens.TiDetailDialog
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
class CivitaiBrowserAndMetadataUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun hordeModel(name: String, baseline: String): HordeModel = HordeModel(
        name = name,
        baseline = baseline,
        workers = 1,
        queued = 0,
        etaSeconds = 10,
        defaultSteps = 20,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 10,
        suggestedMaxSteps = 40,
        suggestedMinCfg = 3f,
        suggestedMaxCfg = 10f,
        suggestedWidth = 512,
        suggestedHeight = 512,
    )

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun civitaiSearchDialogEnterSubmitsAndShowsNsfwSizeAndPreviewClick() {
        val searchCalls = mutableListOf<Triple<String, Boolean, TriStateNsfwFilter>>()
        var clickedPreview: PreviewDetailTarget? = null
        var clickedUrl: String? = null

        val loraItem = AttachedLora(
            id = "lora_10_100",
            modelId = 10L,
            name = "NeonStyle",
            versionName = "v1",
            modelVersionId = 100L,
            baseModel = "Flux.1 D",
            versions = listOf(
                CivitaiVersion(
                    id = 100L,
                    name = "v1",
                    baseModel = "Flux.1 D",
                    sizeKb = 102_400.0,
                    previews = listOf(CivitaiPreview(url = "https://img/v1.png", isMature = false, imageId = 777L)),
                ),
                CivitaiVersion(
                    id = 200L,
                    name = "v2",
                    baseModel = "Flux.1 D",
                    sizeKb = 512_000.0,
                    previews = listOf(CivitaiPreview(url = "https://img/v2.png", isMature = false)),
                ),
            ),
            previews = listOf(CivitaiPreview(url = "https://img/v1.png", isMature = false, imageId = 777L)),
        )

        composeTestRule.setContent {
            var filterState by remember { mutableStateOf(CivitaiTabFilterState()) }
            HordecraftTheme {
                CivitaiSearchDialog(
                    tab = "lora",
                    loras = listOf(loraItem),
                    tis = emptyList(),
                    favorites = emptyList(),
                    loading = false,
                    loraFilterState = filterState,
                    onLoraFilterStateChange = { filterState = it },
                    onSearchLoras = { q, all, _, nsfw -> searchCalls += Triple(q, all, nsfw) },
                    onSearchTis = { _, _, _, _ -> },
                    onSelectLora = {},
                    onSelectTi = {},
                    onOpenPreview = { clickedPreview = it },
                    onOpenCivitaiUrl = { clickedUrl = it },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Size: 100.0 MB – 500.0 MB").assertIsDisplayed()
        composeTestRule.onNodeWithText(">400 MB").assertIsDisplayed()

        composeTestRule.onNodeWithTag("civitai_search_input").performTextInput("neon")
        composeTestRule.onNodeWithTag("civitai_search_input").performKeyInput { pressKey(Key.Enter) }
        composeTestRule.waitForIdle()
        assertTrue(searchCalls.any { it.first == "neon" })

        composeTestRule.onNodeWithTag("civitai_nsfw_filter_sfw").performClick()
        composeTestRule.waitForIdle()
        assertEquals(TriStateNsfwFilter.SFW, searchCalls.last().third)

        composeTestRule.onNodeWithTag("civitai_open_lora_10").performClick()
        assertEquals("https://civitai.com/models/10?modelVersionId=100", clickedUrl)

        composeTestRule.onNodeWithTag("civitai_preview_thumb_10_0").performClick()
        assertEquals(777L, clickedPreview?.preview?.imageId)
    }

    @Test
    fun loraDetailDialogShowsVersionPickerOnlyWhenMultipleVersionsAndWarnsOversized() {
        val v1 = CivitaiVersion(
            id = 100L,
            name = "Normal",
            baseModel = "SDXL 1.0",
            sizeKb = 102_400.0,
            previews = listOf(CivitaiPreview(url = "https://img/normal.png", isMature = false)),
        )
        val v2 = CivitaiVersion(
            id = 200L,
            name = "Oversized",
            baseModel = "SDXL 1.0",
            sizeKb = 512_000.0,
            previews = listOf(CivitaiPreview(url = "https://img/huge.png", isMature = false)),
        )
        val singleVersionLora = AttachedLora(
            id = "single",
            modelId = 1L,
            name = "SingleVer",
            versionName = "Normal",
            modelVersionId = 100L,
            versions = listOf(v1),
            previews = v1.previews,
        )
        val multiVersionLora = singleVersionLora.copy(
            id = "multi",
            modelId = 2L,
            name = "MultiVer",
            versions = listOf(v1, v2),
        )

        var attached: AttachedLora? = null
        composeTestRule.setContent {
            var activeLora by remember { mutableStateOf(singleVersionLora) }
            HordecraftTheme {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.material3.TextButton(
                        onClick = { activeLora = multiVersionLora },
                    ) {
                        androidx.compose.material3.Text("Switch to multi")
                    }
                    LoraDetailDialog(
                        lora = activeLora,
                        selectedModels = emptyList(),
                        onAttachOrSave = { attached = it },
                        onInsertPrompt = {},
                        onInsertNegative = {},
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodesWithText("Switch version", substring = true).assertCountEquals(0)

        composeTestRule.onNodeWithText("Switch to multi").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lora_version_picker_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Oversized · v200 · 500.0 MB (>400 MB)").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("LoRA version over 400 MB").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lora_oversized_confirm_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("lora_detail_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(200L, attached?.modelVersionId)
    }

    @Test
    fun tiDetailDialogShowsMultiVersionNoteWithoutVersionPickerAndTriggerControlsRefineLabels() {
        val multiVerTi = AttachedTi(
            id = "ti_88",
            modelId = 88L,
            modelVersionId = 8801L,
            name = "BadHandsTI",
            versionLabel = "v1",
            versions = listOf(
                CivitaiVersion(id = 8801L, name = "v1", baseModel = "SD 1.5"),
                CivitaiVersion(id = 8802L, name = "v2", baseModel = "SD 1.5"),
            ),
        )
        val oneWordLora = AttachedLora(
            id = "one_word",
            modelId = 1L,
            name = "OneWord",
            versionName = "v1",
            modelVersionId = 11L,
            trainedWords = listOf("solo_trigger"),
        )
        val twoWordLora = oneWordLora.copy(
            id = "two_words",
            trainedWords = listOf("first_kw", "second_kw"),
        )

        composeTestRule.setContent {
            var showTwoWords by remember { mutableStateOf(false) }
            HordecraftTheme {
                androidx.compose.foundation.layout.Column {
                    TiDetailDialog(
                        ti = multiVerTi,
                        onAttachOrSave = {},
                        onInsertPrompt = {},
                        onInsertNegative = {},
                        onDismiss = {},
                    )
                    androidx.compose.material3.TextButton(onClick = { showTwoWords = !showTwoWords }) {
                        androidx.compose.material3.Text("Toggle words")
                    }
                    LoraTriggerControls(
                        lora = if (showTwoWords) twoWordLora else oneWordLora,
                        selectedModels = emptyList(),
                        onUpdateLora = {},
                        onInsertPrompt = {},
                        onInsertNegative = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ti_multiversion_note").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Switch version", substring = true).assertCountEquals(0)

        composeTestRule.onAllNodesWithText("Triggers").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("All Triggers").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("random").assertCountEquals(0)
        composeTestRule.onNodeWithText("solo_trigger").assertIsDisplayed()

        composeTestRule.onNodeWithText("Toggle words").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("Triggers").assertCountEquals(0)
        composeTestRule.onNodeWithText("All Triggers").assertIsDisplayed()
        composeTestRule.onNodeWithText("random").assertIsDisplayed()
    }

    @Test
    fun previewDetailDialogDisplaysMetadataZoomControlsAndFallback() {
        var openedUrl: String? = null
        val targetWithMeta = PreviewDetailTarget(
            preview = CivitaiPreview(
                url = "https://img/sample.png",
                isMature = false,
                imageId = 321L,
                width = 832,
                height = 1216,
                metadata = CivitaiImageMetadataParser.parse(
                    buildJsonObject {
                        put("prompt", "starlit citadel")
                        put("negativePrompt", "lowres")
                        put("sampler", "k_euler_a")
                        put("steps", 24)
                    },
                ),
            ),
            modelId = 55L,
            modelVersionId = 551L,
            assetName = "CitadelLora",
            versionLabel = "v1.0",
            modelDescription = "<p>Rich &amp; detailed citadel style.</p>",
        )
        val targetNoMeta = targetWithMeta.copy(
            preview = CivitaiPreview(url = "https://img/nometa.png", isMature = false, metaUnavailable = true),
        )

        composeTestRule.setContent {
            var current by remember { mutableStateOf(targetWithMeta) }
            HordecraftTheme {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.material3.TextButton(onClick = { current = targetNoMeta }) {
                        androidx.compose.material3.Text("Switch no meta")
                    }
                    CivitaiPreviewDetailDialog(
                        target = current,
                        onOpenCivitaiUrl = { openedUrl = it },
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("starlit citadel").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sampler: k_euler_a").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rich & detailed citadel style.").assertDoesNotExist()
        composeTestRule.onNodeWithTag("preview_zoom_reset").assertTextContains("100%")
        composeTestRule.onNodeWithTag("preview_zoom_in").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_zoom_reset").assertTextContains("150%")
        composeTestRule.onNodeWithTag("preview_zoom_reset").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_zoom_reset").assertTextContains("100%")
        val initialViewport = composeTestRule.onNodeWithTag("preview_detail_media_viewport", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        composeTestRule.onNodeWithTag("preview_detail_open_civitai").performClick()
        assertEquals("https://civitai.com/images/321", openedUrl)

        println("CIVITAI_METADATA_INITIAL viewport=$initialViewport")
        composeTestRule.onNodeWithText("Switch no meta").printToLog("CIVITAI_SWITCH_BEFORE")
        composeTestRule.onNodeWithText("Switch no meta").performClick()
        println("CIVITAI_METADATA_AFTER_SWITCH_CLICK")
        composeTestRule.waitForIdle()
        composeTestRule.waitForIdle()
        println("CIVITAI_METADATA_SHOWN")
        composeTestRule.onNodeWithText("No Civitai generation metadata available for this preview.").performScrollTo().assertIsDisplayed()
        val updatedViewport = composeTestRule.onNodeWithTag("preview_detail_media_viewport", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        println("CIVITAI_METADATA_BOUNDS before=$initialViewport after=$updatedViewport")
        assertEquals(
            (initialViewport.bottom - initialViewport.top).value,
            (updatedViewport.bottom - updatedViewport.top).value,
            0.01f,
        )
        assertEquals(initialViewport.top.value, updatedViewport.top.value, 0.01f)
    }

    @Test
    fun studioScreenInlineFavoritesAreCollapsedByDefaultAndAppliedLoraNameOpensDetailDialog() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val vm = MainViewModel(app)
        val attachedLora = AttachedLora(
            id = "attached_lora_99",
            modelId = 99L,
            name = "AttachedFluxLora",
            versionName = "v1",
            modelVersionId = 9901L,
            versions = listOf(
                CivitaiVersion(id = 9901L, name = "v1", baseModel = "Flux.1 D"),
                CivitaiVersion(id = 9902L, name = "v2", baseModel = "Flux.1 D"),
            ),
        )
        val attachedTi = AttachedTi(
            id = "attached_ti_77",
            modelId = 77L,
            modelVersionId = 7701L,
            name = "AttachedBadHands",
            versionLabel = "v1",
        )
        val studioState = StudioUiState(
            loras = listOf(attachedLora),
            tis = listOf(attachedTi),
            models = listOf(hordeModel(name = "Flux.1-dev fp8", baseline = "flux_1")),
            selectedModels = listOf("Flux.1-dev fp8"),
        )
        val sfwFav = AssetFavorite.Lora("fav_s", 10L, 101L, "SafeFavName", "Safe", "v1", isNsfw = false)
        val nsfwFav = AssetFavorite.Lora("fav_n", 20L, 201L, "NsfwFavName", "Nsfw", "v1", isNsfw = true)

        runBlocking {
            app.container.database.assetFavoriteDao().upsert(
                AssetFavoriteEntity(
                    id = sfwFav.id,
                    type = AssetFavoriteType.LORA.name,
                    modelId = sfwFav.modelId,
                    modelVersionId = sfwFav.modelVersionId,
                    name = sfwFav.name,
                    assetName = sfwFav.assetName,
                    versionLabel = sfwFav.versionLabel,
                    isNsfw = false,
                    displayInStudio = true,
                ),
            )
            app.container.database.assetFavoriteDao().upsert(
                AssetFavoriteEntity(
                    id = nsfwFav.id,
                    type = AssetFavoriteType.LORA.name,
                    modelId = nsfwFav.modelId,
                    modelVersionId = nsfwFav.modelVersionId,
                    name = nsfwFav.name,
                    assetName = nsfwFav.assetName,
                    versionLabel = nsfwFav.versionLabel,
                    isNsfw = true,
                    displayInStudio = true,
                ),
            )
        }

        composeTestRule.setContent {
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

        composeTestRule.onNodeWithText("LoRAs & Embeddings", substring = true).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("studio_inline_favorites_toggle").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("SafeFavName").assertCountEquals(0)

        composeTestRule.onNodeWithTag("studio_inline_favorites_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SafeFavName").assertIsDisplayed()
        composeTestRule.onNodeWithText("NsfwFavName").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_inline_fav_nsfw_sfw").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SafeFavName").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("NsfwFavName").assertCountEquals(0)

        composeTestRule.onNodeWithTag("attached_lora_name_99").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("Find LoRA").assertCountEquals(0)
        composeTestRule.onNodeWithTag("lora_detail_confirm_button").assertIsDisplayed().assertTextContains("Save")
        composeTestRule.onNodeWithTag("lora_version_picker_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("v2 · v9902", substring = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lora_detail_confirm_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("attached_ti_name_77").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Find Embedding").assertIsDisplayed()
    }

    @Test
    fun civitaiBrowserStaysOpenAfterEditingResourceAndFirstUseLinkChooserSavesPreference() {
        val sampleLora = AttachedLora(
            id = "lora_123",
            modelId = 123L,
            name = "KeepBrowserOpenLora",
            versionName = "v1",
            modelVersionId = 12301L,
        )
        var chosenPref: CivitaiLinkOpenPreference? = null

        composeTestRule.setContent {
            var editingLora by remember { mutableStateOf<AttachedLora?>(null) }
            var savedCount by remember { mutableStateOf(0) }
            var showChooser by remember { mutableStateOf(true) }
            HordecraftTheme {
                androidx.compose.foundation.layout.Box {
                    CivitaiSearchDialog(
                        tab = "lora",
                        loras = listOf(sampleLora),
                        tis = emptyList(),
                        loading = false,
                        onSearchLoras = { _, _, _, _ -> },
                        onSearchTis = { _, _, _, _ -> },
                        onSelectLora = { editingLora = it },
                        onSelectTi = {},
                        onDismiss = {},
                    )
                    editingLora?.let { target ->
                        LoraDetailDialog(
                            lora = target,
                            selectedModels = emptyList(),
                            onAttachOrSave = {
                                savedCount++
                                editingLora = null
                            },
                            onInsertPrompt = {},
                            onInsertNegative = {},
                            onDismiss = { editingLora = null },
                        )
                    }
                    if (showChooser) {
                        CivitaiLinkChooserDialog(
                            url = "https://civitai.com/models/123",
                            onChooseWebView = {
                                chosenPref = CivitaiLinkOpenPreference.WEBVIEW
                                showChooser = false
                            },
                            onChooseBrowser = {
                                chosenPref = CivitaiLinkOpenPreference.BROWSER
                                showChooser = false
                            },
                            onDismiss = { showChooser = false },
                        )
                    }
                    if (savedCount > 0) {
                        androidx.compose.material3.Text("Saved:$savedCount")
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("civitai_choose_webview").performClick()
        composeTestRule.waitForIdle()
        assertEquals(CivitaiLinkOpenPreference.WEBVIEW, chosenPref)

        composeTestRule.onNodeWithText("KeepBrowserOpenLora").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lora_detail_confirm_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Saved:1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Find LoRA").assertIsDisplayed()
        composeTestRule.onNodeWithText("KeepBrowserOpenLora").assertIsDisplayed()
    }

    @Test
    fun previewDetailDialogShowsTransientErrorAndRetriesSuccessfully() {
        var attempts = 0
        val target = PreviewDetailTarget(
            preview = CivitaiPreview(
                url = "https://image.civitai.com/acct/12345678-1234-1234-1234-1234567890ab/width=450",
                isMature = false,
                imageId = 612L,
            ),
            modelId = 88L,
            modelVersionId = 881L,
            assetName = "RetryLora",
            versionLabel = "v1.0",
        )
        val loadedMeta = CivitaiImageMetadataParser.parse(
            buildJsonObject {
                put("prompt", "recovered canyon vista")
                put("steps", 18)
            },
        )

        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiPreviewDetailDialog(
                    target = target,
                    onResolveMetadataResult = { preview, _ ->
                        attempts += 1
                        if (attempts == 1) {
                            CivitaiMetadataFetchResult.Error("Temporary network failure")
                        } else {
                            CivitaiMetadataFetchResult.Found(
                                preview.copy(metadata = loadedMeta, metaUnavailable = false),
                            )
                        }
                    },
                    onOpenCivitaiUrl = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_meta_error", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Temporary network failure", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_meta_retry", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("recovered canyon vista", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(2, attempts)
    }
}
