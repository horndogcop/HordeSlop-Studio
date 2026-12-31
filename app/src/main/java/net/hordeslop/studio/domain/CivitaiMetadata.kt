package net.hordeslop.studio.domain

import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

enum class TriStateNsfwFilter(val storageKey: String, val label: String) {
    NSFW("nsfw", "NSFW"),
    SFW("sfw", "SFW"),
    BOTH("both", "Both"),
    ;

    fun matches(isNsfw: Boolean): Boolean = when (this) {
        NSFW -> isNsfw
        SFW -> !isNsfw
        BOTH -> true
    }

    companion object {
        fun fromKey(key: String?): TriStateNsfwFilter =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: BOTH
    }
}

enum class CivitaiLinkOpenPreference(override val storageKey: String, val label: String) : StorageKeyed {
    ASK("ask", "Ask every time"),
    WEBVIEW("webview", "In-app WebView"),
    BROWSER("browser", "External browser"),
    ;

    companion object {
        fun fromKey(key: String?): CivitaiLinkOpenPreference =
            enumFromStorageKey(key, ASK, ignoreCase = true)
    }
}

@Serializable
data class CivitaiImageResource(
    val name: String,
    val type: String = "",
    val weight: Float? = null,
    val modelVersionId: Long? = null,
)

sealed interface CivitaiMetadataFetchResult {
    data class Found(val preview: CivitaiPreview) : CivitaiMetadataFetchResult
    data object NotAvailable : CivitaiMetadataFetchResult
    data class Error(val message: String) : CivitaiMetadataFetchResult
}

@Serializable
data class CivitaiImageMetadata(
    val prompt: String = "",
    val negativePrompt: String = "",
    val model: String? = null,
    val modelHash: String? = null,
    val version: String? = null,
    val sampler: String? = null,
    val scheduler: String? = null,
    val steps: Int? = null,
    val cfgScale: Float? = null,
    val clipSkip: Int? = null,
    val seed: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val resources: List<CivitaiImageResource> = emptyList(),
    val extraFields: Map<String, String> = emptyMap(),
) {
    val dimensionsLabel: String?
        get() = if (width != null && height != null && width > 0 && height > 0) {
            "$width × $height"
        } else {
            null
        }

    val hasAnyContent: Boolean
        get() = prompt.isNotBlank() ||
            negativePrompt.isNotBlank() ||
            !model.isNullOrBlank() ||
            !modelHash.isNullOrBlank() ||
            !version.isNullOrBlank() ||
            !sampler.isNullOrBlank() ||
            !scheduler.isNullOrBlank() ||
            steps != null ||
            cfgScale != null ||
            clipSkip != null ||
            !seed.isNullOrBlank() ||
            dimensionsLabel != null ||
            resources.isNotEmpty() ||
            extraFields.isNotEmpty()
}

object CivitaiImageMetadataParser {
    private val lenientJson = HordeJson.lenient

    private val LORA_TAG_REGEX = Regex("""<lora:([^:>]+)(?::(-?\d+(?:\.\d+)?))?(?::[^>]+)?>""")
    private val SIZE_SPLIT_REGEX = Regex("[xX×]")

    private val MAPPED_KEYS = setOf(
        "prompt",
        "positiveprompt",
        "positive_prompt",
        "positive",
        "negativeprompt",
        "negative_prompt",
        "negative",
        "model",
        "ckpt_name",
        "checkpoint",
        "basemodel",
        "base_model",
        "modelhash",
        "model_hash",
        "model hash",
        "version",
        "sampler",
        "sampler_name",
        "samplername",
        "scheduler",
        "scheduletype",
        "schedule_type",
        "schedule type",
        "steps",
        "cfgscale",
        "cfg_scale",
        "cfg scale",
        "cfg",
        "clipskip",
        "clip_skip",
        "clip skip",
        "seed",
        "size",
        "width",
        "height",
        "resources",
        "civitairesources",
        "civitai_resources",
        "hashes",
        "extrametadata",
        "meta",
        "parameters",
        "comfy",
        "workflow",
        "workflowid",
        "workflow_id",
    )

    private fun parseObjectOrNull(element: JsonElement?): JsonObject? = when (element) {
        null, is JsonNull -> null
        is JsonObject -> element
        is JsonPrimitive -> {
            if (!element.isString) return null
            val raw = element.content.trim()
            if (!raw.startsWith("{")) return null
            runCatching { lenientJson.parseToJsonElement(raw) as? JsonObject }.getOrNull()
        }
        else -> null
    }

    private fun extractRawText(element: JsonElement?): String? = when (element) {
        null, is JsonNull -> null
        is JsonPrimitive -> element.contentOrNull?.trim()?.ifBlank { null }
        is JsonObject -> element.toString().takeIf { it.isNotBlank() }
        else -> null
    }

    private fun buildNormalizedLookup(obj: JsonObject): LinkedHashMap<String, JsonElement> {
        val lookup = LinkedHashMap<String, JsonElement>(obj.size)
        obj.forEach { (k, v) ->
            lookup[k.lowercase(Locale.US)] = v
        }
        return lookup
    }

    fun parse(
        metaElement: JsonElement?,
        fallbackWidth: Int? = null,
        fallbackHeight: Int? = null,
    ): CivitaiImageMetadata? {
        val rootObj = parseObjectOrNull(metaElement) ?: return null
        if (rootObj.isEmpty()) return null

        val rootLookup = buildNormalizedLookup(rootObj)
        val nestedMetaObj = parseObjectOrNull(rootLookup["meta"])
        val extraMetaObj = parseObjectOrNull(rootLookup["extrametadata"])
            ?: nestedMetaObj?.let { parseObjectOrNull(buildNormalizedLookup(it)["extrametadata"]) }

        val candidateObjects = listOfNotNull(rootObj, nestedMetaObj, extraMetaObj)
        val normalizedLookups = candidateObjects.map { buildNormalizedLookup(it) }

        fun findElement(vararg keys: String): JsonElement? {
            for (lookup in normalizedLookups) {
                val match = keys.firstNotNullOfOrNull { key ->
                    lookup[key.lowercase(Locale.US)]?.takeUnless { it is JsonNull }
                }
                if (match != null) return match
            }
            return null
        }

        fun findString(vararg keys: String): String? {
            for (lookup in normalizedLookups) {
                for (key in keys) {
                    val elem = lookup[key.lowercase(Locale.US)] ?: continue
                    val value = (elem as? JsonPrimitive)?.contentOrNull?.trim()?.ifBlank { null }
                    if (value != null) return value
                }
            }
            return null
        }

        fun findInt(vararg keys: String): Int? {
            for (lookup in normalizedLookups) {
                for (key in keys) {
                    val elem = lookup[key.lowercase(Locale.US)] as? JsonPrimitive ?: continue
                    val value = elem.intOrNull ?: elem.contentOrNull?.trim()?.toIntOrNull()
                    if (value != null) return value
                }
            }
            return null
        }

        fun findFloat(vararg keys: String): Float? {
            for (lookup in normalizedLookups) {
                for (key in keys) {
                    val elem = lookup[key.lowercase(Locale.US)] as? JsonPrimitive ?: continue
                    val value = elem.floatOrNull ?: elem.contentOrNull?.trim()?.toFloatOrNull()
                    if (value != null) return value
                }
            }
            return null
        }

        val rawPromptElem = findElement("prompt", "positivePrompt", "positive_prompt", "positive")
        val promptLooksLikeJsonGraph = when (rawPromptElem) {
            is JsonObject -> true
            is JsonPrimitive -> rawPromptElem.isString && rawPromptElem.content.trim().startsWith("{")
            else -> false
        }

        var prompt = if (promptLooksLikeJsonGraph) {
            ""
        } else {
            findString("prompt", "positivePrompt", "positive_prompt", "positive").orEmpty()
        }
        var negativePrompt = findString("negativePrompt", "negative_prompt", "negative").orEmpty()
        var model = findString("Model", "model", "ckpt_name", "checkpoint", "baseModel", "base_model")
        val modelHash = findString("Model hash", "modelHash", "model_hash")
        val version = findString("Version", "version")
        var sampler = findString("sampler", "sampler_name", "samplerName")
        var scheduler = findString("scheduler", "Schedule type", "scheduleType", "schedule_type")
        var steps = findInt("steps")
        var cfgScale = findFloat("cfgScale", "CFG scale", "cfg_scale", "cfg")
        var clipSkip = findInt("clipSkip", "Clip skip", "clip_skip")
        var seed = findString("seed")

        var width = findInt("width") ?: fallbackWidth
        var height = findInt("height") ?: fallbackHeight
        val sizeStr = findString("Size", "size")
        if (sizeStr != null) {
            val parts = sizeStr.split(SIZE_SPLIT_REGEX)
            if (parts.size == 2) {
                val parsedW = parts[0].trim().toIntOrNull()
                val parsedH = parts[1].trim().toIntOrNull()
                if (parsedW != null && parsedW > 0) width = parsedW
                if (parsedH != null && parsedH > 0) height = parsedH
            }
        }

        val parsedResources = mutableListOf<CivitaiImageResource>()
        val seenResourceKeys = mutableSetOf<String>()

        fun addResource(name: String, type: String, weight: Float?, modelVersionId: Long?) {
            val cleanName = name.trim()
            val label = cleanName.ifBlank { modelVersionId?.let { "Version #$it" }.orEmpty() }
            if (label.isBlank()) return
            val key = "${label.lowercase(Locale.US)}:${type.trim().lowercase(Locale.US)}:${modelVersionId ?: 0L}"
            if (seenResourceKeys.add(key)) {
                parsedResources += CivitaiImageResource(
                    name = label,
                    type = type.trim(),
                    weight = weight,
                    modelVersionId = modelVersionId,
                )
            }
        }

        fun addResourcesArray(element: JsonElement?) {
            val arr = element as? JsonArray ?: return
            for (item in arr) {
                val rObj = item as? JsonObject ?: continue
                val rName = (rObj["name"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (rObj["modelName"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (rObj["modelVersionName"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (rObj["title"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: ""
                val rType = (rObj["type"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (rObj["modelType"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: ""
                val rWeight = (rObj["weight"] as? JsonPrimitive)?.floatOrNull
                    ?: (rObj["weight"] as? JsonPrimitive)?.contentOrNull?.toFloatOrNull()
                    ?: (rObj["strength"] as? JsonPrimitive)?.floatOrNull
                    ?: (rObj["strength"] as? JsonPrimitive)?.contentOrNull?.toFloatOrNull()
                val rVersionId = (rObj["modelVersionId"] as? JsonPrimitive)?.longOrNull
                    ?: (rObj["modelVersionId"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
                    ?: (rObj["versionId"] as? JsonPrimitive)?.longOrNull
                    ?: (rObj["versionId"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
                addResource(
                    name = rName,
                    type = rType,
                    weight = rWeight,
                    modelVersionId = rVersionId,
                )
            }
        }

        for (lookup in normalizedLookups) {
            addResourcesArray(lookup["civitairesources"])
            addResourcesArray(lookup["civitai_resources"])
            addResourcesArray(lookup["resources"])
        }

        // Fallback parsing via ImageMetadataExtractor for A1111 `parameters` strings and ComfyUI JSON graphs.
        val rawParameters = findString("parameters")
        val rawComfy = extractRawText(findElement("comfy"))
            ?: extractRawText(findElement("workflow"))
            ?: if (promptLooksLikeJsonGraph) extractRawText(rawPromptElem) else null

        val fallbackFields = linkedMapOf<String, String>()
        if (!rawParameters.isNullOrBlank()) {
            fallbackFields["parameters"] = rawParameters
        }
        if (!rawComfy.isNullOrBlank() && rawComfy.trim().startsWith("{")) {
            fallbackFields["prompt"] = rawComfy
        }
        if (fallbackFields.isNotEmpty()) {
            val extracted = runCatching {
                ImageMetadataExtractor.interpretFields(
                    format = "Civitai",
                    rawFields = fallbackFields,
                    fallbackWidth = width,
                    fallbackHeight = height,
                )
            }.getOrNull()
            if (extracted != null && extracted.hasMeaningfulMetadata) {
                if (prompt.isBlank()) prompt = extracted.prompt
                if (negativePrompt.isBlank()) negativePrompt = extracted.negativePrompt
                if (model.isNullOrBlank()) model = extracted.model
                if (sampler.isNullOrBlank()) sampler = extracted.sampler
                if (scheduler.isNullOrBlank()) scheduler = extracted.scheduler
                if (steps == null) steps = extracted.steps
                if (cfgScale == null) cfgScale = extracted.cfg
                if (clipSkip == null) clipSkip = extracted.clipSkip
                if (seed.isNullOrBlank()) seed = extracted.seed
                if (width == null || width <= 0) width = extracted.width
                if (height == null || height <= 0) height = extracted.height
                extracted.loraSpecs.forEach { spec ->
                    if (parsedResources.none { it.name.equals(spec.name, ignoreCase = true) }) {
                        addResource(
                            name = spec.name,
                            type = "lora",
                            weight = spec.strengthModel,
                            modelVersionId = null,
                        )
                    }
                }
                extracted.tiSpecs.forEach { spec ->
                    if (parsedResources.none { it.name.equals(spec.name, ignoreCase = true) }) {
                        addResource(
                            name = spec.name,
                            type = "embedding",
                            weight = spec.strength,
                            modelVersionId = null,
                        )
                    }
                }
            }
        }

        LORA_TAG_REGEX.findAll(prompt).forEach { match ->
            val name = match.groupValues[1].trim()
            if (name.isNotEmpty()) {
                val weight = match.groupValues.getOrNull(2)?.toFloatOrNull()
                val alreadyPresent = parsedResources.any { it.name.equals(name, ignoreCase = true) }
                if (!alreadyPresent) {
                    addResource(
                        name = name,
                        type = "lora",
                        weight = weight,
                        modelVersionId = null,
                    )
                }
            }
        }

        val extraFields = linkedMapOf<String, String>()
        for (obj in candidateObjects) {
            obj.forEach { (rawKey, elem) ->
                val lower = rawKey.lowercase(Locale.US)
                if (lower in MAPPED_KEYS || extraFields.containsKey(rawKey)) return@forEach
                val displayVal = when (elem) {
                    is JsonPrimitive -> elem.contentOrNull?.trim().orEmpty()
                    is JsonArray -> elem.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                        .filter { it.isNotEmpty() }
                        .joinToString(", ")
                    is JsonObject -> ""
                }
                if (displayVal.isNotBlank() && displayVal.length <= 240) {
                    extraFields[rawKey] = displayVal
                }
            }
        }

        val result = CivitaiImageMetadata(
            prompt = prompt,
            negativePrompt = negativePrompt,
            model = model,
            modelHash = modelHash,
            version = version,
            sampler = sampler,
            scheduler = scheduler,
            steps = steps,
            cfgScale = cfgScale,
            clipSkip = clipSkip,
            seed = seed,
            width = width,
            height = height,
            resources = parsedResources,
            extraFields = extraFields,
        )
        return if (result.hasAnyContent) result else null
    }
}

object CivitaiModelHelper {
    const val OVERSIZED_THRESHOLD_MB = 400.0
    private val CIVITAI_IMAGE_ID_REGEX = Regex("""https?://(?:(?:www|m)\.)?civitai\.(?:com|red|green)/images/(\d+)""", RegexOption.IGNORE_CASE)
    private val CIVITAI_IMAGE_ID_QUERY_REGEX = Regex("""https?://(?:[^/]*\.)?civitai\.(?:com|red|green)/[^#]*?[?&]imageId=(\d+)""", RegexOption.IGNORE_CASE)
    private val CIVITAI_MEDIA_UUID_REGEX = Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}""")
    private val SCRIPT_OR_STYLE_REGEX = Regex("""<(script|style)[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val BR_TAG_REGEX = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
    private val BLOCK_END_TAG_REGEX = Regex("""</(?:p|div|h[1-6]|blockquote|tr)>""", RegexOption.IGNORE_CASE)
    private val LI_TAG_REGEX = Regex("""<li[^>]*>""", RegexOption.IGNORE_CASE)
    private val ANY_HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val MULTI_BLANK_LINE_REGEX = Regex("""\n{3,}""")
    private val NUMERIC_ENTITY_REGEX = Regex("""&#(x?[0-9a-fA-F]+);""")

    fun sizeMb(sizeKb: Double?): Double? =
        sizeKb?.takeIf { it.isFinite() && it > 0.0 }?.div(1024.0)

    fun isOversized(sizeKb: Double?): Boolean =
        sizeKb != null && sizeKb.isFinite() && (sizeKb / 1024.0) > OVERSIZED_THRESHOLD_MB

    fun formatFileSize(sizeKb: Double?): String? {
        if (sizeKb == null || !sizeKb.isFinite() || sizeKb <= 0.0) return null
        val mb = sizeKb / 1024.0
        return when {
            mb < 1.0 -> "${NumberFormatters.formatFixed(sizeKb, 0)} KB"
            mb >= 1024.0 -> "${NumberFormatters.formatFixed(mb / 1024.0, 2)} GB"
            else -> "${NumberFormatters.formatFixed(mb, 1)} MB"
        }
    }

    fun formatMinMaxSizes(versions: List<CivitaiVersion>): String? {
        val sizes = versions.mapNotNull { it.sizeKb?.takeIf { s -> s.isFinite() && s > 0.0 } }
        if (sizes.isEmpty()) return null
        val minKb = sizes.minOrNull() ?: return null
        val maxKb = sizes.maxOrNull() ?: return null
        val minLabel = formatFileSize(minKb) ?: return null
        val maxLabel = formatFileSize(maxKb) ?: return null
        return if (minLabel == maxLabel || kotlin.math.abs(maxKb - minKb) < 1.0) {
            minLabel
        } else {
            "$minLabel – $maxLabel"
        }
    }

    fun extractImageId(explicitId: Long?, url: String?): Long? {
        explicitId?.takeIf { it > 0L }?.let { return it }
        if (url.isNullOrBlank()) return null
        val pathId = CIVITAI_IMAGE_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
        if (pathId != null) return pathId
        return CIVITAI_IMAGE_ID_QUERY_REGEX.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
    }

    fun extractMediaUuid(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return CIVITAI_MEDIA_UUID_REGEX.find(url)?.value?.lowercase(Locale.US)
    }

    fun urlsMatch(a: String, b: String): Boolean {
        val cleanA = a.trim().substringBefore('#').substringBefore('?').trimEnd('/')
        val cleanB = b.trim().substringBefore('#').substringBefore('?').trimEnd('/')
        if (cleanA.isEmpty() || cleanB.isEmpty()) return false
        if (cleanA.equals(cleanB, ignoreCase = true)) return true

        val uuidA = extractMediaUuid(cleanA)
        val uuidB = extractMediaUuid(cleanB)
        if (uuidA != null || uuidB != null) {
            return uuidA != null && uuidA == uuidB
        }

        val segA = meaningfulFilename(cleanA)
        val segB = meaningfulFilename(cleanB)
        return segA != null && segB != null && segA.equals(segB, ignoreCase = true)
    }

    fun previewMatches(a: CivitaiPreview, b: CivitaiPreview): Boolean {
        val idA = extractImageId(a.imageId, a.url)
        val idB = extractImageId(b.imageId, b.url)
        if (idA != null && idB != null) return idA == idB
        return urlsMatch(a.url, b.url)
    }

    private fun meaningfulFilename(urlWithoutQuery: String): String? {
        val segments = urlWithoutQuery.substringAfter("://", urlWithoutQuery)
            .split('/')
            .filter { it.isNotBlank() }
        // Skip scheme/host segment and any CDN transform segments like width=450, original=true, anim=false.
        return segments.drop(1)
            .lastOrNull { seg -> !seg.contains('=') }
            ?.lowercase(Locale.US)
    }

    fun modelUrl(modelId: Long, modelVersionId: Long = 0L): String =
        if (modelVersionId > 0L) {
            "https://civitai.com/models/$modelId?modelVersionId=$modelVersionId"
        } else {
            "https://civitai.com/models/$modelId"
        }

    fun imagePageUrl(preview: CivitaiPreview, modelId: Long, modelVersionId: Long = 0L): String {
        val imageId = extractImageId(preview.imageId, preview.url)
        return if (imageId != null) {
            "https://civitai.com/images/$imageId"
        } else {
            modelUrl(modelId, modelVersionId)
        }
    }

    fun formatDescription(rawHtmlOrText: String?): String {
        if (rawHtmlOrText.isNullOrBlank()) return ""
        var text = rawHtmlOrText
            .replace(SCRIPT_OR_STYLE_REGEX, " ")
            .replace(BR_TAG_REGEX, "\n")
            .replace(BLOCK_END_TAG_REGEX, "\n")
            .replace(LI_TAG_REGEX, "\n• ")
            .replace("</li>", "")
            .replace(ANY_HTML_TAG_REGEX, "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")

        text = NUMERIC_ENTITY_REGEX.replace(text) { m ->
            val raw = m.groupValues[1]
            val code = if (raw.startsWith("x", ignoreCase = true)) {
                raw.drop(1).toIntOrNull(16)
            } else {
                raw.toIntOrNull()
            }
            if (code != null && code in 32..0x10FFFF) {
                runCatching { String(Character.toChars(code)) }.getOrDefault("")
            } else {
                ""
            }
        }

        return text.lines()
            .map { it.trimEnd() }
            .joinToString("\n")
            .replace(MULTI_BLANK_LINE_REGEX, "\n\n")
            .trim()
    }
}

object CivitaiModelFilterDefaults {
    data class FilterSelection(
        val allModels: Boolean,
        val selectedGroupIds: Set<String>,
    )

    fun resolveDefaultFilters(
        selectedModelNames: List<String>,
        availableModels: List<HordeModel>,
        tab: String,
    ): FilterSelection {
        if (tab != "lora" && tab != "ti") {
            return FilterSelection(allModels = true, selectedGroupIds = emptySet())
        }
        val validIds = if (tab == "lora") {
            HordeConstants.CIVITAI_LORA_GROUPS.map { it.id }.toSet()
        } else {
            HordeConstants.CIVITAI_TI_GROUPS.map { it.id }.toSet()
        }

        val matchedIds = linkedSetOf<String>()
        selectedModelNames.forEach { rawName ->
            val pseudo = PseudoModels.fromModelName(rawName)
            if (pseudo == PseudoModel.LET_HORDE_DECIDE || pseudo == PseudoModel.RANDOM_MODEL) {
                return@forEach
            }
            val model = availableModels.firstOrNull { it.name.equals(rawName, ignoreCase = true) }
            val kind = when {
                pseudo == PseudoModel.SD_15 -> ModelBaselineKind.SD_15
                pseudo == PseudoModel.SD_2X -> ModelBaselineKind.SD_2X
                pseudo == PseudoModel.SDXL -> ModelBaselineKind.STANDARD_SDXL
                pseudo == PseudoModel.PONY -> ModelBaselineKind.PONY
                pseudo == PseudoModel.ILLUSTRIOUS -> ModelBaselineKind.ILLUSTRIOUS
                pseudo == PseudoModel.NOOBAI -> ModelBaselineKind.NOOBAI
                model != null -> ModelBaselines.classifyModel(model)
                else -> ModelBaselines.classifyKind(name = rawName)
            }
            if (tab == "lora") {
                when (kind) {
                    ModelBaselineKind.FLUX_1 -> {
                        matchedIds += "flux1_s"
                        matchedIds += "flux1_d"
                    }
                    ModelBaselineKind.Z_IMAGE_TURBO -> {
                        matchedIds += "z_image"
                        matchedIds += "z_image_turbo"
                    }
                    ModelBaselineKind.PONY -> matchedIds += "pony"
                    ModelBaselineKind.ILLUSTRIOUS -> matchedIds += "illustrious"
                    ModelBaselineKind.NOOBAI -> matchedIds += "noobai"
                    ModelBaselineKind.QWEN_IMAGE -> matchedIds += "qwen"
                    ModelBaselineKind.MOSS_IMAGE -> matchedIds += "moss"
                    ModelBaselineKind.KREA -> matchedIds += "krea2"
                    ModelBaselineKind.ANIMA -> matchedIds += "anima"
                    ModelBaselineKind.STANDARD_SDXL -> matchedIds += "sdxl_all"
                    ModelBaselineKind.SD_15 -> matchedIds += "sd1x_all"
                    ModelBaselineKind.SD_2X, ModelBaselineKind.STABLE_CASCADE, ModelBaselineKind.OTHER -> {}
                }
            } else {
                when (kind) {
                    ModelBaselineKind.PONY -> matchedIds += "pony"
                    ModelBaselineKind.ILLUSTRIOUS -> matchedIds += "illustrious"
                    ModelBaselineKind.NOOBAI -> matchedIds += "noobai"
                    ModelBaselineKind.STANDARD_SDXL -> matchedIds += "sdxl"
                    ModelBaselineKind.SD_2X -> matchedIds += "sd21"
                    ModelBaselineKind.SD_15 -> matchedIds += "sd15"
                    else -> {}
                }
            }
        }

        val filtered = matchedIds.filter { it in validIds }.toSet()
        return if (filtered.isEmpty()) {
            FilterSelection(allModels = true, selectedGroupIds = emptySet())
        } else {
            FilterSelection(allModels = false, selectedGroupIds = filtered)
        }
    }
}

object CivitaiMediaHelper {
    private val VIDEO_EXTENSIONS = setOf(".mp4", ".webm", ".mov", ".m4v", ".mkv")
    private val CIVITAI_CDN_HOST_REGEX = Regex(
        """^https?://(?:[^/]*\.)?civitai\.(?:com|red|green)/""",
        RegexOption.IGNORE_CASE,
    )
    private val TRANSFORM_SEGMENT_REGEX = Regex(
        """(?:^|,)(?:width|height|anim|transcode|original|quality|optimized|fit)=""",
        RegexOption.IGNORE_CASE,
    )

    fun isVideoPreview(url: String?, type: String?): Boolean {
        val cleanType = type?.trim().orEmpty()
        if (cleanType.equals("video", ignoreCase = true)) return true
        if (cleanType.equals("image", ignoreCase = true)) return false
        val path = url?.substringBefore('#')?.substringBefore('?')?.lowercase(Locale.US).orEmpty()
        return VIDEO_EXTENSIONS.any { ext -> path.endsWith(ext) }
    }

    /**
     * Derives a still poster/thumbnail URL for Civitai CDN video previews so list cards
     * render a lightweight static frame instead of downloading/decoding video streams.
     */
    fun resolveStillThumbnailUrl(url: String, type: String? = null): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || !isVideoPreview(trimmed, type)) return trimmed
        if (!CIVITAI_CDN_HOST_REGEX.containsMatchIn(trimmed)) return trimmed

        val fragment = if ('#' in trimmed) "#" + trimmed.substringAfter('#') else ""
        val withoutFragment = trimmed.substringBefore('#')
        val query = if ('?' in withoutFragment) "?" + withoutFragment.substringAfter('?') else ""
        val basePath = withoutFragment.substringBefore('?')

        val schemeSep = basePath.indexOf("://")
        if (schemeSep < 0) return trimmed
        val pathStart = basePath.indexOf('/', startIndex = schemeSep + 3)
        if (pathStart < 0) return trimmed

        val prefix = basePath.substring(0, pathStart)
        val segments = basePath.substring(pathStart + 1).split('/').toMutableList()
        if (segments.size < 2) return trimmed

        // Replace trailing video extension with .jpeg so image loaders accept the still frame
        val lastIdx = segments.lastIndex
        val lastSegment = segments[lastIdx]
        val lowerLast = lastSegment.lowercase(Locale.US)
        val matchedExt = VIDEO_EXTENSIONS.firstOrNull { lowerLast.endsWith(it) }
        if (matchedExt != null) {
            segments[lastIdx] = lastSegment.dropLast(matchedExt.length) + ".jpeg"
        }

        // Update existing Civitai transform options segment if present, otherwise insert one
        val optionsIdx = segments.dropLast(1).indexOfLast { TRANSFORM_SEGMENT_REGEX.containsMatchIn(it) }
        if (optionsIdx >= 0) {
            val tokens = segments[optionsIdx].split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .filterNot {
                    it.startsWith("anim=", ignoreCase = true) ||
                        it.startsWith("original=", ignoreCase = true) ||
                        it.startsWith("transcode=", ignoreCase = true)
                }
                .toMutableList()
            tokens.add(0, "anim=false")
            tokens.add("transcode=true")
            if (tokens.none { it.startsWith("width=", ignoreCase = true) }) {
                tokens.add("width=450")
            }
            segments[optionsIdx] = tokens.joinToString(",")
        } else {
            segments.add(lastIdx, "anim=false,transcode=true,width=450")
        }

        return "$prefix/${segments.joinToString("/")}$query$fragment"
    }
}

object CivitaiSearchPaginationHelper {
    fun resolveNextCursor(
        nextCursor: String?,
        nextPageUrl: String?,
        currentPage: Int?,
        totalPages: Int?,
        currentToken: CivitaiSearchPageCursor? = null,
    ): CivitaiSearchPageCursor? {
        val cleanNextCursor = nextCursor?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanNextCursor != null) {
            val candidate = CivitaiSearchPageCursor(cursor = cleanNextCursor)
            return if (candidate.stableKey != currentToken?.stableKey) candidate else null
        }

        val cleanNextPageUrl = nextPageUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanNextPageUrl != null) {
            val urlCursor = extractQueryParam(cleanNextPageUrl, "cursor")?.takeIf { it.isNotBlank() }
            if (urlCursor != null) {
                val candidate = CivitaiSearchPageCursor(cursor = urlCursor)
                return if (candidate.stableKey != currentToken?.stableKey) candidate else null
            }
            val urlPage = extractQueryParam(cleanNextPageUrl, "page")?.toIntOrNull()?.takeIf { it > 0 }
            if (urlPage != null) {
                val candidate = CivitaiSearchPageCursor(page = urlPage)
                return if (candidate.stableKey != currentToken?.stableKey) candidate else null
            }
        }

        if (currentPage != null && totalPages != null && currentPage < totalPages) {
            val nextPageNumber = currentPage + 1
            val candidate = CivitaiSearchPageCursor(page = nextPageNumber)
            return if (candidate.stableKey != currentToken?.stableKey) candidate else null
        }
        return null
    }

    internal fun extractQueryParam(url: String, paramName: String): String? {
        val queryPart = url.substringBefore('#').substringAfter('?', missingDelimiterValue = "")
        if (queryPart.isEmpty()) return null
        for (pair in queryPart.split('&')) {
            if (pair.isEmpty()) continue
            val key = pair.substringBefore('=')
            val decodedKey = runCatching { URLDecoder.decode(key, StandardCharsets.UTF_8.name()) }.getOrDefault(key)
            if (decodedKey == paramName && '=' in pair) {
                val rawValue = pair.substringAfter('=')
                return runCatching { URLDecoder.decode(rawValue, StandardCharsets.UTF_8.name()) }
                    .getOrDefault(rawValue)
                    .trim()
                    .takeIf { it.isNotEmpty() }
            }
        }
        return null
    }
}
