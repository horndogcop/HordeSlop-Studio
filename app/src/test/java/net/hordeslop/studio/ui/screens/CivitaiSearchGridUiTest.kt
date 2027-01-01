package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.TriStateNsfwFilter
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h1400dp-mdpi")
class CivitaiSearchGridUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun sampleLora(id: Long, name: String, isVideo: Boolean = false): AttachedLora {
        val preview = CivitaiPreview(
            url = if (isVideo) "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/vid-$id/clip.mp4" else "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/img-$id/still.jpeg",
            mediaType = if (isVideo) "video" else "image",
            thumbnailUrl = if (isVideo) "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/vid-$id/anim=false,transcode=true,width=450/clip.jpeg" else null,
            isMature = false,
            imageId = id * 100L,
        )
        return AttachedLora(
            id = "lora_${id}_${id * 10}",
            modelId = id,
            name = name,
            versionName = "v1",
            modelVersionId = id * 10L,
            baseModel = "SDXL 1.0",
            versions = listOf(
                CivitaiVersion(
                    id = id * 10L,
                    name = "v1",
                    baseModel = "SDXL 1.0",
                    sizeKb = 200_000.0,
                    previews = listOf(preview),
                ),
            ),
            previews = listOf(preview),
        )
    }

    @Test
    fun loraSearchGridSupportsTwoColumnsPreviewBackgroundAttachedBadgeAndLoadMore() {
        var loadMoreCount = 0
        composeTestRule.setContent {
            var loraFilter by remember { mutableStateOf(CivitaiTabFilterState()) }
            HordecraftTheme {
                CivitaiSearchDialog(
                    tab = "lora",
                    loras = listOf(
                        sampleLora(10L, "AttachedStyle"),
                        sampleLora(20L, "VideoMotion", isVideo = true),
                    ),
                    tis = emptyList(),
                    attachedLoraIds = setOf(10L),
                    loading = false,
                    canLoadMoreLoras = true,
                    loadingMoreLoras = false,
                    loraFilterState = loraFilter,
                    onLoraFilterStateChange = { loraFilter = it },
                    onSearchLoras = { _, _, _, _ -> },
                    onSearchTis = { _, _, _, _ -> },
                    onLoadMoreLoras = { loadMoreCount++ },
                    onSelectLora = {},
                    onSelectTi = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default: 1 column, preview background ON, Attached badge visible on attached LoRA
        composeTestRule.onNodeWithTag("civitai_results_grid_1col").assertIsDisplayed()
        composeTestRule.onNodeWithTag("civitai_preview_background_checkbox").assertIsOn()
        composeTestRule.onNodeWithTag("civitai_two_columns_checkbox").assertIsOff()
        composeTestRule.onNodeWithTag("civitai_lora_preview_bg_10", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("civitai_lora_preview_bg_20", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Attached").assertIsDisplayed()
        composeTestRule.onNodeWithText("AttachedStyle").assertIsDisplayed()

        // Switch to 2 columns
        composeTestRule.onNodeWithTag("civitai_two_columns_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("civitai_two_columns_checkbox").assertIsOn()
        composeTestRule.onNodeWithTag("civitai_results_grid_2col").assertIsDisplayed()

        // Turn off preview background images -> background image nodes removed, card text remains legible
        composeTestRule.onNodeWithTag("civitai_preview_background_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("civitai_preview_background_checkbox").assertIsOff()
        composeTestRule.onNodeWithTag("civitai_lora_preview_bg_10", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("AttachedStyle").assertIsDisplayed()

        // Load more button triggers callback
        composeTestRule.onNodeWithTag("civitai_load_more_button").performClick()
        assertEquals(1, loadMoreCount)
    }

    @Test
    fun embeddingTabShowsLoadingMoreProgressErrorRetryAndMultiColumnGrid() {
        val ti = AttachedTi(
            id = "ti_77_770",
            modelId = 77L,
            modelVersionId = 770L,
            name = "CleanEmbedding",
            versionLabel = "v1",
            baseModel = "SD 1.5",
            previews = listOf(CivitaiPreview(url = "https://img/ti77.png", isMature = false)),
        )

        composeTestRule.setContent {
            var tiFilter by remember { mutableStateOf(CivitaiTabFilterState(twoColumns = true)) }
            var loadingMore by remember { mutableStateOf(true) }
            HordecraftTheme {
                CivitaiSearchDialog(
                    tab = "ti",
                    loras = emptyList(),
                    tis = listOf(ti),
                    attachedTiIds = setOf(77L),
                    loading = false,
                    canLoadMoreTis = true,
                    loadingMoreTis = loadingMore,
                    tiError = if (loadingMore) null else "Network error loading page 2",
                    tiFilterState = tiFilter,
                    onTiFilterStateChange = { tiFilter = it },
                    onSearchLoras = { _, _, _, _ -> },
                    onSearchTis = { _, _, _, _ -> },
                    onLoadMoreTis = {
                        loadingMore = false
                    },
                    onSelectLora = {},
                    onSelectTi = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("civitai_results_grid_2col").assertIsDisplayed()
        composeTestRule.onNodeWithTag("civitai_ti_preview_bg_77", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("civitai_load_more_progress").assertIsDisplayed()
        composeTestRule.onNodeWithText("Loading more...").assertIsDisplayed()
    }

    @Test
    fun embeddingLoadMoreErrorShowsRetryButtonThatTriggersNextFetch() {
        var retryClicks = 0
        val ti = AttachedTi(
            id = "ti_88_880",
            modelId = 88L,
            modelVersionId = 880L,
            name = "DetailEmbed",
            versionLabel = "v1",
            baseModel = "SDXL 1.0",
        )
        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiSearchDialog(
                    tab = "ti",
                    loras = emptyList(),
                    tis = listOf(ti),
                    loading = false,
                    canLoadMoreTis = true,
                    loadingMoreTis = false,
                    tiError = "Failed page 2",
                    tiFilterState = CivitaiTabFilterState(nsfwFilter = TriStateNsfwFilter.SFW),
                    onSearchLoras = { _, _, _, _ -> },
                    onSearchTis = { _, _, _, _ -> },
                    onLoadMoreTis = { retryClicks++ },
                    onSelectLora = {},
                    onSelectTi = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("civitai_load_more_error").assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry loading more").assertIsDisplayed()
        composeTestRule.onNodeWithTag("civitai_load_more_button").performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun favoritesGridSupportsCompactActionsDisplayAndPerPreviewPrivacy() {
        val safe = CivitaiPreview(url = "https://img/safe.png", isMature = false)
        val mature = CivitaiPreview(url = "https://img/mature.png", isMature = true)
        val favorite = AssetFavorite.Lora(
            id = "fav_mixed",
            modelId = 42L,
            modelVersionId = 420L,
            name = "Mixed previews on NSFW asset",
            assetName = "Mixed",
            versionLabel = "v1",
            baseModel = "SDXL 1.0",
            isNsfw = true,
        )
        var applied = 0
        var hydrationCalls = 0
        composeTestRule.setContent {
            var favorites by remember { mutableStateOf(listOf<AssetFavorite>(favorite)) }
            var previewMode by remember { mutableStateOf(GalleryNsfwDisplayMode.BLUR) }
            var revealed by remember { mutableStateOf(setOf<String>()) }
            HordecraftTheme {
                CivitaiSearchDialog(
                    tab = "favorites",
                    loras = emptyList(),
                    tis = emptyList(),
                    favorites = favorites,
                    favoritePreviews = mapOf(favorite.id to listOf(safe, mature)),
                    previewNsfwDisplayMode = previewMode,
                    onPreviewNsfwDisplayModeChange = { previewMode = it },
                    revealedPreviewUrls = revealed,
                    onRevealPreview = { revealed = revealed + it.url },
                    loading = false,
                    onSearchLoras = { _, _, _, _ -> },
                    onSearchTis = { _, _, _, _ -> },
                    onSelectLora = {},
                    onSelectTi = {},
                    onApplyFavorite = { applied++ },
                    onHydrateFavorites = { hydrationCalls++ },
                    onToggleFavoriteDisplay = { target, display ->
                        favorites = listOf((target as AssetFavorite.Lora).copy(displayInStudio = display))
                    },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("civitai_results_grid_1col").assertIsDisplayed()
        assertEquals(1, hydrationCalls)
        composeTestRule.onNodeWithTag("favorite_display_in_studio_fav_mixed").assertIsOff().performClick()
        composeTestRule.onNodeWithTag("favorite_display_in_studio_fav_mixed").assertIsOn()
        composeTestRule.onNodeWithTag("favorite_apply_fav_mixed").performClick()
        assertEquals(1, applied)

        // Parent NSFW keeps the SFW thumbnail clear; only the mature image is blurred.
        composeTestRule.onNodeWithTag("favorite_preview_thumb_fav_mixed_0").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("favorite_preview_thumb_fav_mixed_0_blur").assertDoesNotExist()
        composeTestRule.onNodeWithTag("favorite_preview_thumb_fav_mixed_1_blur", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("favorite_preview_thumb_fav_mixed_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("favorite_preview_thumb_fav_mixed_1_blur").assertDoesNotExist()

        composeTestRule.onNodeWithTag("civitai_browser_preview_mode_hide").performClick()
        composeTestRule.onNodeWithTag("favorite_preview_thumb_fav_mixed_0").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("favorite_preview_thumb_fav_mixed_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("civitai_two_columns_checkbox").performClick()
        composeTestRule.onNodeWithTag("civitai_results_grid_2col").assertIsDisplayed()
    }

    @Test
    fun displayPoliciesShareWideRowWithoutConflatingAssetAndPreviewFilters() {
        composeTestRule.setContent {
            var filter by remember { mutableStateOf(CivitaiTabFilterState()) }
            var previewMode by remember { mutableStateOf(GalleryNsfwDisplayMode.BLUR) }
            HordecraftTheme {
                CivitaiSearchDialog(
                    tab = "lora",
                    loras = listOf(sampleLora(10L, "FilterLayout")),
                    tis = emptyList(),
                    loading = false,
                    loraFilterState = filter,
                    onLoraFilterStateChange = { filter = it },
                    previewNsfwDisplayMode = previewMode,
                    onPreviewNsfwDisplayModeChange = { previewMode = it },
                    onSearchLoras = { _, _, _, _ -> },
                    onSearchTis = { _, _, _, _ -> },
                    onSelectLora = {},
                    onSelectTi = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Display:").assertIsDisplayed()
        composeTestRule.onNodeWithText("Safety:").assertDoesNotExist()
        composeTestRule.onNodeWithText("Preview images:").assertDoesNotExist()
        val assetChip = composeTestRule.onNodeWithTag("civitai_nsfw_filter_both")
        val previewChip = composeTestRule.onNodeWithTag("civitai_browser_preview_mode_blur")
        assetChip.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        previewChip.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        assertEquals(assetChip.getUnclippedBoundsInRoot().top, previewChip.getUnclippedBoundsInRoot().top)

        composeTestRule.onNodeWithTag("civitai_nsfw_filter_sfw").performScrollTo().performClick()
        assertEquals(true, filter.nsfw)
        composeTestRule.onRoot(useUnmergedTree = true).printToLog("CIVITAI_FILTER_AFTER_SFW")
        composeTestRule.onNodeWithTag("civitai_nsfw_filter_sfw").assertIsOn()
        composeTestRule.onNodeWithTag("civitai_browser_preview_mode_blur").assertIsOn()
        composeTestRule.onNodeWithTag("civitai_browser_preview_mode_hide").performClick()
        composeTestRule.onNodeWithTag("civitai_nsfw_filter_sfw").assertIsOn()
        composeTestRule.onNodeWithTag("civitai_browser_preview_mode_hide").assertIsOn()
        composeTestRule.onNodeWithTag("civitai_display_filter_group").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h800dp-mdpi")
    fun displayPoliciesWrapNaturallyOnNarrowWidthsWithoutClippingTouchTargets() {
        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiSearchDialog(
                    tab = "lora",
                    loras = listOf(sampleLora(10L, "FilterLayout")),
                    tis = emptyList(),
                    loading = false,
                    onSearchLoras = { _, _, _, _ -> },
                    onSearchTis = { _, _, _, _ -> },
                    onSelectLora = {},
                    onSelectTi = {},
                    onDismiss = {},
                )
            }
        }
        val first = composeTestRule.onNodeWithTag("civitai_nsfw_filter_both")
        val last = composeTestRule.onNodeWithTag("civitai_browser_preview_mode_hide")
        val group = composeTestRule.onNodeWithTag("civitai_display_filter_group").getUnclippedBoundsInRoot()
        last.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertTrue(last.getUnclippedBoundsInRoot().top > first.getUnclippedBoundsInRoot().top)
        assertTrue(last.getUnclippedBoundsInRoot().bottom <= group.bottom)
    }
}
