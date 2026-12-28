package net.hordeslop.studio.domain

import kotlin.random.Random
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelDispatchAndPresetTest {

    private val modelA = HordeModel(
        name = "Pony Diffusion V6 XL",
        baseline = "stable_diffusion_xl",
        workers = 5,
        defaultSteps = 28,
        defaultSampler = "k_euler_a",
        defaultScheduler = "karras",
        defaultClipSkip = 2,
        suggestedWidth = 832,
        suggestedHeight = 1216,
    )

    private val modelB = HordeModel(
        name = "Standard SDXL Check",
        baseline = "stable_diffusion_xl",
        workers = 3,
        defaultSteps = 30,
        defaultSampler = "k_dpmpp_2m",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedWidth = 1024,
        suggestedHeight = 1024,
    )

    private val offlineModel = HordeModel(
        name = "Offline Model",
        baseline = "stable_diffusion_xl",
        workers = 0,
        defaultSteps = 20,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
    )

    private fun baseSpec(
        mode: ModelSelectionDispatchMode,
        selectedModels: List<String> = listOf(modelA.name, modelB.name, offlineModel.name),
        hasManualOverrides: Boolean = false,
        modelPresets: Map<String, UserModelPreset> = emptyMap(),
        categoryPresets: Map<ModelBaselineKind, UserModelPreset> = emptyMap(),
        legacyModelDefaults: Map<String, UserModelPreset> = emptyMap(),
    ): StudioSubmissionSpec = StudioSubmissionSpec(
        prompt = "test prompt",
        negativePrompt = "blurry",
        selectedModels = selectedModels,
        dispatchMode = MultiModelDispatchMode.COMBINED,
        activeStyle = null,
        seed = "42",
        steps = 22,
        cfg = 6.5f,
        clipSkip = 1,
        width = 768,
        height = 768,
        sampler = "k_euler",
        scheduler = "simple",
        nsfw = false,
        censorNsfw = true,
        imageCount = 1,
        loras = emptyList(),
        tis = emptyList(),
        availableModels = listOf(modelA, modelB, offlineModel),
        modelSelectionDispatchMode = mode,
        hasManualGenerationOverrides = hasManualOverrides,
        modelPresets = modelPresets,
        categoryPresets = categoryPresets,
        legacyModelDefaults = legacyModelDefaults,
    )

    @Test
    fun hordeChosenModeSubmitsAllSelectedModelsInSinglePayload() {
        val chunks = StyleContractEngine.buildSubmissionChunks(
            baseSpec(ModelSelectionDispatchMode.HORDE_CHOSEN),
            random = Random(1),
        )
        assertEquals(1, chunks.size)
        val payloadModels = chunks.first().payload["models"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf(modelA.name, modelB.name, offlineModel.name), payloadModels)
        assertEquals(22, chunks.first().steps)
    }

    @Test
    fun appChosenModePrefersActiveWorkersAndAppliesExactModelPresetFirst() {
        val modelPreset = UserModelPreset(
            steps = 40,
            cfg = 5.5f,
            sampler = "k_dpmpp_sde",
            scheduler = "karras",
            clipSkip = 2,
            width = 1024,
            height = 1024,
        )
        val categoryPreset = UserModelPreset(
            steps = 18,
            cfg = 4.0f,
            sampler = "k_euler",
            scheduler = "normal",
            clipSkip = 1,
            width = 512,
            height = 512,
        )
        val legacyDefaults = UserModelPreset(
            steps = 33,
            cfg = null,
            sampler = "ddim",
            scheduler = "normal",
            clipSkip = 2,
        )
        val chunks = StyleContractEngine.buildSubmissionChunks(
            baseSpec(
                mode = ModelSelectionDispatchMode.APP_CHOSEN,
                selectedModels = listOf(modelA.name, offlineModel.name),
                modelPresets = mapOf(modelA.name to modelPreset),
                categoryPresets = mapOf(ModelBaselineKind.PONY to categoryPreset),
                legacyModelDefaults = mapOf(modelA.name to legacyDefaults),
            ),
            random = Random(7),
        )
        assertEquals(1, chunks.size)
        val chunk = chunks.first()
        assertEquals(listOf(modelA.name), chunk.models)
        assertEquals(40, chunk.steps)
        assertEquals(5.5f, chunk.cfg!!, 0.001f)
        assertEquals("k_dpmpp_sde", chunk.sampler)
        assertEquals("karras", chunk.scheduler)
        assertEquals(2, chunk.clipSkip)
        assertEquals(1024, chunk.width)
        assertEquals(1024, chunk.height)
    }

    @Test
    fun appChosenModeFallsBackToCategoryPresetAndRespectsManualOverrides() {
        val categoryPreset = UserModelPreset(
            steps = 25,
            cfg = 4.5f,
            sampler = "k_euler_a",
            scheduler = "karras",
            clipSkip = 2,
            width = 896,
            height = 1152,
        )
        val resolvedPreset = ModelPresetResolver.resolvePreset(
            chosenModel = modelA,
            modelPresets = emptyMap(),
            categoryPresets = mapOf(ModelBaselineKind.PONY to categoryPreset),
            legacyModelDefaults = emptyMap(),
        )
        assertEquals(categoryPreset, resolvedPreset)

        // When user has NOT manually overridden settings, category preset applies
        val autoApplied = StyleContractEngine.buildSubmissionChunks(
            baseSpec(
                mode = ModelSelectionDispatchMode.APP_CHOSEN,
                selectedModels = listOf(modelA.name, offlineModel.name),
                hasManualOverrides = false,
                categoryPresets = mapOf(ModelBaselineKind.PONY to categoryPreset),
            ),
            random = Random(3),
        ).first()
        assertEquals(listOf(modelA.name), autoApplied.models)
        assertEquals(25, autoApplied.steps)
        assertEquals(896, autoApplied.width)
        assertEquals(1152, autoApplied.height)

        // When user HAS manually overridden settings, user params are preserved
        val preserved = StyleContractEngine.buildSubmissionChunks(
            baseSpec(
                mode = ModelSelectionDispatchMode.APP_CHOSEN,
                selectedModels = listOf(modelA.name, offlineModel.name),
                hasManualOverrides = true,
                categoryPresets = mapOf(ModelBaselineKind.PONY to categoryPreset),
            ),
            random = Random(3),
        ).first()
        assertEquals(listOf(modelA.name), preserved.models)
        assertEquals(22, preserved.steps)
        assertEquals(6.5f, preserved.cfg!!, 0.001f)
        assertEquals("k_euler", preserved.sampler)
        assertEquals("simple", preserved.scheduler)
        assertEquals(768, preserved.width)
        assertEquals(768, preserved.height)
    }

    @Test
    fun backupRoundTripsModelDispatchModeAndPresets() {
        val modelPreset = UserModelPreset(steps = 36, cfg = 6.0f, sampler = "k_euler_a", scheduler = "karras", clipSkip = 2, width = 832, height = 1216)
        val catPreset = UserModelPreset(steps = 28, cfg = 5.0f, sampler = "k_dpmpp_2m", scheduler = "normal", clipSkip = 2)
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = AppSettings(
                modelSelectionDispatchMode = ModelSelectionDispatchMode.APP_CHOSEN,
                modelPresets = mapOf(modelA.name to modelPreset),
                categoryPresets = mapOf(ModelBaselineKind.PONY to catPreset),
            ),
        )
        val encoded = DatabaseBackupCodec.encodeJson(bundle)
        val decoded = DatabaseBackupCodec.decodeJson(encoded)
        val merged = DatabaseBackupCodec.mergeSettings(requireNotNull(decoded.appSettings), AppSettings())

        assertEquals(ModelSelectionDispatchMode.APP_CHOSEN, merged.modelSelectionDispatchMode)
        assertEquals(modelPreset, merged.modelPresets[modelA.name])
        assertEquals(catPreset, merged.categoryPresets[ModelBaselineKind.PONY])
        assertTrue(merged.modelPresets.containsKey(modelA.name))
    }

    @Test
    fun appChosenModeAvoidsRepeatingImmediatelyPrecedingPickWhenMultipleActiveModelsExist() {
        val candidates = listOf(modelA.name, modelB.name, offlineModel.name)
        repeat(10) { seed ->
            val (picked, _) = ModelPresetResolver.pickCandidateModel(
                candidateNames = candidates,
                availableModels = listOf(modelA, modelB, offlineModel),
                random = Random(seed),
                excludeModel = modelA.name,
            )
            assertEquals(modelB.name, picked)
        }

        // Single request honoring lastAppPickedModel
        val nextChunks = StyleContractEngine.buildSubmissionChunks(
            baseSpec(
                mode = ModelSelectionDispatchMode.APP_CHOSEN,
                selectedModels = candidates,
            ).copy(lastAppPickedModel = modelB.name),
            random = Random(42),
        )
        assertEquals(1, nextChunks.size)
        assertEquals(listOf(modelA.name), nextChunks.first().models)

        // Multi-chunk (imageCount = 25 -> chunks of 20 + 5) alternates between modelB and modelA
        val multiChunks = StyleContractEngine.buildSubmissionChunks(
            baseSpec(
                mode = ModelSelectionDispatchMode.APP_CHOSEN,
                selectedModels = candidates,
            ).copy(imageCount = 25, lastAppPickedModel = modelA.name),
            random = Random(0),
        )
        assertEquals(2, multiChunks.size)
        assertEquals(listOf(modelB.name), multiChunks[0].models)
        assertEquals(listOf(modelA.name), multiChunks[1].models)
    }
}
