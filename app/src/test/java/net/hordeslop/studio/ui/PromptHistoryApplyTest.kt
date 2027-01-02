package net.hordeslop.studio.ui

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.domain.TiInjectMode
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.screens.StudioScreen
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class PromptHistoryApplyTest {
    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun configuredViewModel(): MainViewModel {
        val vm = MainViewModel(app)
        val activeStyle = HordeStyle(
            id = "active-style",
            name = "Active Studio Style",
            source = "Styles Repo",
            model = "Juggernaut XL",
            promptTemplate = "{p}, studio lighting",
            negativeTemplate = "{np}, lowres",
            steps = 36,
            cfg = 6.5f,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            clipSkip = 2,
            width = 832,
            height = 1216,
            inRepo = true,
        )
        vm.selectStyle(activeStyle)
        vm.updateSteps(42)
        vm.updateCfg(8.5f)
        vm.updateClipSkip(2)
        vm.updateSampler("k_euler_a")
        vm.updateScheduler("normal")
        vm.updateSeed("554433")
        vm.updateImageCount(3)
        vm.updateHiresFix(true)
        vm.updateNsfw(true)
        vm.updateCensorNsfw(false)
        vm.updateTrustedWorkers(true)
        vm.updateSlowWorkers(false)
        vm.updateSize(896, 1152)
        vm.updateDispatchMode(MultiModelDispatchMode.FAN_OUT)
        vm.upsertLora(
            AttachedLora(
                id = "lora_keep",
                modelId = 9001L,
                name = "KeepMeLoRA",
                versionName = "v1",
                modelVersionId = 90011L,
                strengthModel = 0.8f,
                strengthClip = 0.8f,
            ),
        )
        vm.upsertTi(
            AttachedTi(
                id = "ti_keep",
                modelId = 7001L,
                modelVersionId = 0L,
                name = "KeepMeTI",
                versionLabel = "v1",
                strength = 1.0f,
                injectTi = TiInjectMode.NEGPROMPT,
            ),
        )
        vm.updatePrompt("initial studio prompt")
        vm.updateNegativePrompt("initial studio negative")
        vm.clearToast()
        return vm
    }

    @Test
    fun applyHistoryRecordUpdatesOnlyPromptsAndPreservesAllOtherStudioSettings() {
        val vm = configuredViewModel()
        val before = vm.studio.value

        val plainRecord = PromptRecord(
            id = "hist_plain",
            title = "Other Style Title",
            prompt = "ancient observatory under auroras",
            negativePrompt = "extra fingers, watermark",
            model = "AlbedoBase XL (SDXL)",
            steps = 20,
            cfg = 4.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "karras",
            timestampMillis = 1_000L,
            isFavorite = false,
            styleId = "other-style",
            requestJson = """
                {
                  "prompt": "ancient observatory under auroras ### extra fingers, watermark",
                  "models": ["AlbedoBase XL (SDXL)"],
                  "style": "other-style",
                  "nsfw": false,
                  "censor_nsfw": true,
                  "trusted_workers": false,
                  "slow_workers": true,
                  "params": {
                    "n": 1,
                    "steps": 20,
                    "cfg_scale": 4.0,
                    "clip_skip": 1,
                    "sampler_name": "k_euler",
                    "scheduler": "karras",
                    "width": 512,
                    "height": 512,
                    "seed": "111",
                    "hires_fix": false,
                    "loras": [{"name": "12345", "is_version": true, "model": 0.5, "clip": 0.5}]
                  }
                }
            """.trimIndent(),
        )

        vm.applyHistoryRecord(plainRecord)
        val after = vm.studio.value

        assertEquals("ancient observatory under auroras", after.prompt)
        assertEquals("extra fingers, watermark", after.negativePrompt)
        assertEquals("Applied prompt from history", after.toastMessage)

        assertEquals(before.selectedModels, after.selectedModels)
        assertEquals(before.multiModelEnabled, after.multiModelEnabled)
        assertEquals(before.dispatchMode, after.dispatchMode)
        assertEquals(before.selectedStyleId, after.selectedStyleId)
        assertEquals(before.selectedStyleIds, after.selectedStyleIds)
        assertEquals(before.multiStyleEnabled, after.multiStyleEnabled)
        assertEquals(before.steps, after.steps)
        assertEquals(before.cfg, after.cfg, 0.001f)
        assertEquals(before.clipSkip, after.clipSkip)
        assertEquals(before.sampler, after.sampler)
        assertEquals(before.scheduler, after.scheduler)
        assertEquals(before.seed, after.seed)
        assertEquals(before.width, after.width)
        assertEquals(before.height, after.height)
        assertEquals(before.manualWidth, after.manualWidth)
        assertEquals(before.manualHeight, after.manualHeight)
        assertEquals(before.hasManualSizeOverride, after.hasManualSizeOverride)
        assertEquals(before.imageCount, after.imageCount)
        assertEquals(before.hiresFix, after.hiresFix)
        assertEquals(before.nsfw, after.nsfw)
        assertEquals(before.censorNsfw, after.censorNsfw)
        assertEquals(before.trustedWorkers, after.trustedWorkers)
        assertEquals(before.slowWorkers, after.slowWorkers)
        assertEquals(before.loras, after.loras)
        assertEquals(before.tis, after.tis)
    }

    @Test
    fun applyHistoryRecordPrefersRawPromptsAndEnforcesReplacementFilterLimit() {
        val vm = configuredViewModel()
        val styleBackedRecord = PromptRecord(
            id = "hist_styled",
            title = "Watercolor",
            prompt = "lantern fox, lush watercolor",
            negativePrompt = "mud, blurry",
            model = "DreamShaper",
            steps = 25,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler_a",
            scheduler = "normal",
            timestampMillis = 2_000L,
            isFavorite = true,
            styleId = "repo-watercolor",
            rawPrompt = "lantern fox",
            rawNegativePrompt = "",
            requestJson = "{}",
        )

        vm.updateNegativePrompt("old negative text")
        vm.applyHistoryRecord(styleBackedRecord, toastMessage = "Applied prompt from favorites")
        assertEquals("lantern fox", vm.studio.value.prompt)
        assertEquals("", vm.studio.value.negativePrompt)
        assertEquals("Applied prompt from favorites", vm.studio.value.toastMessage)
        assertEquals("active-style", vm.studio.value.selectedStyleId)

        // Fallback to requestJson.studio_style.raw_prompt / raw_negative_prompt when record columns are null
        val jsonRawPromptRecord = PromptRecord(
            id = "hist_json_raw",
            title = "Oil",
            prompt = "stormy cape, oil paint",
            negativePrompt = "grainy, bad hands",
            model = "DreamShaper",
            steps = 28,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "karras",
            timestampMillis = 3_000L,
            isFavorite = false,
            requestJson = """
                {
                  "studio_style": {
                    "id": "oil-style",
                    "name": "Oil",
                    "raw_prompt": "stormy cape",
                    "raw_negative_prompt": "grainy"
                  }
                }
            """.trimIndent(),
        )
        vm.applyHistoryRecord(jsonRawPromptRecord)
        assertEquals("stormy cape", vm.studio.value.prompt)
        assertEquals("grainy", vm.studio.value.negativePrompt)
        assertEquals("active-style", vm.studio.value.selectedStyleId)

        // Oversized prompt triggers replacement filter enforcement automatically
        assertTrue(vm.studio.value.replacementFilter)
        val oversizedRecord = PromptRecord(
            id = "hist_long",
            title = null,
            prompt = "a".repeat(HordeConstants.MAX_REPLACEMENT_FILTER_PROMPT_CHARS + 50),
            negativePrompt = "",
            model = "Juggernaut XL",
            steps = 30,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            timestampMillis = 4_000L,
            isFavorite = false,
        )
        vm.applyHistoryRecord(oversizedRecord)
        assertFalse(vm.studio.value.replacementFilter)
        assertTrue(vm.studio.value.toastMessage?.contains("7000", ignoreCase = true) == true)
    }

    @Test
    fun historyAndFavoritesDialogApplyPromptOnlyAndSearchNegativeAndRawPrompts() {
        val vm = configuredViewModel()
        val expectedModel = vm.studio.value.selectedModels
        val expectedStyle = vm.studio.value.selectedStyleId
        val expectedSteps = vm.studio.value.steps
        val expectedWidth = vm.studio.value.width
        val expectedHeight = vm.studio.value.height
        val expectedLoras = vm.studio.value.loras
        val expectedTis = vm.studio.value.tis

        val records = listOf(
            PromptRecord(
                id = "h_plain",
                title = null,
                prompt = "clockwork cathedral",
                negativePrompt = "extra limbs, jpeg artifacts",
                model = "DreamShaper",
                steps = 22,
                cfg = 5.5f,
                clipSkip = 1,
                sampler = "k_euler",
                scheduler = "normal",
                timestampMillis = 1_000L,
                isFavorite = false,
            ),
            PromptRecord(
                id = "h_fav",
                title = "Watercolor",
                prompt = "lantern fox, watercolor splash",
                negativePrompt = "washed out, plastic",
                model = "AlbedoBase XL (SDXL)",
                steps = 18,
                cfg = 4.5f,
                clipSkip = 2,
                sampler = "k_dpmpp_2m",
                scheduler = "karras",
                timestampMillis = 2_000L,
                isFavorite = true,
                styleId = "repo-watercolor",
                rawPrompt = "lantern fox",
                rawNegativePrompt = "washed out",
            ),
        )

        composeTestRule.setContent {
            val studioState by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studioState,
                    settings = AppSettings(),
                    history = records,
                    jobs = emptyList(),
                )
            }
        }
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        fun waitUntilHistoryFavoritesDialogDisplayed() {
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                shadowOf(Looper.getMainLooper()).idle()
                runCatching {
                    composeTestRule.onNodeWithTag("history_favorites_dialog").assertIsDisplayed()
                    true
                }.getOrDefault(false)
            }
        }

        // 1. History mode: search by negative prompt term and select record
        composeTestRule.onNodeWithTag("studio_history_button").performClick()
        waitUntilHistoryFavoritesDialogDisplayed()
        composeTestRule.onNodeWithTag("history_favorites_search_input").performTextInput("extra limbs")
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.onNodeWithTag("history_record_h_plain").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_record_h_fav").assertDoesNotExist()

        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.onNodeWithTag("history_record_h_plain").performClick()
            shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.mainClock.advanceTimeBy(100)
            shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("history_favorites_dialog").assertDoesNotExist()
            assertEquals("clockwork cathedral", vm.studio.value.prompt)
            assertEquals("extra limbs, jpeg artifacts", vm.studio.value.negativePrompt)
            assertEquals("Applied prompt from history", vm.studio.value.toastMessage)
            composeTestRule.onNodeWithText("Applied prompt from history").assertIsDisplayed()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
        assertEquals(expectedModel, vm.studio.value.selectedModels)
        assertEquals(expectedStyle, vm.studio.value.selectedStyleId)
        assertEquals(expectedSteps, vm.studio.value.steps)
        assertEquals(expectedWidth, vm.studio.value.width)
        assertEquals(expectedHeight, vm.studio.value.height)
        assertEquals(expectedLoras, vm.studio.value.loras)
        assertEquals(expectedTis, vm.studio.value.tis)

        // 2. Favorites mode: shows favorite only, previews & applies rawPrompt/rawNegativePrompt
        composeTestRule.onNodeWithTag("studio_favorites_button").performClick()
        waitUntilHistoryFavoritesDialogDisplayed()
        composeTestRule.onNodeWithTag("history_record_h_fav").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_record_h_plain").assertDoesNotExist()
        composeTestRule.onNodeWithText("lantern fox").assertIsDisplayed()

        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.onNodeWithTag("history_record_h_fav").performClick()
            shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.mainClock.advanceTimeBy(100)
            shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("history_favorites_dialog").assertDoesNotExist()
            assertEquals("lantern fox", vm.studio.value.prompt)
            assertEquals("washed out", vm.studio.value.negativePrompt)
            assertEquals("Applied prompt from favorites", vm.studio.value.toastMessage)
            composeTestRule.onNodeWithText("Applied prompt from favorites").assertIsDisplayed()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
        assertEquals(expectedModel, vm.studio.value.selectedModels)
        assertEquals(expectedStyle, vm.studio.value.selectedStyleId)
        assertEquals(expectedSteps, vm.studio.value.steps)
        assertEquals(expectedWidth, vm.studio.value.width)
        assertEquals(expectedHeight, vm.studio.value.height)
        assertEquals(expectedLoras, vm.studio.value.loras)
        assertEquals(expectedTis, vm.studio.value.tis)
    }
}
