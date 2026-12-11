package net.hordeslop.studio.domain

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Shared Base64 (standard & URL-safe, padded & unpadded), percent-decoding,
 * and bounded raw/zlib Deflate/Inflate codec utilities used across
 * [GenerationShareEncoder], [StudioLinkDecoder], and [ImageMetadataExtractor].
 */
object PayloadCodec {
    const val DEFAULT_MAX_ZLIB_TEXT_BYTES = 5 * 1024 * 1024 // 5 MB safety cap

    fun deflateRaw(bytes: ByteArray): ByteArray {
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

    fun inflateRawOrZlib(bytes: ByteArray, maxBytes: Int): ByteArray? {
        if (bytes.isEmpty() || maxBytes <= 0) return null
        val rawResult = inflateWithWrap(
            bytes = bytes,
            nowrap = true,
            maxBytes = maxBytes,
            requireFullConsumption = true,
        )
        if (rawResult != null && rawResult.isNotEmpty()) {
            return rawResult
        }
        val zlibResult = inflateWithWrap(
            bytes = bytes,
            nowrap = false,
            maxBytes = maxBytes,
            requireFullConsumption = true,
        )
        return zlibResult?.takeIf { it.isNotEmpty() }
    }

    fun inflateWithWrap(
        bytes: ByteArray,
        nowrap: Boolean,
        maxBytes: Int,
        offset: Int = 0,
        length: Int = bytes.size - offset,
        requireFullConsumption: Boolean = true,
    ): ByteArray? {
        if (maxBytes <= 0 || offset < 0 || length <= 0 || offset > bytes.size - length) {
            return null
        }
        val inflater = Inflater(nowrap)
        return try {
            inflater.setInput(bytes, offset, length)
            val buffer = ByteArray(1024)
            val baos = ByteArrayOutputStream(minOf(length * 2, maxBytes).coerceAtLeast(32))
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        return null
                    }
                }
                if (count > 0) {
                    if (baos.size() + count > maxBytes) {
                        return null
                    }
                    baos.write(buffer, 0, count)
                }
            }
            if (requireFullConsumption && inflater.remaining > 0) {
                return null
            }
            baos.toByteArray()
        } catch (_: Throwable) {
            null
        } finally {
            inflater.end()
        }
    }

    fun inflateZlibUtf8(
        bytes: ByteArray,
        offset: Int = 0,
        length: Int = bytes.size - offset,
        maxBytes: Int = DEFAULT_MAX_ZLIB_TEXT_BYTES,
    ): String? {
        val inflated = inflateWithWrap(
            bytes = bytes,
            nowrap = false,
            maxBytes = maxBytes,
            offset = offset,
            length = length,
            requireFullConsumption = false,
        ) ?: return null
        return runCatching { String(inflated, Charsets.UTF_8) }.getOrNull()
    }

    fun encodeBase64(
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

    fun fromBase64Url(text: String, maxChars: Int = Int.MAX_VALUE): ByteArray? {
        if (text.isEmpty() || text.length > maxChars) return null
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

    fun decodeBase64Strict(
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
}
