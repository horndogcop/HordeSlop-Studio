package net.hordeslop.studio.domain

import com.hordeslop.lzstring4kotlin.LZString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object StudioLinkDecoder {
    private val json = HordeJson.lenient

    private const val STUDIO_LINK_VERSION = 1
    const val STUDIO_LINK_MAX_PARAM_CHARS = 4096
    private const val MAX_UNPACKED_BYTES = 32768
    private const val MAX_SHARE_PARAM_CHARS = 16384

    val BASE64_FRIENDLY_KEYS = setOf("share", "request", "params", "create", "data", "json", "r")

    data class StudioLinkPayload(
        val request: JsonObject,
        val styleKey: String?,
        val overridesStyleLoras: Boolean,
        val kind: String, // "simple" | "full"
        val title: String?,
    )

    private data class UnpackedStudioRequest(
        val request: JsonObject,
        val styleKey: String?,
        val overridesStyleLoras: Boolean,
    )

    sealed interface DecodedSharePayload {
        data class JsonPayload(val json: JsonObject) : DecodedSharePayload
        data class QueryPayload(val queryString: String) : DecodedSharePayload
    }

    fun readLink(get: (String) -> String?): StudioLinkPayload? {
        val packed = get("r")
        val unpacked = if (!packed.isNullOrBlank()) unpackStudioRequest(packed.trim()) else null
        val model = get("model")?.trim().orEmpty()
        val style = get("style")?.trim().orEmpty()
        val styleId = (get("styleid") ?: get("styleId"))?.trim().orEmpty()
        val givenTitle = get("title")?.trim().orEmpty()
        val title = if (givenTitle.isNotEmpty() && givenTitle.length <= STUDIO_LINK_MAX_PARAM_CHARS) {
            givenTitle
        } else {
            null
        }

        val named = when {
            styleId.isNotEmpty() -> "native:$styleId"
            style.isNotEmpty() -> "curated:$style"
            else -> null
        }

        if (unpacked != null) {
            val reqMap = unpacked.request.toMutableMap()
            if (model.isNotEmpty()) {
                reqMap["models"] = JsonArray(listOf(JsonPrimitive(model)))
            }
            val finalStyleKey = named ?: unpacked.styleKey
            val overrides = unpacked.overridesStyleLoras &&
                unpacked.styleKey != null &&
                (named == null || named == unpacked.styleKey)
            return StudioLinkPayload(
                request = JsonObject(reqMap),
                styleKey = finalStyleKey,
                overridesStyleLoras = overrides,
                kind = "full",
                title = title,
            )
        }

        if (model.isEmpty() && named == null) {
            return null
        }

        val simpleReq = buildMap {
            put("prompt", JsonPrimitive(""))
            if (model.isNotEmpty()) {
                put("models", JsonArray(listOf(JsonPrimitive(model))))
            }
        }
        return StudioLinkPayload(
            request = JsonObject(simpleReq),
            styleKey = named,
            overridesStyleLoras = false,
            kind = "simple",
            title = title,
        )
    }

    private fun unpackStudioRequest(packed: String): UnpackedStudioRequest? {
        if (packed.isEmpty() || packed.length > STUDIO_LINK_MAX_PARAM_CHARS) return null
        val bytes = fromBase64Url(packed) ?: return null
        val inflated = inflateDeflateBytes(bytes) ?: return null
        if (inflated.size > MAX_UNPACKED_BYTES) return null
        val jsonString = runCatching { String(inflated, Charsets.UTF_8) }.getOrNull() ?: return null
        val root = runCatching { json.parseToJsonElement(jsonString).jsonObject }.getOrNull() ?: return null
        if (root["v"]?.jsonPrimitive?.intOrNull != STUDIO_LINK_VERSION) return null
        val rawRequest = root["request"]?.jsonObject ?: return null
        val styleId = (root["styleId"] ?: root["styleid"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val style = root["style"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val styleKey = when {
            styleId.isNotEmpty() -> "native:$styleId"
            style.isNotEmpty() -> "curated:$style"
            else -> null
        }
        val overrides = root["overridesStyleLoras"]?.jsonPrimitive?.booleanOrNull == true
        return UnpackedStudioRequest(
            request = rawRequest,
            styleKey = styleKey,
            overridesStyleLoras = overrides,
        )
    }

    fun decodeSharePayload(candidate: String): DecodedSharePayload? {
        val trimmed = candidate.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_SHARE_PARAM_CHARS) return null

        val directJson = parseJsonObjectIfValid(unescapeLeadingBrace(trimmed))
        if (directJson != null) {
            return DecodedSharePayload.JsonPayload(directJson)
        }

        val bytes = decodeBase64Candidate(trimmed)
        if (bytes != null) {
            val decodedString = runCatching { String(bytes, Charsets.UTF_8).trim() }.getOrNull()
            val plainJson = decodedString?.let { parseJsonObjectIfValid(unescapeLeadingBrace(it)) }
            if (plainJson != null) {
                return DecodedSharePayload.JsonPayload(plainJson)
            }

            val inflated = inflateDeflateBytes(bytes)
            if (inflated != null) {
                val text = runCatching { String(inflated, Charsets.UTF_8).trim() }.getOrNull()
                if (!text.isNullOrEmpty()) {
                    val inflatedJson = parseJsonObjectIfValid(unescapeLeadingBrace(text))
                    if (inflatedJson != null) {
                        return DecodedSharePayload.JsonPayload(inflatedJson)
                    }
                    if (looksLikeQueryString(text)) {
                        return DecodedSharePayload.QueryPayload(text)
                    }
                }
            }
        }

        val lzJson = decodeLzStringJsonObject(trimmed)
        if (lzJson != null) {
            return DecodedSharePayload.JsonPayload(lzJson)
        }
        return null
    }

    fun decodeJsonObject(candidate: String): JsonObject? {
        val trimmed = candidate.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_SHARE_PARAM_CHARS) return null

        val direct = parseJsonObjectIfValid(unescapeLeadingBrace(trimmed))
        if (direct != null) return direct

        val bytes = decodeBase64Candidate(trimmed)
        if (bytes != null) {
            val decodedString = runCatching { String(bytes, Charsets.UTF_8).trim() }.getOrNull()
            val plainJson = decodedString?.let { parseJsonObjectIfValid(unescapeLeadingBrace(it)) }
            if (plainJson != null) return plainJson

            val inflated = inflateDeflateBytes(bytes)
            if (inflated != null) {
                val inflatedText = runCatching { String(inflated, Charsets.UTF_8).trim() }.getOrNull()
                val inflatedJson = inflatedText?.let { parseJsonObjectIfValid(unescapeLeadingBrace(it)) }
                if (inflatedJson != null) return inflatedJson
            }
        }

        return decodeLzStringJsonObject(trimmed)
    }

    private fun decodeLzStringJsonObject(candidate: String): JsonObject? {
        val normalizedCandidates = buildList {
            add(candidate)
            if (candidate.contains('%')) {
                val decoded = percentDecode(candidate, decodePlusAsSpace = false).trim()
                if (decoded != candidate) add(decoded)
            }
        }
        for (token in normalizedCandidates) {
            if (!isValidLzStringUriSafeToken(token)) continue
            val decompressed = runCatching {
                LZString.decompressFromEncodedURIComponent(token)
            }.getOrNull() ?: continue
            if (decompressed.length > MAX_UNPACKED_BYTES) continue
            val parsed = parseJsonObjectIfValid(decompressed.trim()) ?: continue
            if ("prompt" in parsed || "params" in parsed) {
                return parsed
            }
        }
        return null
    }

    private fun isValidLzStringUriSafeToken(text: String): Boolean {
        if (text.isEmpty() || text.length > MAX_SHARE_PARAM_CHARS) return false
        return text.all { ch ->
            ch in 'A'..'Z' ||
                ch in 'a'..'z' ||
                ch in '0'..'9' ||
                ch == '+' ||
                ch == '-' ||
                ch == '$'
        }
    }

    private fun decodeBase64Candidate(trimmed: String): ByteArray? {
        decodeBase64Any(trimmed)?.let { return it }
        if (trimmed.contains('%')) {
            val unescaped = percentDecode(trimmed, decodePlusAsSpace = false).trim()
            if (unescaped != trimmed) {
                return decodeBase64Any(unescaped)
            }
        }
        return null
    }

    private fun unescapeLeadingBrace(input: String): String {
        var current = input.trim()
        var iterations = 0
        while (iterations < 3 &&
            (current.startsWith("%7b", ignoreCase = true) || current.startsWith("%257b", ignoreCase = true))
        ) {
            val decoded = percentDecode(current, decodePlusAsSpace = false).trim()
            if (decoded == current) break
            current = decoded
            iterations++
        }
        return current
    }

    private fun parseJsonObjectIfValid(text: String): JsonObject? = HordeJson.parseObjectOrNull(text, json)

    private fun looksLikeQueryString(text: String): Boolean {
        if (!text.contains('=')) return false
        for (ch in text) {
            if (ch.code < 0x20 && ch != '\t' && ch != '\n' && ch != '\r') return false
        }
        return true
    }

    fun fromBase64Url(text: String): ByteArray? =
        PayloadCodec.fromBase64Url(text, maxChars = STUDIO_LINK_MAX_PARAM_CHARS)

    fun decodeBase64Any(text: String): ByteArray? =
        PayloadCodec.decodeBase64Any(text)

    fun inflateDeflateBytes(bytes: ByteArray, maxBytes: Int = MAX_UNPACKED_BYTES): ByteArray? =
        PayloadCodec.inflateRawOrZlib(bytes, maxBytes = maxBytes)

    fun percentDecode(input: String, decodePlusAsSpace: Boolean): String =
        PayloadCodec.percentDecode(input, decodePlusAsSpace = decodePlusAsSpace)

    fun sanitizeUrlForUriCreate(url: String): String {
        val sanitizedHash = url.replace("###", "%23%23%23")
        val firstHashIdx = sanitizedHash.indexOf('#')
        val urlWithSingleHash = if (firstHashIdx != -1) {
            val before = sanitizedHash.substring(0, firstHashIdx + 1)
            val after = sanitizedHash.substring(firstHashIdx + 1).replace("#", "%23")
            before + after
        } else {
            sanitizedHash
        }

        val sb = StringBuilder(urlWithSingleHash.length)
        var i = 0
        while (i < urlWithSingleHash.length) {
            val c = urlWithSingleHash[i]
            if (c == '%') {
                val hasTwoHex = i + 2 < urlWithSingleHash.length &&
                    isHexDigit(urlWithSingleHash[i + 1]) &&
                    isHexDigit(urlWithSingleHash[i + 2])
                if (hasTwoHex) {
                    sb.append('%')
                } else {
                    sb.append("%25")
                }
            } else {
                sb.append(c)
            }
            i++
        }
        return sb.toString()
    }

    private fun isHexDigit(c: Char): Boolean =
        (c in '0'..'9') || (c in 'a'..'f') || (c in 'A'..'F')

    fun parseFragmentParameters(rawFragment: String, out: MutableMap<String, String>) {
        val candidates = mutableListOf<String>()
        candidates += rawFragment
        val decodedFull = percentDecode(rawFragment, decodePlusAsSpace = false)
        if (decodedFull != rawFragment) {
            candidates += decodedFull
        }

        if (rawFragment.contains('#') || decodedFull.contains('#')) {
            (rawFragment.split('#') + decodedFull.split('#')).forEach { token ->
                val t = token.trim()
                if (t.isNotEmpty()) candidates += t
            }
        }

        for (candidate in candidates) {
            val queryPart = when {
                candidate.contains('?') -> candidate.substringAfter('?')
                candidate.contains('=') -> candidate
                else -> ""
            }
            if (queryPart.isNotEmpty()) {
                collectQueryPairs(queryPart, out)
            }
        }
    }

    fun collectQueryPairs(rawQuery: String?, out: MutableMap<String, String>) {
        if (rawQuery.isNullOrBlank()) return
        rawQuery.split('&').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val rawKey = pair.substring(0, idx)
                val rawVal = pair.substring(idx + 1)
                val key = percentDecode(rawKey, decodePlusAsSpace = true).lowercase().trim()
                val decodePlus = key !in BASE64_FRIENDLY_KEYS
                val value = percentDecode(rawVal, decodePlusAsSpace = decodePlus).trim()
                if (key.isNotEmpty() && !out.containsKey(key)) {
                    out[key] = value
                }
            }
        }
    }

    fun normalizeModelParam(raw: String?): String? {
        val trimmed = raw?.trim()?.ifBlank { null } ?: return null
        if (trimmed.startsWith("[")) {
            val fromJson = runCatching {
                json.parseToJsonElement(trimmed).jsonArray.firstOrNull()?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            if (!fromJson.isNullOrBlank()) return fromJson.trim()
        }
        return trimmed.substringBefore(',').trim().ifBlank { null }
    }
}
