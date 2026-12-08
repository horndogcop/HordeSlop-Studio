package net.hordeslop.studio.domain

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.net.URI
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ParsedGenerationUrlResult(
    val hasMetadata: Boolean,
    val metadata: ParsedImageMetadata,
    val originalUrl: String,
)

/**
 * Parses generation metadata from shared web URLs locally (never performing network fetches)
 * using a payload-first, host-independent decoding pipeline.
 *
 * Supported formats:
 * - **AI Horde Frontpage**: packed `r=` v1 studio links (Base64URL + raw DEFLATE JSON) and simple
 *   `model` / `style` / `styleId` / `title` links.
 * - **StableUI**: `share=` compressed query strings (Base64 + raw DEFLATE, including `model_name`),
 *   `request=` Base64/JSON payloads, and direct query/fragment parameters.
 * - **ArtBot**: `#share=` fragment payloads (URL-encoded Base64 + zlib DEFLATE `imageRequest` JSON,
 *   including `negative`, `clipskip`, and `loras[].strength`) and `?model=&steps=&cfg_scale=&clip=`.
 * - **Generic parameter URLs**: standard query or `#` fragment parameters on any `http`/`https` host.
 *
 * Unsupported source-specific formats (non-crashing fallback to `hasMetadata = false` + browser open):
 * - Server-resolved shortlinks or bare job/image IDs without embedded parameters (not fetched remotely).
 * - Binary source-image/ControlNet mask payloads, non-HTTP(S) schemes, or corrupt/oversized (>32 KB)
 *   compressed payloads.
 */
object GenerationUrlParser {
    private val urlExtractRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

    fun parse(uri: Uri): ParsedGenerationUrlResult =
        parseString(uri.toString()) ?: emptyResult(uri.toString())

    fun parseString(text: String): ParsedGenerationUrlResult? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val candidateUrl = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> urlExtractRegex.find(trimmed)?.value ?: return null
        }

        val sanitizedUrl = StudioLinkDecoder.sanitizeUrlForUriCreate(candidateUrl)
        val parsedUri = runCatching { URI.create(sanitizedUrl) }.getOrNull() ?: return null
        val scheme = parsedUri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null

        val params = LinkedHashMap<String, String>()

        // 1. Collect standard query parameters from rawQuery (host-independent)
        StudioLinkDecoder.collectQueryPairs(parsedUri.rawQuery, params)

        // 2. Collect query-like parameters from rawFragment (e.g. #create?prompt=..., #share=..., or #prompt=...&steps=25)
        val rawFragment = parsedUri.rawFragment
        if (!rawFragment.isNullOrBlank()) {
            StudioLinkDecoder.parseFragmentParameters(rawFragment, params)
        }

        // 3. Decode 'share' payload (StableUI deflated query string, ArtBot deflated JSON, or plain/Base64 JSON)
        val decodedShare = params["share"]?.takeIf { it.isNotBlank() }?.let { shareVal ->
            StudioLinkDecoder.decodeSharePayload(shareVal)
        }
        if (decodedShare is StudioLinkDecoder.DecodedSharePayload.QueryPayload) {
            StudioLinkDecoder.collectQueryPairs(decodedShare.queryString, params)
        }
        val shareJson = (decodedShare as? StudioLinkDecoder.DecodedSharePayload.JsonPayload)?.json

        // 4. Inspect packed studio link parameters (readLink) or nested JSON payloads regardless of host
        var jsonPrompt = ""
        var jsonNegPrompt = ""
        var jsonModel: String? = null
        var jsonSteps: Int? = null
        var jsonCfg: Float? = null
        var jsonSampler: String? = null
        var jsonScheduler: String? = null
        var jsonSeed: String? = null
        var jsonWidth: Int? = null
        var jsonHeight: Int? = null
        var jsonClipSkip: Int? = null
        var jsonHiresFix: Boolean? = null
        var jsonNsfw: Boolean? = null
        var jsonCensorNsfw: Boolean? = null
        var jsonImageCount: Int? = null
        var jsonStyleId: String? = null
        var isArtBotJson = false
        val jsonLoras = mutableListOf<String>()
        val jsonLoraSpecs = mutableListOf<ParsedLoraSpec>()
        val jsonTiSpecs = mutableListOf<ParsedTiSpec>()

        val studioPayload = StudioLinkDecoder.readLink { key -> params[key] }
        if (studioPayload != null) {
            studioPayload.styleKey?.let {
                params["styleKey"] = it
                params["style"] = it.substringAfter(':')
            }
            studioPayload.title?.let {
                params["title"] = it
            }
            if (studioPayload.overridesStyleLoras) {
                params["overridesStyleLoras"] = "true"
            }
        }

        val rootJson = when {
            studioPayload != null && studioPayload.kind == "full" -> studioPayload.request
            shareJson != null -> shareJson
            else -> {
                val jsonCandidate = listOfNotNull(
                    params["request"],
                    params["params"],
                    params["create"],
                    params["data"],
                    params["json"],
                ).firstOrNull()
                jsonCandidate?.let(StudioLinkDecoder::decodeJsonObject) ?: studioPayload?.request
            }
        }

        if (rootJson != null) {
            val rawPrompt = rootJson["prompt"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (rawPrompt.contains("###")) {
                jsonPrompt = rawPrompt.substringBefore("###").trim()
                jsonNegPrompt = rawPrompt.substringAfter("###").trim()
            } else {
                jsonPrompt = rawPrompt
                jsonNegPrompt = rootJson["negative_prompt"]?.jsonPrimitive?.contentOrNull
                    ?: rootJson["negative"]?.jsonPrimitive?.contentOrNull
                    ?: rootJson["uc"]?.jsonPrimitive?.contentOrNull.orEmpty()
            }

            jsonModel = runCatching {
                rootJson["models"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.contentOrNull
            }.getOrNull()
                ?: rootJson["model"]?.jsonPrimitive?.contentOrNull
                ?: rootJson["model_name"]?.jsonPrimitive?.contentOrNull
                ?: rootJson["modelName"]?.jsonPrimitive?.contentOrNull

            val artBotParamsArray = (rootJson["params"] as? JsonArray)?.takeIf { arr ->
                (arr.firstOrNull() as? JsonPrimitive)?.contentOrNull == "v1"
            }

            if (artBotParamsArray != null) {
                isArtBotJson = true
                jsonHeight = (artBotParamsArray.getOrNull(1) as? JsonPrimitive)?.intOrNull
                jsonWidth = (artBotParamsArray.getOrNull(2) as? JsonPrimitive)?.intOrNull
                jsonSampler = (artBotParamsArray.getOrNull(3) as? JsonPrimitive)?.contentOrNull?.trim()?.ifBlank { null }
                jsonSteps = (artBotParamsArray.getOrNull(4) as? JsonPrimitive)?.intOrNull
                jsonCfg = (artBotParamsArray.getOrNull(5) as? JsonPrimitive)?.floatOrNull
                jsonSeed = (artBotParamsArray.getOrNull(6) as? JsonPrimitive)?.contentOrNull?.trim()?.ifBlank { null }
                val arrayModel = (artBotParamsArray.getOrNull(7) as? JsonPrimitive)?.contentOrNull?.trim()?.ifBlank { null }
                if (arrayModel != null) {
                    jsonModel = arrayModel
                }
                if ((artBotParamsArray.getOrNull(8) as? JsonPrimitive)?.booleanOrNull == true) {
                    jsonScheduler = "karras"
                }
                val postProc = artBotParamsArray.getOrNull(9) as? JsonArray
                if (postProc != null && postProc.isNotEmpty() && !params.containsKey("post_processing")) {
                    params["post_processing"] = postProc.toString()
                }
                val stylePreset = (artBotParamsArray.getOrNull(11) as? JsonPrimitive)
                    ?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
                if (stylePreset != null) {
                    if (!params.containsKey("style")) params["style"] = stylePreset
                    if (!params.containsKey("styleKey")) params["styleKey"] = "curated:$stylePreset"
                }
                if ((artBotParamsArray.getOrNull(13) as? JsonPrimitive)?.booleanOrNull == true &&
                    !params.containsKey("hires_fix")
                ) {
                    params["hires_fix"] = "true"
                    jsonHiresFix = true
                }
                jsonClipSkip = (artBotParamsArray.getOrNull(14) as? JsonPrimitive)?.intOrNull
            } else {
                val pObj = runCatching { rootJson["params"]?.jsonObject }.getOrNull() ?: rootJson
                jsonSteps = pObj["steps"]?.jsonPrimitive?.intOrNull
                jsonCfg = pObj["cfg_scale"]?.jsonPrimitive?.floatOrNull ?: pObj["cfg"]?.jsonPrimitive?.floatOrNull
                jsonSampler = pObj["sampler_name"]?.jsonPrimitive?.contentOrNull ?: pObj["sampler"]?.jsonPrimitive?.contentOrNull
                jsonScheduler = pObj["scheduler"]?.jsonPrimitive?.contentOrNull
                val karrasPrim = pObj["karras"]?.jsonPrimitive
                if (jsonScheduler == null && (karrasPrim?.booleanOrNull == true || karrasPrim?.contentOrNull == "true")) {
                    jsonScheduler = "karras"
                }
                jsonSeed = pObj["seed"]?.jsonPrimitive?.contentOrNull
                jsonWidth = pObj["width"]?.jsonPrimitive?.intOrNull
                jsonHeight = pObj["height"]?.jsonPrimitive?.intOrNull
                jsonClipSkip = pObj["clip_skip"]?.jsonPrimitive?.intOrNull
                    ?: pObj["clipskip"]?.jsonPrimitive?.intOrNull
                    ?: pObj["clip"]?.jsonPrimitive?.intOrNull
                jsonHiresFix = (pObj["hires_fix"] as? JsonPrimitive)?.booleanOrNull
                    ?: (rootJson["hires_fix"] as? JsonPrimitive)?.booleanOrNull
                jsonNsfw = (rootJson["nsfw"] as? JsonPrimitive)?.booleanOrNull
                jsonCensorNsfw = (rootJson["censor_nsfw"] as? JsonPrimitive)?.booleanOrNull
                jsonImageCount = (pObj["n"] as? JsonPrimitive)?.intOrNull
                    ?: (rootJson["n"] as? JsonPrimitive)?.intOrNull
                jsonStyleId = (rootJson["styleId"] ?: rootJson["style_id"] ?: rootJson["style"])
                    ?.let { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                    ?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }

                if (jsonHiresFix == true && !params.containsKey("hires_fix")) {
                    params["hires_fix"] = "true"
                }
                if ((pObj["tiling"] as? JsonPrimitive)?.booleanOrNull == true && !params.containsKey("tiling")) {
                    params["tiling"] = "true"
                }
                (pObj["post_processing"] as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { postProc ->
                    if (!params.containsKey("post_processing")) {
                        params["post_processing"] = postProc.toString()
                    }
                }

                val loraArray = runCatching { pObj["loras"]?.jsonArray ?: rootJson["loras"]?.jsonArray }.getOrNull()
                loraArray?.forEach { elem ->
                    runCatching {
                        val obj = elem.jsonObject
                        val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim()
                        val strength = obj["model"]?.jsonPrimitive?.floatOrNull
                            ?: obj["strength"]?.jsonPrimitive?.floatOrNull
                            ?: 1.0f
                        val clip = obj["clip"]?.jsonPrimitive?.floatOrNull ?: strength
                        val isVersion = obj["is_version"]?.jsonPrimitive?.booleanOrNull
                        val injectTrigger = obj["inject_trigger"]?.jsonPrimitive?.contentOrNull?.trim()?.ifBlank { null }
                        val injectTriggerTarget = obj["inject_trigger_target"]?.jsonPrimitive?.contentOrNull?.trim()?.ifBlank { null }
                        if (!name.isNullOrBlank()) {
                            jsonLoras += "$name ($strength)"
                            jsonLoraSpecs += ParsedLoraSpec(
                                name = name,
                                strengthModel = strength,
                                strengthClip = clip,
                                isVersion = isVersion,
                                injectTrigger = injectTrigger,
                                injectTriggerTarget = injectTriggerTarget,
                            )
                        }
                    }.onFailure {
                        elem.jsonPrimitive.contentOrNull?.trim()?.takeIf { s -> s.isNotBlank() }?.let { s ->
                            jsonLoras += s
                            ParsedImageMetadata.parseDisplayLora(s)?.let(jsonLoraSpecs::add)
                        }
                    }
                }

                val tiArray = runCatching { pObj["tis"]?.jsonArray ?: rootJson["tis"]?.jsonArray }.getOrNull()
                tiArray?.forEach { elem ->
                    runCatching {
                        val obj = elem.jsonObject
                        val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim()
                        val strength = obj["strength"]?.jsonPrimitive?.floatOrNull ?: 1.0f
                        val injectTi = obj["inject_ti"]?.jsonPrimitive?.contentOrNull?.trim()?.ifBlank { null }
                        if (!name.isNullOrBlank()) {
                            jsonTiSpecs += ParsedTiSpec(
                                name = name,
                                strength = strength,
                                injectTi = injectTi,
                            )
                        }
                    }
                }
            }
        }

        // 5. Extract parameters from direct/expanded query and fragment keys
        val rawPrompt = params["prompt"] ?: params["p"] ?: params["prompt_text"] ?: jsonPrompt
        var prompt = rawPrompt.trim()
        var negativePrompt = (
            params["negative_prompt"]
                ?: params["negative"]
                ?: params["np"]
                ?: params["neg_prompt"]
                ?: jsonNegPrompt
            ).trim()

        if (prompt.contains("###")) {
            val parts = prompt.split("###", limit = 2)
            prompt = parts[0].trim()
            if (negativePrompt.isBlank()) {
                negativePrompt = parts[1].trim()
            }
        }

        val rawModel = params["model"]
            ?: params["model_name"]
            ?: params["modelname"]
            ?: params["models"]
            ?: params["m"]
            ?: jsonModel
        val model = StudioLinkDecoder.normalizeModelParam(rawModel)
        val steps = params["steps"]?.toIntOrNull() ?: params["step"]?.toIntOrNull() ?: jsonSteps
        val cfg = params["cfg_scale"]?.toFloatOrNull()
            ?: params["cfg"]?.toFloatOrNull()
            ?: params["scale"]?.toFloatOrNull()
            ?: jsonCfg
        val sampler = params["sampler"] ?: params["sampler_name"] ?: jsonSampler
        var scheduler = params["scheduler"] ?: params["schedule"] ?: jsonScheduler
        if (scheduler == null && (params["karras"] == "true" || params["karras"] == "1")) {
            scheduler = "karras"
        }

        val seed = params["seed"]?.ifBlank { null } ?: jsonSeed?.ifBlank { null }

        var width = params["width"]?.toIntOrNull() ?: jsonWidth
        var height = params["height"]?.toIntOrNull() ?: jsonHeight
        val sizeParam = params["size"] ?: params["resolution"]
        if (sizeParam != null && sizeParam.contains('x', ignoreCase = true)) {
            val parts = sizeParam.lowercase().split('x', limit = 2)
            val w = parts.getOrNull(0)?.trim()?.toIntOrNull()
            val h = parts.getOrNull(1)?.trim()?.toIntOrNull()
            if (w != null && h != null) {
                width = w
                height = h
            }
        }

        val clipSkip = params["clip_skip"]?.toIntOrNull()
            ?: params["clipskip"]?.toIntOrNull()
            ?: params["clip"]?.toIntOrNull()
            ?: jsonClipSkip
        val hiresFix = when (params["hires_fix"]?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> jsonHiresFix
        }
        val nsfw = when (params["nsfw"]?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> jsonNsfw
        }
        val censorNsfw = when (params["censor_nsfw"]?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> jsonCensorNsfw
        }
        val imageCount = params["n"]?.toIntOrNull()
            ?: params["count"]?.toIntOrNull()
            ?: jsonImageCount
        val styleId = params["styleId"]?.trim()?.ifBlank { null }
            ?: params["styleid"]?.trim()?.ifBlank { null }
            ?: studioPayload?.styleKey?.substringAfter(':')?.trim()?.ifBlank { null }
            ?: params["style"]?.trim()?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
            ?: jsonStyleId
        val styleName = studioPayload?.title?.trim()?.ifBlank { null }
            ?: params["title"]?.trim()?.ifBlank { null }
        val encodedRawPayloadJson = if (rootJson != null && !isArtBotJson &&
            (studioPayload?.kind == "full" || shareJson != null)
        ) {
            runCatching { Json.encodeToString(JsonObject.serializer(), rootJson) }.getOrNull()
        } else {
            null
        }

        val hasMetadata = prompt.isNotBlank() ||
            negativePrompt.isNotBlank() ||
            !model.isNullOrBlank() ||
            steps != null ||
            cfg != null ||
            !sampler.isNullOrBlank() ||
            !scheduler.isNullOrBlank() ||
            seed != null ||
            (width != null && height != null) ||
            clipSkip != null ||
            jsonLoras.isNotEmpty() ||
            jsonTiSpecs.isNotEmpty() ||
            studioPayload != null

        // Infer source payload-first, falling back to host/path only as an optional display label.
        val payloadSource = when {
            studioPayload != null && studioPayload.kind == "full" -> "AI Horde"
            decodedShare is StudioLinkDecoder.DecodedSharePayload.QueryPayload -> "StableUI"
            shareJson != null && looksLikeArtBotPayload(shareJson) -> "ArtBot"
            else -> null
        }
        val host = parsedUri.host?.lowercase().orEmpty()
        val path = parsedUri.path?.lowercase().orEmpty()
        val hostSourceHint = when {
            host.contains("artbot") -> "ArtBot"
            host.contains("aihorde") || host.contains("stablehorde") -> "AI Horde"
            host.contains("stableui") || host.contains("stable-ui") ||
                ((host.contains("aqualxx") || host.contains("efreak")) && path.contains("stable-ui")) -> "StableUI"
            host == "horndogcop.github.io" -> "HordeSlop Studio"
            else -> null
        }
        val generatorSource = payloadSource ?: hostSourceHint ?: "Web Link"

        val meta = ParsedImageMetadata(
            format = "URL",
            generatorSource = generatorSource,
            rawFields = params,
            prompt = prompt,
            negativePrompt = negativePrompt,
            model = model,
            steps = steps,
            cfg = cfg,
            sampler = sampler,
            scheduler = scheduler,
            seed = seed,
            width = width,
            height = height,
            clipSkip = clipSkip,
            rawMetadataText = candidateUrl,
            loras = jsonLoras,
            loraSpecs = jsonLoraSpecs,
            tiSpecs = jsonTiSpecs,
            styleId = styleId,
            styleName = styleName,
            hiresFix = hiresFix,
            nsfw = nsfw,
            censorNsfw = censorNsfw,
            imageCount = imageCount,
            rawPayloadJson = encodedRawPayloadJson,
            isExternalSource = rootJson?.get("studio_style") == null && rootJson?.get("studio_loras") == null,
        )

        return ParsedGenerationUrlResult(
            hasMetadata = hasMetadata,
            metadata = meta,
            originalUrl = candidateUrl,
        )
    }

    private fun looksLikeArtBotPayload(obj: JsonObject): Boolean {
        val paramsArray = obj["params"] as? JsonArray
        if ((paramsArray?.firstOrNull() as? JsonPrimitive)?.contentOrNull == "v1") return true
        if ("clipskip" in obj || "negative" in obj) return true
        if ("sampler" in obj && "cfg_scale" in obj) return true
        val loras = obj["loras"] as? JsonArray ?: return false
        return loras.any { elem ->
            val loraObj = elem as? JsonObject
            loraObj != null && "strength" in loraObj
        }
    }

    private fun emptyResult(url: String) = ParsedGenerationUrlResult(
        hasMetadata = false,
        metadata = ParsedImageMetadata(
            format = "URL",
            generatorSource = "Web Link",
            rawMetadataText = url,
        ),
        originalUrl = url,
    )

    fun forwardToBrowser(context: Context, url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false

        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PackageManager.MATCH_ALL.toLong()
        } else {
            PackageManager.MATCH_DEFAULT_ONLY.toLong()
        }
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(browserIntent, PackageManager.ResolveInfoFlags.of(flags))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(browserIntent, flags.toInt())
        }

        val externalHandlers = resolveList.filter { it.activityInfo.packageName != context.packageName }
        if (externalHandlers.isEmpty()) return false

        val ownComponents = resolveList
            .filter { it.activityInfo.packageName == context.packageName }
            .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
            .toTypedArray()

        val chooser = Intent.createChooser(browserIntent, "Open with").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && ownComponents.isNotEmpty()) {
                putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, ownComponents)
            }
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun openByDefaultSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
        } else {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
        }
    }
}
