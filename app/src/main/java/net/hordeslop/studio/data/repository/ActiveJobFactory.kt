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
        val (_, payloadStr) = normalizeResubmissionPayload(
            parsedReq = parsedReq,
            cleanedParams = cleanedParams,
            fallbackPrompt = combinePrompt(image.prompt, image.negativePrompt),
            fallbackModels = listOf(image.model),
            prettyJson = prettyJson,
            preserveExistingParamsOnly = true,
        )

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
        val hasJobPayload = !LiveGenerationParser.isEmptyPayloadJson(job.submittedPayloadJson)
        val hasEntityPayload = existingEntity != null &&
            !LiveGenerationParser.isEmptyPayloadJson(existingEntity.submittedPayloadJson)
        val sourcePayloadJson = when {
            hasJobPayload -> job.submittedPayloadJson
            hasEntityPayload -> existingEntity!!.submittedPayloadJson
            else -> ""
        }
        val parsedReq = runCatching {
            if (sourcePayloadJson.isNotBlank()) json.parseToJsonElement(sourcePayloadJson).jsonObject else null
        }.getOrNull()
        val sanitizedJobPrompt = job.prompt.takeUnless {
            LiveGenerationParser.isFallbackPrompt(it, job.requestId.ifBlank { job.id })
        }.orEmpty()
        val sanitizedEntityPrompt = existingEntity?.prompt?.takeUnless {
            LiveGenerationParser.isFallbackPrompt(it, existingEntity.requestId.ifBlank { existingEntity.id })
        }.orEmpty()
        val effectiveFallbackPrompt = sanitizedJobPrompt.ifBlank { sanitizedEntityPrompt }
        if (!LiveGenerationParser.hasMeaningfulRequestJson(parsedReq) && effectiveFallbackPrompt.isBlank()) {
            throw IllegalStateException("Request parameters are unavailable for retry")
        }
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
        val effectiveModels = job.models.filter { it.isNotBlank() }
            .ifEmpty { existingEntity?.modelsJoined?.split("||")?.filter { it.isNotBlank() }.orEmpty() }
        val (payload, payloadStr) = normalizeResubmissionPayload(
            parsedReq = parsedReq.takeIf { hasPromptInParsed },
            cleanedParams = cleanedParams,
            fallbackPrompt = combinePrompt(
                effectiveFallbackPrompt,
                job.negativePrompt.ifBlank { existingEntity?.negativePrompt.orEmpty() },
            ),
            fallbackModels = effectiveModels,
            overrideNsfw = overrideNsfw,
            overrideCensorNsfw = overrideCensorNsfw,
            prettyJson = prettyJson,
        )
        val rawPrompt = payload["prompt"]?.jsonPrimitive?.contentOrNull
        val resolvedPromptPair = splitCombinedPrompt(
            rawCombined = rawPrompt,
            fallbackPrompt = effectiveFallbackPrompt,
            fallbackNegative = job.negativePrompt.ifBlank { existingEntity?.negativePrompt.orEmpty() },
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

    private fun normalizeResubmissionPayload(
        parsedReq: JsonObject?,
        cleanedParams: JsonObject,
        fallbackPrompt: String,
        fallbackModels: List<String>,
        overrideNsfw: Boolean? = null,
        overrideCensorNsfw: Boolean? = null,
        prettyJson: Json = HordeJson.pretty,
        preserveExistingParamsOnly: Boolean = false,
    ): Pair<JsonObject, String> {
        val rawPayload = buildJsonObject {
            if (parsedReq != null) {
                parsedReq.forEach { (k, v) ->
                    when (k) {
                        "params" -> put("params", cleanedParams)
                        "nsfw" -> if (overrideNsfw == null) put(k, v)
                        "censor_nsfw" -> if (overrideCensorNsfw == null) put(k, v)
                        else -> put(k, v)
                    }
                }
                if (!preserveExistingParamsOnly && !parsedReq.containsKey("params")) {
                    put("params", cleanedParams)
                }
            } else {
                put("prompt", fallbackPrompt)
                if (fallbackModels.isNotEmpty()) {
                    put("models", JsonArray(fallbackModels.map { JsonPrimitive(it) }))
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
        return payload to payloadStr
    }

    fun buildOrMergeAdoptedJob(
        existing: ActiveJobEntity?,
        live: LiveRemoteGeneration,
        externalRawRequestJson: String,
        nowMillis: Long = System.currentTimeMillis(),
        preserveDismissedState: Boolean = false,
    ): ActiveJobEntity {
        val total = live.imageCount
            .coerceAtLeast(live.finished + live.processing + live.waiting)
            .coerceAtLeast(1)
        val hasIncomingRequestDetails = !LiveGenerationParser.isEmptyPayloadJson(live.rawRequestJson)
        val hasExistingRequestDetails = existing != null &&
            !LiveGenerationParser.isEmptyPayloadJson(existing.submittedPayloadJson)
        val expiredByCheck = live.checkNotFound
        val expiredBeforeFetch = expiredByCheck && !hasIncomingRequestDetails && !hasExistingRequestDetails

        val existingStatus = existing?.let { JobStatus.fromStorage(it.status) }
        val keepExistingRuntimeState = existing != null &&
            (existingStatus?.isTerminal == true || (!live.hasCheckSnapshot && !expiredByCheck))

        // Keep done/faulted remote jobs in runnable PROCESSING state on adoption so HordeJobService
        // fetches /generate/status/{id} and downloads/persists the generated WebP images before
        // transitioning the job to terminal COMPLETED/FAILED.
        val computedStatus = when {
            expiredByCheck -> JobStatus.EXPIRED
            live.done || live.faulted || live.processing > 0 -> JobStatus.PROCESSING
            !live.isPossible -> JobStatus.WAITING_IMPOSSIBLE
            else -> JobStatus.QUEUED
        }
        val nextStatus = if (keepExistingRuntimeState) {
            existingStatus!!
        } else {
            computedStatus
        }

        val existingPromptValid = existing?.prompt
            ?.takeIf { !LiveGenerationParser.isFallbackPrompt(it, live.requestId) }
        val incomingPromptValid = live.prompt
            .takeIf { !LiveGenerationParser.isFallbackPrompt(it, live.requestId) }
        val resolvedPrompt = incomingPromptValid ?: existingPromptValid.orEmpty()

        val resolvedNegative = live.negativePrompt.ifBlank { existing?.negativePrompt.orEmpty() }
        val resolvedModelsJoined = live.models.joinToString("||").ifBlank { existing?.modelsJoined.orEmpty() }

        val resolvedPayload = when {
            !LiveGenerationParser.isEmptyPayloadJson(externalRawRequestJson) -> externalRawRequestJson
            hasIncomingRequestDetails -> live.rawRequestJson
            hasExistingRequestDetails -> existing!!.submittedPayloadJson
            else -> "{}"
        }

        val resolvedSeed = live.seed?.takeIf { it.isNotBlank() }
            ?: existing?.seed?.takeIf { it.isNotBlank() }
            .orEmpty()

        val resolvedError = when {
            keepExistingRuntimeState -> existing!!.errorMessage
            nextStatus == JobStatus.EXPIRED ->
                existing?.errorMessage?.takeIf { it.isNotBlank() }
                    ?: if (expiredBeforeFetch) {
                        LiveGenerationParser.EXPIRED_BEFORE_FETCH_NOTICE
                    } else {
                        LiveGenerationParser.EXPIRED_DEFAULT_MESSAGE
                    }
            nextStatus == JobStatus.FAILED ->
                existing?.errorMessage?.takeIf { it.isNotBlank() } ?: "Remote generation faulted"
            nextStatus == JobStatus.WAITING_IMPOSSIBLE ->
                existing?.errorMessage?.takeIf { it.isNotBlank() } ?: "No workers currently available for this request"
            else -> existing?.errorMessage ?: live.requestLookupError
        }

        val resolvedWait = if (keepExistingRuntimeState) {
            existing!!.waitTimeSeconds
        } else if (expiredByCheck) {
            existing?.waitTimeSeconds?.takeIf { it > 0 } ?: live.waitTimeSeconds
        } else if (nextStatus.isTerminal) {
            0
        } else {
            live.waitTimeSeconds
        }
        val resolvedQueuePos = if (keepExistingRuntimeState) {
            existing!!.queuePosition
        } else if (expiredByCheck) {
            existing?.queuePosition?.takeIf { it > 0 } ?: live.queuePosition
        } else if (nextStatus.isTerminal) {
            0
        } else {
            live.queuePosition
        }
        val resolvedProcessing = if (keepExistingRuntimeState) {
            existing!!.processing
        } else if (nextStatus.isTerminal) {
            0
        } else {
            live.processing
        }

        val candidate = if (existing != null) {
            val nextDismissed = if (preserveDismissedState) existing.dismissed else false
            val nextDismissedCount = if (preserveDismissedState) existing.dismissedAtFinishedCount else 0
            val nextStudioDismissed = if (preserveDismissedState) existing.studioDismissed else false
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
                waitTimeSeconds = resolvedWait,
                queuePosition = resolvedQueuePos,
                finished = maxOf(existing.finished, live.finished),
                processing = resolvedProcessing,
                total = maxOf(existing.total, total),
                submittedPayloadJson = resolvedPayload,
                errorMessage = resolvedError,
                dismissed = nextDismissed,
                dismissedAtFinishedCount = nextDismissedCount,
                studioDismissed = nextStudioDismissed,
            )
        } else {
            ActiveJobEntity(
                id = live.requestId,
                requestId = live.requestId,
                prompt = resolvedPrompt,
                negativePrompt = resolvedNegative,
                modelsJoined = resolvedModelsJoined,
                status = nextStatus.name,
                waitTimeSeconds = resolvedWait,
                queuePosition = resolvedQueuePos,
                finished = live.finished,
                processing = resolvedProcessing,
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
            else -> ""
        }

        val incomingHasPayload = !LiveGenerationParser.isEmptyPayloadJson(incoming.submittedPayloadJson)
        val existingHasPayload = !LiveGenerationParser.isEmptyPayloadJson(existing.submittedPayloadJson)
        val preservedPayload = when {
            incomingHasPayload -> incoming.submittedPayloadJson
            existingHasPayload -> existing.submittedPayloadJson
            else -> "{}"
        }

        val keepExistingNumericParams = existingHasPayload && !incomingHasPayload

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
