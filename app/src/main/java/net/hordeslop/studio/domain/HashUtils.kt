package net.hordeslop.studio.domain

import java.security.MessageDigest

private const val HEX_DIGITS = "0123456789abcdef"

/**
 * Computes the lowercase hexadecimal SHA-256 digest of [input] encoded as UTF-8.
 * Uses a fixed nibble lookup table so output is deterministic across locales.
 */
fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(input.toByteArray(Charsets.UTF_8))
    return buildString(digest.size * 2) {
        for (byte in digest) {
            val value = byte.toInt() and 0xFF
            append(HEX_DIGITS[value ushr 4])
            append(HEX_DIGITS[value and 0x0F])
        }
    }
}
