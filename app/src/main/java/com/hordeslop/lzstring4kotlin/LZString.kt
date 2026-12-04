/**
 * @license
 * SPDX-License-Identifier: Apache-2.0 OR Unlicense
 */
package com.hordeslop.lzstring4kotlin

/**
 * LZ-String compression and decompression library for Kotlin and Android.
 *
 * 100% compatible with pieroxy's JavaScript `lz-string` library (v1.4.x - v1.5.x).
 * Suitable for:
 * - Android applications (Kotlin & Java, API level 14+)
 * - Kotlin Multiplatform (JVM, Android)
 * - Safe URL query parameters ([compressToEncodedURIComponent], [decompressFromEncodedURIComponent])
 * - Local storage, SQLite, Room, or SharedPreferences compression
 * - Web-to-mobile data interchange via WebViews, Deep Links, or REST APIs
 *
 * Thread-safe and zero-dependency.
 */
object LZString {

    private const val KEY_STR_BASE64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/="
    private const val KEY_STR_URI_SAFE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+-$"

    // Lookup caches for fast O(1) character-to-index resolution
    private val BASE64_REVERSE_DIC = IntArray(128) { -1 }
    private val URI_SAFE_REVERSE_DIC = IntArray(128) { -1 }

    init {
        for (i in KEY_STR_BASE64.indices) {
            val c = KEY_STR_BASE64[i].code
            if (c in 0..127) {
                BASE64_REVERSE_DIC[c] = i
            }
        }
        for (i in KEY_STR_URI_SAFE.indices) {
            val c = KEY_STR_URI_SAFE[i].code
            if (c in 0..127) {
                URI_SAFE_REVERSE_DIC[c] = i
            }
        }
    }

    private fun getBaseValue(alphabet: String, cache: IntArray, c: Char): Int {
        val code = c.code
        if (code in 0..127) {
            val v = cache[code]
            if (v != -1) return v
        }
        val idx = alphabet.indexOf(c)
        return if (idx >= 0) idx else 0
    }

    // =========================================================================
    // URI Safe Encoding (compressToEncodedURIComponent / decompressFromEncodedURIComponent)
    // =========================================================================

    /**
     * Compresses [input] into a string safe for direct inclusion in URI query parameters
     * without needing additional URL encoding.
     *
     * Produces characters from `[A-Za-z0-9+-$]`.
     *
     * @param input Plain text string to compress. If null, returns "".
     * @return Compressed URL-safe string.
     */
    @JvmStatic
    fun compressToEncodedURIComponent(input: String?): String {
        if (input == null) return ""
        return compressInternal(input, 6) { a -> KEY_STR_URI_SAFE[a] }
    }

    /**
     * Decompresses a string produced by [compressToEncodedURIComponent] or JavaScript's
     * `LZString.compressToEncodedURIComponent`.
     *
     * Handles replacing '+' that may have been parsed as spaces by URL decoders.
     *
     * @param input Compressed string. If null, returns "". If empty, returns null.
     * @return Decompressed string, or null on corrupted data.
     */
    @JvmStatic
    fun decompressFromEncodedURIComponent(input: String?): String? {
        if (input == null) return ""
        if (input.isEmpty()) return null
        val normalized = input.replace(' ', '+')
        return decompressInternal(normalized.length, 32) { index ->
            getBaseValue(KEY_STR_URI_SAFE, URI_SAFE_REVERSE_DIC, normalized[index])
        }
    }

    // =========================================================================
    // Base64 Encoding (compressToBase64 / decompressFromBase64)
    // =========================================================================

    /**
     * Compresses [input] into standard Base64 representation with '=' padding.
     *
     * @param input Plain text string to compress. If null, returns "".
     * @return Base64-encoded compressed string.
     */
    @JvmStatic
    fun compressToBase64(input: String?): String {
        if (input == null) return ""
        val res = compressInternal(input, 6) { a -> KEY_STR_BASE64[a] }
        return when (res.length % 4) {
            1 -> "$res==="
            2 -> "$res=="
            3 -> "$res="
            else -> res
        }
    }

    /**
     * Decompresses a Base64-encoded compressed string produced by [compressToBase64] or
     * JavaScript's `LZString.compressToBase64`.
     *
     * @param input Compressed Base64 string. If null, returns "". If empty, returns null.
     * @return Decompressed string, or null on corrupted data.
     */
    @JvmStatic
    fun decompressFromBase64(input: String?): String? {
        if (input == null) return ""
        if (input.isEmpty()) return null
        return decompressInternal(input.length, 32) { index ->
            getBaseValue(KEY_STR_BASE64, BASE64_REVERSE_DIC, input[index])
        }
    }

    // =========================================================================
    // UTF-16 Encoding (compressToUTF16 / decompressFromUTF16)
    // =========================================================================

    /**
     * Compresses [input] into a 15-bit character string designed for web storage (e.g. localStorage).
     * Adds an offset of 32 to avoid control characters, plus a trailing space.
     *
     * @param input Plain text string to compress. If null, returns "".
     * @return Compressed UTF-16 string with trailing space.
     */
    @JvmStatic
    fun compressToUTF16(input: String?): String {
        if (input == null) return ""
        return compressInternal(input, 15) { a -> (a + 32).toChar() } + " "
    }

    /**
     * Decompresses a string produced by [compressToUTF16] or JavaScript's `LZString.compressToUTF16`.
     *
     * @param compressed Compressed UTF-16 string. If null, returns "". If empty, returns null.
     * @return Decompressed string, or null on corrupted data.
     */
    @JvmStatic
    fun decompressFromUTF16(compressed: String?): String? {
        if (compressed == null) return ""
        if (compressed.isEmpty()) return null
        return decompressInternal(compressed.length, 16384) { index ->
            compressed[index].code - 32
        }
    }

    // =========================================================================
    // Raw 16-bit Encoding (compress / decompress)
    // =========================================================================

    /**
     * Compresses [uncompressed] into a raw 16-bit unicode string.
     *
     * @param uncompressed Plain text string to compress. If null, returns "".
     * @return Compressed raw 16-bit string.
     */
    @JvmStatic
    fun compress(uncompressed: String?): String {
        if (uncompressed == null) return ""
        return compressInternal(uncompressed, 16) { a -> a.toChar() }
    }

    /**
     * Decompresses a raw 16-bit compressed string produced by [compress] or JavaScript's
     * `LZString.compress`.
     *
     * @param compressed Compressed string. If null, returns "". If empty, returns null.
     * @return Decompressed string, or null on corrupted data.
     */
    @JvmStatic
    fun decompress(compressed: String?): String? {
        if (compressed == null) return ""
        if (compressed.isEmpty()) return null
        return decompressInternal(compressed.length, 32768) { index ->
            compressed[index].code
        }
    }

    // =========================================================================
    // ByteArray / Uint8Array (compressToByteArray / decompressFromByteArray)
    // =========================================================================

    /**
     * Compresses [uncompressed] into a big-endian byte array (UCS-2 format).
     * 100% compatible with JavaScript `LZString.compressToUint8Array`.
     *
     * @param uncompressed Plain text string to compress. If null, returns empty ByteArray.
     * @return Compressed bytes.
     */
    @JvmStatic
    fun compressToByteArray(uncompressed: String?): ByteArray {
        val compressed = compress(uncompressed)
        val buf = ByteArray(compressed.length * 2)
        for (i in compressed.indices) {
            val code = compressed[i].code
            buf[i * 2] = (code ushr 8).toByte()
            buf[i * 2 + 1] = (code and 0xFF).toByte()
        }
        return buf
    }

    /**
     * Decompresses a byte array produced by [compressToByteArray] or JavaScript's
     * `LZString.compressToUint8Array`.
     *
     * @param compressed Byte array to decompress. If null, returns "". If empty, returns null.
     * @return Decompressed string, or null on corrupted data.
     */
    @JvmStatic
    fun decompressFromByteArray(compressed: ByteArray?): String? {
        if (compressed == null) return ""
        if (compressed.isEmpty()) return null
        val totalChars = compressed.size / 2
        val sb = java.lang.StringBuilder(totalChars)
        for (i in 0 until totalChars) {
            val high = compressed[i * 2].toInt() and 0xFF
            val low = compressed[i * 2 + 1].toInt() and 0xFF
            val code = (high shl 8) or low
            sb.append(code.toChar())
        }
        return decompress(sb.toString())
    }

    // =========================================================================
    // Internal Core Compression Algorithm
    // =========================================================================

    private inline fun compressInternal(
        uncompressed: String,
        bitsPerChar: Int,
        getCharFromInt: (Int) -> Char
    ): String {
        var value: Int
        val contextDictionary = HashMap<String, Int>()
        val contextDictionaryToCreate = HashSet<String>()
        var contextC: String
        var contextWc: String
        var contextW = ""
        var contextEnlargeIn = 2
        var contextDictSize = 3
        var contextNumBits = 2
        val contextData = java.lang.StringBuilder()
        var contextDataVal = 0
        var contextDataPosition = 0

        for (ii in 0 until uncompressed.length) {
            val charCode = uncompressed[ii]
            contextC = charCode.toString()
            if (!contextDictionary.containsKey(contextC)) {
                contextDictionary[contextC] = contextDictSize++
                contextDictionaryToCreate.add(contextC)
            }

            contextWc = contextW + contextC
            if (contextDictionary.containsKey(contextWc)) {
                contextW = contextWc
            } else {
                if (contextDictionaryToCreate.contains(contextW)) {
                    val wFirstCode = contextW[0].code
                    if (wFirstCode < 256) {
                        for (i in 0 until contextNumBits) {
                            contextDataVal = contextDataVal shl 1
                            if (contextDataPosition == bitsPerChar - 1) {
                                contextDataPosition = 0
                                contextData.append(getCharFromInt(contextDataVal))
                                contextDataVal = 0
                            } else {
                                contextDataPosition++
                            }
                        }
                        value = wFirstCode
                        for (i in 0 until 8) {
                            contextDataVal = (contextDataVal shl 1) or (value and 1)
                            if (contextDataPosition == bitsPerChar - 1) {
                                contextDataPosition = 0
                                contextData.append(getCharFromInt(contextDataVal))
                                contextDataVal = 0
                            } else {
                                contextDataPosition++
                            }
                            value = value ushr 1
                        }
                    } else {
                        value = 1
                        for (i in 0 until contextNumBits) {
                            contextDataVal = (contextDataVal shl 1) or value
                            if (contextDataPosition == bitsPerChar - 1) {
                                contextDataPosition = 0
                                contextData.append(getCharFromInt(contextDataVal))
                                contextDataVal = 0
                            } else {
                                contextDataPosition++
                            }
                            value = 0
                        }
                        value = wFirstCode
                        for (i in 0 until 16) {
                            contextDataVal = (contextDataVal shl 1) or (value and 1)
                            if (contextDataPosition == bitsPerChar - 1) {
                                contextDataPosition = 0
                                contextData.append(getCharFromInt(contextDataVal))
                                contextDataVal = 0
                            } else {
                                contextDataPosition++
                            }
                            value = value ushr 1
                        }
                    }
                    contextEnlargeIn--
                    if (contextEnlargeIn == 0) {
                        contextEnlargeIn = 1 shl contextNumBits
                        contextNumBits++
                    }
                    contextDictionaryToCreate.remove(contextW)
                } else {
                    value = contextDictionary[contextW] ?: 0
                    for (i in 0 until contextNumBits) {
                        contextDataVal = (contextDataVal shl 1) or (value and 1)
                        if (contextDataPosition == bitsPerChar - 1) {
                            contextDataPosition = 0
                            contextData.append(getCharFromInt(contextDataVal))
                            contextDataVal = 0
                        } else {
                            contextDataPosition++
                        }
                        value = value ushr 1
                    }
                }
                contextEnlargeIn--
                if (contextEnlargeIn == 0) {
                    contextEnlargeIn = 1 shl contextNumBits
                    contextNumBits++
                }
                contextDictionary[contextWc] = contextDictSize++
                contextW = contextC
            }
        }

        // Output code for w
        if (contextW.isNotEmpty()) {
            if (contextDictionaryToCreate.contains(contextW)) {
                val wFirstCode = contextW[0].code
                if (wFirstCode < 256) {
                    for (i in 0 until contextNumBits) {
                        contextDataVal = contextDataVal shl 1
                        if (contextDataPosition == bitsPerChar - 1) {
                            contextDataPosition = 0
                            contextData.append(getCharFromInt(contextDataVal))
                            contextDataVal = 0
                        } else {
                            contextDataPosition++
                        }
                    }
                    value = wFirstCode
                    for (i in 0 until 8) {
                        contextDataVal = (contextDataVal shl 1) or (value and 1)
                        if (contextDataPosition == bitsPerChar - 1) {
                            contextDataPosition = 0
                            contextData.append(getCharFromInt(contextDataVal))
                            contextDataVal = 0
                        } else {
                            contextDataPosition++
                        }
                        value = value ushr 1
                    }
                } else {
                    value = 1
                    for (i in 0 until contextNumBits) {
                        contextDataVal = (contextDataVal shl 1) or value
                        if (contextDataPosition == bitsPerChar - 1) {
                            contextDataPosition = 0
                            contextData.append(getCharFromInt(contextDataVal))
                            contextDataVal = 0
                        } else {
                            contextDataPosition++
                        }
                        value = 0
                    }
                    value = wFirstCode
                    for (i in 0 until 16) {
                        contextDataVal = (contextDataVal shl 1) or (value and 1)
                        if (contextDataPosition == bitsPerChar - 1) {
                            contextDataPosition = 0
                            contextData.append(getCharFromInt(contextDataVal))
                            contextDataVal = 0
                        } else {
                            contextDataPosition++
                        }
                        value = value ushr 1
                    }
                }
                contextEnlargeIn--
                if (contextEnlargeIn == 0) {
                    contextEnlargeIn = 1 shl contextNumBits
                    contextNumBits++
                }
                contextDictionaryToCreate.remove(contextW)
            } else {
                value = contextDictionary[contextW] ?: 0
                for (i in 0 until contextNumBits) {
                    contextDataVal = (contextDataVal shl 1) or (value and 1)
                    if (contextDataPosition == bitsPerChar - 1) {
                        contextDataPosition = 0
                        contextData.append(getCharFromInt(contextDataVal))
                        contextDataVal = 0
                    } else {
                        contextDataPosition++
                    }
                    value = value ushr 1
                }
            }
            contextEnlargeIn--
            if (contextEnlargeIn == 0) {
                contextEnlargeIn = 1 shl contextNumBits
                contextNumBits++
            }
        }

        // Mark the end of the stream (marker = 2)
        value = 2
        for (i in 0 until contextNumBits) {
            contextDataVal = (contextDataVal shl 1) or (value and 1)
            if (contextDataPosition == bitsPerChar - 1) {
                contextDataPosition = 0
                contextData.append(getCharFromInt(contextDataVal))
                contextDataVal = 0
            } else {
                contextDataPosition++
            }
            value = value ushr 1
        }

        // Flush the last char
        while (true) {
            contextDataVal = contextDataVal shl 1
            if (contextDataPosition == bitsPerChar - 1) {
                contextData.append(getCharFromInt(contextDataVal))
                break
            } else {
                contextDataPosition++
            }
        }

        return contextData.toString()
    }

    // =========================================================================
    // Internal Core Decompression Algorithm
    // =========================================================================

    private inline fun decompressInternal(
        length: Int,
        resetValue: Int,
        getNextValue: (Int) -> Int
    ): String? {
        if (length == 0) return null

        val dictionary = ArrayList<String>(128)
        dictionary.add("") // 0
        dictionary.add("") // 1
        dictionary.add("") // 2

        var enlargeIn = 4
        var dictSize = 4
        var numBits = 3
        var entry: String
        val result = java.lang.StringBuilder()
        var w: String
        var bits: Int
        var resb: Int
        var maxpower: Int
        var power: Int
        var c: Int

        var dataVal = getNextValue(0)
        var dataPosition = resetValue
        var dataIndex = 1

        // Read initial symbol (2 bits)
        bits = 0
        maxpower = 4
        power = 1
        while (power != maxpower) {
            resb = dataVal and dataPosition
            dataPosition = dataPosition ushr 1
            if (dataPosition == 0) {
                dataPosition = resetValue
                dataVal = if (dataIndex < length) getNextValue(dataIndex++) else 0
            }
            if (resb > 0) bits = bits or power
            power = power shl 1
        }

        val next = bits
        val initialChar: String = when (next) {
            0 -> {
                bits = 0
                maxpower = 256
                power = 1
                while (power != maxpower) {
                    resb = dataVal and dataPosition
                    dataPosition = dataPosition ushr 1
                    if (dataPosition == 0) {
                        dataPosition = resetValue
                        dataVal = if (dataIndex < length) getNextValue(dataIndex++) else 0
                    }
                    if (resb > 0) bits = bits or power
                    power = power shl 1
                }
                bits.toChar().toString()
            }
            1 -> {
                bits = 0
                maxpower = 65536
                power = 1
                while (power != maxpower) {
                    resb = dataVal and dataPosition
                    dataPosition = dataPosition ushr 1
                    if (dataPosition == 0) {
                        dataPosition = resetValue
                        dataVal = if (dataIndex < length) getNextValue(dataIndex++) else 0
                    }
                    if (resb > 0) bits = bits or power
                    power = power shl 1
                }
                bits.toChar().toString()
            }
            2 -> return ""
            else -> return null
        }

        dictionary.add(initialChar) // index 3
        w = initialChar
        result.append(initialChar)

        while (true) {
            if (dataIndex > length) {
                return ""
            }

            bits = 0
            maxpower = 1 shl numBits
            power = 1
            while (power != maxpower) {
                resb = dataVal and dataPosition
                dataPosition = dataPosition ushr 1
                if (dataPosition == 0) {
                    dataPosition = resetValue
                    dataVal = if (dataIndex < length) getNextValue(dataIndex++) else 0
                }
                if (resb > 0) bits = bits or power
                power = power shl 1
            }

            c = bits
            when (c) {
                0 -> {
                    bits = 0
                    maxpower = 256
                    power = 1
                    while (power != maxpower) {
                        resb = dataVal and dataPosition
                        dataPosition = dataPosition ushr 1
                        if (dataPosition == 0) {
                            dataPosition = resetValue
                            dataVal = if (dataIndex < length) getNextValue(dataIndex++) else 0
                        }
                        if (resb > 0) bits = bits or power
                        power = power shl 1
                    }
                    dictionary.add(bits.toChar().toString())
                    c = dictSize++
                    enlargeIn--
                }
                1 -> {
                    bits = 0
                    maxpower = 65536
                    power = 1
                    while (power != maxpower) {
                        resb = dataVal and dataPosition
                        dataPosition = dataPosition ushr 1
                        if (dataPosition == 0) {
                            dataPosition = resetValue
                            dataVal = if (dataIndex < length) getNextValue(dataIndex++) else 0
                        }
                        if (resb > 0) bits = bits or power
                        power = power shl 1
                    }
                    dictionary.add(bits.toChar().toString())
                    c = dictSize++
                    enlargeIn--
                }
                2 -> return result.toString()
            }

            if (enlargeIn == 0) {
                enlargeIn = 1 shl numBits
                numBits++
            }

            entry = when {
                c < dictionary.size -> dictionary[c]
                c == dictSize -> w + w[0]
                else -> return null
            }

            result.append(entry)

            // Add w + entry[0] to the dictionary
            dictionary.add(w + entry[0])
            dictSize++
            enlargeIn--

            w = entry

            if (enlargeIn == 0) {
                enlargeIn = 1 shl numBits
                numBits++
            }
        }
    }
}

// =============================================================================
// Kotlin Idiomatic Extension Functions
// =============================================================================

inline fun String?.lzCompressToEncodedURIComponent(): String = LZString.compressToEncodedURIComponent(this)
inline fun String?.lzDecompressFromEncodedURIComponent(): String? = LZString.decompressFromEncodedURIComponent(this)

inline fun String?.lzCompressToBase64(): String = LZString.compressToBase64(this)
inline fun String?.lzDecompressFromBase64(): String? = LZString.decompressFromBase64(this)

inline fun String?.lzCompressToUTF16(): String = LZString.compressToUTF16(this)
inline fun String?.lzDecompressFromUTF16(): String? = LZString.decompressFromUTF16(this)

inline fun String?.lzCompress(): String = LZString.compress(this)
inline fun String?.lzDecompress(): String? = LZString.decompress(this)

inline fun String?.lzCompressToByteArray(): ByteArray = LZString.compressToByteArray(this)
inline fun ByteArray?.lzDecompressToString(): String? = LZString.decompressFromByteArray(this)
