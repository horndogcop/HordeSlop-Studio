package net.hordeslop.studio.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

class ImageContainerScannerAndStripperTest {

    @Test
    fun pngWalkerAndStripperHandleMetadataAndOverflowBounds() {
        val pngWithMetadata = buildPng(
            "IHDR" to ByteBuffer.allocate(13).order(ByteOrder.BIG_ENDIAN)
                .putInt(640).putInt(480).put(8).put(6).put(0).put(0).put(0).array(),
            "tEXt" to "parameters\u0000masterpiece\nSteps: 20, CFG scale: 7, Seed: 42".toByteArray(Charsets.UTF_8),
            "IDAT" to byteArrayOf(1, 2, 3, 4),
            "IEND" to ByteArray(0),
        )

        val chunkTypes = mutableListOf<String>()
        val completed = ImageContainerScanner.forEachPngChunk(pngWithMetadata) { type, _, _, _ ->
            chunkTypes += type
            true
        }
        assertTrue(completed)
        assertEquals(listOf("IHDR", "tEXt", "IDAT", "IEND"), chunkTypes)
        assertTrue(ImageMetadataStripper.hasEmbeddedMetadata(pngWithMetadata))

        val stripped = ImageMetadataStripper.stripMetadata(pngWithMetadata)
        assertFalse(ImageMetadataStripper.hasEmbeddedMetadata(stripped))
        val strippedTypes = mutableListOf<String>()
        assertTrue(
            ImageContainerScanner.forEachPngChunk(stripped) { type, _, _, _ ->
                strippedTypes += type
                true
            },
        )
        assertEquals(listOf("IHDR", "IDAT", "IEND"), strippedTypes)

        // Signed 32-bit length overflow (Int.MAX_VALUE) must abort safely and leave bytes unchanged
        val overflowingPng = buildPng("IHDR" to ByteArray(13), "IEND" to ByteArray(0)).copyOf()
        ByteBuffer.wrap(overflowingPng, 8, 4).order(ByteOrder.BIG_ENDIAN).putInt(Int.MAX_VALUE)
        assertFalse(ImageContainerScanner.forEachPngChunk(overflowingPng) { _, _, _, _ -> true })
        assertArrayEquals(overflowingPng, ImageMetadataStripper.stripMetadata(overflowingPng))
    }

    @Test
    fun webpWalkerAndStripperHandleOddPaddingFlagsAndTruncatedChunks() {
        val vp8xPayload = ByteArray(10).apply { this[0] = 0x0C } // EXIF + XMP flags
        val webpWithMeta = buildWebp(
            "VP8X" to vp8xPayload,
            "VP8 " to ByteArray(11), // odd payload length exercises RIFF 2-byte pad handling
            "EXIF" to "{\"prompt\":\"castle\"}".toByteArray(Charsets.UTF_8),
            "XMP " to "<x:xmpmeta/>".toByteArray(Charsets.UTF_8),
        )

        val visited = mutableListOf<String>()
        assertTrue(
            ImageContainerScanner.forEachWebpChunk(webpWithMeta) { tag, _, _, _, _ ->
                visited += tag
                true
            },
        )
        assertEquals(listOf("VP8X", "VP8 ", "EXIF", "XMP "), visited)
        assertTrue(ImageMetadataStripper.hasEmbeddedMetadata(webpWithMeta))

        val stripped = ImageMetadataStripper.stripMetadata(webpWithMeta)
        assertFalse(ImageMetadataStripper.hasEmbeddedMetadata(stripped))
        val strippedTags = mutableListOf<String>()
        assertTrue(
            ImageContainerScanner.forEachWebpChunk(stripped) { tag, dataOffset, _, _, _ ->
                strippedTags += tag
                if (tag == "VP8X") {
                    assertEquals(0, stripped[dataOffset].toInt() and 0x0C)
                }
                true
            },
        )
        assertEquals(listOf("VP8X", "VP8 "), strippedTags)
        val expectedRiffSize = stripped.size - 8
        assertEquals(
            expectedRiffSize,
            ByteBuffer.wrap(stripped, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int,
        )

        // Truncated trailing chunk header aborts scan and returns original bytes untouched
        val truncatedWebp = webpWithMeta.copyOf(webpWithMeta.size - 3)
        assertFalse(ImageContainerScanner.forEachWebpChunk(truncatedWebp) { _, _, _, _, _ -> true })
        assertArrayEquals(truncatedWebp, ImageMetadataStripper.stripMetadata(truncatedWebp))
    }

    @Test
    fun jpegWalkerAndStripperPreserveScanEoiAndRejectMalformedLengths() {
        val comPayload = "{\"prompt\":\"aurora borealis\"}".toByteArray(Charsets.UTF_8)
        val app1Payload = "Exif\u0000\u0000dummy".toByteArray(Charsets.UTF_8)
        val sof0Payload = byteArrayOf(8, 0x02, 0x00, 0x02, 0x00, 3)
        val jpegWithMeta = buildJpeg(
            segments = listOf(
                0xE0 to byteArrayOf('J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0),
                0xFE to comPayload,
                0xE1 to app1Payload,
                0xC0 to sof0Payload,
            ),
            scanData = byteArrayOf(0x11, 0x22, 0x33),
        )

        val markers = mutableListOf<Int>()
        assertTrue(
            ImageContainerScanner.forEachJpegSegment(jpegWithMeta) { marker, _, _, _, _ ->
                markers += marker
                true
            },
        )
        assertEquals(listOf(0xE0, 0xFE, 0xE1, 0xC0, 0xDA), markers)

        val extracted = ImageMetadataExtractor.extractFromBytes(jpegWithMeta)
        assertEquals("aurora borealis", extracted.prompt)
        assertEquals(512, extracted.width)
        assertEquals(512, extracted.height)

        val stripped = ImageMetadataStripper.stripMetadata(jpegWithMeta)
        val strippedMarkers = mutableListOf<Int>()
        assertTrue(
            ImageContainerScanner.forEachJpegSegment(stripped) { marker, _, _, _, _ ->
                strippedMarkers += marker
                true
            },
        )
        assertEquals(listOf(0xE0, 0xC0, 0xDA), strippedMarkers)
        assertEquals(0xFF.toByte(), stripped[stripped.size - 2])
        assertEquals(0xD9.toByte(), stripped[stripped.size - 1])

        // Standalone trailing EOI (0xFF 0xD9) must also be visited and preserved
        val eoiOnlyJpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(),
            0xFF.toByte(), 0xFE.toByte(), 0x00, 0x0A,
            'h'.code.toByte(), 'i'.code.toByte(), 'd'.code.toByte(), 'e'.code.toByte(),
            't'.code.toByte(), 'e'.code.toByte(), 's'.code.toByte(), 't'.code.toByte(),
            0xFF.toByte(), 0xD9.toByte(),
        )
        val strippedEoiOnly = ImageMetadataStripper.stripMetadata(eoiOnlyJpeg)
        assertArrayEquals(
            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()),
            strippedEoiOnly,
        )

        // Segment length < 2 is malformed and aborts scan safely
        val invalidLengthJpeg = jpegWithMeta.copyOf().apply {
            this[4] = 0x00
            this[5] = 0x01
        }
        assertFalse(ImageContainerScanner.forEachJpegSegment(invalidLengthJpeg) { _, _, _, _, _ -> true })
        assertArrayEquals(invalidLengthJpeg, ImageMetadataStripper.stripMetadata(invalidLengthJpeg))
    }

    private fun buildPng(vararg chunks: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        chunks.forEach { (type, data) ->
            val typeBytes = type.toByteArray(Charsets.US_ASCII)
            out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(data.size).array())
            out.write(typeBytes)
            out.write(data)
            val crc = CRC32().apply {
                update(typeBytes)
                update(data)
            }.value.toInt()
            out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc).array())
        }
        return out.toByteArray()
    }

    private fun buildWebp(vararg chunks: Pair<String, ByteArray>): ByteArray {
        val body = ByteArrayOutputStream()
        chunks.forEach { (tag, data) ->
            body.write(tag.toByteArray(Charsets.US_ASCII))
            body.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(data.size).array())
            body.write(data)
            if (data.size % 2 == 1) body.write(0)
        }
        val bodyBytes = body.toByteArray()
        val out = ByteArrayOutputStream(12 + bodyBytes.size)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(4 + bodyBytes.size).array())
        out.write("WEBP".toByteArray(Charsets.US_ASCII))
        out.write(bodyBytes)
        return out.toByteArray()
    }

    private fun buildJpeg(segments: List<Pair<Int, ByteArray>>, scanData: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0xFF)
        out.write(0xD8)
        segments.forEach { (marker, payload) ->
            out.write(0xFF)
            out.write(marker and 0xFF)
            val len = payload.size + 2
            out.write((len shr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(payload)
        }
        out.write(0xFF)
        out.write(0xDA)
        out.write(scanData)
        out.write(0xFF)
        out.write(0xD9)
        return out.toByteArray()
    }
}
