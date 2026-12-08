package net.hordeslop.studio.domain

import com.hordeslop.lzstring4kotlin.LZString
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.zip.Deflater
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

enum class ShareParameterFormat(
    val displayName: String,
    val subtitle: String,
) {
    HORNDOGCOP_GITHUB_IO(
        displayName = "horndogcop.github.io",
        subtitle = "horndogcop.github.io/HordeSlop-Studio/inspector/ (shortest format)",
    ),
    ARTBOT_V2(
        displayName = "ArtBot v2",
        subtitle = "artbot.site/create?share=... (LZ-String)",
    ),
    STABLE_UI(
        displayName = "StableUI",
        subtitle = "aqualxx.github.io/stable-ui/?share=... (deflated query)",
    ),
    AI_HORDE(
        displayName = "aihorde.net",
        subtitle = "aihorde.net/generate/image?r=... (Angular UrlTree)",
    ),
}

sealed interface ParameterShareEncodeResult {
    data class Success(
        val format: ShareParameterFormat,
        val url: String,
        val warnings: List<String> = emptyList(),
    ) : ParameterShareEncodeResult

    data class Failure(
        val format: ShareParameterFormat,
        val message: String,
    ) : ParameterShareEncodeResult
}

object GenerationShareEncoder {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    const val HORNDOGCOP_INSPECTOR_BASE_URL = "https://horndogcop.github.io/HordeSlop-Studio/inspector/"
    private const val ARTBOT_BASE_URL = "https://artbot.site/create"
    private const val STABLE_UI_BASE_URL = "https://aqualxx.github.io/stable-ui/"
    private const val AI_HORDE_STUDIO_URL = "https://aihorde.net/generate/image"
    private const val STUDIO_LINK_VERSION = 1

    private val STRIPPED_AI_HORDE_TOP_KEYS = setOf(
        "source_image",
        "source_mask",
        "extra_source_images",
        "source_processing",
        "generation_response",
        "raw_request_metadata",
        "generator",
        "request_id",
        "generation_id",
        "model",
        "style",
        "styleId",
        "styleid",
        "studio_style",
        "studio_loras",
        "overridesStyleLoras",
    )

    private data class ExtractedParameters(
        val prompt: String,
        val negativePrompt: String,
        val models: List<String>,
        val seed: String,
        val steps: Int,
        val cfg: Float,
        val clipSkip: Int,
        val sampler: String,
        val scheduler: String,
        val karras: Boolean,
        val width: Int,
        val height: Int,
        val hiresFix: Boolean,
        val tiling: Boolean,
        val postProcessing: List<String>,
        val styleName: String?,
        val styleId: String?,
        val overridesStyleLoras: Boolean,
        val loras: JsonArray?,
        val tis: JsonArray?,
        val nsfw: Boolean?,
        val censorNsfw: Boolean?,
        val imageCount: Int?,
        val hasSourceImage: Boolean,
        val rawRequestObject: JsonObject?,
    ) {
        val hasAnyMeaningfulData: Boolean
            get() = prompt.isNotBlank() ||
                negativePrompt.isNotBlank() ||
                models.isNotEmpty() ||
                seed.isNotBlank() ||
                steps > 0 ||
                cfg > 0f ||
                clipSkip > 0 ||
                sampler.isNotBlank() ||
                (width > 0 && height > 0) ||
                !styleName.isNullOrBlank() ||
                !styleId.isNullOrBlank() ||
                (loras != null && loras.isNotEmpty()) ||
                (tis != null && tis.isNotEmpty())
    }

    fun encode(
        image: SavedImage,
        format: ShareParameterFormat,
    ): ParameterShareEncodeResult {
        val extracted = extractParameters(image)
        if (!extracted.hasAnyMeaningfulData) {
            return ParameterShareEncodeResult.Failure(
                format = format,
                message = "No generation parameters are available to share for this image.",
            )
        }

        return runCatching {
            when (format) {
                ShareParameterFormat.HORNDOGCOP_GITHUB_IO -> encodeHorndogcopInspector(extracted)
                ShareParameterFormat.ARTBOT_V2 -> encodeArtBotV2(extracted)
                ShareParameterFormat.STABLE_UI -> encodeStableUi(extracted)
                ShareParameterFormat.AI_HORDE -> encodeAiHorde(extracted)
            }
        }.getOrElse { err ->
            ParameterShareEncodeResult.Failure(
                format = format,
                message = err.message?.takeIf { it.isNotBlank() }
                    ?: "Unable to encode ${format.displayName} share link.",
            )
        }
    }

    private fun encodeHorndogcopInspector(data: ExtractedParameters): ParameterShareEncodeResult {
        val candidates = listOf(
            encodeAiHorde(data),
            encodeStableUi(data),
            encodeArtBotV2(data),
        )
        val rebasedSuccesses = candidates
            .filterIsInstance<ParameterShareEncodeResult.Success>()
            .mapNotNull { candidate ->
                val query = candidate.url.substringAfter('?', "")
                if (query.isBlank()) {
                    null
                } else {
                    ParameterShareEncodeResult.Success(
                        format = ShareParameterFormat.HORNDOGCOP_GITHUB_IO,
                        url = "$HORNDOGCOP_INSPECTOR_BASE_URL?$query",
                        warnings = candidate.warnings,
                    )
                }
            }
        val shortest = rebasedSuccesses.minByOrNull { it.url.length }
        if (shortest != null) {
            return shortest
        }
        val firstFailure = candidates.filterIsInstance<ParameterShareEncodeResult.Failure>().firstOrNull()
        return ParameterShareEncodeResult.Failure(
            format = ShareParameterFormat.HORNDOGCOP_GITHUB_IO,
            message = firstFailure?.message ?: "Unable to encode horndogcop.github.io share link.",
        )
    }

    private fun extractParameters(image: SavedImage): ExtractedParameters {
        val rawParsed = image.requestJson.trim()
            .takeIf { it.startsWith("{") }
            ?.let { raw -> runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() }
            ?.let(StyleContractEngine::stripInvalidNegativePromptField)
        val paramsObj = rawParsed?.get("params") as? JsonObject

        val jsonPromptRaw = rawParsed?.get("prompt")?.jsonPrimitiveContentOrNull().orEmpty()
        val (jsonPos, jsonNeg) = splitPrompt(jsonPromptRaw)
        val rawPos = jsonPos.ifBlank { image.prompt.trim() }
        val (splitPos, splitNegFromImage) = splitPrompt(rawPos)
        val positivePrompt = splitPos
        val negativePrompt = jsonNeg
            .ifBlank {
                rawParsed?.get("negative")?.jsonPrimitiveContentOrNull()?.trim().orEmpty()
            }
            .ifBlank { splitNegFromImage }
            .ifBlank { image.negativePrompt.trim() }

        val jsonModels = (rawParsed?.get("models") as? JsonArray)
            ?.mapNotNull { it.jsonPrimitiveContentOrNull()?.trim()?.ifBlank { null } }
            .orEmpty()
        val models = when {
            jsonModels.isNotEmpty() -> jsonModels
            image.model.isNotBlank() -> listOf(image.model.trim())
            else -> emptyList()
        }

        val seed = paramsObj?.get("seed")?.jsonPrimitiveContentOrNull()?.trim().orEmpty()
            .ifBlank { image.seed.trim() }
        val steps = paramsObj?.get("steps")?.jsonPrimitiveIntOrNull()?.takeIf { it > 0 }
            ?: if (image.steps > 0) image.steps else 0
        val cfg = (paramsObj?.get("cfg_scale")?.jsonPrimitiveFloatOrNull()
            ?: paramsObj?.get("cfg")?.jsonPrimitiveFloatOrNull())
            ?.takeIf { it.isFinite() && it > 0f }
            ?: if (image.cfg.isFinite() && image.cfg > 0f) image.cfg else 0f
        val clipSkip = (paramsObj?.get("clip_skip")?.jsonPrimitiveIntOrNull()
            ?: paramsObj?.get("clipskip")?.jsonPrimitiveIntOrNull())
            ?.takeIf { it > 0 }
            ?: if (image.clipSkip > 0) image.clipSkip else 0
        val sampler = (paramsObj?.get("sampler_name")?.jsonPrimitiveContentOrNull()?.trim()
            ?: paramsObj?.get("sampler")?.jsonPrimitiveContentOrNull()?.trim())
            .orEmpty()
            .ifBlank { image.sampler.trim() }
        val scheduler = paramsObj?.get("scheduler")?.jsonPrimitiveContentOrNull()?.trim().orEmpty()
            .ifBlank { image.scheduler.trim() }
        val karras = paramsObj?.get("karras")?.jsonPrimitiveBooleanOrNull()
            ?: scheduler.equals("karras", ignoreCase = true)

        val width = paramsObj?.get("width")?.jsonPrimitiveIntOrNull()?.takeIf { it > 0 }
            ?: if (image.width > 0) image.width else 0
        val height = paramsObj?.get("height")?.jsonPrimitiveIntOrNull()?.takeIf { it > 0 }
            ?: if (image.height > 0) image.height else 0
        val hiresFix = paramsObj?.get("hires_fix")?.jsonPrimitiveBooleanOrNull() == true
        val tiling = paramsObj?.get("tiling")?.jsonPrimitiveBooleanOrNull() == true
        val postProcessing = (paramsObj?.get("post_processing") as? JsonArray)
            ?.mapNotNull { it.jsonPrimitiveContentOrNull()?.trim()?.ifBlank { null } }
            .orEmpty()

        val styleName = rawParsed?.get("style")?.jsonPrimitiveContentOrNull()?.trim()?.ifBlank { null }
        val styleId = (rawParsed?.get("styleId") ?: rawParsed?.get("styleid"))
            ?.jsonPrimitiveContentOrNull()?.trim()?.ifBlank { null }
        val overridesStyleLoras = rawParsed?.get("overridesStyleLoras")?.jsonPrimitiveBooleanOrNull() == true

        val loras = (paramsObj?.get("loras") as? JsonArray)?.takeIf { it.isNotEmpty() }
            ?: (rawParsed?.get("loras") as? JsonArray)?.takeIf { it.isNotEmpty() }
        val tis = (paramsObj?.get("tis") as? JsonArray)?.takeIf { it.isNotEmpty() }
            ?: (rawParsed?.get("tis") as? JsonArray)?.takeIf { it.isNotEmpty() }

        val nsfw = rawParsed?.get("nsfw")?.jsonPrimitiveBooleanOrNull()
        val censorNsfw = rawParsed?.get("censor_nsfw")?.jsonPrimitiveBooleanOrNull()
        val imageCount = paramsObj?.get("n")?.jsonPrimitiveIntOrNull()?.takeIf { it > 0 }

        val hasSourceImage = rawParsed != null && (
            !rawParsed["source_image"]?.jsonPrimitiveContentOrNull().isNullOrBlank() ||
                !rawParsed["source_mask"]?.jsonPrimitiveContentOrNull().isNullOrBlank() ||
                (rawParsed["extra_source_images"] as? JsonArray)?.isNotEmpty() == true
            )

        return ExtractedParameters(
            prompt = positivePrompt,
            negativePrompt = negativePrompt,
            models = models,
            seed = seed,
            steps = steps,
            cfg = cfg,
            clipSkip = clipSkip,
            sampler = sampler,
            scheduler = scheduler,
            karras = karras,
            width = width,
            height = height,
            hiresFix = hiresFix,
            tiling = tiling,
            postProcessing = postProcessing,
            styleName = styleName,
            styleId = styleId,
            overridesStyleLoras = overridesStyleLoras,
            loras = loras,
            tis = tis,
            nsfw = nsfw,
            censorNsfw = censorNsfw,
            imageCount = imageCount,
            hasSourceImage = hasSourceImage,
            rawRequestObject = rawParsed,
        )
    }

    /**
     * ArtBot v2 `ShareableLink.ts` format:
     * `https://artbot.site/create?share=<LZString.compressToEncodedURIComponent(json)>`
     */
    private fun encodeArtBotV2(data: ExtractedParameters): ParameterShareEncodeResult {
        val warnings = buildList {
            if (data.models.size > 1) {
                add("ArtBot v2 share links only carry one model; extra models were omitted.")
            }
            if (data.loras != null && data.loras.isNotEmpty()) {
                add("ArtBot v2 share links do not include LoRA attachments.")
            }
            if (data.tis != null && data.tis.isNotEmpty()) {
                add("ArtBot v2 share links do not include Textual Inversion attachments.")
            }
            if (data.tiling) {
                add("ArtBot v2 share links do not preserve tiling.")
            }
            if (data.scheduler.isNotBlank() &&
                !data.scheduler.equals("karras", ignoreCase = true) &&
                !data.scheduler.equals("normal", ignoreCase = true)
            ) {
                add("ArtBot v2 share links only track Karras; scheduler '${data.scheduler}' was omitted.")
            }
            if (data.hasSourceImage) {
                add("Source image data was omitted from the share link.")
            }
        }

        val resolvedHeight = if (data.height > 0) data.height else 512
        val resolvedWidth = if (data.width > 0) data.width else 512
        val orientationType = when {
            data.width <= 0 || data.height <= 0 -> "custom"
            data.height > data.width -> "portrait"
            data.width > data.height -> "landscape"
            else -> "square"
        }
        val resolvedSampler = data.sampler.ifBlank { "k_euler" }
        val resolvedSteps = if (data.steps > 0) data.steps else 20
        val resolvedCfg = if (data.cfg.isFinite() && data.cfg > 0f) data.cfg else 7f
        val resolvedModel = data.models.firstOrNull().orEmpty()
        val resolvedStylePreset = data.styleName ?: data.styleId ?: "none"
        val resolvedClipSkip = if (data.clipSkip > 0) data.clipSkip else 1

        val linkData = buildJsonObject {
            put("prompt", data.prompt)
            put("negative", data.negativePrompt)
            put(
                "params",
                buildJsonArray {
                    add(JsonPrimitive("v1"))
                    add(JsonPrimitive(resolvedHeight))
                    add(JsonPrimitive(resolvedWidth))
                    add(JsonPrimitive(resolvedSampler))
                    add(JsonPrimitive(resolvedSteps))
                    add(JsonPrimitive(resolvedCfg))
                    add(JsonPrimitive(data.seed))
                    add(JsonPrimitive(resolvedModel))
                    add(JsonPrimitive(data.karras))
                    add(
                        buildJsonArray {
                            data.postProcessing.forEach { add(JsonPrimitive(it)) }
                        },
                    )
                    add(buildJsonArray { }) // triggers
                    add(JsonPrimitive(resolvedStylePreset))
                    add(JsonPrimitive(orientationType))
                    add(JsonPrimitive(data.hiresFix))
                    add(JsonPrimitive(resolvedClipSkip))
                },
            )
        }

        val compressed = LZString.compressToEncodedURIComponent(linkData.toString())
        if (compressed.isBlank()) {
            return ParameterShareEncodeResult.Failure(
                format = ShareParameterFormat.ARTBOT_V2,
                message = "Unable to compress ArtBot v2 share payload.",
            )
        }
        return ParameterShareEncodeResult.Success(
            format = ShareParameterFormat.ARTBOT_V2,
            url = "$ARTBOT_BASE_URL?share=$compressed",
            warnings = warnings,
        )
    }

    /**
     * StableUI `ImageActions.vue` `copyLink` format:
     * `https://aqualxx.github.io/stable-ui/?share=<base64(deflateRaw(queryString))>`
     */
    private fun encodeStableUi(data: ExtractedParameters): ParameterShareEncodeResult {
        val warnings = buildList {
            if (data.models.size > 1) {
                add("StableUI share links only include one model; extra models were omitted.")
            }
            if (data.loras != null && data.loras.isNotEmpty()) {
                add("StableUI share links do not support LoRA attachments.")
            }
            if (data.tis != null && data.tis.isNotEmpty()) {
                add("StableUI share links do not support Textual Inversion attachments.")
            }
            if (!data.styleName.isNullOrBlank() || !data.styleId.isNullOrBlank()) {
                add("StableUI share links do not preserve style references.")
            }
            if (data.scheduler.isNotBlank() &&
                !data.scheduler.equals("karras", ignoreCase = true) &&
                !data.scheduler.equals("normal", ignoreCase = true)
            ) {
                add("StableUI share links only support Karras; scheduler '${data.scheduler}' was omitted.")
            }
            if (data.hasSourceImage) {
                add("Source image data was omitted from the share link.")
            }
        }

        val combinedPrompt = when {
            data.prompt.isNotBlank() && data.negativePrompt.isNotBlank() ->
                "${data.prompt} ### ${data.negativePrompt}"
            data.prompt.isNotBlank() -> data.prompt
            data.negativePrompt.isNotBlank() -> "### ${data.negativePrompt}"
            else -> ""
        }

        val entries = mutableListOf<Pair<String, String>>()
        if (combinedPrompt.isNotBlank()) {
            entries += "prompt" to encodeUriComponent(combinedPrompt)
        }
        if (data.width > 0) {
            entries += "width" to data.width.toString()
        }
        if (data.height > 0) {
            entries += "height" to data.height.toString()
        }
        if (data.steps > 0) {
            entries += "steps" to data.steps.toString()
        }
        if (data.cfg.isFinite() && data.cfg > 0f) {
            entries += "cfg_scale" to formatNumber(data.cfg)
        }
        if (data.sampler.isNotBlank()) {
            entries += "sampler_name" to encodeUriComponent(data.sampler)
        }
        if (data.karras) {
            entries += "karras" to "true"
        }
        if (data.postProcessing.isNotEmpty()) {
            val arrayJson = buildJsonArray {
                data.postProcessing.forEach { add(JsonPrimitive(it)) }
            }.toString()
            entries += "post_processing" to arrayJson
        }
        val firstModel = data.models.firstOrNull().orEmpty()
        if (firstModel.isNotBlank()) {
            entries += "model_name" to encodeUriComponent(firstModel)
        }
        if (data.seed.isNotBlank()) {
            entries += "seed" to encodeUriComponent(data.seed)
        }
        if (data.hiresFix) {
            entries += "hires_fix" to "true"
        }
        if (data.clipSkip > 0) {
            entries += "clip_skip" to data.clipSkip.toString()
        }
        if (data.tiling) {
            entries += "tiling" to "true"
        }

        if (entries.isEmpty()) {
            return ParameterShareEncodeResult.Failure(
                format = ShareParameterFormat.STABLE_UI,
                message = "No StableUI-compatible generation parameters are available to share.",
            )
        }

        val queryString = entries.joinToString("&") { (k, v) -> "$k=$v" }
        val deflated = deflateRaw(queryString.toByteArray(Charsets.UTF_8))
        val encoded = encodeBase64(deflated, urlSafe = false, padding = true)

        return ParameterShareEncodeResult.Success(
            format = ShareParameterFormat.STABLE_UI,
            url = "$STABLE_UI_BASE_URL?share=$encoded",
            warnings = warnings,
        )
    }

    /**
     * aihorde.net `studio-link.ts` Angular `UrlTree` format:
     * `https://aihorde.net/generate/image?r=<base64url(deflateRaw({"v":1,"request":{...}}))>`
     * plus separate `&style=...` or `&styleId=...` query parameter when a style is present.
     */
    private fun encodeAiHorde(data: ExtractedParameters): ParameterShareEncodeResult {
        val warnings = buildList {
            if (data.hasSourceImage) {
                add("Source image data was omitted from the share link.")
            }
        }

        val combinedPrompt = when {
            data.prompt.isNotBlank() && data.negativePrompt.isNotBlank() ->
                "${data.prompt} ### ${data.negativePrompt}"
            data.prompt.isNotBlank() -> data.prompt
            data.negativePrompt.isNotBlank() -> "### ${data.negativePrompt}"
            else -> ""
        }

        val rawParams = data.rawRequestObject?.get("params") as? JsonObject
        val paramsObject = buildJsonObject {
            rawParams?.forEach { (k, v) ->
                if (k != "negative_prompt") {
                    put(k, v)
                }
            }
            if (data.steps > 0 && rawParams?.containsKey("steps") != true) {
                put("steps", data.steps)
            }
            if (data.imageCount != null && rawParams?.containsKey("n") != true) {
                put("n", data.imageCount)
            }
            if (data.sampler.isNotBlank() && rawParams?.containsKey("sampler_name") != true) {
                put("sampler_name", data.sampler)
            }
            if (data.cfg.isFinite() && data.cfg > 0f && rawParams?.containsKey("cfg_scale") != true) {
                put("cfg_scale", data.cfg)
            }
            if (data.height > 0 && rawParams?.containsKey("height") != true) {
                put("height", data.height)
            }
            if (data.width > 0 && rawParams?.containsKey("width") != true) {
                put("width", data.width)
            }
            if (rawParams?.containsKey("karras") != true && (data.karras || data.scheduler.isNotBlank())) {
                put("karras", data.karras)
            }
            if (data.scheduler.isNotBlank() && rawParams?.containsKey("scheduler") != true) {
                put("scheduler", data.scheduler)
            }
            if (data.hiresFix && rawParams?.containsKey("hires_fix") != true) {
                put("hires_fix", true)
            }
            if (data.tiling && rawParams?.containsKey("tiling") != true) {
                put("tiling", true)
            }
            if (data.clipSkip > 0 && rawParams?.containsKey("clip_skip") != true) {
                put("clip_skip", data.clipSkip)
            }
            if (data.seed.isNotBlank() && rawParams?.get("seed")?.jsonPrimitiveContentOrNull().isNullOrBlank()) {
                put("seed", data.seed)
            }
            if (data.postProcessing.isNotEmpty() && rawParams?.containsKey("post_processing") != true) {
                put("post_processing", buildJsonArray { data.postProcessing.forEach { add(JsonPrimitive(it)) } })
            }
            if (data.loras != null && rawParams?.containsKey("loras") != true) {
                put("loras", data.loras)
            }
            if (data.tis != null && rawParams?.containsKey("tis") != true) {
                put("tis", data.tis)
            }
        }

        val requestObject = buildJsonObject {
            data.rawRequestObject?.forEach { (k, v) ->
                if (k !in STRIPPED_AI_HORDE_TOP_KEYS && k != "params" && k != "prompt" && k != "models") {
                    put(k, v)
                }
            }
            put("prompt", combinedPrompt)
            if (data.models.isNotEmpty()) {
                put("models", buildJsonArray { data.models.forEach { add(JsonPrimitive(it)) } })
            }
            if (paramsObject.isNotEmpty()) {
                put("params", paramsObject)
            }
            if (data.nsfw != null && data.rawRequestObject?.containsKey("nsfw") != true) {
                put("nsfw", data.nsfw)
            }
            if (data.censorNsfw != null && data.rawRequestObject?.containsKey("censor_nsfw") != true) {
                put("censor_nsfw", data.censorNsfw)
            }
        }

        val bodyObject = buildJsonObject {
            put("v", STUDIO_LINK_VERSION)
            put("request", requestObject)
            if (data.overridesStyleLoras) {
                if (!data.styleId.isNullOrBlank()) {
                    put("styleId", data.styleId)
                    put("overridesStyleLoras", true)
                } else if (!data.styleName.isNullOrBlank()) {
                    put("style", data.styleName)
                    put("overridesStyleLoras", true)
                }
            }
        }

        val packed = encodeBase64(
            deflateRaw(bodyObject.toString().toByteArray(Charsets.UTF_8)),
            urlSafe = true,
            padding = false,
        )

        if (packed.length > StudioLinkDecoder.STUDIO_LINK_MAX_PARAM_CHARS) {
            return ParameterShareEncodeResult.Failure(
                format = ShareParameterFormat.AI_HORDE,
                message = "Generation parameters exceed the maximum aihorde.net link length (${StudioLinkDecoder.STUDIO_LINK_MAX_PARAM_CHARS} characters).",
            )
        }

        val queryParts = mutableListOf("r=$packed")
        if (!data.styleId.isNullOrBlank()) {
            queryParts += "styleId=${encodeUriComponent(data.styleId)}"
        } else if (!data.styleName.isNullOrBlank()) {
            queryParts += "style=${encodeUriComponent(data.styleName)}"
        }

        return ParameterShareEncodeResult.Success(
            format = ShareParameterFormat.AI_HORDE,
            url = "$AI_HORDE_STUDIO_URL?${queryParts.joinToString("&")}",
            warnings = warnings,
        )
    }

    private fun deflateRaw(bytes: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        return try {
            deflater.setInput(bytes)
            deflater.finish()
            val buffer = ByteArray(1024)
            val baos = ByteArrayOutputStream()
            while (!deflater.finished()) {
                val count = deflater.deflate(buffer)
                if (count > 0) {
                    baos.write(buffer, 0, count)
                } else if (deflater.needsInput()) {
                    break
                }
            }
            baos.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun encodeUriComponent(value: String): String =
        URLEncoder.encode(value, "UTF-8")
            .replace("+", "%20")
            .replace("%7E", "~")
            .replace("%21", "!")
            .replace("%27", "'")
            .replace("%28", "(")
            .replace("%29", ")")

    private fun encodeBase64(
        bytes: ByteArray,
        urlSafe: Boolean,
        padding: Boolean,
    ): String {
        if (bytes.isEmpty()) return ""
        val alphabet = if (urlSafe) {
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        } else {
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        }
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            sb.append(alphabet[b0 ushr 2])
            sb.append(alphabet[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) {
                sb.append(alphabet[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            } else if (padding) {
                sb.append('=')
            }
            if (hasB2) {
                sb.append(alphabet[b2 and 0x3F])
            } else if (padding) {
                sb.append('=')
            }
            i += 3
        }
        return sb.toString()
    }

    private fun formatNumber(value: Float): String {
        val asInt = value.toInt()
        return if (value == asInt.toFloat()) {
            asInt.toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    }

    private fun splitPrompt(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "" to ""
        val idx = trimmed.indexOf("###")
        return if (idx >= 0) {
            trimmed.substring(0, idx).trim() to trimmed.substring(idx + 3).trim()
        } else {
            trimmed to ""
        }
    }

    private fun kotlinx.serialization.json.JsonElement.jsonPrimitiveContentOrNull(): String? =
        (this as? JsonPrimitive)?.contentOrNull

    private fun kotlinx.serialization.json.JsonElement.jsonPrimitiveIntOrNull(): Int? =
        (this as? JsonPrimitive)?.intOrNull

    private fun kotlinx.serialization.json.JsonElement.jsonPrimitiveFloatOrNull(): Float? =
        (this as? JsonPrimitive)?.floatOrNull

    private fun kotlinx.serialization.json.JsonElement.jsonPrimitiveBooleanOrNull(): Boolean? =
        (this as? JsonPrimitive)?.booleanOrNull
}
