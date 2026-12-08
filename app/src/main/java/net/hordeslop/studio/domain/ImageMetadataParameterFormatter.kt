package net.hordeslop.studio.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import java.util.Locale
import kotlin.math.abs

data class FormattedMetadataParameter(
    val label: String,
    val value: String,
    val entries: List<String> = emptyList(),
)

object ImageMetadataParameterFormatter {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val INTERNAL_ROOT_KEYS = setOf(
        "prompt",
        "negative_prompt",
        "params",
        "models",
        "model",
        "style",
        "styleId",
        "style_id",
        "studio_style",
        "studio_loras",
        "nsfw",
        "censor_nsfw",
        "trusted_workers",
        "slow_workers",
        "extra_slow_workers",
        "allow_downgrade",
        "shared",
        "r2",
        "replacement_filter",
        "dry_run",
        "workers",
        "worker_blacklist",
        "webhook",
        "source_processing",
        "source_image",
        "source_mask",
        "extra_source_images",
        "steps",
        "cfg_scale",
        "sampler",
        "sampler_name",
        "scheduler",
        "karras",
        "seed",
        "clip_skip",
        "width",
        "height",
        "hires_fix",
        "n",
        "loras",
        "tis",
        // Embedded storage wrapper & server response metadata (not sent parameters)
        "generator",
        "request_id",
        "generation_id",
        "generation_response",
        "raw_request_metadata",
    )

    private val CONSUMED_PARAM_KEYS = setOf(
        "n",
        "steps",
        "cfg_scale",
        "sampler_name",
        "sampler",
        "scheduler",
        "karras",
        "seed",
        "clip_skip",
        "width",
        "height",
        "hires_fix",
        "tiling",
        "denoising_strength",
        "post_processing",
        "facefixer_strength",
        "clip_guidance",
        "transparent",
        "control_type",
        "image_is_control",
        "return_control_map",
        "source_processing",
        "loras",
        "tis",
    )

    private val A1111_CORE_KEYS = setOf(
        "steps",
        "sampler",
        "schedule type",
        "scheduler",
        "cfg scale",
        "seed",
        "model",
        "size",
        "clip skip",
    )

    fun formatParameters(metadata: ParsedImageMetadata): List<FormattedMetadataParameter> {
        val primaryRoot = parseJsonObjectOrNull(metadata.rawPayloadJson)
        val fallbackRawRequest = primaryRoot
            ?.get("raw_request_metadata")
            ?.let { elem -> (elem as? JsonPrimitive)?.contentOrNull }
            ?.let(::parseJsonObjectOrNull)
        val root = when {
            primaryRoot != null && primaryRoot.containsKey("params") -> primaryRoot
            fallbackRawRequest != null -> fallbackRawRequest
            else -> primaryRoot
        }
        val params = root?.get("params") as? JsonObject

        val result = mutableListOf<FormattedMetadataParameter>()

        // 1. Style provenance & server style
        val studioStyle = root?.get("studio_style") as? JsonObject
        val styleName = metadata.styleName?.trim()?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
            ?: (studioStyle?.get("name") as? JsonPrimitive)?.contentOrNull?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
        val styleId = metadata.styleId?.trim()?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
            ?: (studioStyle?.get("id") as? JsonPrimitive)?.contentOrNull?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
            ?: (root?.get("style") ?: root?.get("styleId") ?: root?.get("style_id"))
                ?.let { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                ?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }

        val styleDisplay = when {
            styleName != null && styleId != null && !styleName.equals(styleId, ignoreCase = true) ->
                "$styleName (ID: $styleId)"
            styleName != null -> styleName
            styleId != null -> styleId
            else -> null
        }
        if (styleDisplay != null) {
            result += FormattedMetadataParameter("Style", styleDisplay)
        }

        val rawPromptBeforeStyle = metadata.rawPrompt?.trim()?.takeIf { it.isNotBlank() }
            ?: (studioStyle?.get("raw_prompt") as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
        if (rawPromptBeforeStyle != null && rawPromptBeforeStyle != metadata.prompt.trim()) {
            result += FormattedMetadataParameter("Prompt (Before Style)", rawPromptBeforeStyle)
        }
        val rawNegativeBeforeStyle = metadata.rawNegativePrompt?.trim()?.takeIf { it.isNotBlank() }
            ?: (studioStyle?.get("raw_negative_prompt") as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
        if (rawNegativeBeforeStyle != null && rawNegativeBeforeStyle != metadata.negativePrompt.trim()) {
            result += FormattedMetadataParameter("Negative (Before Style)", rawNegativeBeforeStyle)
        }

        // 2. Models
        val sentModels = (root?.get("models") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotBlank) }
            .orEmpty()
        val explicitModel = (root?.get("model") as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
        val resolvedModel = explicitModel ?: metadata.model?.trim()?.takeIf { it.isNotBlank() }
        when {
            sentModels.size > 1 -> {
                result += FormattedMetadataParameter("Models Sent", sentModels.joinToString(", "))
                if (resolvedModel != null) {
                    result += FormattedMetadataParameter("Generated With", resolvedModel)
                }
            }
            sentModels.size == 1 -> {
                val sent = sentModels.first()
                if (resolvedModel != null && !sent.equals(resolvedModel, ignoreCase = false)) {
                    result += FormattedMetadataParameter("Model", resolvedModel)
                    result += FormattedMetadataParameter("Requested Model", sent)
                } else {
                    result += FormattedMetadataParameter("Model", resolvedModel ?: sent)
                }
            }
            resolvedModel != null -> {
                result += FormattedMetadataParameter("Model", resolvedModel)
            }
        }

        // 3. Core sizing & sampling parameters
        if (metadata.width != null && metadata.height != null) {
            result += FormattedMetadataParameter("Size", "${metadata.width} × ${metadata.height}")
        }
        val imageCount = metadata.imageCount
            ?: params?.intOrNull("n")
            ?: root?.intOrNull("n")
        imageCount?.let {
            result += FormattedMetadataParameter("Images", it.toString())
        }
        metadata.steps?.let {
            result += FormattedMetadataParameter("Steps", it.toString())
        }
        metadata.cfg?.let {
            result += FormattedMetadataParameter("CFG Scale", formatFloat(it))
        }
        metadata.sampler?.trim()?.takeIf { it.isNotBlank() }?.let {
            result += FormattedMetadataParameter("Sampler", it)
        }
        metadata.scheduler?.trim()?.takeIf { it.isNotBlank() }?.let {
            result += FormattedMetadataParameter("Scheduler", it)
        }
        val karras = params?.boolOrNull("karras") ?: root?.boolOrNull("karras")
        if (karras != null && !metadata.scheduler.equals("karras", ignoreCase = true)) {
            result += FormattedMetadataParameter("Karras", enabledLabel(karras))
        }
        metadata.seed?.trim()?.takeIf { it.isNotBlank() }?.let {
            result += FormattedMetadataParameter("Seed", it)
        }
        metadata.clipSkip?.let {
            result += FormattedMetadataParameter("Clip Skip", it.toString())
        }

        // 4. Advanced / image-level parameters sent in params or root
        val hiresFix = metadata.hiresFix
            ?: params?.boolOrNull("hires_fix")
            ?: root?.boolOrNull("hires_fix")
        hiresFix?.let {
            result += FormattedMetadataParameter("Hires Fix", enabledLabel(it))
        }
        (params?.boolOrNull("tiling") ?: root?.boolOrNull("tiling"))?.let {
            result += FormattedMetadataParameter("Tiling", enabledLabel(it))
        }
        (params?.floatOrNull("denoising_strength") ?: root?.floatOrNull("denoising_strength"))?.let {
            result += FormattedMetadataParameter("Denoising Strength", formatFloat(it))
        }
        val postProcessing = (params?.get("post_processing") as? JsonArray)
            ?.mapNotNull { formatScalarHumanReadable(it) }
            .orEmpty()
        if (postProcessing.isNotEmpty()) {
            result += FormattedMetadataParameter("Post-Processing", postProcessing.joinToString(", "))
        }
        params?.floatOrNull("facefixer_strength")?.let {
            result += FormattedMetadataParameter("Face Fixer Strength", formatFloat(it))
        }
        params?.boolOrNull("clip_guidance")?.let {
            result += FormattedMetadataParameter("CLIP Guidance", enabledLabel(it))
        }
        params?.boolOrNull("transparent")?.let {
            result += FormattedMetadataParameter("Transparent Background", enabledLabel(it))
        }
        params?.stringOrNull("control_type")?.let {
            result += FormattedMetadataParameter("Control Type", it)
        }
        params?.boolOrNull("image_is_control")?.let {
            result += FormattedMetadataParameter("Image Is Control", yesNoLabel(it))
        }
        params?.boolOrNull("return_control_map")?.let {
            result += FormattedMetadataParameter("Return Control Map", yesNoLabel(it))
        }
        (root?.stringOrNull("source_processing") ?: params?.stringOrNull("source_processing"))?.let {
            result += FormattedMetadataParameter("Source Processing", it)
        }
        root?.stringOrNull("source_image")?.let {
            result += FormattedMetadataParameter("Source Image", summarizeBinaryOrText("Image", it))
        }
        root?.stringOrNull("source_mask")?.let {
            result += FormattedMetadataParameter("Source Mask", summarizeBinaryOrText("Mask", it))
        }
        (root?.get("extra_source_images") as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { arr ->
            result += FormattedMetadataParameter("Extra Source Images", "${arr.size} attached")
        }

        // 5. Safety & worker / request flags sent to server
        val nsfw = metadata.nsfw ?: root?.boolOrNull("nsfw")
        nsfw?.let {
            result += FormattedMetadataParameter("NSFW", if (it) "Allowed" else "Blocked")
        }
        val censorNsfw = metadata.censorNsfw ?: root?.boolOrNull("censor_nsfw")
        censorNsfw?.let {
            result += FormattedMetadataParameter("Censor NSFW", enabledLabel(it))
        }
        root?.boolOrNull("trusted_workers")?.let {
            result += FormattedMetadataParameter("Trusted Workers Only", yesNoLabel(it))
        }
        root?.boolOrNull("slow_workers")?.let {
            result += FormattedMetadataParameter("Slow Workers", if (it) "Allowed" else "Disabled")
        }
        root?.boolOrNull("extra_slow_workers")?.let {
            result += FormattedMetadataParameter("Extra Slow Workers", if (it) "Allowed" else "Disabled")
        }
        root?.boolOrNull("allow_downgrade")?.let {
            result += FormattedMetadataParameter("Allow Model Downgrade", yesNoLabel(it))
        }
        root?.boolOrNull("shared")?.let {
            result += FormattedMetadataParameter("Shared", yesNoLabel(it))
        }
        root?.boolOrNull("r2")?.let {
            result += FormattedMetadataParameter("R2 Storage", enabledLabel(it))
        }
        root?.boolOrNull("replacement_filter")?.let {
            result += FormattedMetadataParameter("Replacement Filter", enabledLabel(it))
        }
        root?.boolOrNull("dry_run")?.let {
            result += FormattedMetadataParameter("Dry Run", yesNoLabel(it))
        }
        val workers = (root?.get("workers") as? JsonArray)
            ?.mapNotNull { formatScalarHumanReadable(it) }
            .orEmpty()
        if (workers.isNotEmpty()) {
            result += FormattedMetadataParameter("Workers", workers.joinToString(", "))
        }
        root?.boolOrNull("worker_blacklist")?.let {
            result += FormattedMetadataParameter("Worker Blacklist", yesNoLabel(it))
        }
        root?.stringOrNull("webhook")?.let {
            result += FormattedMetadataParameter("Webhook", it)
        }

        // 6. LoRAs (formatted cleanly under Parameters)
        val effectiveLoraSpecs = metadata.loraSpecs.ifEmpty {
            metadata.loras.mapNotNull(ParsedImageMetadata::parseDisplayLora)
        }
        if (effectiveLoraSpecs.isNotEmpty()) {
            val entries = effectiveLoraSpecs.map(::formatLoraEntry)
            result += FormattedMetadataParameter(
                label = if (entries.size == 1) "LoRA" else "LoRAs",
                value = entries.joinToString("\n"),
                entries = entries,
            )
        }

        // 7. Textual Inversions / Embeddings (TIs)
        if (metadata.tiSpecs.isNotEmpty()) {
            val entries = metadata.tiSpecs.map(::formatTiEntry)
            result += FormattedMetadataParameter(
                label = if (entries.size == 1) "Embedding (TI)" else "Embeddings (TIs)",
                value = entries.joinToString("\n"),
                entries = entries,
            )
        }

        // 8. Any remaining parameters sent in `params` or root JSON (without raw JSON)
        if (params != null) {
            for ((key, elem) in params) {
                if (key in CONSUMED_PARAM_KEYS) continue
                appendFormattedJsonEntry(result, key, elem)
            }
        }
        if (root != null) {
            for ((key, elem) in root) {
                if (key in INTERNAL_ROOT_KEYS) continue
                if (params != null && params.containsKey(key)) continue
                appendFormattedJsonEntry(result, key, elem)
            }
        }

        // 9. Any extra Automatic1111 parameter pairs (e.g., Denoising strength, Hires upscale, Model hash)
        extractExtraA1111Parameters(metadata.rawFields, result)

        return result
    }

    fun formatSummaryText(metadata: ParsedImageMetadata): String {
        val parameters = formatParameters(metadata)
        return buildString {
            appendLine("Format: ${metadata.format} (${metadata.generatorSource})")
            if (metadata.prompt.isNotBlank()) {
                appendLine()
                appendLine("Prompt:")
                appendLine(metadata.prompt)
            }
            if (metadata.negativePrompt.isNotBlank()) {
                appendLine()
                appendLine("Negative Prompt:")
                appendLine(metadata.negativePrompt)
            }
            if (parameters.isNotEmpty()) {
                appendLine()
                appendLine("Parameters:")
                for (param in parameters) {
                    if (param.entries.isNotEmpty()) {
                        appendLine("${param.label}:")
                        for (entry in param.entries) {
                            appendLine("  - $entry")
                        }
                    } else {
                        appendLine("${param.label}: ${param.value}")
                    }
                }
            }
        }.trim()
    }

    private fun formatLoraEntry(spec: ParsedLoraSpec): String {
        val weightPart = if (abs(spec.strengthModel - spec.strengthClip) < 0.001f) {
            "Strength ${formatFloat(spec.strengthModel)}"
        } else {
            "Model ${formatFloat(spec.strengthModel)}, CLIP ${formatFloat(spec.strengthClip)}"
        }
        val idKindLabel = when {
            spec.useModelId == true || (spec.isVersion == false && spec.name.toLongOrNull() != null) -> "Model ID"
            spec.isVersion == true -> "Version ID"
            else -> null
        }
        val details = buildList {
            add(weightPart)
            if (idKindLabel != null) {
                add(idKindLabel)
            }
            val trigger = spec.injectTrigger?.trim()?.takeIf { it.isNotBlank() }
            if (trigger != null) {
                val targetSuffix = if (spec.injectTriggerTarget.equals("negprompt", ignoreCase = true)) {
                    " (Negative Prompt)"
                } else {
                    ""
                }
                add("Trigger: $trigger$targetSuffix")
            }
        }.joinToString(" · ")
        val titlePart = if (!spec.displayName.isNullOrBlank() && spec.displayName != spec.name) {
            val verPart = spec.versionName?.trim()?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val numericSuffix = if (spec.name.toLongOrNull() != null) " [${spec.name}]" else ""
            "${spec.displayName}$verPart$numericSuffix"
        } else {
            spec.name
        }
        return "$titlePart — $details"
    }

    private fun formatTiEntry(spec: ParsedTiSpec): String {
        val injectLabel = when (spec.injectTi?.trim()?.lowercase(Locale.US)) {
            "prompt" -> "Prompt"
            "negprompt" -> "Negative Prompt"
            null, "" -> null
            else -> humanizeKey(spec.injectTi)
        }
        val details = buildList {
            add("Strength ${formatFloat(spec.strength)}")
            if (injectLabel != null) {
                add("Inject: $injectLabel")
            }
        }.joinToString(" · ")
        return "${spec.name} — $details"
    }

    private fun appendFormattedJsonEntry(
        out: MutableList<FormattedMetadataParameter>,
        rawKey: String,
        element: JsonElement,
    ) {
        if (element is JsonNull) return
        val label = humanizeKey(rawKey)
        when (element) {
            is JsonArray -> {
                if (element.isEmpty()) return
                val objectItems = element.mapNotNull { item ->
                    when (item) {
                        is JsonObject -> formatObjectInline(item)
                        else -> formatJsonElementHumanReadable(item)
                    }
                }
                if (objectItems.isEmpty()) return
                if (element.any { it is JsonObject } || objectItems.size > 3) {
                    out += FormattedMetadataParameter(
                        label = label,
                        value = objectItems.joinToString("\n"),
                        entries = objectItems,
                    )
                } else {
                    out += FormattedMetadataParameter(
                        label = label,
                        value = objectItems.joinToString(", "),
                    )
                }
            }
            is JsonObject -> {
                if (element.isEmpty()) return
                val entries = element.entries.mapNotNull { (k, v) ->
                    val formattedVal = formatJsonElementHumanReadable(v) ?: return@mapNotNull null
                    "${humanizeKey(k)}: $formattedVal"
                }
                if (entries.isEmpty()) return
                if (entries.size > 1) {
                    out += FormattedMetadataParameter(
                        label = label,
                        value = entries.joinToString("\n"),
                        entries = entries,
                    )
                } else {
                    out += FormattedMetadataParameter(
                        label = label,
                        value = entries.first(),
                    )
                }
            }
            else -> {
                val formatted = formatJsonElementHumanReadable(element) ?: return
                out += FormattedMetadataParameter(label = label, value = formatted)
            }
        }
    }

    internal fun formatJsonElementHumanReadable(element: JsonElement): String? = when (element) {
        is JsonNull -> null
        is JsonPrimitive -> {
            if (!element.isString) {
                val b = element.booleanOrNull
                if (b != null) {
                    yesNoLabel(b)
                } else {
                    val f = element.floatOrNull
                    val i = element.intOrNull
                    when {
                        i != null -> i.toString()
                        f != null -> formatFloat(f)
                        else -> element.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
                    }
                }
            } else {
                val s = element.contentOrNull?.trim()?.takeIf { it.isNotBlank() } ?: return null
                if ((s.startsWith("{") && s.endsWith("}")) || (s.startsWith("[") && s.endsWith("]"))) {
                    val nested = runCatching { lenientJson.parseToJsonElement(s) }.getOrNull()
                    if (nested != null && nested !== element) {
                        formatJsonElementHumanReadable(nested) ?: s
                    } else {
                        s
                    }
                } else if (s.length > 200 && !s.contains(' ')) {
                    "Provided (${s.length} chars)"
                } else {
                    s
                }
            }
        }
        is JsonArray -> {
            val items = element.mapNotNull(::formatJsonElementHumanReadable)
            if (items.isEmpty()) null else items.joinToString(", ")
        }
        is JsonObject -> formatObjectInline(element)
    }

    private fun formatObjectInline(obj: JsonObject): String? {
        val parts = obj.entries.mapNotNull { (k, v) ->
            val formatted = formatJsonElementHumanReadable(v) ?: return@mapNotNull null
            "${humanizeKey(k)}: $formatted"
        }
        return if (parts.isEmpty()) null else parts.joinToString(", ")
    }

    private fun formatScalarHumanReadable(element: JsonElement): String? =
        formatJsonElementHumanReadable(element)?.takeIf { it.isNotBlank() }

    private fun extractExtraA1111Parameters(
        rawFields: Map<String, String>,
        out: MutableList<FormattedMetadataParameter>,
    ) {
        val a1111Text = rawFields["parameters"]
            ?: rawFields["UserComment"]?.takeIf { !it.trim().startsWith("{") && it.contains("Steps: ") }
            ?: rawFields["Comment"]?.takeIf { !it.trim().startsWith("{") && it.contains("Steps: ") }
            ?: rawFields["Description"]?.takeIf { !it.trim().startsWith("{") && it.contains("Steps: ") }
            ?: return
        val stepsIdx = a1111Text.indexOf("Steps:")
        if (stepsIdx < 0) return
        val paramLine = a1111Text.substring(stepsIdx).trim()
        if (paramLine.isBlank()) return
        val existingLabels = out.mapTo(HashSet()) { it.label.lowercase(Locale.US) }
        for (part in paramLine.split(", ")) {
            val colon = part.indexOf(':')
            if (colon <= 0) continue
            val rawKey = part.substring(0, colon).trim()
            val rawVal = part.substring(colon + 1).trim()
            if (rawKey.lowercase(Locale.US) in A1111_CORE_KEYS || rawVal.isBlank()) continue
            val label = humanizeKey(rawKey)
            if (existingLabels.add(label.lowercase(Locale.US))) {
                out += FormattedMetadataParameter(label = label, value = rawVal)
            }
        }
    }

    internal fun humanizeKey(key: String): String {
        val spaced = key
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("""([a-z0-9])([A-Z])"""), "$1 $2")
            .trim()
        if (spaced.isEmpty()) return key
        return spaced.split(Regex("""\s+""")).joinToString(" ") { word ->
            when (word.lowercase(Locale.US)) {
                "cfg" -> "CFG"
                "nsfw" -> "NSFW"
                "r2" -> "R2"
                "id" -> "ID"
                "clip" -> "CLIP"
                "lora", "loras" -> if (word.endsWith("s", ignoreCase = true)) "LoRAs" else "LoRA"
                "ti", "tis" -> if (word.endsWith("s", ignoreCase = true)) "TIs" else "TI"
                "url" -> "URL"
                else -> word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
        }
    }

    private fun parseJsonObjectOrNull(raw: String?): JsonObject? {
        val trimmed = raw?.trim()?.takeIf { it.startsWith("{") } ?: return null
        return runCatching { lenientJson.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
    }

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }

    private fun JsonObject.boolOrNull(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.intOrNull(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.floatOrNull(key: String): Float? =
        (this[key] as? JsonPrimitive)?.floatOrNull

    private fun enabledLabel(enabled: Boolean): String = if (enabled) "Enabled" else "Disabled"

    private fun yesNoLabel(value: Boolean): String = if (value) "Yes" else "No"

    private fun summarizeBinaryOrText(kind: String, value: String): String =
        if (value.length > 160 && !value.contains(' ')) {
            "Included (${value.length} chars)"
        } else {
            "$kind provided ($value)"
        }

    internal fun formatFloat(value: Float): String {
        val formatted = String.format(Locale.US, "%.3f", value)
        return formatted.trimEnd('0').trimEnd('.')
    }
}
