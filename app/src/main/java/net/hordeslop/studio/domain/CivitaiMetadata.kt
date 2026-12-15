package net.hordeslop.studio.domain

import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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

enum class CivitaiLinkOpenPreference(val storageKey: String, val label: String) {
    ASK("ask", "Ask every time"),
    WEBVIEW("webview", "In-app WebView"),
    BROWSER("browser", "External browser"),
    ;

    companion object {
        fun fromKey(key: String?): CivitaiLinkOpenPreference =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: ASK
    }
}

@Serializable
data class CivitaiImageResource(
    val name: String,
    val type: String = "",
    val weight: Float? = null,
    val modelVersionId: Long? = null,
)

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
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val LORA_TAG_REGEX = Regex("""<lora:([^:>]+)(?::(-?\d+(?:\.\d+)?))?(?::[^>]+)?>""")

    private val MAPPED_KEYS = setOf(
        "prompt",
        "positiveprompt",
        "positive_prompt",
        "negativeprompt",
        "negative_prompt",
        "model",
        "ckpt_name",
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
    )

    fun parse(
        metaElement: JsonElement?,
        fallbackWidth: Int? = null,
        fallbackHeight: Int? = null,
    ): CivitaiImageMetadata? {
        val obj = when (metaElement) {
            null, is JsonNull -> return null
            is JsonObject -> metaElement
            is JsonPrimitive -> {
                if (!metaElement.isString) return null
                val raw = metaElement.content.trim()
                if (!raw.startsWith("{")) return null
                runCatching { lenientJson.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
            }
            else -> return null
        }

        if (obj.isEmpty()) return null

        val normalizedLookup = LinkedHashMap<String, JsonElement>(obj.size)
        obj.forEach { (k, v) ->
            normalizedLookup[k.lowercase(Locale.US)] = v
        }

        fun findElement(vararg keys: String): JsonElement? =
            keys.firstNotNullOfOrNull { normalizedLookup[it.lowercase(Locale.US)] }

        fun findString(vararg keys: String): String? =
            findElement(*keys)?.let { elem ->
                (elem as? JsonPrimitive)?.contentOrNull?.trim()?.ifBlank { null }
            }

        fun findInt(vararg keys: String): Int? {
            val elem = findElement(*keys) as? JsonPrimitive ?: return null
            return elem.intOrNull ?: elem.contentOrNull?.trim()?.toIntOrNull()
        }

        fun findFloat(vararg keys: String): Float? {
            val elem = findElement(*keys) as? JsonPrimitive ?: return null
            return elem.floatOrNull ?: elem.contentOrNull?.trim()?.toFloatOrNull()
        }

        val prompt = findString("prompt", "positivePrompt", "positive_prompt").orEmpty()
        val negativePrompt = findString("negativePrompt", "negative_prompt").orEmpty()
        val model = findString("Model", "model", "ckpt_name")
        val modelHash = findString("Model hash", "modelHash", "model_hash")
        val version = findString("Version", "version")
        val sampler = findString("sampler", "sampler_name", "samplerName")
        val scheduler = findString("scheduler", "Schedule type", "scheduleType", "schedule_type")
        val steps = findInt("steps")
        val cfgScale = findFloat("cfgScale", "CFG scale", "cfg_scale", "cfg")
        val clipSkip = findInt("clipSkip", "Clip skip", "clip_skip")
        val seed = findString("seed")

        var width = findInt("width") ?: fallbackWidth
        var height = findInt("height") ?: fallbackHeight
        val sizeStr = findString("Size", "size")
        if (sizeStr != null && sizeStr.contains('x', ignoreCase = true)) {
            val parts = sizeStr.lowercase(Locale.US).split('x')
            if (parts.size == 2) {
                val parsedW = parts[0].trim().toIntOrNull()
                val parsedH = parts[1].trim().toIntOrNull()
                if (parsedW != null && parsedW > 0) width = parsedW
                if (parsedH != null && parsedH > 0) height = parsedH
            }
        }

        val parsedResources = mutableListOf<CivitaiImageResource>()
        val seenResourceKeys = mutableSetOf<String>()

        fun addResourcesArray(element: JsonElement?) {
            val arr = element as? JsonArray ?: return
            for (item in arr) {
                val rObj = item as? JsonObject ?: continue
                val rName = (rObj["name"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (rObj["modelName"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (rObj["modelVersionName"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: ""
                val rType = (rObj["type"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val rWeight = (rObj["weight"] as? JsonPrimitive)?.floatOrNull
                    ?: (rObj["weight"] as? JsonPrimitive)?.contentOrNull?.toFloatOrNull()
                val rVersionId = (rObj["modelVersionId"] as? JsonPrimitive)?.longOrNull
                    ?: (rObj["modelVersionId"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
                val label = rName.ifBlank {
                    rVersionId?.let { "Version #$it" }.orEmpty()
                }
                if (label.isBlank()) continue
                val key = "${label.lowercase(Locale.US)}:${rType.lowercase(Locale.US)}:${rVersionId ?: 0L}"
                if (seenResourceKeys.add(key)) {
                    parsedResources += CivitaiImageResource(
                        name = label,
                        type = rType,
                        weight = rWeight,
                        modelVersionId = rVersionId,
                    )
                }
            }
        }

        addResourcesArray(findElement("civitaiResources", "civitai_resources"))
        addResourcesArray(findElement("resources"))

        LORA_TAG_REGEX.findAll(prompt).forEach { match ->
            val name = match.groupValues[1].trim()
            if (name.isNotEmpty()) {
                val weight = match.groupValues.getOrNull(2)?.toFloatOrNull()
                val alreadyPresent = parsedResources.any { it.name.equals(name, ignoreCase = true) }
                if (!alreadyPresent) {
                    parsedResources += CivitaiImageResource(
                        name = name,
                        type = "lora",
                        weight = weight,
                    )
                }
            }
        }

        val extraFields = linkedMapOf<String, String>()
        obj.forEach { (rawKey, elem) ->
            val lower = rawKey.lowercase(Locale.US)
            if (lower in MAPPED_KEYS) return@forEach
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
    private val CIVITAI_IMAGE_ID_REGEX = Regex("""https?://(?:www\.)?civitai\.com/images/(\d+)""", RegexOption.IGNORE_CASE)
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
            mb < 1.0 -> String.format(Locale.US, "%.0f KB", sizeKb)
            mb >= 1024.0 -> String.format(Locale.US, "%.2f GB", mb / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", mb)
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
        return CIVITAI_IMAGE_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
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
    private val ANIMA_TOKEN_REGEX = Regex("""(?:^|[^a-z0-9])anima(?:$|[^a-z0-9])""")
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
            val candidates = listOfNotNull(
                rawName,
                model?.baseline,
                pseudo?.subtitle,
            ).joinToString(" ").lowercase(Locale.US)

            if (candidates.isBlank()) return@forEach

            if (tab == "lora") {
                when {
                    "flux" in candidates -> {
                        matchedIds += "flux1_s"
                        matchedIds += "flux1_d"
                    }
                    "z-image" in candidates || "zimage" in candidates || "z_image" in candidates || "z image" in candidates -> {
                        matchedIds += "z_image"
                        matchedIds += "z_image_turbo"
                    }
                    "pony" in candidates -> matchedIds += "pony"
                    "illustrious" in candidates -> matchedIds += "illustrious"
                    "noobai" in candidates || "noob ai" in candidates || "noob-ai" in candidates -> matchedIds += "noobai"
                    "qwen" in candidates -> matchedIds += "qwen"
                    "moss" in candidates -> matchedIds += "moss"
                    "krea 2" in candidates || "krea2" in candidates -> matchedIds += "krea2"
                    ANIMA_TOKEN_REGEX.containsMatchIn(candidates) -> matchedIds += "anima"
                    "sdxl" in candidates || "sd xl" in candidates || "stable diffusion xl" in candidates -> matchedIds += "sdxl_all"
                    "sd 1." in candidates || "sd1" in candidates || "sd 1.5" in candidates ||
                        "sd 1.4" in candidates || "stable_diffusion" in candidates || "stable diffusion 1" in candidates -> {
                        matchedIds += "sd1x_all"
                    }
                }
            } else {
                when {
                    "pony" in candidates -> matchedIds += "pony"
                    "illustrious" in candidates -> matchedIds += "illustrious"
                    "noobai" in candidates || "noob ai" in candidates || "noob-ai" in candidates -> matchedIds += "noobai"
                    "sdxl" in candidates || "sd xl" in candidates || "stable diffusion xl" in candidates -> matchedIds += "sdxl"
                    "sd 2." in candidates || "sd2" in candidates || "sd 2.1" in candidates || "sd 2.0" in candidates -> matchedIds += "sd21"
                    "sd 1." in candidates || "sd1" in candidates || "sd 1.5" in candidates ||
                        "sd 1.4" in candidates || "stable_diffusion" in candidates || "stable diffusion 1" in candidates -> {
                        matchedIds += "sd15"
                    }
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
