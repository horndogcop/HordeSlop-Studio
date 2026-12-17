package net.hordeslop.studio.data.repository

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.PromptHistoryEntity
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.data.local.toDomain
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.LiveRemoteGeneration
import net.hordeslop.studio.domain.RequestWarning
import net.hordeslop.studio.domain.SavedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ActiveJobFactoryAndMapperTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun seqIdGen(): () -> String {
        val counter = AtomicInteger(0)
        return { "seq${counter.incrementAndGet()}" }
    }

    @Test
    fun buildRerollJobStripsSeedAndForcesSingleImageCount() {
        val image = SavedImage(
            id = "img_1",
            requestId = "req_1",
            generationId = "gen_1",
            fileUri = "file:///tmp/1.webp",
            prompt = "mountain temple",
            negativePrompt = "blurry",
            model = "Deliberate",
            seed = "998877",
            steps = 28,
            cfg = 6.5f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 768,
            height = 1024,
            destinationLabel = "Downloads",
            isFavorite = true,
            partialFromCancel = false,
            requestJson = """
                {
                  "prompt": "mountain temple ### blurry",
                  "models": ["Deliberate"],
                  "params": {
                    "seed": "998877",
                    "n": 4,
                    "steps": 28,
                    "cfg_scale": 6.5
                  }
                }
            """.trimIndent(),
            statusMetadataJson = "{}",
            createdAtMillis = 1_000L,
            styleId = "style_1",
            styleName = "Painterly",
            rawPrompt = "mountain",
            rawNegativePrompt = "lowres",
        )

        val entity = ActiveJobFactory.buildRerollJob(
            image = image,
            json = json,
            nowMillis = 5_000L,
            idGenerator = seqIdGen(),
        )

        assertEquals("local_seq1", entity.id)
        assertEquals("", entity.requestId)
        assertEquals(JobStatus.LOCAL_QUEUED.name, entity.status)
        assertEquals(1, entity.total)
        assertEquals("", entity.seed)
        assertEquals("style_1", entity.styleId)
        assertEquals("Painterly", entity.styleName)
        assertEquals(5_000L, entity.createdAtMillis)

        val payloadObj = json.parseToJsonElement(entity.submittedPayloadJson).jsonObject
        val paramsObj = payloadObj["params"]!!.jsonObject
        assertFalse(paramsObj.containsKey("seed"))
        assertEquals(1, paramsObj["n"]!!.jsonPrimitive.intOrNull)
    }

    @Test
    fun buildResubmitJobHonorsKeepSameSeedAndThrowsWhenSeedMissing() {
        val baseJob = HordeJob(
            id = "job_1",
            requestId = "req_1",
            prompt = "aurora skyline",
            negativePrompt = "noise",
            models = listOf("Juggernaut XL"),
            status = JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 2,
            submittedPayloadJson = """
                {
                  "prompt": "aurora skyline ### noise",
                  "models": ["Juggernaut XL"],
                  "params": {
                    "n": 2,
                    "seed": "424242",
                    "steps": 30,
                    "cfg_scale": 7.0
                  }
                }
            """.trimIndent(),
            seed = "424242",
            styleId = "st_1",
            styleName = "Night",
            rawPrompt = "aurora",
            rawNegativePrompt = "grain",
        )

        val sameSeedJob = ActiveJobFactory.buildResubmitJob(
            job = baseJob,
            existingEntity = null,
            keepSameSeed = true,
            json = json,
            nowMillis = 6_000L,
            idGenerator = seqIdGen(),
        )
        assertEquals("424242", sameSeedJob.seed)
        assertEquals(2, sameSeedJob.total)
        assertEquals("424242", json.parseToJsonElement(sameSeedJob.submittedPayloadJson).jsonObject["params"]!!.jsonObject["seed"]!!.jsonPrimitive.content)

        val newSeedJob = ActiveJobFactory.buildResubmitJob(
            job = baseJob,
            existingEntity = null,
            keepSameSeed = false,
            json = json,
            nowMillis = 6_001L,
            idGenerator = seqIdGen(),
        )
        assertEquals("", newSeedJob.seed)
        assertFalse(json.parseToJsonElement(newSeedJob.submittedPayloadJson).jsonObject["params"]!!.jsonObject.containsKey("seed"))

        val noSeedJob = baseJob.copy(
            seed = "",
            submittedPayloadJson = """{"prompt":"aurora skyline","params":{"n":1}}""",
        )
        try {
            ActiveJobFactory.buildResubmitJob(
                job = noSeedJob,
                existingEntity = null,
                keepSameSeed = true,
                json = json,
            )
            fail("Expected IllegalStateException when keepSameSeed is true and no seed exists")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message!!.contains("No seed is available"))
        }
    }

    @Test
    fun buildResubmitJobSupportsOverridesForNsfwAndClipSkip() {
        val baseJob = HordeJob(
            id = "job_override",
            requestId = "req_override",
            prompt = "pony art",
            negativePrompt = "blurry",
            models = listOf("Pony Diffusion XL"),
            status = JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            submittedPayloadJson = """
                {
                  "prompt": "pony art ### blurry",
                  "models": ["Pony Diffusion XL"],
                  "nsfw": false,
                  "censor_nsfw": true,
                  "params": {
                    "seed": "777",
                    "clip_skip": 1,
                    "steps": 25
                  }
                }
            """.trimIndent(),
            seed = "777",
        )

        val clipSkipJob = ActiveJobFactory.buildResubmitJob(
            job = baseJob,
            existingEntity = null,
            keepSameSeed = true,
            overrideClipSkip = 2,
            json = json,
        )
        assertEquals(2, clipSkipJob.clipSkip)
        val clipParams = json.parseToJsonElement(clipSkipJob.submittedPayloadJson).jsonObject["params"]!!.jsonObject
        assertEquals(2, clipParams["clip_skip"]!!.jsonPrimitive.intOrNull)

        val nsfwJob = ActiveJobFactory.buildResubmitJob(
            job = baseJob,
            existingEntity = null,
            keepSameSeed = false,
            overrideNsfw = true,
            overrideCensorNsfw = false,
            json = json,
        )
        val nsfwPayload = json.parseToJsonElement(nsfwJob.submittedPayloadJson).jsonObject
        assertEquals(true, nsfwPayload["nsfw"]!!.jsonPrimitive.booleanOrNull)
        assertEquals(false, nsfwPayload["censor_nsfw"]!!.jsonPrimitive.booleanOrNull)
        assertEquals("", nsfwJob.seed)
    }

    @Test
    fun buildOrMergeAdoptedJobHandlesNewAndExistingEntities() {
        val live = LiveRemoteGeneration(
            requestId = "remote-req-1234",
            prompt = "cyberpunk canal",
            negativePrompt = "foggy",
            models = listOf("Deliberate", "DreamShaper"),
            steps = null,
            cfg = null,
            clipSkip = null,
            sampler = null,
            scheduler = null,
            width = null,
            height = null,
            seed = "77",
            imageCount = 3,
            finished = 1,
            processing = 1,
            waiting = 1,
            queuePosition = 4,
            waitTimeSeconds = 12,
        )

        val created = ActiveJobFactory.buildOrMergeAdoptedJob(
            existing = null,
            live = live,
            externalRawRequestJson = """{"generator":"AI Horde (External)"}""",
            nowMillis = 9_000L,
        )
        assertEquals("remote-req-1234", created.id)
        assertEquals(JobStatus.PROCESSING.name, created.status)
        assertEquals("Deliberate||DreamShaper", created.modelsJoined)
        assertEquals(3, created.total)
        assertEquals(30, created.steps)
        assertEquals(512, created.width)
        assertFalse(created.dismissed)

        val existing = created.copy(
            prompt = "preserved local prompt",
            status = JobStatus.COMPLETED.name,
            finished = 2,
            dismissed = true,
            dismissedAtFinishedCount = 2,
        )
        val merged = ActiveJobFactory.buildOrMergeAdoptedJob(
            existing = existing,
            live = live.copy(prompt = "", finished = 1),
            externalRawRequestJson = """{"generator":"other"}""",
            nowMillis = 9_500L,
        )
        assertEquals("preserved local prompt", merged.prompt)
        assertEquals(JobStatus.COMPLETED.name, merged.status)
        assertEquals(2, merged.finished)
        assertFalse(merged.dismissed)
        assertEquals(0, merged.dismissedAtFinishedCount)
    }

    @Test
    fun entityToDomainMappersPreserveAllFields() {
        val savedEntity = SavedImageEntity(
            id = "img_9",
            requestId = "req_9",
            generationId = "gen_9",
            fileUri = "content://media/9",
            prompt = "forest shrine",
            negativePrompt = "blur",
            model = "Deliberate",
            seed = "101",
            steps = 24,
            cfg = 7.5f,
            clipSkip = 2,
            sampler = "k_euler_a",
            scheduler = "karras",
            width = 640,
            height = 896,
            destinationLabel = "Pictures",
            isFavorite = true,
            partialFromCancel = true,
            requestJson = """{"prompt":"forest shrine"}""",
            statusMetadataJson = """{"worker":"w1"}""",
            createdAtMillis = 123_456L,
            styleId = "shrine",
            styleName = "Shrine Style",
            rawPrompt = "shrine",
            rawNegativePrompt = "low",
        )
        val savedDomain = savedEntity.toDomain()
        assertEquals(savedEntity.id, savedDomain.id)
        assertEquals(savedEntity.requestId, savedDomain.requestId)
        assertEquals(savedEntity.generationId, savedDomain.generationId)
        assertEquals(savedEntity.fileUri, savedDomain.fileUri)
        assertEquals(savedEntity.prompt, savedDomain.prompt)
        assertEquals(savedEntity.negativePrompt, savedDomain.negativePrompt)
        assertEquals(savedEntity.model, savedDomain.model)
        assertEquals(savedEntity.seed, savedDomain.seed)
        assertEquals(savedEntity.steps, savedDomain.steps)
        assertEquals(savedEntity.cfg, savedDomain.cfg)
        assertEquals(savedEntity.clipSkip, savedDomain.clipSkip)
        assertEquals(savedEntity.sampler, savedDomain.sampler)
        assertEquals(savedEntity.scheduler, savedDomain.scheduler)
        assertEquals(savedEntity.width, savedDomain.width)
        assertEquals(savedEntity.height, savedDomain.height)
        assertEquals(savedEntity.destinationLabel, savedDomain.destinationLabel)
        assertEquals(savedEntity.isFavorite, savedDomain.isFavorite)
        assertEquals(savedEntity.partialFromCancel, savedDomain.partialFromCancel)
        assertEquals(savedEntity.requestJson, savedDomain.requestJson)
        assertEquals(savedEntity.statusMetadataJson, savedDomain.statusMetadataJson)
        assertEquals(savedEntity.createdAtMillis, savedDomain.createdAtMillis)
        assertEquals(savedEntity.styleId, savedDomain.styleId)
        assertEquals(savedEntity.styleName, savedDomain.styleName)
        assertEquals(savedEntity.rawPrompt, savedDomain.rawPrompt)
        assertEquals(savedEntity.rawNegativePrompt, savedDomain.rawNegativePrompt)

        val historyEntity = PromptHistoryEntity(
            id = "h_9",
            title = "Shrine Style",
            prompt = "forest shrine",
            negativePrompt = "blur",
            model = "Deliberate",
            steps = 24,
            cfg = 7.5f,
            clipSkip = 2,
            sampler = "k_euler_a",
            scheduler = "karras",
            timestampMillis = 999L,
            isFavorite = true,
            requestJson = """{"prompt":"forest shrine"}""",
            styleId = "shrine",
            rawPrompt = "shrine",
            rawNegativePrompt = "low",
        )
        val historyDomain = historyEntity.toDomain()
        assertEquals(historyEntity.id, historyDomain.id)
        assertEquals(historyEntity.title, historyDomain.title)
        assertEquals(historyEntity.requestJson, historyDomain.requestJson)
        assertEquals(historyEntity.styleId, historyDomain.styleId)

        val jobEntity = ActiveJobEntity(
            id = "j_9",
            requestId = "req_9",
            prompt = "forest shrine",
            modelsJoined = "Deliberate||DreamShaper",
            status = JobStatus.WAITING_IMPOSSIBLE.name,
            seed = "",
            submittedPayloadJson = """{"params":{"seed":"555"}}""",
            warningsJson = """[{"code":"NoAvailableWorker","message":"No workers"}]""",
            styleId = "shrine",
            styleName = "Shrine Style",
        )
        val jobDomain = jobEntity.toDomain(json)
        assertEquals(listOf("Deliberate", "DreamShaper"), jobDomain.models)
        assertEquals(JobStatus.WAITING_IMPOSSIBLE, jobDomain.status)
        assertEquals("555", jobDomain.seed)
        assertEquals(listOf(RequestWarning("NoAvailableWorker", "No workers")), jobDomain.warnings)
    }

    @Test
    fun legacyBackupJsonDecodesDirectlyIntoRoomEntitiesWithSchemaDefaults() {
        val legacyJson = """
            {
              "app": "hordeslop-studio",
              "formatVersion": 1,
              "exportedAtMillis": 1000,
              "promptHistory": [
                { "id": "h1", "prompt": "minimal history" }
              ],
              "modelDefaults": [
                { "modelName": "Deliberate" }
              ],
              "savedImages": [
                {
                  "id": "i1",
                  "requestId": "r1",
                  "generationId": "g1",
                  "fileUri": "file:///1.webp",
                  "prompt": "minimal image"
                }
              ],
              "activeJobs": [
                { "id": "j1", "requestId": "r1", "prompt": "minimal job" }
              ],
              "assetFavorites": [
                { "id": "f1", "type": "LORA", "modelId": 123, "name": "Test LoRA" }
              ]
            }
        """.trimIndent()

        val decoded = DatabaseBackupCodec.decodeJson(legacyJson)
        DatabaseBackupCodec.validateBackupBundle(decoded)

        val history = decoded.promptHistory.single()
        assertEquals(30, history.steps)
        assertEquals("{}", history.requestJson)

        val defaults = decoded.modelDefaults.single()
        assertEquals("k_euler", defaults.sampler)

        val image = decoded.savedImages.single()
        assertEquals(1024, image.width)
        assertEquals("{}", image.statusMetadataJson)

        val job = decoded.activeJobs.single()
        assertEquals("COMPLETED", job.status)
        assertEquals("[]", job.warningsJson)

        val favorite = decoded.assetFavorites.single()
        assertEquals(1.0f, favorite.strengthModel)
        assertTrue(favorite.isAvailable)
    }
}
