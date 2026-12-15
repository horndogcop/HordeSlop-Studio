package net.hordeslop.studio.ui

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.StudioSubmissionSpec
import net.hordeslop.studio.domain.StyleContractEngine
import net.hordeslop.studio.ui.screens.StudioScreen
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h5000dp-mdpi")
class AdvancedPostProcessingAndHordeSettingsTest {
    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun testModel(name: String, baseline: String): HordeModel = HordeModel(
        name = name,
        baseline = baseline,
        workers = 1,
        queued = 0,
        etaSeconds = 10,
        defaultSteps = 28,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 15,
        suggestedMaxSteps = 45,
        suggestedMinCfg = 3.5f,
        suggestedMaxCfg = 9.5f,
        suggestedWidth = 512,
        suggestedHeight = 512,
    )

    @Test
    fun defaultsAndPayloadSerializationMatchIssue225Requirements() {
        val state = StudioUiState()
        assertFalse(state.trustedWorkers)
        assertFalse(state.extraSlowWorkers)
        assertTrue(state.slowWorkers)
        assertTrue(state.allowDowngrade)
        assertTrue(state.replacementFilter)
        assertFalse(state.transparent)
        assertNull(state.faceFixer)
        assertEquals(0.75f, state.faceFixerStrength, 0.001f)
        assertNull(state.upscaler)
        assertFalse(state.stripBackground)

        val sdxlModel = testModel("Juggernaut XL", "SDXL")
        val fluxModel = testModel("Flux.1-dev fp8", "flux_1")

        val specWithPostProc = StudioSubmissionSpec(
            prompt = "crystal lantern",
            negativePrompt = "blurry",
            selectedModels = listOf("Juggernaut XL"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = null,
            seed = "",
            steps = 30,
            cfg = 7f,
            clipSkip = 1,
            width = 1024,
            height = 1024,
            sampler = "k_euler",
            scheduler = "normal",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = emptyList(),
            tis = emptyList(),
            hiresFix = true,
            transparent = true,
            faceFixer = "GFPGAN",
            faceFixerStrength = 0.65f,
            upscaler = "RealESRGAN_x4plus",
            stripBackground = true,
            trustedWorkers = true,
            slowWorkers = false,
            extraSlowWorkers = true,
            allowDowngrade = false,
            replacementFilter = true,
            availableModels = listOf(sdxlModel, fluxModel),
        )

        val sdxlPayload = StyleContractEngine.buildSinglePayload(specWithPostProc, listOf("Juggernaut XL"), 1)
        assertEquals(true, sdxlPayload["trusted_workers"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(false, sdxlPayload["slow_workers"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(true, sdxlPayload["extra_slow_workers"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(false, sdxlPayload["allow_downgrade"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(true, sdxlPayload["replacement_filter"]?.jsonPrimitive?.booleanOrNull)

        val sdxlParams = sdxlPayload["params"]!!.jsonObject
        assertEquals(true, sdxlParams["transparent"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(
            listOf("GFPGAN", "RealESRGAN_x4plus", "strip_background"),
            sdxlParams["post_processing"]?.jsonArray?.map { it.jsonPrimitive.content },
        )
        assertEquals(0.65f, sdxlParams["facefixer_strength"]?.jsonPrimitive?.floatOrNull ?: -1f, 0.001f)

        // Transparent is omitted for unsupported model baselines such as Flux.1
        val fluxPayload = StyleContractEngine.buildSinglePayload(specWithPostProc, listOf("Flux.1-dev fp8"), 1)
        assertFalse(fluxPayload["params"]!!.jsonObject.containsKey("transparent"))

        // Without face fixer, facefixer_strength is omitted
        val noFaceFixerPayload = StyleContractEngine.buildSinglePayload(
            specWithPostProc.copy(faceFixer = null),
            listOf("Juggernaut XL"),
            1,
        )
        assertFalse(noFaceFixerPayload["params"]!!.jsonObject.containsKey("facefixer_strength"))
        assertEquals(
            listOf("RealESRGAN_x4plus", "strip_background"),
            noFaceFixerPayload["params"]!!.jsonObject["post_processing"]?.jsonArray?.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun promptFilterAutoDisablesWithToastWhenCombinedPromptExceeds7000Chars() {
        val vm = MainViewModel(app)
        assertTrue(vm.studio.value.replacementFilter)

        // Exactly 7000 chars stays enabled
        val exact7000 = "a".repeat(7000)
        vm.updateNegativePrompt("")
        vm.updatePrompt(exact7000)
        assertTrue(vm.studio.value.replacementFilter)

        // Exceeding 7000 via negative prompt auto-disables and sets toast
        vm.updateNegativePrompt("bad")
        assertFalse(vm.studio.value.replacementFilter)
        assertTrue(vm.studio.value.toastMessage?.contains("7000", ignoreCase = true) == true)

        // Attempting to re-enable while >7000 chars stays disabled with toast
        vm.clearToast()
        vm.updateReplacementFilter(true)
        assertFalse(vm.studio.value.replacementFilter)
        assertTrue(vm.studio.value.toastMessage?.contains("7000", ignoreCase = true) == true)

        // Style template contribution counts toward the 7000 character limit
        vm.updatePrompt("short prompt")
        vm.updateNegativePrompt("")
        vm.updateReplacementFilter(true)
        assertTrue(vm.studio.value.replacementFilter)

        val longTemplateStyle = HordeStyle(
            id = "long_style",
            name = "Long Template Style",
            source = "Styles API",
            inApi = true,
            promptTemplate = "{p}, " + "detail ".repeat(1000),
            negativeTemplate = "{np}, " + "noise ".repeat(100),
            rawPromptTemplate = "{p}, " + "detail ".repeat(1000) + "###{np}, " + "noise ".repeat(100),
        )
        vm.clearToast()
        vm.selectStyle(longTemplateStyle)
        assertFalse(vm.studio.value.replacementFilter)
        assertTrue(vm.studio.value.toastMessage?.contains("7000", ignoreCase = true) == true)
    }

    @Test
    fun studioUiShowsTransparentInAdvancedAndCollapsiblePostProcessingAndHordeSettings() {
        val vm = MainViewModel(app)
        val sdxl = testModel("Juggernaut XL", "SDXL")
        val flux = testModel("Flux.1-dev fp8", "flux_1")
        assertTrue(HordeConstants.supportsTransparentGeneration(sdxl))
        assertFalse(HordeConstants.supportsTransparentGeneration(flux))

        composeTestRule.setContent {
            val studioState by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studioState.copy(
                        models = listOf(sdxl, flux),
                        selectedModels = listOf("Juggernaut XL"),
                    ),
                    settings = AppSettings(),
                    history = emptyList(),
                    jobs = emptyList(),
                )
            }
        }
        composeTestRule.waitForIdle()

        // Expand Advanced: Hires-Fix and Transparent are shown for SDXL
        composeTestRule.onNodeWithTag("studio_header_advanced").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hires-Fix").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_transparent_checkbox_row").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_transparent_checkbox_row").performClick()
        assertTrue(vm.studio.value.transparent)

        // Expand Post-Processing below Advanced
        composeTestRule.onNodeWithTag("studio_header_post_processing").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Face Fixer").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Face Fixer Strength").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Upscaler").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_strip_background_row").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_strip_background_row").performClick()
        assertTrue(vm.studio.value.stripBackground)

        // Expand Horde Settings below Post-Processing
        composeTestRule.onNodeWithTag("studio_header_horde_settings").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Trusted Workers Only").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Allow Slow Workers").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Allow Extra Slow Workers").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Allow Downgrade").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Prompt Filter").performScrollTo().assertIsDisplayed()

        // Toggle Trusted Workers Only and Prompt Filter
        composeTestRule.onNodeWithTag("studio_trusted_workers_row").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("studio_slow_workers_row").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("studio_extra_slow_workers_row").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("studio_allow_downgrade_row").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("studio_prompt_filter_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue(vm.studio.value.trustedWorkers)
        assertFalse(vm.studio.value.slowWorkers)
        assertTrue(vm.studio.value.extraSlowWorkers)
        assertFalse(vm.studio.value.allowDowngrade)
        assertFalse(vm.studio.value.replacementFilter)
    }

    @Test
    fun savedImagePayloadRestoresPostProcessingTransparentAndHordeSettings() {
        val initial = StudioUiState()
        val requestJson = """
            {
              "prompt": "starship ### blurry",
              "models": ["Juggernaut XL"],
              "trusted_workers": true,
              "slow_workers": false,
              "extra_slow_workers": true,
              "allow_downgrade": false,
              "replacement_filter": false,
              "params": {
                "steps": 28,
                "cfg_scale": 6.5,
                "sampler_name": "k_euler",
                "scheduler": "karras",
                "width": 1024,
                "height": 1024,
                "transparent": true,
                "facefixer_strength": 0.45,
                "post_processing": ["CodeFormers", "NMKD_Siax", "strip_background"]
              }
            }
        """.trimIndent()
        val saved = SavedImage(
            id = "img_1",
            requestId = "req_1",
            generationId = "gen_1",
            fileUri = "content://test/1.webp",
            prompt = "starship",
            negativePrompt = "blurry",
            model = "Juggernaut XL",
            seed = "123",
            steps = 28,
            cfg = 6.5f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "karras",
            width = 1024,
            height = 1024,
            destinationLabel = "App",
            isFavorite = false,
            partialFromCancel = false,
            requestJson = requestJson,
            statusMetadataJson = "{}",
            createdAtMillis = 1L,
        )
        val restored = initial.applyingSavedImage(saved)
        assertTrue(restored.transparent)
        assertEquals("CodeFormers", restored.faceFixer)
        assertEquals(0.45f, restored.faceFixerStrength, 0.001f)
        assertEquals("NMKD_Siax", restored.upscaler)
        assertTrue(restored.stripBackground)
        assertTrue(restored.trustedWorkers)
        assertFalse(restored.slowWorkers)
        assertTrue(restored.extraSlowWorkers)
        assertFalse(restored.allowDowngrade)
        assertFalse(restored.replacementFilter)
    }
}
