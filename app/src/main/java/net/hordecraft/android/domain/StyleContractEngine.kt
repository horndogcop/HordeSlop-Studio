package net.hordeslop.studio.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import net.hordeslop.studio.domain.HordeConstants

data class StudioSubmissionSpec(
    val prompt: String,
    val negativePrompt: String,
    val selectedModels: List<String>,
    val dispatchMode: MultiModelDispatchMode,
    val activeStyle: HordeStyle?,
    val activeStyles: List<HordeStyle> = listOfNotNull(activeStyle),
    val seed: String,
    val steps: Int,
    val cfg: Float,
    val clipSkip: Int,
    val width: Int,
    val height: Int,
    val sampler: String,
    val scheduler: String,
    val nsfw: Boolean,
    val censorNsfw: Boolean,
    val imageCount: Int,
    val loras: List<AttachedLora>,
    val tis: List<AttachedTi>,
    val hiresFix: Boolean = false,
    val sizeLockEnabled: Boolean = false,
    val hasManualSizeOverride: Boolean = false,
)

data class StyleSizeResolution(
    val width: Int,
    val height: Int,
    val styleProvidedWidth: Int?,
    val styleProvidedHeight: Int?,
    val winningStyleId: String?,
    val hasStyleSize: Boolean,
    val isLocked: Boolean,
    val isLockedBySetting: Boolean,
    val isLockedByStylePolicy: Boolean,
    val isManualOverride: Boolean,
    val differsFromStyleSize: Boolean,
    val parameterAlpha: Float,
)

data class GenerationChunk(
    val models: List<String>,
    val count: Int,
    val payload: JsonObject,
    val payloadJsonString: String,
    val styleName: String? = null,
    val steps: Int? = null,
    val cfg: Float? = null,
    val clipSkip: Int? = null,
    val sampler: String? = null,
    val scheduler: String? = null,
    val width: Int? = null,
    val height: Int? = null,
)

object StyleContractEngine {
    private val prettyJson = Json { prettyPrint = true }

    private fun HordeStyle.hasValidDimensions(): Boolean {
        val w = width
        val h = height
        return w != null && h != null && w > 0 && h > 0
    }

    fun resolveStyleSize(
        selectedStyles: List<HordeStyle>,
        sizeLockEnabled: Boolean,
        manualWidth: Int,
        manualHeight: Int,
        hasManualOverride: Boolean = true,
        multiStyleEnabled: Boolean = false,
    ): StyleSizeResolution {
        val safeManualW = SizeMathEngine.snapTo64(manualWidth)
        val safeManualH = SizeMathEngine.snapTo64(manualHeight)
        val nonEmptyStyles = selectedStyles.filter { it.id != "none" }
        val winningStyle = nonEmptyStyles.lastOrNull { it.hasValidDimensions() }

        if (winningStyle == null) {
            return StyleSizeResolution(
                width = safeManualW,
                height = safeManualH,
                styleProvidedWidth = null,
                styleProvidedHeight = null,
                winningStyleId = null,
                hasStyleSize = false,
                isLocked = false,
                isLockedBySetting = false,
                isLockedByStylePolicy = false,
                isManualOverride = false,
                differsFromStyleSize = false,
                parameterAlpha = 1.0f,
            )
        }

        val styleW = SizeMathEngine.snapTo64(winningStyle.width!!)
        val styleH = SizeMathEngine.snapTo64(winningStyle.height!!)
        val differs = safeManualW != styleW || safeManualH != styleH
        val lockedByStylePolicy = StyleFieldLock.SIZE in winningStyle.lockedFields
        val lockedBySetting = sizeLockEnabled
        val isLocked = lockedBySetting || lockedByStylePolicy
        val preserveManual = !isLocked && hasManualOverride && differs
        val resolvedW = if (preserveManual) safeManualW else styleW
        val resolvedH = if (preserveManual) safeManualH else styleH
        val alpha = when {
            isLocked -> 1.0f
            preserveManual -> 1.0f
            multiStyleEnabled && nonEmptyStyles.size > 1 -> 0.90f
            else -> 1.0f
        }

        return StyleSizeResolution(
            width = resolvedW,
            height = resolvedH,
            styleProvidedWidth = styleW,
            styleProvidedHeight = styleH,
            winningStyleId = winningStyle.id,
            hasStyleSize = true,
            isLocked = isLocked,
            isLockedBySetting = lockedBySetting,
            isLockedByStylePolicy = lockedByStylePolicy,
            isManualOverride = preserveManual,
            differsFromStyleSize = differs,
            parameterAlpha = alpha,
        )
    }

    fun buildSubmissionChunks(spec: StudioSubmissionSpec): List<GenerationChunk> {
        val safeCount = spec.imageCount.coerceAtLeast(1)
        val perGroupCounts = mutableListOf<Int>()
        var remaining = safeCount
        while (remaining > 0) {
            val next = minOf(HordeConstants.MAX_IMAGES_PER_REQUEST, remaining)
            perGroupCounts += next
            remaining -= next
        }

        val effectiveStyles = spec.activeStyles.filter { it.id != "none" }
            .ifEmpty { listOfNotNull(spec.activeStyle?.takeIf { it.id != "none" }) }
        val styleTargets: List<HordeStyle?> = if (effectiveStyles.isEmpty()) listOf(null) else effectiveStyles

        val chunks = mutableListOf<GenerationChunk>()
        for (styleTarget in styleTargets) {
            val perStyleSpec = if (styleTarget == null) {
                spec.copy(activeStyle = null, activeStyles = emptyList())
            } else if (effectiveStyles.size > 1) {
                val resolvedModels = if (spec.selectedModels.size <= 1 && !styleTarget.model.isNullOrBlank()) {
                    listOf(styleTarget.model)
                } else {
                    spec.selectedModels
                }
                val sizeRes = resolveStyleSize(
                    selectedStyles = listOf(styleTarget),
                    sizeLockEnabled = spec.sizeLockEnabled,
                    manualWidth = spec.width,
                    manualHeight = spec.height,
                    hasManualOverride = spec.hasManualSizeOverride,
                )
                spec.copy(
                    activeStyle = styleTarget,
                    activeStyles = listOf(styleTarget),
                    selectedModels = resolvedModels,
                    steps = styleTarget.steps ?: spec.steps,
                    cfg = styleTarget.cfg ?: spec.cfg,
                    clipSkip = styleTarget.clipSkip ?: spec.clipSkip,
                    sampler = styleTarget.sampler ?: spec.sampler,
                    scheduler = styleTarget.scheduler ?: spec.scheduler,
                    width = sizeRes.width,
                    height = sizeRes.height,
                )
            } else {
                val sizeRes = resolveStyleSize(
                    selectedStyles = listOf(styleTarget),
                    sizeLockEnabled = spec.sizeLockEnabled,
                    manualWidth = spec.width,
                    manualHeight = spec.height,
                    hasManualOverride = true,
                )
                spec.copy(
                    activeStyle = styleTarget,
                    activeStyles = listOf(styleTarget),
                    width = sizeRes.width,
                    height = sizeRes.height,
                )
            }

            val modelGroups = if (perStyleSpec.selectedModels.size > 1 && perStyleSpec.dispatchMode == MultiModelDispatchMode.FAN_OUT) {
                perStyleSpec.selectedModels.map { listOf(it) }
            } else {
                listOf(perStyleSpec.selectedModels)
            }

            for (groupModels in modelGroups) {
                for (chunkN in perGroupCounts) {
                    val payload = buildSinglePayload(perStyleSpec, groupModels, chunkN)
                    chunks += GenerationChunk(
                        models = groupModels,
                        count = chunkN,
                        payload = payload,
                        payloadJsonString = prettyJson.encodeToString(JsonObject.serializer(), payload),
                        styleName = styleTarget?.name,
                        steps = perStyleSpec.steps,
                        cfg = perStyleSpec.cfg,
                        clipSkip = perStyleSpec.clipSkip,
                        sampler = perStyleSpec.sampler,
                        scheduler = perStyleSpec.scheduler,
                        width = SizeMathEngine.snapTo64(perStyleSpec.width),
                        height = SizeMathEngine.snapTo64(perStyleSpec.height),
                    )
                }
            }
        }
        return chunks
    }

    fun buildSinglePayload(
        spec: StudioSubmissionSpec,
        chunkModels: List<String>,
        chunkN: Int,
    ): JsonObject {
        val effectiveStyles = spec.activeStyles.filter { it.id != "none" }
        val style = effectiveStyles.firstOrNull() ?: spec.activeStyle?.takeIf { it.id != "none" }
        val serverStyle = effectiveStyles.firstOrNull { it.inApi || it.source == "Styles API" }
            ?: style?.takeIf { it.inApi || it.source == "Styles API" }
        val locked = if (serverStyle != null) {
            buildSet {
                effectiveStyles.filter { it.inApi || it.source == "Styles API" }.forEach { addAll(it.lockedFields) }
                style?.let { addAll(it.lockedFields) }
            }
        } else {
            emptySet()
        }
        val sizeRes = resolveStyleSize(
            selectedStyles = effectiveStyles,
            sizeLockEnabled = spec.sizeLockEnabled,
            manualWidth = spec.width,
            manualHeight = spec.height,
            hasManualOverride = spec.hasManualSizeOverride || effectiveStyles.size <= 1,
        )

        val params = buildJsonObject {
            put("n", chunkN.coerceIn(1, HordeConstants.MAX_IMAGES_PER_REQUEST))

            if (serverStyle == null) {
                put("steps", spec.steps)
                put("cfg_scale", spec.cfg)
                put("clip_skip", spec.clipSkip)
                put("sampler_name", spec.sampler)
                put("scheduler", spec.scheduler)
                put("width", sizeRes.width)
                put("height", sizeRes.height)
            } else {
                if (StyleFieldLock.STEPS !in locked && spec.steps != serverStyle.steps) {
                    put("steps", spec.steps)
                }
                if (StyleFieldLock.CFG !in locked && spec.cfg != serverStyle.cfg) {
                    put("cfg_scale", spec.cfg)
                }
                if (StyleFieldLock.CLIP_SKIP !in locked && spec.clipSkip != serverStyle.clipSkip) {
                    put("clip_skip", spec.clipSkip)
                }
                if (StyleFieldLock.SAMPLER !in locked && spec.sampler != serverStyle.sampler) {
                    put("sampler_name", spec.sampler)
                }
                if (StyleFieldLock.SCHEDULER !in locked && spec.scheduler != serverStyle.scheduler) {
                    put("scheduler", spec.scheduler)
                }
                val serverHasSize = serverStyle.hasValidDimensions()
                val serverSizeLocked = serverHasSize && sizeRes.isLocked
                if (!serverSizeLocked && (!serverHasSize || sizeRes.width != serverStyle.width || sizeRes.height != serverStyle.height)) {
                    put("width", sizeRes.width)
                    put("height", sizeRes.height)
                }
            }

            if (spec.seed.isNotBlank()) {
                put("seed", spec.seed.trim())
            }

            if (spec.hiresFix) {
                put("hires_fix", true)
            }

            if (spec.loras.isNotEmpty()) {
                val loraArray: JsonArray = buildJsonArray {
                    for (lora in spec.loras.take(HordeConstants.MAX_ATTACHED_LORAS)) {
                        val trigger = TemplatePrompts.resolveLoraApiTrigger(
                            useApi = lora.useApiTrigger,
                            mode = lora.triggerMode,
                            selectedTriggers = lora.selectedTriggers.ifEmpty {
                                lora.trainedWords.firstOrNull()?.let(::listOf) ?: emptyList()
                            },
                        )
                        add(
                            buildJsonObject {
                                put("name", lora.modelVersionId.toString())
                                put("is_version", true)
                                put("model", lora.strengthModel)
                                put("clip", lora.strengthClip)
                                if (trigger != null) {
                                    put("inject_trigger", trigger)
                                    if (lora.triggerTarget == PromptTarget.NEGPROMPT) {
                                        put("inject_trigger_target", PromptTarget.NEGPROMPT.apiValue)
                                    }
                                }
                            },
                        )
                    }
                }
                put("loras", loraArray)
            }

            val apiTis = spec.tis
                .filter { it.injectTi != TiInjectMode.NONE }
                .take(HordeConstants.MAX_ATTACHED_TIS)
            if (apiTis.isNotEmpty()) {
                val tiArray: JsonArray = buildJsonArray {
                    for (ti in apiTis) {
                        add(
                            buildJsonObject {
                                put("name", ti.modelId.toString())
                                put("strength", ti.strength)
                                put("inject_ti", ti.injectTi.apiValue)
                            },
                        )
                    }
                }
                put("tis", tiArray)
            }
        }

        val clientStyles = effectiveStyles.filter { !it.inApi && it.source != "Styles API" }
        val combinedPrompt = if (clientStyles.isNotEmpty()) {
            var curPos = spec.prompt
            var curNeg = spec.negativePrompt
            for (cs in clientStyles) {
                val expanded = expandClientStylePrompt(cs, curPos, curNeg)
                if (expanded.contains("###")) {
                    val parts = expanded.split("###", limit = 2)
                    curPos = parts[0].trim()
                    curNeg = parts[1].trim()
                } else {
                    curPos = expanded.trim()
                }
            }
            if (curNeg.isBlank()) curPos else "$curPos ### $curNeg"
        } else if (style != null && serverStyle == null) {
            expandClientStylePrompt(style, spec.prompt, spec.negativePrompt)
        } else if (spec.negativePrompt.isBlank()) {
            spec.prompt.trim()
        } else {
            "${spec.prompt.trim()} ### ${spec.negativePrompt.trim()}"
        }

        return buildJsonObject {
            put("prompt", combinedPrompt)
            if (serverStyle != null) {
                put("style", serverStyle.id)
            }
            if (serverStyle == null || StyleFieldLock.MODEL !in locked) {
                if (chunkModels.isNotEmpty()) {
                    put(
                        "models",
                        JsonArray(chunkModels.map { JsonPrimitive(it) }),
                    )
                }
            }
            put("nsfw", resolveEffectiveNsfw(spec.nsfw, spec.censorNsfw))
            put("censor_nsfw", spec.censorNsfw)
            put("params", params)
        }
    }

    fun resolveEffectiveNsfw(nsfw: Boolean, censorNsfw: Boolean): Boolean =
        nsfw || !censorNsfw

    fun normalizeCensorNsfwPayload(payload: JsonObject): JsonObject {
        val censorDisabled = payload["censor_nsfw"]?.let { elem ->
            runCatching { elem.jsonPrimitive.booleanOrNull }.getOrNull()
        } == false
        if (!censorDisabled) return payload
        val currentNsfw = payload["nsfw"]?.let { elem ->
            runCatching { elem.jsonPrimitive.booleanOrNull }.getOrNull()
        }
        if (currentNsfw == true) return payload
        return JsonObject(payload + ("nsfw" to JsonPrimitive(true)))
    }

    fun expandClientStylePrompt(style: HordeStyle, positive: String, negative: String): String {
        val raw = style.rawPromptTemplate ?: "${style.promptTemplate}###${style.negativeTemplate}"
        val cleanPos = positive.trim()
        val cleanNeg = negative.trim()
        if (raw.contains("###")) {
            val parts = raw.split("###", limit = 2)
            val expandedPos = parts.getOrElse(0) { "{p}" }.replace("{p}", cleanPos).trim()
            val negTpl = parts.getOrElse(1) { "{np}" }
            val expandedNeg = negTpl.replace("{np}", cleanNeg)
                .trim()
                .trimStart(',')
                .trimEnd(',')
                .trim()
            return if (expandedNeg.isBlank()) expandedPos else "$expandedPos ### $expandedNeg"
        }
        val withoutNp = raw.replace("{np}", "").replace("{p}", cleanPos).trim().trimEnd(',').trim()
        return if (cleanNeg.isBlank()) withoutNp else "$withoutNp ### $cleanNeg"
    }

    private val I2I_KEYS = setOf("source_image", "source_mask", "extra_source_images", "source_processing")

    fun sanitizePayloadForCurl(payload: JsonObject): JsonObject =
        JsonObject(payload.filterKeys { it !in I2I_KEYS })

    fun buildCurlCommand(
        apiBaseUrl: String,
        apiKey: String,
        payload: JsonObject,
        maskApiKey: Boolean = true,
    ): String {
        val cleanPayload = sanitizePayloadForCurl(payload)
        val endpoint = "${HordeConstants.normalizeBaseUrl(apiBaseUrl)}generate/async"
        val resolvedKey = when {
            apiKey.isBlank() -> HordeConstants.ANONYMOUS_KEY
            maskApiKey && apiKey != HordeConstants.ANONYMOUS_KEY -> "YOUR_HORDE_API_KEY"
            else -> apiKey.trim()
        }
        val bodyJson = prettyJson.encodeToString(JsonObject.serializer(), cleanPayload)
        fun escapeSingleQuotes(s: String): String = s.replace("'", "'\"'\"'")
        return buildString {
            appendLine("curl -X POST '${escapeSingleQuotes(endpoint)}' \\")
            appendLine("  -H 'Content-Type: application/json' \\")
            appendLine("  -H 'apikey: ${escapeSingleQuotes(resolvedKey)}' \\")
            appendLine("  -H 'Client-Agent: ${escapeSingleQuotes(HordeConstants.CLIENT_AGENT)}' \\")
            append("  -d '${escapeSingleQuotes(bodyJson)}'")
        }
    }
}
