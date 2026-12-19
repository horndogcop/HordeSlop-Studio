package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.repository.ActiveJobFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpiredMetadataRetentionTest {

    private fun sampleEntity(
        id: String = "req-12345678-abcd",
        status: JobStatus = JobStatus.QUEUED,
    ): ActiveJobEntity = ActiveJobEntity(
        id = id,
        requestId = id,
        prompt = "cinematic cyberpunk alley in rain",
        negativePrompt = "blurry, lowres",
        modelsJoined = "AlbedoBase XL (SDXL)",
        steps = 32,
        cfg = 6.5f,
        clipSkip = 2,
        sampler = "k_dpmpp_2m",
        scheduler = "karras",
        width = 1024,
        height = 1024,
        seed = "987654321",
        total = 1,
        finished = 0,
        processing = 1,
        waitTimeSeconds = 12,
        queuePosition = 1,
        status = status.name,
        submittedPayloadJson = """{"prompt":"cinematic cyberpunk alley in rain###blurry, lowres","models":["AlbedoBase XL (SDXL)"],"params":{"steps":32,"cfg_scale":6.5,"clip_skip":2,"sampler_name":"k_dpmpp_2m","karras":true,"width":1024,"height":1024,"seed":"987654321"}}""",
        errorMessage = null,
        createdAtMillis = 1_700_000_000_000L,
        dismissed = false,
        dismissedAtFinishedCount = 0,
        studioDismissed = false,
        warningsJson = """[{"code":"SlowWorker","message":"Queue delay"}]""",
        styleId = "style-cyber",
        styleName = "Cyberpunk",
        rawPrompt = "cyberpunk alley",
        rawNegativePrompt = "blurry",
    )

    @Test
    fun `buildOrMergeAdoptedJob preserves fetched metadata when subsequent sync gets 404`() {
        val reqId = "req-99887766-1122"
        val reqJson = buildJsonObject {
            put("prompt", "ethereal forest temple###bad anatomy")
            put("models", buildJsonArray { add(JsonPrimitive("Juggernaut XL")) })
            put(
                "params",
                buildJsonObject {
                    put("steps", 28)
                    put("cfg_scale", 5.5)
                    put("clip_skip", 2)
                    put("sampler_name", "k_euler_a")
                    put("width", 832)
                    put("height", 1216)
                    put("seed", "424242")
                },
            )
        }

        val initialLive = LiveGenerationParser.parse(
            requestId = reqId,
            requestJson = reqJson,
            check = GenerationStatusSnapshot(waiting = 1, isPossible = true),
            isTrackedLocally = false,
        )
        val persisted = ActiveJobFactory.buildOrMergeAdoptedJob(
            existing = null,
            live = initialLive,
            externalRawRequestJson = initialLive.rawRequestJson,
        )

        val expiredLive = LiveGenerationParser.parse(
            requestId = reqId,
            requestJson = null,
            check = null,
            isTrackedLocally = true,
            requestLookupError = "HTTP 404 submission error",
            requestNotFound = true,
        )
        val mergedAfter404 = ActiveJobFactory.buildOrMergeAdoptedJob(
            existing = persisted,
            live = expiredLive,
            externalRawRequestJson = expiredLive.rawRequestJson,
        )

        assertEquals("ethereal forest temple", mergedAfter404.prompt)
        assertEquals("bad anatomy", mergedAfter404.negativePrompt)
        assertEquals("Juggernaut XL", mergedAfter404.modelsJoined)
        assertEquals(28, mergedAfter404.steps)
        assertEquals(5.5f, mergedAfter404.cfg, 0.001f)
        assertEquals(2, mergedAfter404.clipSkip)
        assertEquals("k_euler_a", mergedAfter404.sampler)
        assertEquals(832, mergedAfter404.width)
        assertEquals(1216, mergedAfter404.height)
        assertEquals("424242", mergedAfter404.seed)
        assertFalse(LiveGenerationParser.isEmptyPayloadJson(mergedAfter404.submittedPayloadJson))
    }

    @Test
    fun `collector job expired before parameters fetched sets clear notice and retains partial fields`() {
        val reqId = "req-deadbeef-0001"
        val liveExpiredEarly = LiveGenerationParser.parse(
            requestId = reqId,
            requestJson = null,
            check = GenerationStatusSnapshot(waitTimeSeconds = 45, isPossible = true),
            isTrackedLocally = false,
            requestLookupError = "HTTP 404 submission error",
            requestNotFound = true,
        )
        val adopted = ActiveJobFactory.buildOrMergeAdoptedJob(
            existing = null,
            live = liveExpiredEarly,
            externalRawRequestJson = liveExpiredEarly.rawRequestJson,
        )

        assertEquals(JobStatus.EXPIRED.name, adopted.status)
        assertEquals(LiveGenerationParser.EXPIRED_BEFORE_FETCH_NOTICE, adopted.errorMessage)
        assertEquals("Request req-dead", adopted.prompt)
        assertEquals("{}", adopted.submittedPayloadJson)
    }

    @Test
    fun `preserveLocalMetadata never overwrites stored fields with fallback or empty payload`() {
        val existing = sampleEntity(status = JobStatus.PROCESSING)
        val degradedIncoming = existing.copy(
            prompt = "Request ${existing.requestId.take(8)}",
            negativePrompt = "",
            modelsJoined = "",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "karras",
            width = 512,
            height = 512,
            seed = "",
            status = JobStatus.EXPIRED.name,
            submittedPayloadJson = "{}",
            errorMessage = "Request expired from API",
            warningsJson = "[]",
            styleId = null,
            styleName = null,
            rawPrompt = null,
            rawNegativePrompt = null,
        )

        val preserved = ActiveJobFactory.preserveLocalMetadata(existing = existing, incoming = degradedIncoming)

        assertEquals(JobStatus.EXPIRED.name, preserved.status)
        assertEquals("Request expired from API", preserved.errorMessage)
        assertEquals(existing.prompt, preserved.prompt)
        assertEquals(existing.negativePrompt, preserved.negativePrompt)
        assertEquals(existing.modelsJoined, preserved.modelsJoined)
        assertEquals(existing.steps, preserved.steps)
        assertEquals(existing.cfg, preserved.cfg, 0.001f)
        assertEquals(existing.clipSkip, preserved.clipSkip)
        assertEquals(existing.sampler, preserved.sampler)
        assertEquals(existing.scheduler, preserved.scheduler)
        assertEquals(existing.width, preserved.width)
        assertEquals(existing.height, preserved.height)
        assertEquals(existing.seed, preserved.seed)
        assertEquals(existing.submittedPayloadJson, preserved.submittedPayloadJson)
        assertEquals(degradedIncoming.warningsJson, preserved.warningsJson)
        assertEquals(existing.styleId, preserved.styleId)
        assertEquals(existing.styleName, preserved.styleName)
        assertEquals(existing.rawPrompt, preserved.rawPrompt)
        assertEquals(existing.rawNegativePrompt, preserved.rawNegativePrompt)
    }

    @Test
    fun `lifecycle classifier transitions to EXPIRED on NotFound while retaining local capability flags`() {
        val transition = GenerationLifecycleClassifier.classify(
            current = JobProgressState(
                status = JobStatus.PROCESSING,
                total = 1,
                finished = 0,
                processing = 1,
                waitTimeSeconds = 0,
                queuePosition = 0,
                hasRequestId = true,
            ),
            outcome = PollApiOutcome.NotFound,
        )
        assertEquals(JobStatus.EXPIRED, transition.nextStatus)
        assertTrue(transition.isTerminal)
        assertEquals("Request expired or was removed from API", transition.errorMessage)
    }
}
