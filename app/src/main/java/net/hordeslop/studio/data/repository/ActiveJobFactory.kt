package net.hordeslop.studio.data.repository

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.PromptHistoryEntity
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.HordePromptFormat
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.LiveGenerationParser
import net.hordeslop.studio.domain.LiveRemoteGeneration
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.StyleContractEngine
import java.util.UUID

data class SubmissionJobDraft(
    val prompt: String,
    val negativePrompt: String,
    val models: List<String>,
    val total: Int,
    val seed: String,
    val steps: Int,
    val cfg: Float,
    val clipSkip: Int,
    val sampler: String,
    val scheduler: String,
    val width: Int,
    val height: Int,
    val payloadJson: String,
    val styleId: String? = null,
    val styleName: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
)

private data class HistoryDedupeKey(
    val title: String?,
    val styleId: String? = null,
    val prompt: String,
    val negativePrompt: String,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
    val modelSummary: String,
    val steps: Int,
    val cfg: Float,
    val clipSkip: Int,
    val sampler: String,
    val scheduler: String,
    val width: Int = 0,
    val height: Int = 0,
)

object ActiveJobFactory {
    fun buildLocalQueuedJob(
        draft: SubmissionJobDraft,
        createdAtMillis: Long = System.currentTimeMillis(),
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): ActiveJobEntity = ActiveJobEntity(
        id = "local_${idGenerator()}",
        requestId = "",
        prompt = draft.prompt,
        negativePrompt = draft.negativePrompt,
        modelsJoined = draft.models.joinToString("||"),
        status = JobStatus.LOCAL_QUEUED.name,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = draft.total,
        seed = draft.seed,
        steps = draft.steps,
        cfg = draft.cfg,
        clipSkip = draft.clipSkip,
        sampler = draft.sampler,
        scheduler = draft.scheduler,
        width = draft.width,
        height = draft.height,
        submittedPayloadJson = draft.payloadJson,
        errorMessage = null,
        createdAtMillis = createdAtMillis,
        dismissed = false,
        dismissedAtFinishedCount = 0,
        warningsJson = "[]",
        styleId = draft.styleId,
        styleName = draft.styleName,
        rawPrompt = draft.rawPrompt,
        rawNegativePrompt = draft.rawNegativePrompt,
    )

    fun buildPromptHistoryEntry(
        draft: SubmissionJobDraft,
        id: String,
        timestampMillis: Long,
        modelSummary: String = draft.models.joinToString(", "),
    ): PromptHistoryEntity = PromptHistoryEntity(
        id = id,
        title = draft.styleName,
        prompt = draft.prompt,
        negativePrompt = draft.negativePrompt,
        model = modelSummary,
        steps = draft.steps,
        cfg = draft.cfg,
        clipSkip = draft.clipSkip,
        sampler = draft.sampler,
        scheduler = draft.scheduler,
        timestampMillis = timestampMillis,
        isFavorite = false,
        requestJson = draft.payloadJson,
        styleId = draft.styleId,
        rawPrompt = draft.rawPrompt,
        rawNegativePrompt = draft.rawNegativePrompt,
    )

    fun planSubmissions(
        drafts: List<SubmissionJobDraft>,
        nowMillis: Long = System.currentTimeMillis(),
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): PlannedSubmission {
        val jobs = mutableListOf<ActiveJobEntity>()
        val historyEntries = mutableListOf<PromptHistoryEntity>()
        val seenHistoryKeys = HashSet<HistoryDedupeKey>()

        drafts.forEachIndexed { idx, draft ->
            jobs += buildLocalQueuedJob(
                draft = draft,
                createdAtMillis = nowMillis + idx,
                idGenerator = idGenerator,
            )

            val modelSummary = draft.models.joinToString(", ")
            val key = HistoryDedupeKey(
                title = draft.styleName,
                styleId = draft.styleId,
                prompt = draft.prompt,
                negativePrompt = draft.negativePrompt,
                rawPrompt = draft.rawPrompt,
                rawNegativePrompt = draft.rawNegativePrompt,
                modelSummary = modelSummary,
                steps = draft.steps,
                cfg = draft.cfg,
                clipSkip = draft.clipSkip,
                sampler = draft.sampler,
                scheduler = draft.scheduler,
                width = draft.width,
                height = draft.height,
            )
            if (seenHistoryKeys.add(key)) {
                historyEntries += buildPromptHistoryEntry(
                    draft = draft,
                    id = "h_${nowMillis}_${idGenerator().take(8)}",
                    timestampMillis = nowMillis + historyEntries.size,
                    modelSummary = modelSummary,
                )
            }
        }

        return PlannedSubmission(jobs = jobs, historyEntries = historyEntries)
    }

    fun buildRerollJob(
        image: SavedImage,
        json: Json,
        prettyJson: Json = HordeJson.pretty,
        nowMillis: Long = System.currentTimeMillis(),
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): ActiveJobEntity {
        val parsedReq = runCatching {
            json.parseToJsonElement(image.requestJson).jsonObject
        }.getOrNull()

        val existingParams = parsedReq?.get("params") as? JsonObject
        val cleanedParams = buildJsonObject {
            existingParams?.forEach { (k, v) ->
                if (k != "seed") put(k, v)
            }
            put("n", 1)
        }
        val rawPayload = buildJsonObject {
            if (parsedReq != null) {
                parsedReq.forEach { (k, v) ->
                    if (k == "params") put("params", cleanedParams) else put(k, v)
                }
            } else {
                put("prompt", combinePrompt(image.prompt, image.negativePrompt))
                put("models", JsonArray(listOf(JsonPrimitive(image.model))))
                put("params", cleanedParams)
            }
        }
        val payload = StyleContractEngine.normalizeSubmissionPayload(rawPayload)
        val payloadStr = prettyJson.encodeToString(JsonObject.serializer(), payload)

        return buildLocalQueuedJob(
            draft = SubmissionJobDraft(
                prompt = image.prompt,
                negativePrompt = image.negativePrompt,
                models = listOf(image.model),
                total = 1,
                seed = "",
                steps = image.steps,
                cfg = image.cfg,
                clipSkip = image.clipSkip,
                sampler = image.sampler,
                scheduler = image.scheduler,
                width = image.width,
                height = image.height,
                payloadJson = payloadStr,
                styleId = image.styleId,
                styleName = image.styleName,
                rawPrompt = image.rawPrompt,
                rawNegativePrompt = image.rawNegativePrompt,
            ),
            createdAtMillis = nowMillis,
            idGenerator = idGenerator,
        )
    }

    fun buildResubmitJob(
        job: HordeJob,
        existingEntity: ActiveJobEntity?,
        keepSameSeed: Boolean,
        overrideNsfw: Boolean? = null,
        overrideCensorNsfw: Boolean? = null,
        overrideClipSkip: Int? = null,
        json: Json,
        prettyJson: Json = HordeJson.pretty,
        nowMillis: Long = System.currentTimeMillis(),
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): ActiveJobEntity {
        val parsedReq = runCatching {
            json.parseToJsonElement(job.submittedPayloadJson).jsonObject
        }.getOrNull()
        val existingParams = parsedReq?.get("params") as? JsonObject
        val payloadSeed = (existingParams?.get("seed") as? JsonPrimitive)
            ?.contentOrNull
            ?.trim()
            .orEmpty()
        val resolvedSeed = job.seed.trim()
            .ifBlank { existingEntity?.seed?.trim().orEmpty() }
            .ifBlank { payloadSeed }

        if (keepSameSeed && resolvedSeed.isBlank()) {
            throw IllegalStateException("No seed is available to resubmit with the same seed")
        }

        val fallbackN = (existingParams?.get("n")?.jsonPrimitive?.intOrNull ?: job.total)
            .coerceIn(1, HordeConstants.MAX_IMAGES_PER_REQUEST)

        val steps = existingParams?.get("steps")?.jsonPrimitive?.intOrNull
            ?: existingEntity?.steps
            ?: 30
        val cfg = existingParams?.get("cfg_scale")?.jsonPrimitive?.floatOrNull
            ?: existingEntity?.cfg
            ?: 7.0f
        val clipSkip = overrideClipSkip
            ?: existingParams?.get("clip_skip")?.jsonPrimitive?.intOrNull
            ?: existingEntity?.clipSkip
            ?: 1
        val sampler = existingParams?.get("sampler_name")?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            ?: existingEntity?.sampler?.ifBlank { null }
            ?: "k_euler"
        val scheduler = existingParams?.get("scheduler")?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            ?: existingEntity?.scheduler?.ifBlank { null }
            ?: "normal"
        val width = existingParams?.get("width")?.jsonPrimitive?.intOrNull
            ?: existingEntity?.width
            ?: 512
        val height = existingParams?.get("height")?.jsonPrimitive?.intOrNull
            ?: existingEntity?.height
            ?: 512

        val cleanedParams = buildJsonObject {
            if (existingParams != null && existingParams.isNotEmpty()) {
                existingParams.forEach { (k, v) ->
                    if (k != "seed" && (overrideClipSkip == null || k != "clip_skip")) {
                        put(k, v)
                    }
                }
                if (!existingParams.containsKey("n")) {
                    put("n", fallbackN)
                }
                if (overrideClipSkip != null) {
                    put("clip_skip", overrideClipSkip)
                }
            } else {
                put("n", fallbackN)
                put("steps", steps)
                put("cfg_scale", cfg)
                put("clip_skip", clipSkip)
                put("sampler_name", sampler)
                put("scheduler", scheduler)
                put("width", width)
                put("height", height)
            }
            if (keepSameSeed) {
                put("seed", resolvedSeed)
            }
        }

        val hasPromptInParsed = parsedReq?.get("prompt")?.jsonPrimitive?.contentOrNull?.isNotBlank() == true
        val rawPayload = buildJsonObject {
            if (parsedReq != null && hasPromptInParsed) {
                parsedReq.forEach { (k, v) ->
                    when (k) {
                        "params" -> put("params", cleanedParams)
                        "nsfw" -> if (overrideNsfw == null) put(k, v)
                        "censor_nsfw" -> if (overrideCensorNsfw == null) put(k, v)
                        else -> put(k, v)
                    }
                }
                if (!parsedReq.containsKey("params")) {
                    put("params", cleanedParams)
                }
            } else {
                put("prompt", combinePrompt(job.prompt, job.negativePrompt))
                if (job.models.isNotEmpty()) {
                    put("models", JsonArray(job.models.map { JsonPrimitive(it) }))
                }
                put("params", cleanedParams)
            }
            if (overrideNsfw != null) {
                put("nsfw", overrideNsfw)
            }
            if (overrideCensorNsfw != null) {
                put("censor_nsfw", overrideCensorNsfw)
            }
        }

        val payload = StyleContractEngine.normalizeSubmissionPayload(rawPayload)
        val payloadStr = prettyJson.encodeToString(JsonObject.serializer(), payload)
        val rawPrompt = payload["prompt"]?.jsonPrimitive?.contentOrNull
        val resolvedPromptPair = splitCombinedPrompt(
            rawCombined = rawPrompt,
            fallbackPrompt = job.prompt,
            fallbackNegative = job.negativePrompt,
            preserveFallbackOnEmptyPositive = false,
        )
        val resolvedPrompt = resolvedPromptPair.first
        val resolvedNegPrompt = resolvedPromptPair.second
        val modelsList = payload["models"]?.let { elem ->
            runCatching { elem.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull } }.getOrNull()
        }?.filter { it.isNotBlank() } ?: job.models

        return buildLocalQueuedJob(
            draft = SubmissionJobDraft(
                prompt = resolvedPrompt,
                negativePrompt = resolvedNegPrompt,
                models = modelsList,
                total = fallbackN,
                seed = if (keepSameSeed) resolvedSeed else "",
                steps = steps,
                cfg = cfg,
                clipSkip = clipSkip,
                sampler = sampler,
                scheduler = scheduler,
                width = width,
                height = height,
                payloadJson = payloadStr,
                styleId = job.styleId ?: existingEntity?.styleId,
                styleName = job.styleName ?: existingEntity?.styleName,
                rawPrompt = job.rawPrompt ?: existingEntity?.rawPrompt,
                rawNegativePrompt = job.rawNegativePrompt ?: existingEntity?.rawNegativePrompt,
            ),
            createdAtMillis = nowMillis,
            idGenerator = idGenerator,
        )
    }

    fun buildOrMergeAdoptedJob(
        existing: ActiveJobEntity?,
        live: LiveRemoteGeneration,
        externalRawRequestJson: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): ActiveJobEntity {
        val total = live.imageCount
            .coerceAtLeast(live.finished + live.processing + live.waiting)
            .coerceAtLeast(1)
        val hasIncomingRequestDetails = !LiveGenerationParser.isEmptyPayloadJson(live.rawRequestJson)
        val expiredBeforeFetch = !hasIncomingRequestDetails &&
            live.requestLookupError == LiveGenerationParser.EXPIRED_BEFORE_FETCH_NOTICE &&
            (existing == null || LiveGenerationParser.isEmptyPayloadJson(existing.submittedPayloadJson))

        // Keep done/faulted remote jobs in runnable PROCESSING state on adoption so HordeJobService
        // fetches /generate/status/{id} and downloads/persists the generated WebP images before
        // transitioning the job to terminal COMPLETED/FAILED.
        val computedStatus = when {
            expiredBeforeFetch -> JobStatus.EXPIRED
            live.done || live.faulted || live.processing > 0 -> JobStatus.PROCESSING
            !live.isPossible -> JobStatus.WAITING_IMPOSSIBLE
            else -> JobStatus.QUEUED
        }
        val nextStatus = if (existing != null && JobStatus.fromStorage(existing.status).isTerminal) {
            JobStatus.fromStorage(existing.status)
        } else {
            computedStatus
        }

        val existingPromptValid = existing?.prompt
            ?.takeIf { !LiveGenerationParser.isFallbackPrompt(it, live.requestId) }
        val incomingPromptValid = live.prompt
            .takeIf { !LiveGenerationParser.isFallbackPrompt(it, live.requestId) }
        val resolvedPrompt = incomingPromptValid
            ?: existingPromptValid
            ?: existing?.prompt?.takeIf { it.isNotBlank() }
            ?: "Request ${live.requestId.take(8)}"

        val resolvedNegative = live.negativePrompt.ifBlank { existing?.negativePrompt.orEmpty() }
        val resolvedModelsJoined = live.models.joinToString("||").ifBlank { existing?.modelsJoined.orEmpty() }

        val resolvedPayload = when {
            !LiveGenerationParser.isEmptyPayloadJson(externalRawRequestJson) -> externalRawRequestJson
            !LiveGenerationParser.isEmptyPayloadJson(live.rawRequestJson) -> live.rawRequestJson
            existing != null && !LiveGenerationParser.isEmptyPayloadJson(existing.submittedPayloadJson) ->
                existing.submittedPayloadJson
            else -> "{}"
        }

        val resolvedSeed = live.seed?.takeIf { it.isNotBlank() }
            ?: existing?.seed?.takeIf { it.isNotBlank() }
            .orEmpty()

        val resolvedError = when {
            nextStatus == JobStatus.EXPIRED ->
                existing?.errorMessage?.takeIf { it.isNotBlank() }
                    ?: if (expiredBeforeFetch) {
                        LiveGenerationParser.EXPIRED_BEFORE_FETCH_NOTICE
                    } else {
                        "Request expired from API"
                    }
            nextStatus == JobStatus.FAILED ->
                existing?.errorMessage?.takeIf { it.isNotBlank() } ?: "Remote generation faulted"
            nextStatus == JobStatus.WAITING_IMPOSSIBLE ->
                existing?.errorMessage?.takeIf { it.isNotBlank() } ?: "No workers currently available for this request"
            else -> existing?.errorMessage ?: live.requestLookupError
        }

        val candidate = if (existing != null) {
            existing.copy(
                requestId = live.requestId,
                prompt = resolvedPrompt,
                negativePrompt = resolvedNegative,
                modelsJoined = resolvedModelsJoined,
                steps = live.steps ?: existing.steps,
                cfg = live.cfg ?: existing.cfg,
                clipSkip = live.clipSkip ?: existing.clipSkip,
                sampler = live.sampler?.takeIf { it.isNotBlank() } ?: existing.sampler,
                scheduler = live.scheduler?.takeIf { it.isNotBlank() } ?: existing.scheduler,
                width = live.width ?: existing.width,
                height = live.height ?: existing.height,
                seed = resolvedSeed,
                status = nextStatus.name,
                waitTimeSeconds = if (nextStatus.isTerminal) 0 else live.waitTimeSeconds,
                queuePosition = if (nextStatus.isTerminal) 0 else live.queuePosition,
                finished = maxOf(existing.finished, live.finished),
                processing = if (nextStatus.isTerminal) 0 else live.processing,
                total = maxOf(existing.total, total),
                submittedPayloadJson = resolvedPayload,
                errorMessage = resolvedError,
                dismissed = false,
                dismissedAtFinishedCount = 0,
                studioDismissed = false,
            )
        } else {
            ActiveJobEntity(
                id = live.requestId,
                requestId = live.requestId,
                prompt = resolvedPrompt,
                negativePrompt = resolvedNegative,
                modelsJoined = resolvedModelsJoined,
                status = nextStatus.name,
                waitTimeSeconds = if (nextStatus.isTerminal) 0 else live.waitTimeSeconds,
                queuePosition = if (nextStatus.isTerminal) 0 else live.queuePosition,
                finished = live.finished,
                processing = if (nextStatus.isTerminal) 0 else live.processing,
                total = total,
                seed = resolvedSeed,
                steps = live.steps ?: 30,
                cfg = live.cfg ?: 7.0f,
                clipSkip = live.clipSkip ?: 1,
                sampler = live.sampler?.takeIf { it.isNotBlank() } ?: "k_euler",
                scheduler = live.scheduler?.takeIf { it.isNotBlank() } ?: "normal",
                width = live.width ?: 512,
                height = live.height ?: 512,
                submittedPayloadJson = resolvedPayload,
                errorMessage = resolvedError,
                createdAtMillis = nowMillis,
                dismissed = false,
                dismissedAtFinishedCount = 0,
            )
        }
        return preserveLocalMetadata(existing = existing, incoming = candidate)
    }

    fun preserveLocalMetadata(
        existing: ActiveJobEntity?,
        incoming: ActiveJobEntity,
    ): ActiveJobEntity {
        if (existing == null) return incoming
        val reqId = incoming.requestId.ifBlank { existing.requestId }.ifBlank { existing.id }

        val preservedPrompt = when {
            !LiveGenerationParser.isFallbackPrompt(incoming.prompt, reqId) -> incoming.prompt
            !LiveGenerationParser.isFallbackPrompt(existing.prompt, reqId) -> existing.prompt
            incoming.prompt.isNotBlank() -> incoming.prompt
            else -> existing.prompt
        }

        val preservedPayload = when {
            !LiveGenerationParser.isEmptyPayloadJson(incoming.submittedPayloadJson) -> incoming.submittedPayloadJson
            !LiveGenerationParser.isEmptyPayloadJson(existing.submittedPayloadJson) -> existing.submittedPayloadJson
            else -> incoming.submittedPayloadJson.ifBlank { "{}" }
        }

        val incomingHasFullParams = !LiveGenerationParser.isEmptyPayloadJson(incoming.submittedPayloadJson)
        val existingHasFullParams = !LiveGenerationParser.isEmptyPayloadJson(existing.submittedPayloadJson)
        val keepExistingNumericParams = existingHasFullParams && !incomingHasFullParams

        return incoming.copy(
            requestId = reqId,
            prompt = preservedPrompt,
            negativePrompt = incoming.negativePrompt.ifBlank { existing.negativePrompt },
            modelsJoined = incoming.modelsJoined.ifBlank { existing.modelsJoined },
            steps = if (keepExistingNumericParams) existing.steps else incoming.steps,
            cfg = if (keepExistingNumericParams) existing.cfg else incoming.cfg,
            clipSkip = if (keepExistingNumericParams) existing.clipSkip else incoming.clipSkip,
            sampler = if (keepExistingNumericParams) existing.sampler else incoming.sampler.ifBlank { existing.sampler },
            scheduler = if (keepExistingNumericParams) existing.scheduler else incoming.scheduler.ifBlank { existing.scheduler },
            width = if (keepExistingNumericParams) existing.width else incoming.width,
            height = if (keepExistingNumericParams) existing.height else incoming.height,
            seed = incoming.seed.ifBlank { existing.seed },
            submittedPayloadJson = preservedPayload,
            warningsJson = incoming.warningsJson,
            styleId = incoming.styleId ?: existing.styleId,
            styleName = incoming.styleName ?: existing.styleName,
            rawPrompt = incoming.rawPrompt ?: existing.rawPrompt,
            rawNegativePrompt = incoming.rawNegativePrompt ?: existing.rawNegativePrompt,
        )
    }

    fun splitCombinedPrompt(
        rawCombined: String?,
        fallbackPrompt: String,
        fallbackNegative: String,
        preserveFallbackOnEmptyPositive: Boolean = true,
    ): Pair<String, String> {
        if (rawCombined == null) {
            return fallbackPrompt to fallbackNegative
        }
        val splitPromptPair = HordePromptFormat.splitCombinedPrompt(rawCombined)
        val pos = if (preserveFallbackOnEmptyPositive) {
            splitPromptPair.first.ifEmpty { fallbackPrompt }
        } else {
            splitPromptPair.first
        }
        return pos to splitPromptPair.second
    }

    private fun combinePrompt(prompt: String, negativePrompt: String): String =
        HordePromptFormat.joinCombinedPrompt(prompt, negativePrompt)
}
