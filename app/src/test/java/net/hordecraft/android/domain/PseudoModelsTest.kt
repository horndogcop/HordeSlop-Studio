package net.hordeslop.studio.domain

import kotlin.random.Random
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.data.repository.SubmissionQueueCoordinator
import net.hordeslop.studio.ui.StudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PseudoModelsTest {
    private val sampleModels = listOf(
        HordeModel(
            name = "Deliberate",
            baseline = "SD 1.5",
            workers = 5,
            queued = 0,
            etaSeconds = 8,
            defaultSteps = 26,
            defaultSampler = "k_dpmpp_2m",
            defaultScheduler = "karras",
            defaultClipSkip = 1,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 9f,
            suggestedWidth = 512,
            suggestedHeight = 768,
            modelStyle = "photorealistic",
        ),
        HordeModel(
            name = "MeinaMix",
            baseline = "SD 1.5",
            workers = 3,
            queued = 0,
            etaSeconds = 10,
            defaultSteps = 28,
            defaultSampler = "k_euler_a",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 5f,
            suggestedMaxCfg = 10f,
            suggestedWidth = 512,
            suggestedHeight = 512,
            modelStyle = "anime",
        ),
        HordeModel(
            name = "Juggernaut XL",
            baseline = "SDXL",
            workers = 8,
            queued = 1,
            etaSeconds = 12,
            defaultSteps = 32,
            defaultSampler = "k_dpmpp_2s_a",
            defaultScheduler = "karras",
            defaultClipSkip = 1,
            suggestedMinSteps = 22,
            suggestedMaxSteps = 45,
            suggestedMinCfg = 3.5f,
            suggestedMaxCfg = 8.5f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
            modelStyle = "photorealistic",
        ),
        HordeModel(
            name = "CyberRealistic Pony",
            baseline = "Pony",
            workers = 2,
            queued = 0,
            etaSeconds = 14,
            defaultSteps = 30,
            defaultSampler = "k_euler_a",
            defaultScheduler = "karras",
            defaultClipSkip = 2,
            suggestedMinSteps = 20,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 8f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Illustrious-XL",
            baseline = "Illustrious",
            workers = 6,
            queued = 0,
            etaSeconds = 11,
            defaultSteps = 28,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 8f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
            modelStyle = "anime",
        ),
        HordeModel(
            name = "OfflineAnime15",
            baseline = "SD 1.5",
            workers = 0,
            queued = 0,
            etaSeconds = 0,
            defaultSteps = 25,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 15,
            suggestedMaxSteps = 35,
            suggestedMinCfg = 5f,
            suggestedMaxCfg = 9f,
            suggestedWidth = 512,
            suggestedHeight = 512,
            tags = listOf("anime", "illustration"),
        ),
    )

    private fun baseSpec(
        selectedModels: List<String>,
        imageCount: Int = 1,
        lastRandomModel: String? = null,
    ): StudioSubmissionSpec = StudioSubmissionSpec(
        prompt = "a scenic mountain village at dawn",
        negativePrompt = "blurry, lowres",
        selectedModels = selectedModels,
        dispatchMode = MultiModelDispatchMode.COMBINED,
        activeStyle = null,
        activeStyles = emptyList(),
        seed = "42",
        steps = 40,
        cfg = 9.0f,
        clipSkip = 2,
        width = 768,
        height = 512,
        sampler = "k_heun",
        scheduler = "exponential",
        nsfw = false,
        censorNsfw = true,
        imageCount = imageCount,
        loras = listOf(
            AttachedLora(
                id = "lora-1",
                modelId = 100L,
                name = "TestLora",
                versionName = "v1",
                modelVersionId = 200L,
            ),
        ),
        tis = listOf(
            AttachedTi(
                id = "ti-1",
                modelId = 300L,
                modelVersionId = 301L,
                name = "TestTi",
                versionLabel = "v1",
                injectTi = TiInjectMode.NEGPROMPT,
            ),
        ),
        hiresFix = true,
        availableModels = sampleModels,
        lastRandomModel = lastRandomModel,
    )

    @Test
    fun letHordeDecideOmitsModelsKeyAndKeepsParametersUnlocked() {
        val spec = baseSpec(selectedModels = listOf(PseudoModel.LET_HORDE_DECIDE.displayName))
        val chunk = StyleContractEngine.buildSubmissionChunks(spec).single()
        assertFalse(chunk.payload.containsKey("models"))

        val params = chunk.payload["params"]!!.jsonObject
        assertEquals(40, params["steps"]?.jsonPrimitive?.intOrNull)
        assertEquals("k_heun", params["sampler_name"]?.jsonPrimitive?.content)

        val planned = SubmissionQueueCoordinator.planStudioSubmission(spec)
        assertEquals("Let Horde Decide", planned.jobs.single().modelsJoined)

        val state = StudioUiState(selectedModels = listOf(PseudoModel.LET_HORDE_DECIDE.displayName))
        assertEquals(PseudoModel.LET_HORDE_DECIDE, state.activePseudoModel)
        assertFalse(state.isPseudoModelLocked)
        assertFalse(state.isFieldLocked(StyleFieldLock.STEPS))
        assertFalse(state.isFieldLocked(StyleFieldLock.SIZE))
    }

    @Test
    fun randomModelPicksDifferentRealModelsAndAppliesModelDefaults() {
        val spec = baseSpec(
            selectedModels = listOf(PseudoModel.RANDOM_MODEL.displayName),
            imageCount = 25, // splits into 2 chunks (20 + 5)
            lastRandomModel = "Deliberate",
        )
        val chunks = StyleContractEngine.buildSubmissionChunks(spec, random = Random(1234))
        assertEquals(2, chunks.size)

        val firstModelName = chunks[0].payload["models"]!!.jsonArray.single().jsonPrimitive.content
        val secondModelName = chunks[1].payload["models"]!!.jsonArray.single().jsonPrimitive.content
        assertNotEquals("Deliberate", firstModelName)
        assertNotEquals(firstModelName, secondModelName)
        assertFalse(PseudoModels.isPseudoModelName(firstModelName))
        assertFalse(PseudoModels.isPseudoModelName(secondModelName))

        val pickedModel = sampleModels.first { it.name == firstModelName }
        val firstParams = chunks[0].payload["params"]!!.jsonObject
        assertEquals(pickedModel.defaultSteps, firstParams["steps"]?.jsonPrimitive?.intOrNull)
        assertEquals(pickedModel.defaultSampler, firstParams["sampler_name"]?.jsonPrimitive?.content)
        assertEquals(pickedModel.defaultScheduler, firstParams["scheduler"]?.jsonPrimitive?.content)
        assertEquals(pickedModel.defaultClipSkip, firstParams["clip_skip"]?.jsonPrimitive?.intOrNull)
        assertEquals(pickedModel.suggestedWidth, firstParams["width"]?.jsonPrimitive?.intOrNull)
        assertEquals(pickedModel.suggestedHeight, firstParams["height"]?.jsonPrimitive?.intOrNull)
        assertFalse(firstParams.containsKey("seed"))
        assertFalse(firstParams.containsKey("hires_fix"))
        assertFalse(firstParams.containsKey("loras"))
        assertFalse(firstParams.containsKey("tis"))
    }

    @Test
    fun baselineCategoryGroupsMatchCorrectModelsAndApplyGroupDefaults() {
        assertEquals(
            listOf("Deliberate"),
            PseudoModels.resolveGroupModels(PseudoModel.SD15_REALISTIC, sampleModels),
        )
        assertEquals(
            listOf("MeinaMix"),
            PseudoModels.resolveGroupModels(PseudoModel.SD15_ANIME, sampleModels),
        )
        assertEquals(
            listOf("Juggernaut XL", "CyberRealistic Pony"),
            PseudoModels.resolveGroupModels(PseudoModel.SDXL_REALISTIC, sampleModels),
        )
        assertEquals(
            listOf("Illustrious-XL"),
            PseudoModels.resolveGroupModels(PseudoModel.SDXL_ANIME, sampleModels),
        )

        val sdxlAnimeChunk = StyleContractEngine.buildSubmissionChunks(
            baseSpec(selectedModels = listOf(PseudoModel.SDXL_ANIME.displayName)),
        ).single()
        val sentModels = sdxlAnimeChunk.payload["models"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf("Illustrious-XL"), sentModels)

        val params = sdxlAnimeChunk.payload["params"]!!.jsonObject
        assertEquals(30, params["steps"]?.jsonPrimitive?.intOrNull)
        assertEquals(7.0f, params["cfg_scale"]?.jsonPrimitive?.floatOrNull)
        assertEquals(1024, params["width"]?.jsonPrimitive?.intOrNull)
        assertEquals(1024, params["height"]?.jsonPrimitive?.intOrNull)
        assertEquals("k_euler", params["sampler_name"]?.jsonPrimitive?.content)
        assertEquals("normal", params["scheduler"]?.jsonPrimitive?.content)
        assertFalse(params.containsKey("seed"))
        assertFalse(params.containsKey("hires_fix"))
        assertFalse(params.containsKey("loras"))
        assertFalse(params.containsKey("tis"))
    }

    @Test
    fun lockedPseudoModelsLockAllNonPromptParameterFieldsWhileKeepingModelPickerUnlocked() {
        val state = StudioUiState(selectedModels = listOf(PseudoModel.SD15_ANIME.displayName))
        assertTrue(state.isPseudoModelLocked)
        assertFalse(state.isFieldLocked(StyleFieldLock.MODEL))
        assertTrue(state.isFieldLocked(StyleFieldLock.STEPS))
        assertTrue(state.isFieldLocked(StyleFieldLock.CFG))
        assertTrue(state.isFieldLocked(StyleFieldLock.SAMPLER))
        assertTrue(state.isFieldLocked(StyleFieldLock.SCHEDULER))
        assertTrue(state.isFieldLocked(StyleFieldLock.CLIP_SKIP))
        assertTrue(state.isFieldLocked(StyleFieldLock.SIZE))
    }

    @Test
    fun pseudoModelsExposeDedicatedPseudoModelsCategoryInStyleSelector() {
        val pseudoStyles = PseudoModels.allAsStyles()
        assertEquals(PseudoModel.entries.size, pseudoStyles.size)
        assertTrue(pseudoStyles.all { it.categories == listOf(PseudoModels.STYLE_CATEGORY) })
        assertTrue(pseudoStyles.all { !it.inApi && !it.inRepo })
        assertEquals(PseudoModel.SD15_REALISTIC, PseudoModels.fromStyleId(PseudoModel.SD15_REALISTIC.styleId))

        val defaultState = StudioUiState()
        assertTrue(defaultState.styles.any { it.id == "none" })
        assertTrue(defaultState.styles.count { PseudoModels.isPseudoStyle(it) } == PseudoModel.entries.size)
    }
}
