package net.hordeslop.studio

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLEncoder
import java.util.Base64
import java.util.zip.Deflater
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.ModelDefaultsEntity
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.data.local.StyleCacheManager
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiVersionParentModelDto
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.GenerationCheckDto
import net.hordeslop.studio.data.remote.GenerationStatusDto
import net.hordeslop.studio.data.repository.HordecraftRepository
import net.hordeslop.studio.data.repository.SubmissionQueueCoordinator
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ImageMetadataExtractor
import net.hordeslop.studio.domain.ImageMetadataParameterFormatter
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.LiveRemoteGeneration
import net.hordeslop.studio.domain.LoraTriggerMode
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.domain.ParsedLoraSpec
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.StudioSubmissionSpec
import net.hordeslop.studio.domain.StyleContractEngine
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.testing.FakeCivitaiApiService
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Issue243MetadataBugsTest {

    private lateinit var harness: TestRepositoryHarness
    private lateinit var fakeHordeApi: RecordingHordeApiService
    private lateinit var fakeCivitaiApi: RecordingCivitaiApiService
    private val app: HordecraftApp get() = harness.app
    private val context: Context get() = harness.context
    private val json: Json get() = harness.json
    private val database: HordecraftDatabase get() = harness.database
    private val storageManager: WebpStorageManager get() = harness.storageManager
    private val repository: HordecraftRepository get() = harness.repository

    private class RecordingHordeApiService : FakeHordeApiService() {
        val submittedPayloads = mutableListOf<JsonObject>()
        var failNextSubmit = false

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto {
            if (failNextSubmit) {
                failNextSubmit = false
                error("Simulated transient submit failure")
            }
            submittedPayloads += payload
            return AsyncRequestResponseDto(id = "remote-${submittedPayloads.size}")
        }

        override suspend fun checkGeneration(id: String): GenerationCheckDto = GenerationCheckDto(done = false)
        override suspend fun getGenerationStatus(id: String): GenerationStatusDto = GenerationStatusDto(done = false)
        override suspend fun getImageRequestParameters(id: String): JsonObject = JsonObject(emptyMap())
        override suspend fun cancelGeneration(id: String): GenerationStatusDto = GenerationStatusDto(done = true)
    }

    private class RecordingCivitaiApiService : FakeCivitaiApiService() {
        val modelsById = mutableMapOf<Long, CivitaiModelDto>()
        val versionsById = mutableMapOf<Long, CivitaiModelVersionDto>()
        val requestedModelIds = mutableListOf<Long>()
        val requestedVersionIds = mutableListOf<Long>()
        var throwOnModelLookupIds = mutableSetOf<Long>()

        override suspend fun getModelById(authHeader: String?, id: Long): CivitaiModelDto {
            requestedModelIds += id
            if (id in throwOnModelLookupIds) error("HTTP 404")
            return modelsById[id] ?: CivitaiModelDto()
        }

        override suspend fun getModelVersionById(authHeader: String?, id: Long): CivitaiModelVersionDto {
            requestedVersionIds += id
            return versionsById[id] ?: CivitaiModelVersionDto()
        }
    }

    private fun createValidWebpBytes(): ByteArray = byteArrayOf(
        0x52, 0x49, 0x46, 0x46,
        0x24, 0x00, 0x00, 0x00,
        0x57, 0x45, 0x42, 0x50,
        0x56, 0x50, 0x38, 0x20,
        0x18, 0x00, 0x00, 0x00,
        0x30, 0x01, 0x00, 0x9d.toByte(),
        0x01, 0x2a, 0x01, 0x00,
        0x01, 0x00, 0x02, 0x00,
        0x34, 0x25, 0xa4.toByte(), 0x00,
        0x03, 0x70, 0x00, 0xfe.toByte(),
        0xfb.toByte(), 0x94.toByte(), 0x00, 0x00,
    )

    private fun compressBase64(text: String, nowrap: Boolean = false): String {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, nowrap)
        deflater.setInput(text.toByteArray(Charsets.UTF_8))
        deflater.finish()
        val buffer = ByteArray(1024)
        val out = ByteArrayOutputStream()
        while (!deflater.finished()) {
            val n = deflater.deflate(buffer)
            out.write(buffer, 0, n)
        }
        deflater.end()
        return Base64.getEncoder().encodeToString(out.toByteArray())
    }

    @Before
    fun setUp() {
        fakeHordeApi = RecordingHordeApiService()
        fakeCivitaiApi = RecordingCivitaiApiService()
        harness = TestRepositoryHarness(hordeApi = fakeHordeApi, civitaiApi = fakeCivitaiApi)
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun studioLorasStoreHumanNamesNeverUseModelIdAndFormatRichlyInMetadata() = runBlocking {
        val lora = AttachedLora(
            id = "lora_555",
            modelId = 555L,
            name = "Watercolor FX",
            versionName = "v2.0",
            modelVersionId = 8888L,
            baseModel = "SDXL 1.0",
            trainedWords = listOf("wc_fx"),
            strengthModel = 0.85f,
            strengthClip = 0.75f,
            useApiTrigger = true,
            triggerMode = LoraTriggerMode.RANDOM,
            useModelId = false,
        )
        val style = HordeStyle(
            id = "server-cinematic",
            name = "Cinematic API",
            source = "Styles API",
            model = "AlbedoBase XL (SDXL)",
            steps = 30,
            cfg = 6.0f,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            clipSkip = 2,
            width = 832,
            height = 1216,
            lockedFields = setOf(StyleFieldLock.CLIP_SKIP),
            inApi = true,
        )
        val spec = StudioSubmissionSpec(
            prompt = "sunlit valley",
            negativePrompt = "blurry",
            selectedModels = listOf("AlbedoBase XL (SDXL)"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = style,
            seed = "12345",
            steps = 30,
            cfg = 6.0f,
            clipSkip = 2,
            width = 832,
            height = 1216,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = listOf(lora),
            tis = emptyList(),
        )

        // 1. Outgoing Horde API payload must use modelVersionId (is_version = true), never modelId.
        val chunk = StyleContractEngine.buildSubmissionChunks(spec).single()
        val apiPayload = StyleContractEngine.prepareApiSubmissionPayload(chunk.payload)
        val apiLora = apiPayload["params"]!!.jsonObject["loras"]!!.jsonArray.single().jsonObject
        assertEquals("8888", apiLora["name"]!!.jsonPrimitive.content)
        assertEquals(true, apiLora["is_version"]!!.jsonPrimitive.booleanOrNull)
        assertFalse(apiPayload.containsKey("studio_loras"))
        assertFalse(apiPayload.containsKey("studio_style"))

        // 2. Stored submission JSON attaches studio_loras & studio_style provenance.
        val queued = SubmissionQueueCoordinator.planStudioSubmission(spec)
        val jobEntity = queued.jobs.single()
        val storedObj = json.parseToJsonElement(jobEntity.submittedPayloadJson).jsonObject
        assertTrue(storedObj.containsKey("studio_loras"))
        assertTrue(storedObj.containsKey("studio_style"))
        assertEquals("HordeSlop Studio", storedObj["generator"]?.jsonPrimitive?.content)

        // 3. Extracting metadata recovers full LoRA displayName, versionName, modelId, modelVersionId & marks internal.
        val extracted = ImageMetadataExtractor.parseRawMetadataText(jobEntity.submittedPayloadJson)!!
        assertFalse(extracted.isExternalSource)
        assertEquals(1, extracted.loraSpecs.size)
        val parsedLora = extracted.loraSpecs.single()
        assertEquals("8888", parsedLora.name)
        assertEquals("Watercolor FX", parsedLora.displayName)
        assertEquals("v2.0", parsedLora.versionName)
        assertEquals(555L, parsedLora.modelId)
        assertEquals(8888L, parsedLora.modelVersionId)
        assertEquals(false, parsedLora.useModelId)
        assertTrue(extracted.loras.single().contains("Watercolor FX"))

        val formattedParams = ImageMetadataParameterFormatter.formatParameters(extracted)
        val formattedLora = formattedParams.first { it.label == "LoRA" || it.label == "LoRAs" }
        assertTrue(formattedLora.value.contains("Watercolor FX"))
        assertTrue(formattedLora.value.contains("v2.0"))
        assertTrue(formattedLora.value.contains("8888"))

        // 4. Even if WebP EXIF omitted studio_loras, mergeSavedImageFallback recovers names from SavedImage.requestJson.
        val minimalExif = ImageMetadataExtractor.parseRawMetadataText(apiPayload.toString())!!
        assertNull(minimalExif.loraSpecs.single().displayName)
        val merged = ImageMetadataExtractor.mergeSavedImageFallback(
            extracted = minimalExif,
            requestJson = jobEntity.submittedPayloadJson,
            styleId = style.id,
            styleName = style.name,
            rawPrompt = spec.prompt,
            rawNegativePrompt = spec.negativePrompt,
        )
        assertEquals("Watercolor FX", merged.loraSpecs.single().displayName)
        assertFalse(merged.isExternalSource)

        // 5. MainViewModel.resolveMetadataLoraNames enriches numeric specs from attached/catalog LoRAs for inspect modals.
        val vm = MainViewModel(app)
        vm.upsertLora(lora)
        val enriched = vm.resolveMetadataLoraNames(minimalExif)
        assertEquals("Watercolor FX", enriched.loraSpecs.single().displayName)
        assertTrue(enriched.loras.single().contains("Watercolor FX"))
    }

    @Test
    fun versionIdIsNeverConfusedWithModelIdAndNoUnrelatedLoraIsSelected() = runBlocking {
        // Collision trap: an unrelated model happens to have modelId == 148291,
        // while the requested version 148291 belongs to parent modelId == 77.
        fakeCivitaiApi.modelsById[148291L] = CivitaiModelDto(
            id = 148291L,
            name = "WrongUnrelatedModel",
            type = "LORA",
            modelVersions = listOf(CivitaiModelVersionDto(id = 999999L, name = "vUnrelated")),
        )
        fakeCivitaiApi.modelsById[77L] = CivitaiModelDto(
            id = 77L,
            name = "RightVersionedLora",
            type = "LORA",
            modelVersions = listOf(
                CivitaiModelVersionDto(
                    id = 148291L,
                    name = "vReal",
                    baseModel = "SDXL 1.0",
                    trainedWords = listOf("right_trigger"),
                ),
            ),
        )
        fakeCivitaiApi.versionsById[148291L] = CivitaiModelVersionDto(
            id = 148291L,
            modelId = 77L,
            name = "vReal",
            baseModel = "SDXL 1.0",
            trainedWords = listOf("right_trigger"),
            model = CivitaiVersionParentModelDto(name = "RightVersionedLora", type = "LORA", nsfw = false),
        )

        // 1. Repository must fetch version endpoint first and NEVER touch unrelated model 148291.
        val resolved = repository.fetchCivitaiLoraById(modelId = 0L, preferredVersionId = 148291L)
        assertNotNull(resolved)
        assertEquals("RightVersionedLora", resolved!!.name)
        assertEquals(77L, resolved.modelId)
        assertEquals(148291L, resolved.modelVersionId)
        assertFalse(148291L in fakeCivitaiApi.requestedModelIds)

        // 2. Even if parent model lookup fails (HTTP 404), it must NOT fall back to getModelById(versionId)!
        fakeCivitaiApi.requestedModelIds.clear()
        fakeCivitaiApi.throwOnModelLookupIds.add(77L)
        val fallbackVersionOnly = repository.fetchCivitaiLoraById(modelId = 0L, preferredVersionId = 148291L)
        assertNotNull(fallbackVersionOnly)
        assertEquals("RightVersionedLora", fallbackVersionOnly!!.name)
        assertEquals(77L, fallbackVersionOnly.modelId)
        assertEquals(148291L, fallbackVersionOnly.modelVersionId)
        assertFalse(148291L in fakeCivitaiApi.requestedModelIds)

        // 3. StudioUiState.applyingParsedMetadata must never match catalog LoRA whose modelId == versionId.
        val unrelatedCatalogLora = AttachedLora(
            id = "lora_148291",
            modelId = 148291L,
            name = "WrongUnrelatedModel",
            versionName = "vUnrelated",
            modelVersionId = 999999L,
        )
        val baseState = StudioUiState(civitaiResultsLoras = listOf(unrelatedCatalogLora))
        val parsedStudioMeta = ParsedImageMetadata(
            format = "JSON",
            generatorSource = "HordeSlop Studio",
            prompt = "test",
            loraSpecs = listOf(
                ParsedLoraSpec(name = "148291", isVersion = true, strengthModel = 0.8f, strengthClip = 0.8f),
                ParsedLoraSpec(name = "259302", isVersion = true, strengthModel = 0.6f, strengthClip = 0.6f),
            ),
            isExternalSource = false,
        )
        val applied = baseState.applyingParsedMetadata(parsedStudioMeta)
        assertEquals(2, applied.loras.size)
        assertFalse(applied.loras.any { it.name == "WrongUnrelatedModel" })
        assertEquals(148291L, applied.loras[0].modelVersionId)
        assertEquals(0L, applied.loras[0].modelId)
        assertFalse(applied.loras[0].useModelId)
        assertEquals(259302L, applied.loras[1].modelVersionId)
        assertEquals(0L, applied.loras[1].modelId)

        // 4. Multiple unhydrated versioned LoRAs with modelId == 0L must not overwrite each other in upsertLora.
        val vm = MainViewModel(app)
        vm.studio.value.loras.map { it.id }.forEach { vm.removeLora(it) }
        vm.upsertLora(applied.loras[0])
        vm.upsertLora(applied.loras[1])
        assertEquals(2, vm.studio.value.loras.size)
    }

    @Test
    fun modelIdIsSupportedOnlyOnExternalGenerationsOrExplicitEditNeverInternalStudio() = runBlocking {
        // External Path 1: Background Collector adopts a remote job from AI Horde.
        val externalJsonWithModelIdAndOmittedFlag = """
            {
              "prompt": "external remote art",
              "models": ["AlbedoBase XL (SDXL)"],
              "params": {
                "steps": 24,
                "cfg_scale": 7.0,
                "loras": [
                  {"name": "54321", "model": 0.9, "clip": 0.9},
                  {"name": "65432", "is_version": false, "model": 0.7, "clip": 0.7},
                  {"name": "98765", "is_version": true, "model": 0.5, "clip": 0.5}
                ]
              }
            }
        """.trimIndent()
        val remoteLive = LiveRemoteGeneration(
            requestId = "ext-req-1",
            prompt = "external remote art",
            models = listOf("AlbedoBase XL (SDXL)"),
            rawRequestJson = externalJsonWithModelIdAndOmittedFlag,
            isTrackedLocally = false,
        )
        repository.adoptRemoteGeneration(remoteLive)
        val adoptedEntity = database.activeJobDao().findById("ext-req-1")!!
        val adoptedJob = HordeJob(
            id = adoptedEntity.id,
            requestId = adoptedEntity.requestId,
            prompt = adoptedEntity.prompt,
            negativePrompt = adoptedEntity.negativePrompt,
            models = listOf("AlbedoBase XL (SDXL)"),
            status = JobStatus.QUEUED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            submittedPayloadJson = adoptedEntity.submittedPayloadJson,
        )
        val stateFromCollector = StudioUiState().applyingJobParameters(adoptedJob)
        assertEquals(3, stateFromCollector.loras.size)
        // Omitted is_version -> useModelId = true on external
        assertTrue(stateFromCollector.loras[0].useModelId)
        assertEquals(54321L, stateFromCollector.loras[0].modelId)
        assertEquals(0L, stateFromCollector.loras[0].modelVersionId)
        // Explicit is_version = false -> useModelId = true
        assertTrue(stateFromCollector.loras[1].useModelId)
        assertEquals(65432L, stateFromCollector.loras[1].modelId)
        // Explicit is_version = true -> version ID
        assertFalse(stateFromCollector.loras[2].useModelId)
        assertEquals(98765L, stateFromCollector.loras[2].modelVersionId)

        // When re-submitting those imported LoRAs, StyleContractEngine only emits is_version=false for useModelId=true.
        val resubmitPayload = StyleContractEngine.buildSinglePayload(
            StudioSubmissionSpec(
                prompt = "external remote art",
                negativePrompt = "",
                selectedModels = listOf("AlbedoBase XL (SDXL)"),
                dispatchMode = MultiModelDispatchMode.COMBINED,
                activeStyle = null,
                seed = "",
                steps = 24,
                cfg = 7.0f,
                clipSkip = 1,
                width = 512,
                height = 512,
                sampler = "k_euler",
                scheduler = "normal",
                nsfw = false,
                censorNsfw = true,
                imageCount = 1,
                loras = stateFromCollector.loras,
                tis = emptyList(),
            ),
            chunkModels = listOf("AlbedoBase XL (SDXL)"),
            chunkN = 1,
        )["params"]!!.jsonObject["loras"]!!.jsonArray
        assertEquals("54321", resubmitPayload[0].jsonObject["name"]!!.jsonPrimitive.content)
        assertEquals(false, resubmitPayload[0].jsonObject["is_version"]!!.jsonPrimitive.booleanOrNull)
        assertEquals("98765", resubmitPayload[2].jsonObject["name"]!!.jsonPrimitive.content)
        assertEquals(true, resubmitPayload[2].jsonObject["is_version"]!!.jsonPrimitive.booleanOrNull)

        // External Path 2: Inspecting / importing an external image (ArtBot / unknown generator, no studio_loras).
        val externalExifJson = """
            {
              "generator": "ArtBot",
              "prompt": "imported external image",
              "models": ["AlbedoBase XL (SDXL)"],
              "params": {
                "loras": [{"name": "33445", "model": 0.8, "clip": 0.8}]
              }
            }
        """.trimIndent()
        val parsedExternalImage = ImageMetadataExtractor.parseRawMetadataText(externalExifJson)!!
        assertTrue(parsedExternalImage.isExternalSource)
        val stateFromExternalImage = StudioUiState().applyingParsedMetadata(parsedExternalImage)
        assertTrue(stateFromExternalImage.loras.single().useModelId)
        assertEquals(33445L, stateFromExternalImage.loras.single().modelId)

        // External Path 3: Importing a URL from another UI (ArtBot #share= link).
        val artBotShareJson = """
            {
              "prompt": "shared link image",
              "models": ["AlbedoBase XL (SDXL)"],
              "loras": [{"name": "66778", "strength": 0.7}]
            }
        """.trimIndent()
        val encoded = URLEncoder.encode(compressBase64(artBotShareJson, nowrap = false), "UTF-8")
        val urlParsed = GenerationUrlParser.parseString("https://artbot.site/create#share=$encoded")!!
        assertTrue(urlParsed.metadata.isExternalSource)
        val stateFromUrl = StudioUiState().applyingParsedMetadata(urlParsed.metadata)
        assertTrue(stateFromUrl.loras.single().useModelId)
        assertEquals(66778L, stateFromUrl.loras.single().modelId)

        // Internal Studio payload with omitted is_version MUST default to versionId (useModelId = false).
        val internalStudioJson = """
            {
              "generator": "HordeSlop Studio",
              "prompt": "internal image",
              "models": ["AlbedoBase XL (SDXL)"],
              "params": {
                "loras": [{"name": "33445", "model": 0.8, "clip": 0.8}]
              }
            }
        """.trimIndent()
        val parsedInternal = ImageMetadataExtractor.parseRawMetadataText(internalStudioJson)!!
        assertFalse(parsedInternal.isExternalSource)
        val stateFromInternal = StudioUiState().applyingParsedMetadata(parsedInternal)
        assertFalse(stateFromInternal.loras.single().useModelId)
        assertEquals(33445L, stateFromInternal.loras.single().modelVersionId)
        assertEquals(0L, stateFromInternal.loras.single().modelId)

        // Explicit user metadata edit setting is_version = false works even when source is Studio.
        val explicitEditMeta = ParsedImageMetadata(
            format = "JSON",
            generatorSource = "HordeSlop Studio",
            prompt = "edited",
            loraSpecs = listOf(ParsedLoraSpec(name = "11223", isVersion = false)),
            isExternalSource = false,
        )
        val stateFromExplicitEdit = StudioUiState().applyingParsedMetadata(explicitEditMeta)
        assertTrue(stateFromExplicitEdit.loras.single().useModelId)
        assertEquals(11223L, stateFromExplicitEdit.loras.single().modelId)
    }

    @Test
    fun utf8SmartQuotesAndPolishDiacriticsRoundTripAcrossDatabaseBackupAndWebpMetadata() = runBlocking {
        val utf8Prompt = "“Zdzisław Beksiński” — ‘surreal’ nightscape 🎨✨ & «gothic» cathedral"
        val utf8Negative = "“ugly”, ‘blurry’, słaby"
        val utf8LoraName = "Zdzisław’s “Surreal” LoRA 🖌️"
        val utf8StyleName = "Beksiński — Dark Oil"

        val lora = AttachedLora(
            id = "lora_utf8",
            modelId = 901L,
            name = utf8LoraName,
            versionName = "v1.0 — “Special”",
            modelVersionId = 9001L,
            strengthModel = 0.8f,
            strengthClip = 0.8f,
        )
        val style = HordeStyle(
            id = "style-utf8",
            name = utf8StyleName,
            source = "Styles Repo",
            model = "AlbedoBase XL (SDXL)",
            promptTemplate = "{p}, “painterly”",
            negativeTemplate = "{np}",
            inRepo = true,
        )
        val spec = StudioSubmissionSpec(
            prompt = utf8Prompt,
            negativePrompt = utf8Negative,
            selectedModels = listOf("AlbedoBase XL (SDXL)"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = style,
            seed = "424242",
            steps = 25,
            cfg = 7.0f,
            clipSkip = 1,
            width = 768,
            height = 768,
            sampler = "k_euler",
            scheduler = "normal",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = listOf(lora),
            tis = emptyList(),
        )

        val plan = SubmissionQueueCoordinator.planStudioSubmission(spec)
        val job = plan.jobs.single()
        database.activeJobDao().upsert(job)
        plan.historyEntries.forEach { database.promptHistoryDao().upsert(it) }

        // 1. Database round-trip (ActiveJobDao, PromptHistoryDao, SavedImageDao, BackupCodec)
        val dbJob = database.activeJobDao().findById(job.id)!!
        assertEquals("$utf8Prompt, “painterly”", dbJob.prompt)
        assertEquals(utf8Prompt, dbJob.rawPrompt)
        assertEquals(utf8Negative, dbJob.negativePrompt)
        assertTrue(dbJob.submittedPayloadJson.contains(utf8LoraName))
        assertTrue(dbJob.submittedPayloadJson.contains(utf8StyleName))

        val dbHistory = database.promptHistoryDao().observeAll().first().single()
        assertEquals("$utf8Prompt, “painterly”", dbHistory.prompt)
        assertEquals(utf8Prompt, dbHistory.rawPrompt)
        assertEquals(utf8Negative, dbHistory.negativePrompt)
        assertEquals(utf8StyleName, dbHistory.title)
        assertTrue(dbHistory.requestJson.contains("Beksiński"))

        val stored = storageManager.saveGeneratedWebp(
            rawBytes = createValidWebpBytes(),
            generationId = "utf8_img",
            requestId = job.requestId,
            prompt = utf8Prompt,
            negativePrompt = utf8Negative,
            model = "AlbedoBase XL (SDXL)",
            seed = "424242",
            steps = 25,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 768,
            height = 768,
            settings = AppSettings(keepImagesInInternalStorage = true, embedMetadataOnSave = true),
            requestJson = job.submittedPayloadJson,
            styleId = style.id,
            styleName = utf8StyleName,
            rawPrompt = utf8Prompt,
            rawNegativePrompt = utf8Negative,
            generatorName = "HordeSlop Studio",
        )
        val savedEntity = SavedImageEntity(
            id = "utf8_img",
            requestId = job.requestId,
            generationId = "utf8_img",
            fileUri = stored.uriString,
            prompt = utf8Prompt,
            negativePrompt = utf8Negative,
            model = "AlbedoBase XL (SDXL)",
            seed = "424242",
            steps = 25,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 768,
            height = 768,
            destinationLabel = stored.destinationLabel,
            isFavorite = false,
            partialFromCancel = false,
            requestJson = job.submittedPayloadJson,
            statusMetadataJson = "{}",
            createdAtMillis = System.currentTimeMillis(),
            styleId = style.id,
            styleName = utf8StyleName,
            rawPrompt = utf8Prompt,
            rawNegativePrompt = utf8Negative,
        )
        database.savedImageDao().upsert(savedEntity)
        val dbSaved = database.savedImageDao().findById("utf8_img")!!
        assertEquals(utf8Prompt, dbSaved.prompt)
        assertEquals(utf8Negative, dbSaved.negativePrompt)
        assertEquals(utf8StyleName, dbSaved.styleName)

        val backupJson = DatabaseBackupCodec.encodeJson(
            DatabaseBackupCodec.buildBundle(
                promptHistory = listOf(dbHistory),
                modelDefaults = emptyList(),
                savedImages = listOf(dbSaved),
                activeJobs = listOf(dbJob),
            ),
        )
        val decodedBackup = DatabaseBackupCodec.decodeJson(backupJson)
        assertEquals(utf8Prompt, decodedBackup.savedImages.single().prompt)
        assertEquals(utf8StyleName, decodedBackup.promptHistory.single().title)

        // 2. WebP EXIF metadata round-trip (ASCII ExifInterface UserComment corruption guard)
        val savedFile = File(Uri.parse(stored.uriString).path!!)
        val extracted = ImageMetadataExtractor.extractFromBytes(savedFile.readBytes())
        assertFalse(extracted.prompt.contains("?"))
        assertEquals("$utf8Prompt, “painterly”", extracted.prompt)
        assertEquals(utf8Prompt, extracted.rawPrompt)
        assertEquals(utf8Negative, extracted.negativePrompt)
        assertEquals(utf8StyleName, extracted.styleName)
        assertEquals(utf8LoraName, extracted.loraSpecs.single().displayName)
        assertEquals("v1.0 — “Special”", extracted.loraSpecs.single().versionName)
    }

    @Test
    fun sessionOpenVsColdStartParityAcrossHistoryImmediateResubmitAndImageImport() = runBlocking {
        val model = HordeModel(
            name = "AlbedoBase XL (SDXL)",
            baseline = "SDXL 1.0",
            workers = 5,
            queued = 0,
            etaSeconds = 5,
            defaultSteps = 28,
            defaultSampler = "k_dpmpp_2m",
            defaultScheduler = "karras",
            defaultClipSkip = 2,
            suggestedMinSteps = 10,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 3f,
            suggestedMaxCfg = 12f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        )
        val style = HordeStyle(
            id = "server-oil",
            name = "Oil Masterpiece",
            source = "Styles API",
            model = "AlbedoBase XL (SDXL)",
            steps = 32,
            cfg = 6.5f,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            clipSkip = 2,
            width = 832,
            height = 1216,
            lockedFields = setOf(StyleFieldLock.CLIP_SKIP),
            inApi = true,
        )
        val lora = AttachedLora(
            id = "lora_12",
            modelId = 12L,
            name = "OilBrush",
            versionName = "v3",
            modelVersionId = 1203L,
            baseModel = "SDXL 1.0",
            trainedWords = listOf("oil_brush"),
            strengthModel = 0.75f,
            strengthClip = 0.65f,
            useApiTrigger = true,
            triggerMode = LoraTriggerMode.ALL,
            versions = listOf(CivitaiVersion(id = 1203L, name = "v3", baseModel = "SDXL 1.0")),
        )
        val spec = StudioSubmissionSpec(
            prompt = "stormy lighthouse at dusk",
            negativePrompt = "blurry, watermark",
            selectedModels = listOf("AlbedoBase XL (SDXL)"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = style,
            seed = "998877",
            steps = 32,
            cfg = 6.5f,
            clipSkip = 2,
            width = 832,
            height = 1216,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = listOf(lora),
            tis = emptyList(),
        )

        val queued = SubmissionQueueCoordinator.planStudioSubmission(spec)
        val jobEntity = queued.jobs.single()
        database.activeJobDao().upsert(jobEntity)
        queued.historyEntries.forEach { database.promptHistoryDao().upsert(it) }
        val historyEntity = database.promptHistoryDao().observeAll().first().single()

        val historyRecord = PromptRecord(
            id = historyEntity.id,
            title = historyEntity.title,
            prompt = historyEntity.prompt,
            negativePrompt = historyEntity.negativePrompt,
            model = historyEntity.model,
            steps = historyEntity.steps,
            cfg = historyEntity.cfg,
            clipSkip = historyEntity.clipSkip,
            sampler = historyEntity.sampler,
            scheduler = historyEntity.scheduler,
            timestampMillis = historyEntity.timestampMillis,
            isFavorite = historyEntity.isFavorite,
            requestJson = historyEntity.requestJson,
            styleId = historyEntity.styleId,
            rawPrompt = historyEntity.rawPrompt,
            rawNegativePrompt = historyEntity.rawNegativePrompt,
        )

        val openSessionBase = StudioUiState(
            models = listOf(model),
            styles = listOf(HordeStyle(id = "none", name = "Raw Prompt", source = "None"), style),
            civitaiResultsLoras = listOf(lora),
        )
        // Cold-start session (app closed & reopened before network catalog/styles/Civitai queries finish)
        val coldStartBase = StudioUiState()

        // 1. Parity for Using History (#421: applies prompt & negative prompt only; non-prompt Studio settings stay intact)
        val openCustomBase = openSessionBase.copy(
            prompt = "existing open prompt",
            negativePrompt = "existing open negative",
            selectedModels = listOf("Juggernaut XL"),
            selectedStyleId = "none",
            selectedStyleIds = listOf("none"),
            steps = 22,
            cfg = 5.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
        )
        val coldCustomBase = coldStartBase.copy(
            prompt = "existing cold prompt",
            negativePrompt = "existing cold negative",
            selectedModels = listOf("DreamShaper"),
            selectedStyleId = "none",
            selectedStyleIds = listOf("none"),
            steps = 18,
            cfg = 8.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
        )
        val openHistoryState = openCustomBase.applyingHistoryRecord(historyRecord)
        val coldHistoryState = coldCustomBase.applyingHistoryRecord(historyRecord)
        assertEquals("stormy lighthouse at dusk", openHistoryState.prompt)
        assertEquals("blurry, watermark", openHistoryState.negativePrompt)
        assertEquals(openHistoryState.prompt, coldHistoryState.prompt)
        assertEquals(openHistoryState.negativePrompt, coldHistoryState.negativePrompt)
        assertEquals(listOf("Juggernaut XL"), openHistoryState.selectedModels)
        assertEquals(listOf("DreamShaper"), coldHistoryState.selectedModels)
        assertEquals("none", openHistoryState.selectedStyleId)
        assertEquals("none", coldHistoryState.selectedStyleId)
        assertEquals(22, openHistoryState.steps)
        assertEquals(18, coldHistoryState.steps)
        assertEquals(5.0f, openHistoryState.cfg, 0.01f)
        assertEquals(8.0f, coldHistoryState.cfg, 0.01f)
        assertTrue(openHistoryState.loras.isEmpty())
        assertTrue(coldHistoryState.loras.isEmpty())

        // 2. Parity for Immediate Resubmit (open session dispatch + resubmit from DB after restart)
        repository.dispatchLocalQueuedJob(jobEntity)
        val firstApiPayload = fakeHordeApi.submittedPayloads.last()
        assertFalse(firstApiPayload.containsKey("studio_style"))
        assertFalse(firstApiPayload.containsKey("studio_loras"))

        val reloadedJobEntity = database.activeJobDao().findById("remote-${fakeHordeApi.submittedPayloads.size}")!!
        assertTrue(reloadedJobEntity.submittedPayloadJson.contains("studio_style"))
        assertTrue(reloadedJobEntity.submittedPayloadJson.contains("studio_loras"))

        val hordeJob = HordeJob(
            id = reloadedJobEntity.id,
            requestId = reloadedJobEntity.requestId,
            prompt = reloadedJobEntity.prompt,
            negativePrompt = reloadedJobEntity.negativePrompt,
            models = listOf("AlbedoBase XL (SDXL)"),
            status = JobStatus.COMPLETED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 1,
            processing = 0,
            total = 1,
            submittedPayloadJson = reloadedJobEntity.submittedPayloadJson,
            seed = reloadedJobEntity.seed,
            styleId = reloadedJobEntity.styleId,
            styleName = reloadedJobEntity.styleName,
            rawPrompt = reloadedJobEntity.rawPrompt,
            rawNegativePrompt = reloadedJobEntity.rawNegativePrompt,
        )
        val resubmittedEntity = repository.resubmitJob(hordeJob, keepSameSeed = true)
        val resubmittedObj = json.parseToJsonElement(resubmittedEntity.submittedPayloadJson).jsonObject
        assertTrue(resubmittedObj.containsKey("studio_style"))
        assertTrue(resubmittedObj.containsKey("studio_loras"))
        assertEquals("998877", resubmittedObj["params"]!!.jsonObject["seed"]!!.jsonPrimitive.content)

        repository.dispatchLocalQueuedJob(resubmittedEntity)
        val secondApiPayload = fakeHordeApi.submittedPayloads.last()
        assertEquals(firstApiPayload, secondApiPayload)

        // 3. Parity for Importing Metadata (WebP EXIF -> open session vs cold-start session)
        val stored = storageManager.saveGeneratedWebp(
            rawBytes = createValidWebpBytes(),
            generationId = "parity_img",
            requestId = jobEntity.requestId,
            prompt = spec.prompt,
            negativePrompt = spec.negativePrompt,
            model = "AlbedoBase XL (SDXL)",
            seed = "998877",
            steps = 32,
            cfg = 6.5f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 832,
            height = 1216,
            settings = AppSettings(keepImagesInInternalStorage = true, embedMetadataOnSave = true),
            requestJson = jobEntity.submittedPayloadJson,
            styleId = style.id,
            styleName = style.name,
            rawPrompt = spec.prompt,
            rawNegativePrompt = spec.negativePrompt,
            generatorName = "HordeSlop Studio",
        )
        val savedFile = File(Uri.parse(stored.uriString).path!!)
        val extracted = ImageMetadataExtractor.extractFromBytes(savedFile.readBytes())
        val openImportState = openSessionBase.applyingParsedMetadata(extracted)
        val coldImportState = coldStartBase.applyingParsedMetadata(extracted)
        assertEquals(openImportState.prompt, coldImportState.prompt)
        assertEquals(openImportState.negativePrompt, coldImportState.negativePrompt)
        assertEquals(openImportState.selectedStyleId, coldImportState.selectedStyleId)
        assertEquals(openImportState.selectedModels, coldImportState.selectedModels)
        assertEquals(openImportState.loras.single().name, coldImportState.loras.single().name)
        assertEquals(openImportState.loras.single().modelVersionId, coldImportState.loras.single().modelVersionId)
        assertEquals(openImportState.loras.single().useModelId, coldImportState.loras.single().useModelId)

        // 4. Cached models & styles snapshots load offline on cold-start startup
        database.modelDefaultsDao().upsert(
            ModelDefaultsEntity(
                modelName = model.name,
                steps = model.defaultSteps,
                sampler = model.defaultSampler,
                scheduler = model.defaultScheduler,
                clipSkip = model.defaultClipSkip,
            ),
        )
        StyleCacheManager(context = context, json = json).saveCachedApiBundle(listOf(style))
        assertTrue(repository.loadCachedModelsSnapshot()?.any { it.name == model.name } == true)
        assertTrue(repository.loadCachedStylesSnapshot()?.any { it.id == style.id } == true)
    }
}
