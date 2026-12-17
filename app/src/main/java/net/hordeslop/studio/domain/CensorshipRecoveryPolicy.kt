package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object CensorshipRecoveryPolicy {

    const val NSFW_EXPLANATION =
        "This generation was censored by the AI Horde worker because NSFW content was detected. The placeholder image was discarded and nothing was saved to your gallery."

    const val CSAM_EXPLANATION =
        "This generation was blocked by the safety checker for a suspected CSAM filter match. No image was generated or downloaded."

    const val MIXED_EXPLANATION =
        "This request was blocked and censored by AI Horde safety filters (CSAM block and NSFW censorship). No images were saved."

    const val DEFAULT_EXPLANATION =
        "This generation failed to complete. No image was saved."

    fun isCensoredOrBlocked(job: HordeJob): Boolean =
        GalleryViewerCapabilities.classifyJob(job).isCensoredOrBlocked

    fun explanationText(job: HordeJob): String =
        when (GalleryViewerCapabilities.classifyJob(job)) {
            GalleryViewerEntryKind.CENSORED_NSFW -> NSFW_EXPLANATION
            GalleryViewerEntryKind.CSAM_BLOCKED -> CSAM_EXPLANATION
            GalleryViewerEntryKind.CENSORED_MIXED -> MIXED_EXPLANATION
            else -> DEFAULT_EXPLANATION
        }

    fun resolveOriginalNsfw(job: HordeJob): Boolean {
        val root = HordeJson.parseObjectOrNull(job.submittedPayloadJson) ?: return false
        val rawNsfw = root["nsfw"]?.let { elem ->
            runCatching { elem.jsonPrimitive.booleanOrNull }.getOrNull()
        } ?: false
        val rawCensorNsfw = root["censor_nsfw"]?.let { elem ->
            runCatching { elem.jsonPrimitive.booleanOrNull }.getOrNull()
        } ?: true
        return StyleContractEngine.resolveEffectiveNsfw(rawNsfw, rawCensorNsfw)
    }

    fun targetToggledNsfw(job: HordeJob): Pair<Boolean, Boolean> {
        val targetEffectiveNsfw = !resolveOriginalNsfw(job)
        return if (targetEffectiveNsfw) {
            true to false
        } else {
            false to true
        }
    }

    fun hasSeed(job: HordeJob): Boolean {
        val directSeed = job.seed.trim()
        if (directSeed.isNotEmpty()) return true
        val payloadSeed = StyleContractEngine.extractSeedFromPayload(job.submittedPayloadJson).trim()
        return payloadSeed.isNotEmpty()
    }

    fun resolveSeed(job: HordeJob): String {
        val directSeed = job.seed.trim()
        if (directSeed.isNotEmpty()) return directSeed
        return StyleContractEngine.extractSeedFromPayload(job.submittedPayloadJson).trim()
    }

    fun isEligibleForClipSkip2(job: HordeJob): Boolean {
        if (!isStyleNoneOrAbsent(job)) return false
        val root = HordeJson.parseObjectOrNull(job.submittedPayloadJson)
        val models = extractModels(job, root)
        if (models.isEmpty()) return false
        val hasPseudoModel = models.any { PseudoModels.fromModelName(it) != null }
        if (hasPseudoModel) return false
        val allTargetArch = models.all { modelName ->
            val kind = ModelBaselines.classifyKind(modelName)
            kind == ModelBaselineKind.PONY ||
                kind == ModelBaselineKind.ILLUSTRIOUS ||
                kind == ModelBaselineKind.NOOBAI
        }
        if (!allTargetArch) return false
        val params = root?.get("params")?.let { elem ->
            runCatching { elem.jsonObject }.getOrNull()
        }
        val clipSkip = params?.get("clip_skip")?.let { elem ->
            runCatching { elem.jsonPrimitive.intOrNull }.getOrNull()
        }
        return clipSkip == null || clipSkip == 1
    }

    private fun isStyleNoneOrAbsent(job: HordeJob): Boolean {
        val cleanStyleId = job.styleId?.trim()
        if (!cleanStyleId.isNullOrBlank() &&
            !cleanStyleId.equals("none", ignoreCase = true) &&
            !PseudoModels.isPseudoStyleId(cleanStyleId)
        ) {
            return false
        }
        val cleanStyleName = job.styleName?.trim()
        if (!cleanStyleName.isNullOrBlank() &&
            !cleanStyleName.equals("none", ignoreCase = true) &&
            PseudoModels.fromModelName(cleanStyleName) == null
        ) {
            return false
        }
        val root = HordeJson.parseObjectOrNull(job.submittedPayloadJson) ?: return true
        val payloadStyle = root["style"]?.let { elem ->
            runCatching { elem.jsonPrimitive.contentOrNull }.getOrNull()
        }?.trim()
        if (!payloadStyle.isNullOrBlank() &&
            !payloadStyle.equals("none", ignoreCase = true) &&
            !PseudoModels.isPseudoStyleId(payloadStyle)
        ) {
            return false
        }
        val studioStyle = root["studio_style"]?.let { elem ->
            runCatching { elem.jsonObject }.getOrNull()
        }
        if (studioStyle != null) {
            val id = studioStyle["id"]?.let { elem ->
                runCatching { elem.jsonPrimitive.contentOrNull }.getOrNull()
            }?.trim()
            val name = studioStyle["name"]?.let { elem ->
                runCatching { elem.jsonPrimitive.contentOrNull }.getOrNull()
            }?.trim()
            val hasRealId = !id.isNullOrBlank() &&
                !id.equals("none", ignoreCase = true) &&
                !PseudoModels.isPseudoStyleId(id)
            val hasRealName = !name.isNullOrBlank() &&
                !name.equals("none", ignoreCase = true) &&
                PseudoModels.fromModelName(name) == null
            if (hasRealId || hasRealName) {
                return false
            }
        }
        return true
    }

    private fun extractModels(job: HordeJob, root: JsonObject?): List<String> {
        val jobModels = job.models.map { it.trim() }.filter { it.isNotEmpty() }
        if (jobModels.isNotEmpty()) return jobModels
        val payloadModels = root?.get("models")?.let { elem ->
            runCatching { elem.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() } }.getOrNull()
        }?.filter { it.isNotEmpty() }.orEmpty()
        return payloadModels
    }
}
