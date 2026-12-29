package net.hordeslop.studio.data.repository

import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.ActiveJobSummary
import net.hordeslop.studio.data.local.PromptHistoryEntity
import net.hordeslop.studio.domain.GenerationChunk
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.StudioPayloadMetadata
import net.hordeslop.studio.domain.StudioSubmissionSpec
import net.hordeslop.studio.domain.StyleContractEngine

data class PlannedSubmission(
    val jobs: List<ActiveJobEntity>,
    val historyEntries: List<PromptHistoryEntity>,
)

object SubmissionQueueCoordinator {
    private val provenanceJson = HordeJson.pretty

    fun planStudioSubmission(
        spec: StudioSubmissionSpec,
        nowMillis: Long = System.currentTimeMillis(),
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): PlannedSubmission {
        val drafts = StyleContractEngine.buildSubmissionChunks(spec).map { chunk ->
            val rawPrompt = chunk.payload["prompt"]?.jsonPrimitive?.contentOrNull
            val (resolvedPrompt, resolvedNegative) = ActiveJobFactory.splitCombinedPrompt(
                rawCombined = rawPrompt,
                fallbackPrompt = spec.prompt,
                fallbackNegative = spec.negativePrompt,
            )
            val effectiveModels = chunk.models.filter { it.isNotBlank() }
                .ifEmpty { spec.selectedModels.filter { it.isNotBlank() } }
            val provenancePayload = StyleContractEngine.attachStudioProvenance(chunk.payload, spec, chunk)

            SubmissionJobDraft(
                prompt = resolvedPrompt,
                negativePrompt = resolvedNegative,
                models = effectiveModels,
                total = chunk.count,
                seed = spec.seed,
                steps = chunk.steps ?: spec.steps,
                cfg = chunk.cfg ?: spec.cfg,
                clipSkip = chunk.clipSkip ?: spec.clipSkip,
                sampler = chunk.sampler ?: spec.sampler,
                scheduler = chunk.scheduler ?: spec.scheduler,
                width = chunk.width ?: spec.width,
                height = chunk.height ?: spec.height,
                payloadJson = provenanceJson.encodeToString(JsonObject.serializer(), provenancePayload),
                styleId = chunk.styleId,
                styleName = chunk.styleName,
                rawPrompt = chunk.rawPrompt,
                rawNegativePrompt = chunk.rawNegativePrompt,
            )
        }

        return ActiveJobFactory.planSubmissions(
            drafts = drafts,
            nowMillis = nowMillis,
            idGenerator = idGenerator,
        )
    }

    fun planRawSubmission(
        spec: StudioSubmissionSpec,
        rawPayloadJsons: List<String>,
        json: Json,
        nowMillis: Long = System.currentTimeMillis(),
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): PlannedSubmission {
        require(rawPayloadJsons.isNotEmpty()) { "No generation payloads provided" }

        val drafts = rawPayloadJsons.map { raw ->
            val payload = StyleContractEngine.normalizeSubmissionPayload(json.parseToJsonElement(raw).jsonObject)
            val modelsFromPayload = payload["models"]?.let { elem ->
                runCatching { elem.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull } }.getOrNull()
            }?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
                ?: spec.selectedModels.filter { it.isNotBlank() }

            val paramsObj = payload["params"]?.let { runCatching { it.jsonObject }.getOrNull() }
            val countFromPayload = (paramsObj?.get("n")?.jsonPrimitive?.intOrNull ?: 1).coerceAtLeast(1)
            val rawPrompt = payload["prompt"]?.jsonPrimitive?.contentOrNull
            val (resolvedPrompt, resolvedNegative) = ActiveJobFactory.splitCombinedPrompt(
                rawCombined = rawPrompt,
                fallbackPrompt = spec.prompt,
                fallbackNegative = spec.negativePrompt,
            )
            val styleIdOrName = payload["style"]?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            val fallbackSpecStyle = spec.activeStyle?.takeIf {
                it.id != "none" && !PseudoModels.isPseudoStyle(it) &&
                    (styleIdOrName == null || it.id.equals(styleIdOrName, ignoreCase = true) || it.name.equals(styleIdOrName, ignoreCase = true))
            }
            val resolvedStyleId = styleIdOrName ?: fallbackSpecStyle?.id
            val resolvedStyleName = fallbackSpecStyle?.name ?: styleIdOrName
            val resolvedRawPrompt = fallbackSpecStyle?.let { spec.prompt }
            val resolvedRawNegPrompt = fallbackSpecStyle?.let { spec.negativePrompt }

            // Intentionally checks studio metadata fields only (not raw "generator") so synthetic chunk enrichment still runs.
            val provenancePayload = if (StudioPayloadMetadata.hasStudioMetadataFields(payload)) {
                payload
            } else {
                val syntheticChunk = GenerationChunk(
                    models = modelsFromPayload,
                    count = countFromPayload,
                    payload = payload,
                    payloadJsonString = "",
                    styleName = resolvedStyleName,
                    styleId = resolvedStyleId,
                    rawPrompt = resolvedRawPrompt,
                    rawNegativePrompt = resolvedRawNegPrompt,
                )
                StyleContractEngine.attachStudioProvenance(payload, spec, syntheticChunk)
            }

            SubmissionJobDraft(
                prompt = resolvedPrompt,
                negativePrompt = resolvedNegative,
                models = modelsFromPayload,
                total = countFromPayload,
                seed = paramsObj?.get("seed")?.jsonPrimitive?.contentOrNull ?: spec.seed,
                steps = paramsObj?.get("steps")?.jsonPrimitive?.intOrNull ?: spec.steps,
                cfg = paramsObj?.get("cfg_scale")?.jsonPrimitive?.floatOrNull ?: spec.cfg,
                clipSkip = paramsObj?.get("clip_skip")?.jsonPrimitive?.intOrNull ?: spec.clipSkip,
                sampler = paramsObj?.get("sampler_name")?.jsonPrimitive?.contentOrNull ?: spec.sampler,
                scheduler = paramsObj?.get("scheduler")?.jsonPrimitive?.contentOrNull ?: spec.scheduler,
                width = paramsObj?.get("width")?.jsonPrimitive?.intOrNull ?: spec.width,
                height = paramsObj?.get("height")?.jsonPrimitive?.intOrNull ?: spec.height,
                payloadJson = json.encodeToString(JsonObject.serializer(), provenancePayload),
                styleId = resolvedStyleId,
                styleName = resolvedStyleName,
                rawPrompt = resolvedRawPrompt,
                rawNegativePrompt = resolvedRawNegPrompt,
            )
        }

        return ActiveJobFactory.planSubmissions(
            drafts = drafts,
            nowMillis = nowMillis,
            idGenerator = idGenerator,
        )
    }

    suspend fun persistAtomically(
        plan: PlannedSubmission,
        runInTransaction: suspend (suspend () -> Unit) -> Unit,
        insertJobs: suspend (List<ActiveJobEntity>) -> Unit,
        insertHistory: suspend (List<PromptHistoryEntity>) -> Unit,
    ): List<ActiveJobEntity> {
        require(plan.jobs.isNotEmpty()) { "Cannot persist submission without queued jobs" }
        runInTransaction {
            insertJobs(plan.jobs)
            if (plan.historyEntries.isNotEmpty()) {
                insertHistory(plan.historyEntries)
            }
        }
        return plan.jobs
    }

    @JvmName("countInFlightServerRequestSummaries")
    fun countInFlightServerRequests(jobs: List<ActiveJobSummary>): Int =
        jobs.count { job ->
            val status = JobStatus.fromStorage(job.status)
            !status.isTerminal &&
                status != JobStatus.LOCAL_QUEUED &&
                job.requestId.isNotBlank()
        }

    fun countInFlightServerRequests(jobs: List<ActiveJobEntity>): Int =
        jobs.count { job ->
            val status = JobStatus.fromStorage(job.status)
            !status.isTerminal &&
                status != JobStatus.LOCAL_QUEUED &&
                job.requestId.isNotBlank()
        }
}
