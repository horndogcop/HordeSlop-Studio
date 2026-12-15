package net.hordeslop.studio.domain

import kotlin.random.Random
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.data.repository.SubmissionQueueCoordinator
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        StyleFieldLock.entries.forEach { lock ->
            assertFalse(state.isFieldLocked(lock))
        }
    }

    @Test
    fun randomModelAndGroupPseudoModelsResolveToMultiModelAnySelectedWithEditableDefaults() {
        val initial = StudioUiState(
            models = sampleModels,
            selectedModels = listOf("Deliberate"),
            multiModelEnabled = false,
            dispatchMode = MultiModelDispatchMode.FAN_OUT,
            seed = "999",
            hiresFix = true,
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
        )

        val randomApplied = MainViewModel.applyPseudoModelToState(initial, PseudoModel.RANDOM_MODEL)
        assertTrue(randomApplied.multiModelEnabled)
        assertEquals(MultiModelDispatchMode.COMBINED, randomApplied.dispatchMode)
        assertEquals(
            PseudoModels.resolveGroupModels(PseudoModel.RANDOM_MODEL, sampleModels),
            randomApplied.selectedModels,
        )
        assertFalse(randomApplied.selectedModels.contains("OfflineAnime15"))
        assertTrue(randomApplied.selectedModels.none { PseudoModels.isPseudoModelName(it) })
        assertEquals(30, randomApplied.steps)
        assertEquals(1024, randomApplied.width)
        assertEquals(1024, randomApplied.height)
        assertEquals("999", randomApplied.seed)
        assertTrue(randomApplied.hiresFix)
        assertEquals(1, randomApplied.loras.size)
        assertEquals(1, randomApplied.tis.size)
        StyleFieldLock.entries.forEach { lock ->
            assertFalse(randomApplied.isFieldLocked(lock))
        }

        val sd15AnimeApplied = MainViewModel.applyPseudoModelToState(initial, PseudoModel.SD15_ANIME)
        assertTrue(sd15AnimeApplied.multiModelEnabled)
        assertEquals(MultiModelDispatchMode.COMBINED, sd15AnimeApplied.dispatchMode)
        assertEquals(listOf("MeinaMix"), sd15AnimeApplied.selectedModels)
        assertEquals(28, sd15AnimeApplied.steps)
        assertEquals(512, sd15AnimeApplied.width)
        assertEquals(512, sd15AnimeApplied.height)
        assertEquals("k_euler", sd15AnimeApplied.sampler)
        assertEquals("normal", sd15AnimeApplied.scheduler)
        assertEquals(1, sd15AnimeApplied.loras.size)
        assertEquals(1, sd15AnimeApplied.tis.size)
    }

    @Test
    fun baselineCategoryGroupsMatchCorrectModelsAndBuildSubmissionChunksPreservesUserEdits() {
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

        val resolvedSdxlRealistic = MainViewModel.applyPseudoModelToState(
            StudioUiState(models = sampleModels),
            PseudoModel.SDXL_REALISTIC,
        )
        val userCustomizedSpec = baseSpec(
            selectedModels = resolvedSdxlRealistic.selectedModels,
        )
        val chunk = StyleContractEngine.buildSubmissionChunks(userCustomizedSpec).single()
        val sentModels = chunk.payload["models"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf("Juggernaut XL", "CyberRealistic Pony"), sentModels)

        val params = chunk.payload["params"]!!.jsonObject
        assertEquals(40, params["steps"]?.jsonPrimitive?.intOrNull)
        assertEquals(9.0f, params["cfg_scale"]?.jsonPrimitive?.floatOrNull)
        assertEquals(2, params["clip_skip"]?.jsonPrimitive?.intOrNull)
        assertEquals(768, params["width"]?.jsonPrimitive?.intOrNull)
        assertEquals(512, params["height"]?.jsonPrimitive?.intOrNull)
        assertEquals("k_heun", params["sampler_name"]?.jsonPrimitive?.content)
        assertEquals("exponential", params["scheduler"]?.jsonPrimitive?.content)
        assertEquals("42", params["seed"]?.jsonPrimitive?.content)
        assertTrue(params["hires_fix"]?.jsonPrimitive?.content?.toBoolean() == true)
        assertTrue(params.containsKey("loras"))
        assertTrue(params.containsKey("tis"))

        // Even legacy persisted group pseudo-model names resolve models without overwriting user params/LoRAs/TIs
        val legacyChunk = StyleContractEngine.buildSubmissionChunks(
            baseSpec(selectedModels = listOf(PseudoModel.SDXL_ANIME.displayName)),
        ).single()
        assertEquals(
            listOf("Illustrious-XL"),
            legacyChunk.payload["models"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        val legacyParams = legacyChunk.payload["params"]!!.jsonObject
        assertEquals(40, legacyParams["steps"]?.jsonPrimitive?.intOrNull)
        assertEquals(768, legacyParams["width"]?.jsonPrimitive?.intOrNull)
        assertTrue(legacyParams.containsKey("loras"))
        assertTrue(legacyParams.containsKey("tis"))
    }

    @Test
    fun pseudoModelsNeverLockAnyParameterFields() {
        for (pseudo in PseudoModel.entries) {
            assertTrue(PseudoModels.toStyle(pseudo).lockedFields.isEmpty())
            val state = StudioUiState(
                models = sampleModels,
                selectedModels = listOf(pseudo.displayName),
            )
            StyleFieldLock.entries.forEach { lock ->
                assertFalse(
                    "Expected $lock to remain unlocked for ${pseudo.displayName}",
                    state.isFieldLocked(lock),
                )
            }
        }
    }

    @Test
    fun pseudoModelsAreExcludedFromDefaultStylesAndLegacyPseudoStyleIdsResolveToNone() {
        val defaultState = StudioUiState()
        assertTrue(defaultState.styles.any { it.id == "none" })
        assertTrue(defaultState.styles.none { PseudoModels.isPseudoStyle(it) })

        val legacyState = StudioUiState(
            selectedStyleId = PseudoModel.SD15_REALISTIC.styleId,
            selectedStyleIds = listOf(PseudoModel.SD15_REALISTIC.styleId),
        )
        assertEquals("none", legacyState.activeStyle?.id)
        assertEquals(listOf("none"), legacyState.activeStyles.map { it.id })
        assertEquals(null, legacyState.activePseudoModel)
    }
}
