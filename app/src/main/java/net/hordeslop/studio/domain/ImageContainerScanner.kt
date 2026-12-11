package net.hordeslop.studio.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Robust binary container scanner providing shared PNG chunk, WebP RIFF chunk,
 * and JPEG segment traversal for both [ImageMetadataExtractor] and [ImageMetadataStripper].
 *
 * All offset/length bounds checks use 64-bit arithmetic to guard against signed 32-bit integer
 * overflow on malformed or hostile inputs.
 */
object ImageContainerScanner {

    /**
     * Walks PNG chunks sequentially starting after the 8-byte PNG signature.
     *
     * @return `true` if traversal reached `IEND`, EOF cleanly, or was halted early by [onChunk];
     * `false` if the signature is missing or a chunk header/length/CRC is truncated or malformed.
     */
    inline fun forEachPngChunk(
        bytes: ByteArray,
        onChunk: (type: String, dataOffset: Int, length: Int, chunkEnd: Int) -> Boolean,
    ): Boolean {
        if (!ImageFormatDetector.isPng(bytes)) return false
        var offset = 8 // skip PNG signature
        while (offset < bytes.size) {
            if (offset + 12 > bytes.size) return false
            val length = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int
            if (length < 0) return false
            val dataOffset = offset + 8
            val chunkEndLong = offset.toLong() + 12L + length.toLong()
            if (chunkEndLong > bytes.size.toLong()) return false
            val chunkEnd = chunkEndLong.toInt()
            val chunkType = String(bytes, offset + 4, 4, Charsets.US_ASCII)

            val continueScanning = onChunk(chunkType, dataOffset, length, chunkEnd)
            if (!continueScanning || chunkType == "IEND") return true

            offset = chunkEnd
        }
        return true
    }

    /**
     * Walks WebP RIFF subchunks sequentially starting after the 12-byte `RIFF....WEBP` header.
     *
     * @return `true` if traversal reached EOF cleanly or was halted early by [onChunk];
     * `false` if the header is missing or a chunk header/length is truncated or malformed.
     */
    inline fun forEachWebpChunk(
        bytes: ByteArray,
        onChunk: (tag: String, dataOffset: Int, length: Int, dataEnd: Int, paddedEnd: Int) -> Boolean,
    ): Boolean {
        if (!ImageFormatDetector.isWebp(bytes)) return false
        var offset = 12 // after "RIFF....WEBP"
        while (offset < bytes.size) {
            if (offset + 8 > bytes.size) return false
            val tag = String(bytes, offset, 4, Charsets.US_ASCII)
            val length = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (length < 0) return false
            val dataOffset = offset + 8
            val dataEndLong = dataOffset.toLong() + length.toLong()
            if (dataEndLong > bytes.size.toLong()) return false
            val dataEnd = dataEndLong.toInt()
            val paddedEndLong = dataEndLong + (length % 2).toLong()
            val paddedEnd = minOf(paddedEndLong, bytes.size.toLong()).toInt()

            val continueScanning = onChunk(tag, dataOffset, length, dataEnd, paddedEnd)
            if (!continueScanning) return true
            if (paddedEndLong > bytes.size.toLong()) {
                // Odd-length final chunk missing optional RIFF alignment byte at EOF:
                // its full payload has already been delivered to [onChunk].
                return true
            }

            offset = paddedEnd
        }
        return true
    }

    /**
     * Walks JPEG marker segments sequentially starting after the 2-byte `0xFFD8` SOI marker.
     * Stops after emitting `0xDA` (SOS) or `0xD9` (EOI).
     *
     * @param allowResync when `true`, advances past unexpected non-`0xFF` bytes before markers
     * (useful for best-effort extraction); when `false`, treats non-`0xFF` bytes before SOS as malformed.
     * @return `true` if traversal ended cleanly at SOS/EOI, EOF, or via early stop from [onSegment];
     * `false` if the SOI header is missing or a marker segment is truncated/malformed.
     */
    inline fun forEachJpegSegment(
        bytes: ByteArray,
        allowResync: Boolean = false,
        onSegment: (marker: Int, headerOffset: Int, payloadOffset: Int, payloadLength: Int, segmentEnd: Int) -> Boolean,
    ): Boolean {
        if (bytes.size < 2 || bytes[0] != 0xFF.toByte() || bytes[1] != 0xD8.toByte()) return false
        var offset = 2 // after SOI 0xFFD8
        while (offset < bytes.size) {
            if (bytes[offset] != 0xFF.toByte()) {
                if (!allowResync) return false
                offset++
                continue
            }
            var markerOffset = offset + 1
            while (markerOffset < bytes.size && bytes[markerOffset] == 0xFF.toByte()) {
                markerOffset++
            }
            if (markerOffset >= bytes.size) return false
            val marker = bytes[markerOffset].toInt() and 0xFF

            if (marker == 0xDA || marker == 0xD9) { // SOS or EOI
                onSegment(marker, offset, markerOffset + 1, bytes.size - (markerOffset + 1), bytes.size)
                return true
            }
            if (marker == 0x00 || marker == 0x01 || marker in 0xD0..0xD8) {
                val continueScanning = onSegment(marker, offset, markerOffset + 1, 0, markerOffset + 1)
                if (!continueScanning) return true
                offset = markerOffset + 1
                continue
            }

            if (markerOffset + 2 >= bytes.size) return false
            val len = ((bytes[markerOffset + 1].toInt() and 0xFF) shl 8) or (bytes[markerOffset + 2].toInt() and 0xFF)
            if (len < 2) return false
            val nextOffset = markerOffset + 1 + len
            if (nextOffset > bytes.size) return false

            val continueScanning = onSegment(marker, offset, markerOffset + 3, len - 2, nextOffset)
            if (!continueScanning) return true
            offset = nextOffset
        }
        return true
    }
}
