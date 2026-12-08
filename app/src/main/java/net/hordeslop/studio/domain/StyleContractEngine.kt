package net.hordeslop.studio.domain

import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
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
    val transparent: Boolean = false,
    val faceFixer: String? = null,
    val faceFixerStrength: Float = HordeConstants.DEFAULT_FACE_FIXER_STRENGTH,
    val upscaler: String? = null,
    val stripBackground: Boolean = false,
    val trustedWorkers: Boolean = false,
    val slowWorkers: Boolean = true,
    val extraSlowWorkers: Boolean = false,
    val allowDowngrade: Boolean = true,
    val replacementFilter: Boolean = true,
    val sizeLockEnabled: Boolean = false,
    val hasManualWidthOverride: Boolean = false,
    val hasManualHeightOverride: Boolean = false,
    val hasManualSizeOverride: Boolean = hasManualWidthOverride || hasManualHeightOverride,
    val availableModels: List<HordeModel> = emptyList(),
    val lastRandomModel: String? = null,
)

data class StyleSizeResolution(
    val width: Int,
    val height: Int,
    val widthPolicy: DimensionLockPolicy = DimensionLockPolicy.UNSET,
    val heightPolicy: DimensionLockPolicy = DimensionLockPolicy.UNSET,
    val styleProvidedWidth: Int? = null,
    val styleProvidedHeight: Int? = null,
    val winningWidthStyleId: String? = null,
    val winningHeightStyleId: String? = null,
    val winningStyleId: String? = winningWidthStyleId ?: winningHeightStyleId,
    val hasStyleWidth: Boolean = styleProvidedWidth != null,
    val hasStyleHeight: Boolean = styleProvidedHeight != null,
    val hasStyleSize: Boolean = hasStyleWidth || hasStyleHeight,
    val isWidthLocked: Boolean = widthPolicy == DimensionLockPolicy.HARD_LOCKED,
    val isHeightLocked: Boolean = heightPolicy == DimensionLockPolicy.HARD_LOCKED,
    val isLocked: Boolean = isWidthLocked && isHeightLocked,
    val isAnyLocked: Boolean = isWidthLocked || isHeightLocked,
    val isLockedBySetting: Boolean = false,
    val isLockedByStylePolicy: Boolean = false,
    val isWidthManualOverride: Boolean = false,
    val isHeightManualOverride: Boolean = false,
    val isManualOverride: Boolean = isWidthManualOverride || isHeightManualOverride,
    val differsFromStyleWidth: Boolean = false,
    val differsFromStyleHeight: Boolean = false,
    val differsFromStyleSize: Boolean = differsFromStyleWidth || differsFromStyleHeight,
    val widthAlpha: Float = when (widthPolicy) {
        DimensionLockPolicy.HARD_LOCKED -> 0.75f
        DimensionLockPolicy.SOFT_LOCKED -> 0.85f
        DimensionLockPolicy.UNSET -> 1.0f
    },
    val heightAlpha: Float = when (heightPolicy) {
        DimensionLockPolicy.HARD_LOCKED -> 0.75f
        DimensionLockPolicy.SOFT_LOCKED -> 0.85f
        DimensionLockPolicy.UNSET -> 1.0f
    },
    val parameterAlpha: Float = 1.0f,
)

data class GenerationChunk(
    val models: List<String>,
    val count: Int,
    val payload: JsonObject,
    val payloadJsonString: String,
    val styleName: String? = null,
    val styleId: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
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

    fun HordeStyle.hasValidWidth(): Boolean = width != null && width > 0
    fun HordeStyle.hasValidHeight(): Boolean = height != null && height > 0
    fun HordeStyle.hasValidDimensions(): Boolean = hasValidWidth() && hasValidHeight()

    fun resolveStyleSize(
        selectedStyles: List<HordeStyle>,
        sizeLockEnabled: Boolean,
        manualWidth: Int,
        manualHeight: Int,
        hasManualWidthOverride: Boolean = true,
        hasManualHeightOverride: Boolean = true,
        multiStyleEnabled: Boolean = false,
    ): StyleSizeResolution {
        val safeManualW = SizeMathEngine.snapTo64(manualWidth)
        val safeManualH = SizeMathEngine.snapTo64(manualHeight)
        val nonEmptyStyles = selectedStyles.filter { it.id != "none" }

        val winningWidthStyle = nonEmptyStyles.lastOrNull { it.hasValidWidth() }
        val winningHeightStyle = nonEmptyStyles.lastOrNull { it.hasValidHeight() }

        // Width policy resolution
        val rawStyleW = winningWidthStyle?.width?.let(SizeMathEngine::snapTo64)
        val hasStyleW = rawStyleW != null
        val widthPolicyLocked = winningWidthStyle != null && (
            StyleFieldLock.WIDTH in winningWidthStyle.lockedFields ||
            @Suppress("DEPRECATION") (StyleFieldLock.SIZE in winningWidthStyle.lockedFields)
        )
        val widthSettingLocked = hasStyleW && sizeLockEnabled
        val widthHardLocked = widthPolicyLocked || widthSettingLocked
        val widthPolicy = when {
            !hasStyleW -> DimensionLockPolicy.UNSET
            widthHardLocked -> DimensionLockPolicy.HARD_LOCKED
            else -> DimensionLockPolicy.SOFT_LOCKED
        }
        val differsW = hasStyleW && safeManualW != rawStyleW
        val preserveManualW = !widthHardLocked && hasManualWidthOverride && differsW
        val resolvedW = when {
            widthHardLocked -> rawStyleW!!
            preserveManualW -> safeManualW
            hasStyleW -> rawStyleW!!
            else -> safeManualW
        }

        // Height policy resolution
        val rawStyleH = winningHeightStyle?.height?.let(SizeMathEngine::snapTo64)
        val hasStyleH = rawStyleH != null
        val heightPolicyLocked = winningHeightStyle != null && (
            StyleFieldLock.HEIGHT in winningHeightStyle.lockedFields ||
            @Suppress("DEPRECATION") (StyleFieldLock.SIZE in winningHeightStyle.lockedFields)
        )
        val heightSettingLocked = hasStyleH && sizeLockEnabled
        val heightHardLocked = heightPolicyLocked || heightSettingLocked
        val heightPolicy = when {
            !hasStyleH -> DimensionLockPolicy.UNSET
            heightHardLocked -> DimensionLockPolicy.HARD_LOCKED
            else -> DimensionLockPolicy.SOFT_LOCKED
        }
        val differsH = hasStyleH && safeManualH != rawStyleH
        val preserveManualH = !heightHardLocked && hasManualHeightOverride && differsH
        val resolvedH = when {
            heightHardLocked -> rawStyleH!!
            preserveManualH -> safeManualH
            hasStyleH -> rawStyleH!!
            else -> safeManualH
        }

        val isLocked = widthHardLocked && heightHardLocked
        val isAnyLocked = widthHardLocked || heightHardLocked
        val hasStyleSize = hasStyleW || hasStyleH
        val differs = differsW || differsH
        val isManual = preserveManualW || preserveManualH

        val alpha = when {
            isLocked -> 1.0f
            isManual -> 1.0f
            multiStyleEnabled && nonEmptyStyles.size > 1 -> 0.90f
            else -> 1.0f
        }

        return StyleSizeResolution(
            width = resolvedW,
            height = resolvedH,
            widthPolicy = widthPolicy,
            heightPolicy = heightPolicy,
            styleProvidedWidth = rawStyleW,
            styleProvidedHeight = rawStyleH,
            winningWidthStyleId = winningWidthStyle?.id,
            winningHeightStyleId = winningHeightStyle?.id,
            winningStyleId = winningHeightStyle?.id ?: winningWidthStyle?.id,
            hasStyleWidth = hasStyleW,
            hasStyleHeight = hasStyleH,
            hasStyleSize = hasStyleSize,
            isWidthLocked = widthHardLocked,
            isHeightLocked = heightHardLocked,
            isLocked = isLocked,
            isAnyLocked = isAnyLocked,
            isLockedBySetting = widthSettingLocked || heightSettingLocked,
            isLockedByStylePolicy = widthPolicyLocked || heightPolicyLocked,
            isWidthManualOverride = preserveManualW,
            isHeightManualOverride = preserveManualH,
            isManualOverride = isManual,
            differsFromStyleWidth = differsW,
            differsFromStyleHeight = differsH,
            differsFromStyleSize = differs,
            widthAlpha = when (widthPolicy) {
                DimensionLockPolicy.HARD_LOCKED -> 0.75f
                DimensionLockPolicy.SOFT_LOCKED -> 0.85f
                DimensionLockPolicy.UNSET -> 1.0f
            },
            heightAlpha = when (heightPolicy) {
                DimensionLockPolicy.HARD_LOCKED -> 0.75f
                DimensionLockPolicy.SOFT_LOCKED -> 0.85f
                DimensionLockPolicy.UNSET -> 1.0f
            },
            parameterAlpha = alpha,
        )
    }

    fun resolveStyleSize(
        selectedStyles: List<HordeStyle>,
        sizeLockEnabled: Boolean,
        manualWidth: Int,
        manualHeight: Int,
        hasManualOverride: Boolean,
        multiStyleEnabled: Boolean = false,
    ): StyleSizeResolution = resolveStyleSize(
        selectedStyles = selectedStyles,
        sizeLockEnabled = sizeLockEnabled,
        manualWidth = manualWidth,
        manualHeight = manualHeight,
        hasManualWidthOverride = hasManualOverride,
        hasManualHeightOverride = hasManualOverride,
        multiStyleEnabled = multiStyleEnabled,
    )

    fun buildSubmissionChunks(
        spec: StudioSubmissionSpec,
        random: Random = Random.Default,
    ): List<GenerationChunk> {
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

        var lastRandomModelName: String? = spec.lastRandomModel
        val chunks = mutableListOf<GenerationChunk>()
        for (styleTarget in styleTargets) {
            val isPseudoStyleTarget = styleTarget != null && PseudoModels.isPseudoStyle(styleTarget)
            val perStyleSpec = if (styleTarget == null) {
                spec.copy(activeStyle = null, activeStyles = emptyList())
            } else if (isPseudoStyleTarget) {
                val targetPseudoModel = styleTarget.model?.takeIf { it.isNotBlank() } ?: styleTarget.name
                val resolvedModels = if (spec.selectedModels.any { PseudoModels.isPseudoModelName(it) }) {
                    spec.selectedModels
                } else {
                    listOf(targetPseudoModel)
                }
                spec.copy(
                    activeStyle = null,
                    activeStyles = emptyList(),
                    selectedModels = resolvedModels,
                )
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
                    hasManualWidthOverride = spec.hasManualWidthOverride,
                    hasManualHeightOverride = spec.hasManualHeightOverride,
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
                val pseudo = groupModels.firstNotNullOfOrNull { PseudoModels.fromModelName(it) }
                for (chunkN in perGroupCounts) {
                    var effectiveChunkSpec = perStyleSpec
                    val payloadModels: List<String> = when (pseudo) {
                        null -> groupModels
                        PseudoModel.LET_HORDE_DECIDE -> emptyList()
                        PseudoModel.RANDOM_MODEL -> {
                            val picked = PseudoModels.pickRandomModel(
                                models = spec.availableModels,
                                excludeName = lastRandomModelName,
                                random = random,
                            )
                            lastRandomModelName = picked.name
                            effectiveChunkSpec = perStyleSpec.copy(
                                activeStyle = null,
                                activeStyles = emptyList(),
                                selectedModels = listOf(picked.name),
                                seed = "",
                                steps = picked.defaultSteps,
                                cfg = PseudoModels.defaultCfgFor(picked),
                                clipSkip = picked.defaultClipSkip,
                                sampler = picked.defaultSampler,
                                scheduler = picked.defaultScheduler,
                                width = SizeMathEngine.snapTo64(picked.suggestedWidth),
                                height = SizeMathEngine.snapTo64(picked.suggestedHeight),
                                hiresFix = false,
                                transparent = false,
                                loras = emptyList(),
                                tis = emptyList(),
                                sizeLockEnabled = false,
                                hasManualSizeOverride = false,
                            )
                            listOf(picked.name)
                        }
                        PseudoModel.SD15_REALISTIC,
                        PseudoModel.SD15_ANIME,
                        PseudoModel.SDXL_REALISTIC,
                        PseudoModel.SDXL_ANIME -> {
                            val defaults = PseudoModels.resolveGroupDefaults(pseudo)
                            val groupModelNames = PseudoModels.resolveGroupModels(pseudo, spec.availableModels)
                            effectiveChunkSpec = perStyleSpec.copy(
                                activeStyle = null,
                                activeStyles = emptyList(),
                                selectedModels = groupModelNames,
                                seed = "",
                                steps = defaults.steps,
                                cfg = defaults.cfg,
                                clipSkip = defaults.clipSkip,
                                sampler = defaults.sampler,
                                scheduler = defaults.scheduler,
                                width = SizeMathEngine.snapTo64(defaults.width),
                                height = SizeMathEngine.snapTo64(defaults.height),
                                hiresFix = false,
                                transparent = false,
                                loras = emptyList(),
                                tis = emptyList(),
                                sizeLockEnabled = false,
                                hasManualSizeOverride = false,
                            )
                            groupModelNames
                        }
                    }

                    val payload = buildSinglePayload(effectiveChunkSpec, payloadModels, chunkN)
                    val resolvedStyleTarget = styleTarget?.takeIf { !PseudoModels.isPseudoStyle(it) }
                    chunks += GenerationChunk(
                        models = payloadModels,
                        count = chunkN,
                        payload = payload,
                        payloadJsonString = prettyJson.encodeToString(JsonObject.serializer(), payload),
                        styleName = resolvedStyleTarget?.name,
                        styleId = resolvedStyleTarget?.id,
                        rawPrompt = resolvedStyleTarget?.let { spec.prompt },
                        rawNegativePrompt = resolvedStyleTarget?.let { spec.negativePrompt },
                        steps = effectiveChunkSpec.steps,
                        cfg = effectiveChunkSpec.cfg,
                        clipSkip = effectiveChunkSpec.clipSkip,
                        sampler = effectiveChunkSpec.sampler,
                        scheduler = effectiveChunkSpec.scheduler,
                        width = SizeMathEngine.snapTo64(effectiveChunkSpec.width),
                        height = SizeMathEngine.snapTo64(effectiveChunkSpec.height),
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
            hasManualWidthOverride = spec.hasManualWidthOverride || effectiveStyles.size <= 1,
            hasManualHeightOverride = spec.hasManualHeightOverride || effectiveStyles.size <= 1,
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
                val serverHasWidth = serverStyle.hasValidWidth()
                val serverWidthLocked = (StyleFieldLock.WIDTH in locked || @Suppress("DEPRECATION") (StyleFieldLock.SIZE in locked)) || sizeRes.isWidthLocked
                if (!serverWidthLocked && (!serverHasWidth || sizeRes.width != serverStyle.width)) {
                    put("width", sizeRes.width)
                }
                val serverHasHeight = serverStyle.hasValidHeight()
                val serverHeightLocked = (StyleFieldLock.HEIGHT in locked || @Suppress("DEPRECATION") (StyleFieldLock.SIZE in locked)) || sizeRes.isHeightLocked
                if (!serverHeightLocked && (!serverHasHeight || sizeRes.height != serverStyle.height)) {
                    put("height", sizeRes.height)
                }
            }

            if (spec.seed.isNotBlank()) {
                put("seed", spec.seed.trim())
            }

            if (spec.hiresFix) {
                put("hires_fix", true)
            }
            val selectedModelObjs = chunkModels.mapNotNull { modelName ->
                spec.availableModels.firstOrNull { it.name.equals(modelName, ignoreCase = true) }
            }
            val supportsTransparent = if (selectedModelObjs.isNotEmpty()) {
                selectedModelObjs.all { HordeConstants.supportsTransparentGeneration(it) }
            } else {
                true
            }
            if (spec.transparent && supportsTransparent) {
                put("transparent", true)
            }
            val postProcessing = buildList {
                spec.faceFixer?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
                spec.upscaler?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
                if (spec.stripBackground) add(HordeConstants.POST_PROCESSOR_STRIP_BACKGROUND)
            }
            if (postProcessing.isNotEmpty()) {
                put("post_processing", JsonArray(postProcessing.map(::JsonPrimitive)))
            }
            if (!spec.faceFixer.isNullOrBlank()) {
                val roundedStrength = (spec.faceFixerStrength.coerceIn(0f, 1f) * 100f).roundToInt() / 100f
                put("facefixer_strength", roundedStrength)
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
                                if (lora.useModelId && lora.modelId > 0L) {
                                    put("name", lora.modelId.toString())
                                    put("is_version", false)
                                } else if (lora.modelVersionId > 0L) {
                                    put("name", lora.modelVersionId.toString())
                                    put("is_version", true)
                                } else if (lora.modelId <= 0L && lora.name.toLongOrNull() == null && lora.name.isNotBlank()) {
                                    put("name", lora.name)
                                    put("is_version", false)
                                }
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
            val expandedPromptLength = maxExpandedPromptLength(
                prompt = spec.prompt,
                negativePrompt = spec.negativePrompt,
                activeStyles = effectiveStyles,
                multiStyleEnabled = false,
            )
            val effectiveReplacementFilter = spec.replacementFilter &&
                expandedPromptLength <= HordeConstants.MAX_REPLACEMENT_FILTER_PROMPT_CHARS
            put("nsfw", resolveEffectiveNsfw(spec.nsfw, spec.censorNsfw))
            put("censor_nsfw", spec.censorNsfw)
            put("trusted_workers", spec.trustedWorkers)
            put("slow_workers", spec.slowWorkers)
            put("extra_slow_workers", spec.extraSlowWorkers)
            put("allow_downgrade", spec.allowDowngrade)
            put("replacement_filter", effectiveReplacementFilter)
            put("params", params)
        }
    }

    fun expandPromptWithStyles(
        prompt: String,
        negativePrompt: String,
        activeStyles: List<HordeStyle>,
    ): String {
        val effectiveStyles = activeStyles.filter { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
        if (effectiveStyles.isEmpty()) {
            val pos = prompt.trim()
            val neg = negativePrompt.trim()
            return if (neg.isBlank()) pos else "$pos ### $neg"
        }
        var curPos = prompt
        var curNeg = negativePrompt
        for (st in effectiveStyles) {
            val expanded = expandClientStylePrompt(st, curPos, curNeg)
            if (expanded.contains("###")) {
                val parts = expanded.split("###", limit = 2)
                curPos = parts[0].trim()
                curNeg = parts[1].trim()
            } else {
                curPos = expanded.trim()
            }
        }
        return if (curNeg.isBlank()) curPos else "$curPos ### $curNeg"
    }

    fun maxExpandedPromptLength(
        prompt: String,
        negativePrompt: String,
        activeStyles: List<HordeStyle>,
        multiStyleEnabled: Boolean,
    ): Int {
        val nonEmpty = activeStyles.filter { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
        if (multiStyleEnabled && nonEmpty.size > 1) {
            return nonEmpty.maxOf { st -> expandPromptWithStyles(prompt, negativePrompt, listOf(st)).length }
        }
        return expandPromptWithStyles(prompt, negativePrompt, nonEmpty).length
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

    fun normalizeSubmissionPayload(payload: JsonObject): JsonObject =
        stripInvalidNegativePromptField(normalizeCensorNsfwPayload(payload))

    private val INTERNAL_PROVENANCE_AND_WRAPPER_KEYS = setOf(
        "studio_style",
        "studio_loras",
        "generator",
        "request_id",
        "generation_id",
        "generation_response",
        "raw_request_metadata",
        "model",
    )

    fun prepareApiSubmissionPayload(payload: JsonObject): JsonObject {
        val cleaned = JsonObject(payload.filterKeys { it !in INTERNAL_PROVENANCE_AND_WRAPPER_KEYS })
        return normalizeSubmissionPayload(cleaned)
    }

    fun attachStudioProvenance(
        payload: JsonObject,
        spec: StudioSubmissionSpec,
        chunk: GenerationChunk,
    ): JsonObject {
        val effectiveStyles = spec.activeStyles.filter { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
        val resolvedStyle = chunk.styleId?.let { cid ->
            effectiveStyles.firstOrNull { it.id.equals(cid, ignoreCase = true) }
        } ?: effectiveStyles.firstOrNull()
            ?: spec.activeStyle?.takeIf { it.id != "none" && !PseudoModels.isPseudoStyle(it) }

        val studioStyleObj = if (resolvedStyle != null || !chunk.styleId.isNullOrBlank() || !chunk.styleName.isNullOrBlank()) {
            buildJsonObject {
                val sid = resolvedStyle?.id ?: chunk.styleId
                val sname = resolvedStyle?.name ?: chunk.styleName
                if (!sid.isNullOrBlank()) put("id", sid)
                if (!sname.isNullOrBlank()) put("name", sname)
                if (resolvedStyle != null) {
                    put("source", resolvedStyle.source)
                    put("in_api", resolvedStyle.inApi)
                    put("in_repo", resolvedStyle.inRepo)
                    resolvedStyle.model?.let { put("model", it) }
                    put("prompt_template", resolvedStyle.promptTemplate)
                    put("negative_template", resolvedStyle.negativeTemplate)
                    resolvedStyle.rawPromptTemplate?.let { put("raw_prompt_template", it) }
                    resolvedStyle.steps?.let { put("steps", it) }
                    resolvedStyle.cfg?.let { put("cfg", it) }
                    resolvedStyle.clipSkip?.let { put("clip_skip", it) }
                    resolvedStyle.sampler?.let { put("sampler", it) }
                    resolvedStyle.scheduler?.let { put("scheduler", it) }
                    resolvedStyle.width?.let { put("width", it) }
                    resolvedStyle.height?.let { put("height", it) }
                    if (resolvedStyle.lockedFields.isNotEmpty()) {
                        put("locked_fields", JsonArray(resolvedStyle.lockedFields.map { JsonPrimitive(it.name) }))
                    }
                }
                val rawP = chunk.rawPrompt ?: spec.prompt
                val rawN = chunk.rawNegativePrompt ?: spec.negativePrompt
                put("raw_prompt", rawP)
                put("raw_negative_prompt", rawN)
            }
        } else {
            null
        }

        val studioLorasArr = if (spec.loras.isNotEmpty() && chunk.styleId?.let { PseudoModels.fromStyleId(it) } == null) {
            buildJsonArray {
                for (lora in spec.loras.take(HordeConstants.MAX_ATTACHED_LORAS)) {
                    val requestName = when {
                        lora.useModelId && lora.modelId > 0L -> lora.modelId.toString()
                        lora.modelVersionId > 0L -> lora.modelVersionId.toString()
                        else -> lora.name
                    }
                    add(
                        buildJsonObject {
                            put("name", lora.name)
                            put("request_name", requestName)
                            if (lora.modelId > 0L) put("model_id", lora.modelId)
                            if (lora.modelVersionId > 0L) put("model_version_id", lora.modelVersionId)
                            if (lora.versionName.isNotBlank()) put("version_name", lora.versionName)
                            if (lora.baseModel.isNotBlank()) put("base_model", lora.baseModel)
                            put("use_model_id", lora.useModelId)
                            put("strength_model", lora.strengthModel)
                            put("strength_clip", lora.strengthClip)
                            if (lora.trainedWords.isNotEmpty()) {
                                put("trained_words", JsonArray(lora.trainedWords.map(::JsonPrimitive)))
                            }
                        },
                    )
                }
            }
        } else {
            null
        }

        if (studioStyleObj == null && studioLorasArr == null) {
            return payload
        }
        return buildJsonObject {
            payload.forEach { (k, v) ->
                if (k != "studio_style" && k != "studio_loras") {
                    put(k, v)
                }
            }
            if (!payload.containsKey("generator")) {
                put("generator", "HordeSlop Studio")
            }
            if (studioStyleObj != null) {
                put("studio_style", studioStyleObj)
            }
            if (studioLorasArr != null) {
                put("studio_loras", studioLorasArr)
            }
        }
    }

    fun stripInvalidNegativePromptField(payload: JsonObject): JsonObject {
        val existingParams = payload["params"] as? JsonObject
        val hasTopNeg = payload.containsKey("negative_prompt")
        val hasParamsNeg = existingParams?.containsKey("negative_prompt") == true
        if (!hasTopNeg && !hasParamsNeg) return payload

        val topNeg = payload["negative_prompt"]?.let { elem ->
            runCatching { elem.jsonPrimitive.contentOrNull }.getOrNull()
        }?.trim().orEmpty()
        val paramNeg = existingParams?.get("negative_prompt")?.let { elem ->
            runCatching { elem.jsonPrimitive.contentOrNull }.getOrNull()
        }?.trim().orEmpty()
        val extractedNeg = topNeg.ifBlank { paramNeg }

        val currentPrompt = payload["prompt"]?.let { elem ->
            runCatching { elem.jsonPrimitive.contentOrNull }.getOrNull()
        }.orEmpty()
        val mergedPrompt = if (extractedNeg.isNotBlank() && !currentPrompt.contains("###")) {
            val trimmedPos = currentPrompt.trim()
            if (trimmedPos.isBlank()) "### $extractedNeg" else "$trimmedPos ### $extractedNeg"
        } else {
            currentPrompt
        }

        return buildJsonObject {
            payload.forEach { (k, v) ->
                when (k) {
                    "negative_prompt" -> Unit
                    "prompt" -> put("prompt", mergedPrompt)
                    "params" -> if (existingParams != null) {
                        put(
                            "params",
                            JsonObject(existingParams.filterKeys { it != "negative_prompt" }),
                        )
                    } else {
                        put(k, v)
                    }
                    else -> put(k, v)
                }
            }
            if (!payload.containsKey("prompt") && extractedNeg.isNotBlank()) {
                put("prompt", mergedPrompt)
            }
        }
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

    fun unexpandClientStylePrompt(
        style: HordeStyle,
        expandedPrompt: String,
        expandedNegative: String,
    ): Pair<String, String> {
        val raw = style.rawPromptTemplate ?: "${style.promptTemplate}###${style.negativeTemplate}"
        val cleanPos = expandedPrompt.trim()
        val cleanNeg = expandedNegative.trim()

        val posTplRaw = if (raw.contains("###")) raw.substringBefore("###") else raw
        val posTpl = posTplRaw.replace("{np}", "").trim().trimEnd(',').trim()
        val unexpandedPos = if (posTpl.contains("{p}")) {
            val idx = posTpl.indexOf("{p}")
            val prefix = posTpl.substring(0, idx)
            val suffix = posTpl.substring(idx + 3)
            extractWrappedValue(cleanPos, prefix, suffix) ?: cleanPos
        } else {
            cleanPos
        }

        val unexpandedNeg = if (raw.contains("###")) {
            val negTpl = raw.substringAfter("###").trim()
            if (negTpl.contains("{np}")) {
                val idx = negTpl.indexOf("{np}")
                val prefix = negTpl.substring(0, idx)
                val suffix = negTpl.substring(idx + 4)
                val emptyExpanded = negTpl.replace("{np}", "")
                    .trim()
                    .trimStart(',')
                    .trimEnd(',')
                    .trim()
                if (cleanNeg.isEmpty() || cleanNeg == emptyExpanded) {
                    ""
                } else {
                    extractWrappedValue(
                        target = cleanNeg,
                        rawPrefix = prefix.trimStart(',').trimStart(),
                        rawSuffix = suffix.trimEnd(',').trimEnd(),
                    )?.trim()?.trimStart(',')?.trimEnd(',')?.trim() ?: cleanNeg
                }
            } else {
                val literalNeg = negTpl.trim().trimStart(',').trimEnd(',').trim()
                if (cleanNeg == literalNeg) "" else cleanNeg
            }
        } else {
            cleanNeg
        }

        return unexpandedPos to unexpandedNeg
    }

    private fun extractWrappedValue(
        target: String,
        rawPrefix: String,
        rawSuffix: String,
    ): String? {
        if (rawPrefix.isEmpty() && rawSuffix.isEmpty()) return target
        val afterPrefix = when {
            rawPrefix.isEmpty() -> target
            target.startsWith(rawPrefix) -> target.removePrefix(rawPrefix)
            else -> {
                val trimmedPrefix = rawPrefix.trimEnd()
                if (trimmedPrefix.isEmpty() || !target.startsWith(trimmedPrefix)) return null
                target.removePrefix(trimmedPrefix)
            }
        }
        return stripSuffixIfMatches(afterPrefix, rawSuffix)?.trim()
    }

    private fun stripSuffixIfMatches(value: String, rawSuffix: String): String? {
        if (rawSuffix.isEmpty()) return value
        if (value.endsWith(rawSuffix)) {
            return value.substring(0, value.length - rawSuffix.length)
        }
        val trimmedSuffix = rawSuffix.trimStart()
        if (trimmedSuffix.isNotEmpty() && value.endsWith(trimmedSuffix)) {
            return value.substring(0, value.length - trimmedSuffix.length)
        }
        return null
    }

    private val I2I_KEYS = setOf("source_image", "source_mask", "extra_source_images", "source_processing")

    fun sanitizePayloadForCurl(payload: JsonObject): JsonObject =
        JsonObject(payload.filterKeys { it !in I2I_KEYS && it !in INTERNAL_PROVENANCE_AND_WRAPPER_KEYS })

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

    fun extractSeedFromPayload(payloadJson: String): String {
        if (payloadJson.isBlank()) return ""
        return runCatching {
            val root = prettyJson.parseToJsonElement(payloadJson).jsonObject
            val params = root["params"] as? JsonObject ?: return@runCatching ""
            (params["seed"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        }.getOrDefault("")
    }
}
