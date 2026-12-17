package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CensorshipRecoveryPolicyTest {

    private fun buildJob(
        id: String = "test-job-1",
        errorMessage: String? = null,
        models: List<String> = listOf("Pony Diffusion XL"),
        seed: String = "12345",
        styleId: String? = null,
        styleName: String? = null,
        payloadJson: String = """{"prompt":"a portrait","models":["Pony Diffusion XL"],"params":{"steps":30,"cfg_scale":7.0,"clip_skip":1,"seed":"12345"}}""",
    ): HordeJob = HordeJob(
        id = id,
        requestId = "req-1",
        prompt = "a portrait",
        negativePrompt = "",
        models = models,
        status = JobStatus.FAILED,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        submittedPayloadJson = payloadJson,
        errorMessage = errorMessage,
        seed = seed,
        styleId = styleId,
        styleName = styleName,
    )

    @Test
    fun isCensoredOrBlockedClassifiesCorrectly() {
        val nsfwJob = buildJob(errorMessage = "Censored NSFW")
        assertTrue(CensorshipRecoveryPolicy.isCensoredOrBlocked(nsfwJob))

        val csamJob = buildJob(errorMessage = "CSAM blocked")
        assertTrue(CensorshipRecoveryPolicy.isCensoredOrBlocked(csamJob))

        val mixedJob = buildJob(errorMessage = "CSAM blocked; Censored NSFW")
        assertTrue(CensorshipRecoveryPolicy.isCensoredOrBlocked(mixedJob))

        val generalError = buildJob(errorMessage = "Worker timeout: out of memory")
        assertFalse(CensorshipRecoveryPolicy.isCensoredOrBlocked(generalError))
    }

    @Test
    fun explanationTextDistinguishesCategories() {
        val nsfwJob = buildJob(errorMessage = "Censored NSFW")
        assertEquals(CensorshipRecoveryPolicy.NSFW_EXPLANATION, CensorshipRecoveryPolicy.explanationText(nsfwJob))

        val csamJob = buildJob(errorMessage = "CSAM blocked")
        assertEquals(CensorshipRecoveryPolicy.CSAM_EXPLANATION, CensorshipRecoveryPolicy.explanationText(csamJob))

        val mixedJob = buildJob(errorMessage = "CSAM blocked; Censored NSFW")
        assertEquals(CensorshipRecoveryPolicy.MIXED_EXPLANATION, CensorshipRecoveryPolicy.explanationText(mixedJob))

        val generalJob = buildJob(errorMessage = "Failed request")
        assertEquals(CensorshipRecoveryPolicy.DEFAULT_EXPLANATION, CensorshipRecoveryPolicy.explanationText(generalJob))
    }

    @Test
    fun resolveOriginalNsfwAndTargetToggledNsfw() {
        val defaultJob = buildJob(
            payloadJson = """{"prompt":"test","nsfw":false,"censor_nsfw":true}""",
        )
        assertFalse(CensorshipRecoveryPolicy.resolveOriginalNsfw(defaultJob))
        val toggledFromFalse = CensorshipRecoveryPolicy.targetToggledNsfw(defaultJob)
        assertEquals(true to false, toggledFromFalse)

        val nsfwJob = buildJob(
            payloadJson = """{"prompt":"test","nsfw":true,"censor_nsfw":false}""",
        )
        assertTrue(CensorshipRecoveryPolicy.resolveOriginalNsfw(nsfwJob))
        val toggledFromTrue = CensorshipRecoveryPolicy.targetToggledNsfw(nsfwJob)
        assertEquals(false to true, toggledFromTrue)

        val missingFieldsJob = buildJob(payloadJson = """{"prompt":"test"}"""")
        assertFalse(CensorshipRecoveryPolicy.resolveOriginalNsfw(missingFieldsJob))
        assertEquals(true to false, CensorshipRecoveryPolicy.targetToggledNsfw(missingFieldsJob))
    }

    @Test
    fun hasSeedAndResolveSeed() {
        val withDirectSeed = buildJob(seed = "54321", payloadJson = """{"prompt":"test"}"""")
        assertTrue(CensorshipRecoveryPolicy.hasSeed(withDirectSeed))
        assertEquals("54321", CensorshipRecoveryPolicy.resolveSeed(withDirectSeed))

        val withPayloadSeed = buildJob(
            seed = "",
            payloadJson = """{"prompt":"test","params":{"seed":"98765"}}""",
        )
        assertTrue(CensorshipRecoveryPolicy.hasSeed(withPayloadSeed))
        assertEquals("98765", CensorshipRecoveryPolicy.resolveSeed(withPayloadSeed))

        val withoutSeed = buildJob(
            seed = "   ",
            payloadJson = """{"prompt":"test","params":{"steps":20}}""",
        )
        assertFalse(CensorshipRecoveryPolicy.hasSeed(withoutSeed))
        assertEquals("", CensorshipRecoveryPolicy.resolveSeed(withoutSeed))
    }

    @Test
    fun isEligibleForClipSkip2ValidatesAllConditions() {
        val ponyJob = buildJob(
            models = listOf("Pony Diffusion XL"),
            payloadJson = """{"prompt":"test","models":["Pony Diffusion XL"],"params":{"clip_skip":1}}""",
        )
        assertTrue(CensorshipRecoveryPolicy.isEligibleForClipSkip2(ponyJob))

        val illustriousJob = buildJob(
            models = listOf("Illustrious-XL"),
            styleId = "none",
            payloadJson = """{"prompt":"test","models":["Illustrious-XL"],"params":{}}""",
        )
        assertTrue(CensorshipRecoveryPolicy.isEligibleForClipSkip2(illustriousJob))

        val noobJob = buildJob(
            models = listOf("noobEvo"),
            payloadJson = """{"prompt":"test","models":["noobEvo"],"params":{"clip_skip":1}}""",
        )
        assertTrue(CensorshipRecoveryPolicy.isEligibleForClipSkip2(noobJob))

        val sdxlJob = buildJob(
            models = listOf("Juggernaut XL"),
            payloadJson = """{"prompt":"test","models":["Juggernaut XL"],"params":{"clip_skip":1}}""",
        )
        assertFalse(CensorshipRecoveryPolicy.isEligibleForClipSkip2(sdxlJob))

        val alreadyClipSkip2 = buildJob(
            models = listOf("Pony Diffusion XL"),
            payloadJson = """{"prompt":"test","models":["Pony Diffusion XL"],"params":{"clip_skip":2}}""",
        )
        assertFalse(CensorshipRecoveryPolicy.isEligibleForClipSkip2(alreadyClipSkip2))

        val pseudoModelJob = buildJob(
            models = listOf("Pony"),
            payloadJson = """{"prompt":"test","models":["Pony"],"params":{"clip_skip":1}}""",
        )
        assertFalse(CensorshipRecoveryPolicy.isEligibleForClipSkip2(pseudoModelJob))

        val styledJob = buildJob(
            models = listOf("Pony Diffusion XL"),
            styleId = "cyberpunk_neon",
            payloadJson = """{"prompt":"test","models":["Pony Diffusion XL"],"params":{"clip_skip":1}}""",
        )
        assertFalse(CensorshipRecoveryPolicy.isEligibleForClipSkip2(styledJob))
    }
}
