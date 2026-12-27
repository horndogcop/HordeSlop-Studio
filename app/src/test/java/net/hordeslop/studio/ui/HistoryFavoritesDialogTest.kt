package net.hordeslop.studio.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.screens.HistoryFavoritesDialog
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h2000dp-mdpi")
class HistoryFavoritesDialogTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun record(
        id: String,
        prompt: String,
        negativePrompt: String = "",
        model: String = "Deliberate",
        steps: Int = 25,
        timestampMillis: Long = 1_000L,
        isFavorite: Boolean = false,
    ): PromptRecord = PromptRecord(
        id = id,
        title = null,
        prompt = prompt,
        negativePrompt = negativePrompt,
        model = model,
        steps = steps,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler_a",
        scheduler = "karras",
        timestampMillis = timestampMillis,
        isFavorite = isFavorite,
    )

    @Test
    fun collapsesExactDuplicatesShowsVariantsAndTogglesAllFavoritedDuplicates() {
        val records = listOf(
            record(
                id = "dup_new",
                prompt = "sunlit botanical conservatory, ferns, glass dome, crisp detail",
                model = "Model B",
                steps = 30,
                timestampMillis = 3_000L,
                isFavorite = false,
            ),
            record(
                id = "dup_old_fav",
                prompt = "Sunlit   botanical conservatory, ferns, glass dome, crisp detail,",
                model = "Model A",
                steps = 20,
                timestampMillis = 2_000L,
                isFavorite = true,
            ),
            record(
                id = "minor_var",
                prompt = "sunlit botanical conservatory, ferns, glass dome, crisp detail, lantern",
                model = "Model A",
                steps = 24,
                timestampMillis = 1_000L,
                isFavorite = false,
            ),
        )

        var selectedId: String? = null
        val toggledFavorites = mutableListOf<Pair<String, Boolean>>()

        composeTestRule.setContent {
            HordecraftTheme {
                HistoryFavoritesDialog(
                    mode = "history",
                    records = records,
                    onSelect = { selectedId = it.id },
                    onToggleFavorite = { id, current -> toggledFavorites.add(id to current) },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("history_record_dup_new").assertIsDisplayed()
        composeTestRule.onNodeWithText("Model B · 30 steps · ×2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_record_dup_old_fav").assertDoesNotExist()
        composeTestRule.onNodeWithTag("history_record_minor_var").assertDoesNotExist()

        // Star reflects merged favorite state from dup_old_fav; clicking un-favorites favorited duplicate(s).
        composeTestRule.onNodeWithTag("history_favorite_toggle_dup_new").performClick()
        assertEquals(listOf("dup_old_fav" to true), toggledFavorites)

        // Expanding variants reveals minor_var and lets the user apply it directly.
        composeTestRule.onNodeWithTag("history_variants_toggle_dup_new").performClick()
        composeTestRule.onNodeWithTag("history_record_minor_var").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_record_minor_var").performClick()
        assertEquals("minor_var", selectedId)
    }

    @Test
    fun searchMatchingOnlyVariantAutoExpandsVariant() {
        val records = listOf(
            record(
                id = "primary",
                prompt = "alpine village at twilight, snow roofs, warm windows, cinematic",
                timestampMillis = 3_000L,
            ),
            record(
                id = "variant_sleigh",
                prompt = "alpine village at twilight, snow roofs, warm windows, cinematic, sleigh",
                timestampMillis = 2_000L,
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                HistoryFavoritesDialog(
                    mode = "history",
                    records = records,
                    onSelect = {},
                    onToggleFavorite = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("history_record_variant_sleigh").assertDoesNotExist()
        composeTestRule.onNodeWithTag("history_favorites_search_input").performTextInput("sleigh")
        composeTestRule.onNodeWithTag("history_record_variant_sleigh").assertIsDisplayed()
    }
}
