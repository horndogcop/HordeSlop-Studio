package net.hordeslop.studio.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.TiInjectMode
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.screens.CivitaiSearchDialog
import net.hordeslop.studio.ui.screens.EditAssetFavoriteDialog
import net.hordeslop.studio.ui.screens.LoraDetailDialog
import net.hordeslop.studio.ui.screens.TiDetailDialog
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
@Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
class LoraTiDescriptionAndFavoriteLinksUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun multiLineDescription(prefix: String, lines: Int = 10): String =
        (1..lines).joinToString("\n") { idx -> "$prefix line $idx with descriptive usage notes." }

    private fun assertFullUnclippedText(tag: String, expectedSubstring: String) {
        val node = composeTestRule.onNodeWithTag(tag)
        node.performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(expectedSubstring, substring = true)
        val layouts = mutableListOf<TextLayoutResult>()
        val action = node.fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)
        val invoked = action?.action?.invoke(layouts) == true
        assertTrue("Expected text layout result for $tag", invoked && layouts.isNotEmpty())
        val layout = layouts.first()
        assertEquals("Expected unlimited maxLines for $tag", Int.MAX_VALUE, layout.layoutInput.maxLines)
        assertTrue("Expected non-ellipsis overflow for $tag", layout.layoutInput.overflow != TextOverflow.Ellipsis)
        assertTrue("Expected > 4 lines rendered for $tag, got ${layout.lineCount}", layout.lineCount > 4)
        assertFalse("Expected $tag not to exceed maxLines", layout.multiParagraph.didExceedMaxLines)
        assertFalse("Expected last line not ellipsized for $tag", layout.isLineEllipsized(layout.lineCount - 1))
        assertFalse(
            "Expected no visual overflow for $tag (" +
                "didOverflowWidth=${layout.didOverflowWidth}, " +
                "didOverflowHeight=${layout.didOverflowHeight}, " +
                "didExceedMaxLines=${layout.multiParagraph.didExceedMaxLines}, " +
                "size=${layout.size}, " +
                "mpWidth=${layout.multiParagraph.width}, " +
                "mpHeight=${layout.multiParagraph.height}, " +
                "lineCount=${layout.lineCount})",
            layout.hasVisualOverflow,
        )
    }

    @Test
    fun loraDetailDialogDisplaysFullScrollableVersionAndModelDescriptions() {
        val versionDesc = multiLineDescription("VersionDesc")
        val modelDesc = multiLineDescription("ModelDesc")
        val lora = AttachedLora(
            id = "lora_101_202",
            modelId = 101L,
            name = "VerboseLoRA",
            versionName = "v1.0",
            modelVersionId = 202L,
            description = modelDesc,
            versions = listOf(
                CivitaiVersion(
                    id = 202L,
                    name = "v1.0",
                    baseModel = "SDXL 1.0",
                    description = versionDesc,
                ),
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                LoraDetailDialog(
                    lora = lora,
                    selectedModels = emptyList(),
                    onAttachOrSave = {},
                    onInsertPrompt = {},
                    onInsertNegative = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Version description").performScrollTo().assertIsDisplayed()
        assertFullUnclippedText("lora_detail_description_version", "VersionDesc line 10")
        composeTestRule.onNodeWithText("Model description").performScrollTo().assertIsDisplayed()
        assertFullUnclippedText("lora_detail_description_model", "ModelDesc line 10")
        composeTestRule.onNodeWithTag("lora_detail_confirm_button").assertIsDisplayed()
    }

    @Test
    fun tiDetailDialogDisplaysFullScrollableVersionAndModelDescriptions() {
        val versionDesc = multiLineDescription("TiVersionDesc")
        val modelDesc = multiLineDescription("TiModelDesc")
        val ti = AttachedTi(
            id = "ti_303_404",
            modelId = 303L,
            modelVersionId = 404L,
            name = "VerboseTI",
            versionLabel = "v1.0 (SD 1.5)",
            description = modelDesc,
            versions = listOf(
                CivitaiVersion(
                    id = 404L,
                    name = "v1.0",
                    baseModel = "SD 1.5",
                    description = versionDesc,
                ),
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                TiDetailDialog(
                    ti = ti,
                    onAttachOrSave = {},
                    onInsertPrompt = {},
                    onInsertNegative = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Version description").performScrollTo().assertIsDisplayed()
        assertFullUnclippedText("ti_detail_description_version", "TiVersionDesc line 10")
        composeTestRule.onNodeWithText("Model description").performScrollTo().assertIsDisplayed()
        assertFullUnclippedText("ti_detail_description_model", "TiModelDesc line 10")
        composeTestRule.onNodeWithTag("ti_detail_confirm_button").assertIsDisplayed()
    }

    @Test
    fun favoritesListOpensDetailViewerForLoraAndTi() {
        val loraFav = AssetFavorite.Lora(
            id = "fav_lora_1",
            modelId = 11L,
            modelVersionId = 111L,
            name = "Saved LoRA",
            assetName = "Saved LoRA Asset",
            versionLabel = "v1",
        )
        val tiFav = AssetFavorite.TextualInversion(
            id = "fav_ti_2",
            modelId = 22L,
            modelVersionId = 222L,
            name = "Saved Embedding",
            assetName = "Saved Embedding Asset",
            versionLabel = "v1",
        )
        val opened = mutableListOf<AssetFavorite>()

        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiSearchDialog(
                    tab = "favorites",
                    loras = emptyList(),
                    tis = emptyList(),
                    favorites = listOf(loraFav, tiFav),
                    loading = false,
                    onSearchLoras = { _, _, _, _ -> },
                    onSearchTis = { _, _, _, _ -> },
                    onSelectLora = {},
                    onSelectTi = {},
                    onViewFavoriteDetails = { opened.add(it) },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("favorite_view_details_fav_lora_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("favorite_card_info_fav_lora_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("favorite_view_details_fav_ti_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("favorite_card_info_fav_ti_2").performScrollTo().performClick()

        assertEquals(listOf<AssetFavorite>(loraFav, loraFav, tiFav, tiFav), opened)
    }

    @Test
    fun editAssetFavoriteDialogViewDetailsWorksForLoraAndTi() {
        val loraFav = AssetFavorite.Lora(
            id = "fav_lora_10",
            modelId = 10L,
            modelVersionId = 100L,
            name = "My Favorite LoRA",
            assetName = "Favorite LoRA",
            versionLabel = "v1",
        )
        val tiFav = AssetFavorite.TextualInversion(
            id = "fav_ti_20",
            modelId = 20L,
            modelVersionId = 200L,
            name = "My Favorite TI",
            assetName = "Favorite TI",
            versionLabel = "v1",
        )
        val opened = mutableListOf<AssetFavorite>()

        var currentFav by mutableStateOf<AssetFavorite>(loraFav)
        composeTestRule.setContent {
            HordecraftTheme {
                EditAssetFavoriteDialog(
                    favorite = currentFav,
                    onViewDetails = { opened.add(it) },
                    onSave = {},
                    onRemove = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_favorite_view_details_button").performClick()
        composeTestRule.runOnIdle { currentFav = tiFav }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_favorite_view_details_button").performClick()

        assertEquals(listOf<AssetFavorite>(loraFav, tiFav), opened)
    }

    @Test
    fun resolveFavoriteDetailTargetsPrefersAttachedThenCatalogThenFallback() {
        val loraFav = AssetFavorite.Lora(
            id = "fav_l",
            modelId = 50L,
            modelVersionId = 501L,
            name = "FavLabel",
            assetName = "AssetName",
            versionLabel = "v1",
            baseModel = "SDXL 1.0",
            strengthModel = 0.7f,
            strengthClip = 0.5f,
            isNsfw = true,
        )
        val attachedLora = AttachedLora(
            id = "attached_50",
            modelId = 50L,
            name = "AttachedName",
            versionName = "v1",
            modelVersionId = 501L,
            description = "Attached desc",
            selectedTriggers = listOf("tok"),
        )
        val catalogLora = AttachedLora(
            id = "cat_50",
            modelId = 50L,
            name = "CatalogName",
            versionName = "v2",
            modelVersionId = 502L,
            description = "Catalog desc",
            versions = listOf(
                CivitaiVersion(
                    id = 501L,
                    name = "v1",
                    baseModel = "SDXL 1.0",
                    trainedWords = listOf("cat_tok"),
                    previews = listOf(CivitaiPreview(url = "https://img/p1.png", isMature = false)),
                ),
            ),
        )

        assertEquals(
            attachedLora,
            AssetFavoritePolicy.resolveLoraDetailTarget(loraFav, listOf(attachedLora), listOf(catalogLora)),
        )
        val fromCatalog = AssetFavoritePolicy.resolveLoraDetailTarget(loraFav, emptyList(), listOf(catalogLora))
        assertEquals(501L, fromCatalog.modelVersionId)
        assertEquals(0.7f, fromCatalog.strengthModel, 0.001f)
        assertEquals(0.5f, fromCatalog.strengthClip, 0.001f)
        assertTrue(fromCatalog.isNsfw)
        assertEquals(listOf("cat_tok"), fromCatalog.trainedWords)

        val fallbackLora = AssetFavoritePolicy.resolveLoraDetailTarget(loraFav, emptyList(), emptyList())
        assertEquals("lora_50_501", fallbackLora.id)
        assertEquals("AssetName", fallbackLora.name)

        val tiFav = AssetFavorite.TextualInversion(
            id = "fav_t",
            modelId = 60L,
            modelVersionId = 601L,
            name = "TiFav",
            assetName = "TiAsset",
            versionLabel = "v1",
            baseModel = "SD 1.5",
            strength = 0.8f,
        )
        val attachedTi = AttachedTi(
            id = "attached_60",
            modelId = 60L,
            modelVersionId = 601L,
            name = "AttachedTi",
            versionLabel = "v1",
            injectTi = TiInjectMode.NEGPROMPT,
        )
        assertEquals(
            attachedTi,
            AssetFavoritePolicy.resolveTiDetailTarget(tiFav, listOf(attachedTi), emptyList()),
        )
        val fallbackTi = AssetFavoritePolicy.resolveTiDetailTarget(tiFav, emptyList(), emptyList())
        assertEquals("ti_60_601", fallbackTi.id)
        assertEquals("TiAsset", fallbackTi.name)
        assertEquals(0.8f, fallbackTi.strength, 0.001f)
    }
}
