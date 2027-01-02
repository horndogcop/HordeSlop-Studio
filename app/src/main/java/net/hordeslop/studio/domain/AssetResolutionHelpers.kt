package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * Pure resolution helpers for Civitai LoRA/TI identifier matching, version labeling,
 * and AI Horde payload TI specification parsing.
 */
object LoraVersionResolver {
    fun parsePositiveLongOrNull(raw: String?): Long? =
        raw?.toLongOrNull()?.takeIf { it > 0L }

    fun isPlaceholderName(name: String): Boolean =
        name.isBlank() || name.toLongOrNull() != null

    fun shouldUseModelId(
        useModelIdFlag: Boolean?,
        isVersion: Boolean?,
        isExternalSource: Boolean,
        numericId: Long?,
    ): Boolean {
        val explicitModelIdRequest = (isVersion == false && numericId != null)
        return explicitModelIdRequest ||
            useModelIdFlag == true ||
            (numericId != null && isExternalSource && isVersion != true)
    }

    fun findMatchingLora(
        pool: List<AttachedLora>,
        useModelId: Boolean,
        targetModelId: Long,
        targetVersionId: Long,
        fallbackName: String? = null,
        displayName: String? = null,
    ): AttachedLora? = when {
        useModelId -> {
            pool.firstOrNull { targetModelId > 0L && it.modelId == targetModelId }
                ?: displayName?.let { dn -> pool.firstOrNull { it.name.equals(dn, ignoreCase = true) } }
        }
        targetVersionId > 0L -> {
            pool.firstOrNull {
                it.modelVersionId == targetVersionId || it.versions.any { v -> v.id == targetVersionId }
            }
                ?: pool.firstOrNull { targetModelId > 0L && it.modelId == targetModelId }
                ?: displayName?.let { dn -> pool.firstOrNull { it.name.equals(dn, ignoreCase = true) } }
        }
        !fallbackName.isNullOrBlank() -> {
            pool.firstOrNull { it.name.equals(fallbackName, ignoreCase = true) }
        }
        else -> null
    }

    fun resolveVersionName(
        useModelId: Boolean,
        versionId: Long,
        matchedVersionName: String?,
        existingVersionName: String?,
        fallbackVersionName: String?,
        defaultLabel: String,
    ): String = if (useModelId) {
        "Model ID"
    } else {
        matchedVersionName
            ?: existingVersionName?.takeIf { it.isNotBlank() && !it.startsWith("v$versionId") }
            ?: fallbackVersionName?.takeIf { it.isNotBlank() }
            ?: defaultLabel
    }

    fun parseTiSpecsFromArray(tiArray: JsonArray?): List<ParsedTiSpec> =
        tiArray?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = obj.nonBlankStringOrNull("name") ?: return@mapNotNull null
            val strength = obj.floatOrNull("strength") ?: 1.0f
            val injectTi = obj.nonBlankStringOrNull("inject_ti")
            ParsedTiSpec(name = name, strength = strength, injectTi = injectTi)
        }.orEmpty()

    fun parseStyleLoraParams(loraArray: JsonArray?): List<HordeStyleLoraParam> =
        loraArray?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = obj.nonBlankStringOrNull("name") ?: return@mapNotNull null
            val modelStrength = (obj.floatOrNull("model") ?: obj.floatOrNull("strength"))
                ?.takeIf { it.isFinite() }
            val clipStrength = obj.floatOrNull("clip")?.takeIf { it.isFinite() }
            val isVersion = obj.boolOrNull("is_version")
            val injectTrigger = obj.nonBlankStringOrNull("inject_trigger")
            val injectTriggerTarget = obj.nonBlankStringOrNull("inject_trigger_target")
            HordeStyleLoraParam(
                name = name,
                modelStrength = modelStrength,
                clipStrength = clipStrength,
                isVersion = isVersion,
                injectTrigger = injectTrigger,
                injectTriggerTarget = injectTriggerTarget,
            )
        }.orEmpty()

    fun parseStyleTiParams(tiArray: JsonArray?): List<HordeStyleTiParam> =
        tiArray?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = obj.nonBlankStringOrNull("name") ?: return@mapNotNull null
            val strength = obj.floatOrNull("strength")?.takeIf { it.isFinite() }
            val injectTi = obj.nonBlankStringOrNull("inject_ti")
            HordeStyleTiParam(
                name = name,
                strength = strength,
                injectTi = injectTi,
            )
        }.orEmpty()
}

data class ResolvedStyleLoraTarget(
    val param: HordeStyleLoraParam,
    val title: String,
    val metadata: String,
    val numericId: Long?,
    val useModelId: Boolean,
    val detailTarget: AttachedLora?,
)

data class ResolvedStyleTiTarget(
    val param: HordeStyleTiParam,
    val title: String,
    val metadata: String,
    val modelId: Long?,
    val detailTarget: AttachedTi?,
)

/**
 * Resolves structured style-supplied LoRA/TI parameters for read-only inspection without
 * inferring assets from prompt text or mutating Studio state.
 */
object StyleAssetResolver {
    fun resolveLoraTarget(
        param: HordeStyleLoraParam,
        index: Int,
        attachedLoras: List<AttachedLora>,
        catalogLoras: List<AttachedLora>,
    ): ResolvedStyleLoraTarget {
        val numericId = LoraVersionResolver.parsePositiveLongOrNull(param.name)
        if (numericId == null) {
            return ResolvedStyleLoraTarget(
                param = param,
                title = param.name,
                metadata = formatLoraMetadata(param = param, numericId = null, includeId = false),
                numericId = null,
                useModelId = false,
                detailTarget = null,
            )
        }
        val useModelId = LoraVersionResolver.shouldUseModelId(
            useModelIdFlag = null,
            isVersion = param.isVersion,
            isExternalSource = true,
            numericId = numericId,
        )
        val pool = attachedLoras + catalogLoras
        val matched = LoraVersionResolver.findMatchingLora(
            pool = pool,
            useModelId = useModelId,
            targetModelId = if (useModelId) numericId else 0L,
            targetVersionId = if (useModelId) 0L else numericId,
            fallbackName = null,
            displayName = null,
        )
        val matchedName = matched?.name?.takeUnless(LoraVersionResolver::isPlaceholderName)
        val idKindLabel = when (param.isVersion) {
            true -> "LoRA Version #$numericId"
            false -> "LoRA Model #$numericId"
            null -> "LoRA #$numericId"
        }
        val title = matchedName ?: idKindLabel
        val targetVersionId = if (useModelId) 0L else numericId
        val targetModelId = if (useModelId) numericId else (matched?.modelId ?: 0L)
        val matchedVersion = if (!useModelId) {
            matched?.versions?.firstOrNull { it.id == numericId }
        } else {
            null
        }
        val resolvedVersionName = LoraVersionResolver.resolveVersionName(
            useModelId = useModelId,
            versionId = targetVersionId,
            matchedVersionName = matchedVersion?.name,
            existingVersionName = matched?.versionName,
            fallbackVersionName = null,
            defaultLabel = if (useModelId) "Model ID" else "v$numericId",
        )
        val resolvedTarget = if (matched != null) {
            matched.copy(
                id = "style_lora_${index}_${if (useModelId) "m_$numericId" else "v_$numericId"}",
                modelId = targetModelId,
                modelVersionId = targetVersionId,
                name = matchedName ?: idKindLabel,
                versionName = resolvedVersionName,
                strengthModel = param.modelStrength ?: matched.strengthModel,
                strengthClip = param.clipStrength ?: param.modelStrength ?: matched.strengthClip,
                baseModel = matchedVersion?.baseModel ?: matched.baseModel,
                trainedWords = matchedVersion?.trainedWords?.ifEmpty { matched.trainedWords } ?: matched.trainedWords,
                previews = matchedVersion?.previews?.ifEmpty { matched.previews } ?: matched.previews,
                useModelId = useModelId,
            )
        } else {
            AttachedLora(
                id = "style_lora_${index}_${if (useModelId) "m_$numericId" else "v_$numericId"}",
                modelId = targetModelId,
                name = idKindLabel,
                versionName = resolvedVersionName,
                modelVersionId = targetVersionId,
                strengthModel = param.modelStrength ?: 1.0f,
                strengthClip = param.clipStrength ?: param.modelStrength ?: 1.0f,
                baseModel = "",
                useModelId = useModelId,
            )
        }
        return ResolvedStyleLoraTarget(
            param = param,
            title = title,
            metadata = formatLoraMetadata(
                param = param,
                numericId = numericId,
                includeId = matchedName != null,
            ),
            numericId = numericId,
            useModelId = useModelId,
            detailTarget = resolvedTarget,
        )
    }

    fun resolveTiTarget(
        param: HordeStyleTiParam,
        index: Int,
        attachedTis: List<AttachedTi>,
        catalogTis: List<AttachedTi>,
    ): ResolvedStyleTiTarget {
        val modelId = LoraVersionResolver.parsePositiveLongOrNull(param.name)
        if (modelId == null) {
            return ResolvedStyleTiTarget(
                param = param,
                title = param.name,
                metadata = formatTiMetadata(param = param, modelId = null, includeId = false),
                modelId = null,
                detailTarget = null,
            )
        }
        val pool = attachedTis + catalogTis
        val matched = pool.firstOrNull { it.modelId == modelId }
        val matchedName = matched?.name?.takeUnless(LoraVersionResolver::isPlaceholderName)
        val defaultTitle = "TI Model #$modelId"
        val title = matchedName ?: defaultTitle
        val injectMode = when (param.injectTi?.trim()?.lowercase()) {
            "prompt" -> TiInjectMode.PROMPT
            "negprompt" -> TiInjectMode.NEGPROMPT
            "none" -> TiInjectMode.NONE
            else -> matched?.injectTi ?: TiInjectMode.NONE
        }
        val resolvedTarget = if (matched != null) {
            matched.copy(
                id = "style_ti_${index}_m_$modelId",
                modelId = modelId,
                name = matchedName ?: defaultTitle,
                strength = param.strength ?: matched.strength,
                injectTi = injectMode,
            )
        } else {
            AttachedTi(
                id = "style_ti_${index}_m_$modelId",
                modelId = modelId,
                modelVersionId = 0L,
                name = defaultTitle,
                versionLabel = "",
                strength = param.strength ?: 1.0f,
                injectTi = injectMode,
                baseModel = "",
            )
        }
        return ResolvedStyleTiTarget(
            param = param,
            title = title,
            metadata = formatTiMetadata(
                param = param,
                modelId = modelId,
                includeId = matchedName != null,
            ),
            modelId = modelId,
            detailTarget = resolvedTarget,
        )
    }

    fun formatLoraMetadata(
        param: HordeStyleLoraParam,
        numericId: Long?,
        includeId: Boolean,
    ): String = buildList {
        if (includeId && numericId != null) {
            add(
                when (param.isVersion) {
                    true -> "Version ID $numericId"
                    false -> "Model ID $numericId"
                    null -> "ID $numericId"
                },
            )
        }
        param.modelStrength?.let {
            add("model ${NumberFormatters.formatTrimmed(it, decimals = 2)}")
        }
        param.clipStrength?.let {
            add("clip ${NumberFormatters.formatTrimmed(it, decimals = 2)}")
        }
        param.injectTrigger?.takeIf { it.isNotBlank() }?.let { trigger ->
            val target = param.injectTriggerTarget?.takeIf { it.isNotBlank() }
            add(if (target != null) "trigger $trigger -> $target" else "trigger $trigger")
        }
    }.joinToString(" · ")

    fun formatTiMetadata(
        param: HordeStyleTiParam,
        modelId: Long?,
        includeId: Boolean,
    ): String = buildList {
        if (includeId && modelId != null) {
            add("Model ID $modelId")
        }
        param.strength?.let {
            add("strength ${NumberFormatters.formatTrimmed(it, decimals = 2)}")
        }
        param.injectTi?.takeIf { it.isNotBlank() }?.let { mode ->
            add("inject $mode")
        }
    }.joinToString(" · ")
}

/**
 * Immutable preview metadata replacement helpers for attached and search-result LoRAs/TIs.
 */
object AssetPreviewUpdater {
    fun replaceMatching(
        previews: List<CivitaiPreview>,
        target: CivitaiPreview,
        replacement: CivitaiPreview,
    ): List<CivitaiPreview> =
        previews.map { preview ->
            if (CivitaiModelHelper.previewMatches(preview, target)) replacement else preview
        }

    fun updateLora(
        lora: AttachedLora,
        target: CivitaiPreview,
        replacement: CivitaiPreview,
    ): AttachedLora = lora.copy(
        previews = replaceMatching(lora.previews, target, replacement),
        versions = lora.versions.map { version ->
            version.copy(previews = replaceMatching(version.previews, target, replacement))
        },
    )

    fun updateTi(
        ti: AttachedTi,
        target: CivitaiPreview,
        replacement: CivitaiPreview,
    ): AttachedTi = ti.copy(
        previews = replaceMatching(ti.previews, target, replacement),
        versions = ti.versions.map { version ->
            version.copy(previews = replaceMatching(version.previews, target, replacement))
        },
    )
}
