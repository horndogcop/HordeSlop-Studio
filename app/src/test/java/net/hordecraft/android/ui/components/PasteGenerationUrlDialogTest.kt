package net.hordeslop.studio.ui.components

import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.Base64
import java.util.zip.Deflater
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h4500dp-mdpi")
class PasteGenerationUrlDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun compressToStandardBase64(text: String, nowrap: Boolean): String {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, nowrap)
        deflater.setInput(text.toByteArray(Charsets.UTF_8))
        deflater.finish()
        val buffer = ByteArray(1024)
        val baos = ByteArrayOutputStream()
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            baos.write(buffer, 0, count)
        }
        deflater.end()
        return Base64.getEncoder().encodeToString(baos.toByteArray())
    }

    @Test
    fun pasteDialogDetectsAndAppliesStableUiAndArtBotMetadata() {
        var appliedMeta: ParsedImageMetadata? = null
        val stableUiShare = compressToStandardBase64(
            "prompt=mossy%20ruins&steps=25&cfg_scale=7.0&sampler_name=k_euler&model_name=Deliberate&width=512&height=768",
            nowrap = true,
        )
        val stableUiUrl = "https://aqualxx.github.io/stable-ui/?share=$stableUiShare"

        composeTestRule.setContent {
            HordecraftTheme {
                PasteGenerationUrlDialog(
                    initialUrl = stableUiUrl,
                    onApplyMetadata = { appliedMeta = it },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Detected StableUI parameters").assertIsDisplayed()
        composeTestRule.onNodeWithTag("apply_url_metadata_button").assertIsEnabled().performClick()

        assertNotNull(appliedMeta)
        assertEquals("StableUI", appliedMeta?.generatorSource)
        assertEquals("mossy ruins", appliedMeta?.prompt)
        assertEquals("Deliberate", appliedMeta?.model)
        assertEquals(25, appliedMeta?.steps)

        // Switch input to an ArtBot #share= link and verify live update & apply
        appliedMeta = null
        val artBotPayload = """{"prompt":"crimson dragon","negative":"blurry","models":["AlbedoBase XL (SDXL)"],"steps":22,"cfg_scale":6.0,"sampler":"k_euler_a","karras":true,"clipskip":2}"""
        val artBotShare = URLEncoder.encode(compressToStandardBase64(artBotPayload, nowrap = false), "UTF-8")
        composeTestRule.onNodeWithTag("paste_url_input")
            .performTextReplacement("https://tinybots.net/artbot/create#share=$artBotShare")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Detected ArtBot parameters").assertIsDisplayed()
        composeTestRule.onNodeWithTag("apply_url_metadata_button").assertIsEnabled().performClick()

        assertNotNull(appliedMeta)
        assertEquals("ArtBot", appliedMeta?.generatorSource)
        assertEquals("crimson dragon", appliedMeta?.prompt)
        assertEquals("blurry", appliedMeta?.negativePrompt)
        assertEquals("AlbedoBase XL (SDXL)", appliedMeta?.model)
        assertEquals(2, appliedMeta?.clipSkip)
    }

    @Test
    fun pasteDialogShowsBrowserFallbackAndDisablesApplyForNonMetadataLinks() {
        var appliedMeta: ParsedImageMetadata? = null
        composeTestRule.setContent {
            HordecraftTheme {
                PasteGenerationUrlDialog(
                    initialUrl = "https://aihorde.net/news",
                    onApplyMetadata = { appliedMeta = it },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("apply_url_metadata_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("open_url_in_browser_button").assertIsDisplayed()
        assertNull(appliedMeta)

        for (nonMetadataUrl in listOf(
            "https://tinybots.net/artbot/about",
            "https://stableui.org/workers",
            "https://aqualxx.github.io/stable-ui/?tab=workers",
        )) {
            composeTestRule.onNodeWithTag("paste_url_input").performTextReplacement(nonMetadataUrl)
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("apply_url_metadata_button").assertIsNotEnabled()
            composeTestRule.onNodeWithTag("open_url_in_browser_button").assertIsDisplayed()
            assertNull(appliedMeta)
        }
    }
}
