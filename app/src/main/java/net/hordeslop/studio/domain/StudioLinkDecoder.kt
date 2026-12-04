package net.hordeslop.studio.domain

import com.hordeslop.lzstring4kotlin.LZString
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater
import kotlinx.serialization.json.Json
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
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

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

    private fun parseJsonObjectIfValid(text: String): JsonObject? {
        if (!text.startsWith("{")) return null
        return runCatching {
            json.parseToJsonElement(text) as? JsonObject
        }.getOrNull()
    }

    private fun looksLikeQueryString(text: String): Boolean {
        if (!text.contains('=')) return false
        for (ch in text) {
            if (ch.code < 0x20 && ch != '\t' && ch != '\n' && ch != '\r') return false
        }
        return true
    }

    fun fromBase64Url(text: String): ByteArray? {
        if (text.isEmpty() || text.length > STUDIO_LINK_MAX_PARAM_CHARS) return null
        return decodeBase64Strict(
            text = text,
            allowStandard = false,
            allowUrlSafe = true,
            allowPadding = false,
            allowUnpadded = true,
        )
    }

    fun decodeBase64Any(text: String): ByteArray? =
        decodeBase64Strict(
            text = text,
            allowStandard = true,
            allowUrlSafe = true,
            allowPadding = true,
            allowUnpadded = true,
        )

    fun inflateDeflateBytes(bytes: ByteArray, maxBytes: Int = MAX_UNPACKED_BYTES): ByteArray? {
        if (bytes.isEmpty()) return null
        val rawResult = inflateWithWrap(bytes, nowrap = true, maxBytes = maxBytes)
        if (rawResult != null && rawResult.isNotEmpty()) {
            return rawResult
        }
        val zlibResult = inflateWithWrap(bytes, nowrap = false, maxBytes = maxBytes)
        return zlibResult?.takeIf { it.isNotEmpty() }
    }

    private fun inflateWithWrap(bytes: ByteArray, nowrap: Boolean, maxBytes: Int): ByteArray? {
        val inflater = Inflater(nowrap)
        return try {
            inflater.setInput(bytes)
            val buffer = ByteArray(1024)
            val baos = ByteArrayOutputStream()
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        return null
                    }
                }
                baos.write(buffer, 0, count)
                if (baos.size() > maxBytes) {
                    return null
                }
            }
            if (inflater.remaining > 0) {
                return null
            }
            baos.toByteArray()
        } catch (_: Throwable) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun decodeBase64Bytes(input: String): ByteArray? =
        decodeBase64Strict(
            text = input,
            allowStandard = true,
            allowUrlSafe = false,
            allowPadding = true,
            allowUnpadded = false,
        )

    private fun decodeBase64Strict(
        text: String,
        allowStandard: Boolean,
        allowUrlSafe: Boolean,
        allowPadding: Boolean,
        allowUnpadded: Boolean,
    ): ByteArray? {
        if (text.isEmpty()) return null
        var sawStd = false
        var sawUrl = false
        var firstPadIdx = -1

        for (i in 0 until text.length) {
            val ch = text[i]
            if (ch == '=') {
                if (!allowPadding) return null
                if (firstPadIdx == -1) {
                    firstPadIdx = i
                }
            } else {
                if (firstPadIdx != -1) return null
                when (ch) {
                    in 'A'..'Z', in 'a'..'z', in '0'..'9' -> Unit
                    '+', '/' -> {
                        if (!allowStandard) return null
                        sawStd = true
                    }
                    '-', '_' -> {
                        if (!allowUrlSafe) return null
                        sawUrl = true
                    }
                    else -> return null
                }
            }
        }

        if (sawStd && sawUrl) return null

        if (firstPadIdx != -1) {
            if (text.length % 4 != 0) return null
            val padCount = text.length - firstPadIdx
            if (padCount > 2) return null
        } else if (!allowUnpadded && text.length % 4 != 0) {
            return null
        }

        val dataLen = if (firstPadIdx != -1) firstPadIdx else text.length
        if (dataLen == 0 || dataLen % 4 == 1) return null

        val out = ByteArrayOutputStream(((dataLen + 3) / 4) * 3)
        val fullGroupsEnd = (dataLen / 4) * 4
        var i = 0
        while (i < fullGroupsEnd) {
            val c0 = base64Index(text[i])
            val c1 = base64Index(text[i + 1])
            val c2 = base64Index(text[i + 2])
            val c3 = base64Index(text[i + 3])
            out.write((c0 shl 2) or (c1 shr 4))
            out.write(((c1 and 0x0F) shl 4) or (c2 shr 2))
            out.write(((c2 and 0x03) shl 6) or c3)
            i += 4
        }

        when (dataLen - fullGroupsEnd) {
            2 -> {
                val c0 = base64Index(text[i])
                val c1 = base64Index(text[i + 1])
                if ((c1 and 0x0F) != 0) return null
                out.write((c0 shl 2) or (c1 shr 4))
            }
            3 -> {
                val c0 = base64Index(text[i])
                val c1 = base64Index(text[i + 1])
                val c2 = base64Index(text[i + 2])
                if ((c2 and 0x03) != 0) return null
                out.write((c0 shl 2) or (c1 shr 4))
                out.write(((c1 and 0x0F) shl 4) or (c2 shr 2))
            }
        }

        return out.toByteArray()
    }

    private fun base64Index(ch: Char): Int = when (ch) {
        in 'A'..'Z' -> ch - 'A'
        in 'a'..'z' -> ch - 'a' + 26
        in '0'..'9' -> ch - '0' + 52
        '+', '-' -> 62
        '/', '_' -> 63
        else -> -1
    }

    fun percentDecode(input: String, decodePlusAsSpace: Boolean): String {
        val out = ByteArrayOutputStream(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch == '%' && i + 2 < input.length -> {
                    val hi = Character.digit(input[i + 1], 16)
                    val lo = Character.digit(input[i + 2], 16)
                    if (hi >= 0 && lo >= 0) {
                        out.write((hi shl 4) or lo)
                        i += 3
                    } else {
                        out.write(ch.code)
                        i++
                    }
                }
                ch == '+' && decodePlusAsSpace -> {
                    out.write(' '.code)
                    i++
                }
                else -> {
                    val bytes = ch.toString().toByteArray(Charsets.UTF_8)
                    out.write(bytes)
                    i++
                }
            }
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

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
