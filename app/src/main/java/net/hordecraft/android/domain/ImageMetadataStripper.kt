package net.hordeslop.studio.domain

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object ImageMetadataStripper {
    private const val VP8X_EXIF_FLAG = 0x08
    private const val VP8X_XMP_FLAG = 0x04

    fun hasEmbeddedMetadata(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        if (hasWebpMetadataChunks(bytes)) return true
        if (hasPngMetadataChunks(bytes)) return true
        return ImageMetadataExtractor.extractFromBytes(bytes).hasMeaningfulMetadata
    }

    fun stripMetadata(bytes: ByteArray): ByteArray {
        if (bytes.size < 12) return bytes
        return when {
            isWebp(bytes) -> stripWebpMetadata(bytes)
            isPng(bytes) -> stripPngMetadata(bytes)
            isJpeg(bytes) -> stripJpegMetadata(bytes)
            else -> bytes
        }
    }

    private fun isWebp(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()

    private fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()

    private fun isJpeg(bytes: ByteArray): Boolean =
        bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()

    private fun hasWebpMetadataChunks(bytes: ByteArray): Boolean {
        if (!isWebp(bytes)) return false
        var offset = 12
        while (offset + 8 <= bytes.size) {
            val tag = String(bytes, offset, 4, Charsets.US_ASCII)
            val length = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (length < 0) break
            val dataEnd = offset.toLong() + 8L + length.toLong()
            if (dataEnd > bytes.size.toLong()) break
            if ((tag == "EXIF" || tag == "XMP ") && length > 0) {
                return true
            }
            val paddedEnd = dataEnd + (length % 2)
            if (paddedEnd > Int.MAX_VALUE) break
            offset = paddedEnd.toInt()
        }
        return false
    }

    private fun hasPngMetadataChunks(bytes: ByteArray): Boolean {
        if (!isPng(bytes)) return false
        var offset = 8
        while (offset + 8 <= bytes.size) {
            val length = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int
            val type = String(bytes, offset + 4, 4, Charsets.US_ASCII)
            if (length < 0) break
            val chunkEnd = offset.toLong() + 12L + length.toLong()
            if (chunkEnd > bytes.size.toLong()) break
            if ((type == "tEXt" || type == "zTXt" || type == "iTXt" || type == "eXIf") && length > 0) {
                return true
            }
            if (type == "IEND") break
            offset = chunkEnd.toInt()
        }
        return false
    }

    private fun stripWebpMetadata(bytes: ByteArray): ByteArray {
        val bodyOut = ByteArrayOutputStream(bytes.size)
        var changed = false
        var offset = 12
        while (offset + 8 <= bytes.size) {
            val tag = String(bytes, offset, 4, Charsets.US_ASCII)
            val length = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (length < 0) return bytes
            val dataOffset = offset + 8
            val dataEndLong = dataOffset.toLong() + length.toLong()
            if (dataEndLong > bytes.size.toLong()) return bytes
            val dataEnd = dataEndLong.toInt()

            if (tag == "EXIF" || tag == "XMP ") {
                changed = true
            } else {
                bodyOut.write(bytes, offset, 8)
                if (tag == "VP8X" && length >= 1) {
                    val originalFlags = bytes[dataOffset].toInt() and 0xFF
                    val updatedFlags = originalFlags and (VP8X_EXIF_FLAG or VP8X_XMP_FLAG).inv()
                    if (updatedFlags != originalFlags) {
                        changed = true
                    }
                    bodyOut.write(updatedFlags)
                    if (length > 1) {
                        bodyOut.write(bytes, dataOffset + 1, length - 1)
                    }
                } else {
                    bodyOut.write(bytes, dataOffset, length)
                }
                if (length % 2 == 1) {
                    bodyOut.write(0)
                }
            }

            val nextOffsetLong = dataEndLong + (length % 2)
            if (nextOffsetLong > bytes.size.toLong()) break
            offset = nextOffsetLong.toInt()
        }

        if (!changed) return bytes

        val chunkBytes = bodyOut.toByteArray()
        val totalRiffPayload = 4 + chunkBytes.size
        val result = ByteArrayOutputStream(12 + chunkBytes.size)
        result.write(byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte()))
        result.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(totalRiffPayload).array())
        result.write(byteArrayOf('W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte()))
        result.write(chunkBytes)
        return result.toByteArray()
    }

    private fun stripPngMetadata(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(bytes.size)
        out.write(bytes, 0, 8)
        var changed = false
        var offset = 8
        while (offset + 12 <= bytes.size) {
            val length = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int
            val type = String(bytes, offset + 4, 4, Charsets.US_ASCII)
            if (length < 0) return bytes
            val chunkTotalLong = 12L + length.toLong()
            if (offset.toLong() + chunkTotalLong > bytes.size.toLong()) return bytes
            val chunkTotal = chunkTotalLong.toInt()

            if (type == "tEXt" || type == "zTXt" || type == "iTXt" || type == "eXIf") {
                changed = true
            } else {
                out.write(bytes, offset, chunkTotal)
            }
            offset += chunkTotal
            if (type == "IEND") break
        }
        return if (changed) out.toByteArray() else bytes
    }

    private fun stripJpegMetadata(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(bytes.size)
        out.write(bytes, 0, 2) // SOI
        var changed = false
        var offset = 2
        while (offset < bytes.size) {
            if (bytes[offset] != 0xFF.toByte()) return bytes
            var markerOffset = offset + 1
            while (markerOffset < bytes.size && bytes[markerOffset] == 0xFF.toByte()) {
                markerOffset++
            }
            if (markerOffset >= bytes.size) return bytes
            val marker = bytes[markerOffset].toInt() and 0xFF

            if (marker == 0xDA || marker == 0xD9) {
                out.write(bytes, offset, bytes.size - offset)
                break
            }
            if (marker == 0x00 || marker == 0x01 || marker in 0xD0..0xD8) {
                val segLen = (markerOffset + 1) - offset
                out.write(bytes, offset, segLen)
                offset = markerOffset + 1
                continue
            }

            if (markerOffset + 2 >= bytes.size) return bytes
            val len = ((bytes[markerOffset + 1].toInt() and 0xFF) shl 8) or (bytes[markerOffset + 2].toInt() and 0xFF)
            if (len < 2) return bytes
            val nextOffset = markerOffset + 1 + len
            if (nextOffset > bytes.size) return bytes

            if (marker == 0xFE || marker == 0xE1) {
                changed = true
            } else {
                out.write(bytes, offset, nextOffset - offset)
            }
            offset = nextOffset
        }
        return if (changed) out.toByteArray() else bytes
    }
}
