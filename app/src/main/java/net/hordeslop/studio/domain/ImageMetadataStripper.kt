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
            ImageFormatDetector.isWebp(bytes) -> stripWebpMetadata(bytes)
            ImageFormatDetector.isPng(bytes) -> stripPngMetadata(bytes)
            ImageFormatDetector.isJpeg(bytes) -> stripJpegMetadata(bytes)
            else -> bytes
        }
    }

    private fun hasWebpMetadataChunks(bytes: ByteArray): Boolean {
        var found = false
        ImageContainerScanner.forEachWebpChunk(bytes) { tag, _, length, _, _ ->
            if ((tag == "EXIF" || tag == "XMP ") && length > 0) {
                found = true
                false
            } else {
                true
            }
        }
        return found
    }

    private fun hasPngMetadataChunks(bytes: ByteArray): Boolean {
        var found = false
        ImageContainerScanner.forEachPngChunk(bytes) { type, _, length, _ ->
            if ((type == "tEXt" || type == "zTXt" || type == "iTXt" || type == "eXIf") && length > 0) {
                found = true
                false
            } else {
                true
            }
        }
        return found
    }

    private fun stripWebpMetadata(bytes: ByteArray): ByteArray {
        val bodyOut = ByteArrayOutputStream(bytes.size)
        var changed = false
        val completed = ImageContainerScanner.forEachWebpChunk(bytes) { tag, dataOffset, length, _, _ ->
            if (tag == "EXIF" || tag == "XMP ") {
                changed = true
            } else {
                val chunkOffset = dataOffset - 8
                bodyOut.write(bytes, chunkOffset, 8)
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
            true
        }

        if (!completed || !changed) return bytes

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
        val completed = ImageContainerScanner.forEachPngChunk(bytes) { type, dataOffset, _, chunkEnd ->
            if (type == "tEXt" || type == "zTXt" || type == "iTXt" || type == "eXIf") {
                changed = true
            } else {
                val chunkOffset = dataOffset - 8
                out.write(bytes, chunkOffset, chunkEnd - chunkOffset)
            }
            true
        }
        return if (completed && changed) out.toByteArray() else bytes
    }

    private fun stripJpegMetadata(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(bytes.size)
        out.write(bytes, 0, 2) // SOI
        var changed = false
        val completed = ImageContainerScanner.forEachJpegSegment(bytes) { marker, headerOffset, _, _, segmentEnd ->
            if (marker == 0xFE || marker == 0xE1) {
                changed = true
            } else {
                out.write(bytes, headerOffset, segmentEnd - headerOffset)
            }
            true
        }
        return if (completed && changed) out.toByteArray() else bytes
    }
}
