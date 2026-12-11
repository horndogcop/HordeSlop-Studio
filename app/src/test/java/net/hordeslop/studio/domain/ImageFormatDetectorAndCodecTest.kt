package net.hordeslop.studio.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

class ImageFormatDetectorAndCodecTest {

    @Test
    fun detectMagicBytesForSupportedImageFormats() {
        val webp = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val gif89a = "GIF89a".toByteArray(Charsets.US_ASCII)
        val gif87a = "GIF87a".toByteArray(Charsets.US_ASCII)

        assertTrue(ImageFormatDetector.isWebp(webp))
        assertEquals(ImageContainerFormat.WEBP, ImageFormatDetector.detectFromBytes(webp))

        assertTrue(ImageFormatDetector.isPng(png))
        assertEquals(ImageContainerFormat.PNG, ImageFormatDetector.detectFromBytes(png))

        assertTrue(ImageFormatDetector.isJpeg(jpeg))
        assertEquals(ImageContainerFormat.JPEG, ImageFormatDetector.detectFromBytes(jpeg))

        assertTrue(ImageFormatDetector.isGif(gif89a))
        assertTrue(ImageFormatDetector.isGif(gif87a))
        assertEquals(ImageContainerFormat.GIF, ImageFormatDetector.detectFromBytes(gif89a))

        assertFalse(ImageFormatDetector.isWebp(byteArrayOf(1, 2, 3)))
        assertFalse(ImageFormatDetector.isPng(byteArrayOf(0x89.toByte(), 0x50)))
        assertFalse(ImageFormatDetector.isJpeg(byteArrayOf(0xFF.toByte(), 0xD8.toByte())))
        assertFalse(ImageFormatDetector.isGif("GIF80a".toByteArray(Charsets.US_ASCII)))
        assertNull(ImageFormatDetector.detectFromBytes(null))
        assertNull(ImageFormatDetector.detectFromBytes("NOT_AN_IMAGE".toByteArray()))
    }

    @Test
    fun detectFormatFromPathAndMimeType() {
        assertEquals(ImageContainerFormat.PNG, ImageFormatDetector.detectFromPathOrName("/tmp/Sample.PNG"))
        assertEquals(ImageContainerFormat.JPEG, ImageFormatDetector.detectFromPathOrName("photo.JPEG"))
        assertEquals(ImageContainerFormat.JPEG, ImageFormatDetector.detectFromPathOrName("photo.jpg"))
        assertEquals(ImageContainerFormat.GIF, ImageFormatDetector.detectFromPathOrName("anim.gif"))
        assertEquals(ImageContainerFormat.WEBP, ImageFormatDetector.detectFromPathOrName("render.webp"))
        assertNull(ImageFormatDetector.detectFromPathOrName("archive.bin"))
        assertNull(ImageFormatDetector.detectFromPathOrName("   "))

        assertEquals("png", ImageFormatDetector.extensionForMimeType("image/png"))
        assertEquals("jpg", ImageFormatDetector.extensionForMimeType("image/jpeg"))
        assertEquals("jpg", ImageFormatDetector.extensionForMimeType("IMAGE/JPG"))
        assertEquals("gif", ImageFormatDetector.extensionForMimeType("image/gif"))
        assertEquals("webp", ImageFormatDetector.extensionForMimeType("application/octet-stream"))
    }

    @Test
    fun base64EncodeAndDecodeSupportsStandardAndUrlSafeStrictly() {
        val raw = byteArrayOf(0x00, 0x10, 0x83.toByte(), 0x10, 0x51, 0x87.toByte(), 0x20, 0x92.toByte(), 0x8B.toByte(), 0xFF.toByte())

        val stdPadded = PayloadCodec.encodeBase64(raw, urlSafe = false, padding = true)
        assertTrue(stdPadded.endsWith("=="))
        assertArrayEquals(raw, PayloadCodec.decodeBase64Any(stdPadded))

        val urlUnpadded = PayloadCodec.encodeBase64(raw, urlSafe = true, padding = false)
        assertFalse(urlUnpadded.contains('='))
        assertArrayEquals(raw, PayloadCodec.fromBase64Url(urlUnpadded))

        assertNull(PayloadCodec.fromBase64Url(stdPadded))
        assertNull(PayloadCodec.decodeBase64Any("mixed+char_s=="))
        assertNull(PayloadCodec.decodeBase64Any("QUJ=")) // non-zero trailing pad bits
        assertNull(PayloadCodec.decodeBase64Any("abc de"))
    }

    @Test
    fun deflateAndInflateRoundTripsAndEnforcesSizeBounds() {
        val payload = "prompt=masterpiece, high detail&steps=30".toByteArray(Charsets.UTF_8)
        val rawDeflated = PayloadCodec.deflateRaw(payload)
        assertArrayEquals(payload, PayloadCodec.inflateRawOrZlib(rawDeflated, maxBytes = 4096))

        val zlibDeflated = compressZlib("zTXt metadata payload".repeat(50).toByteArray(Charsets.UTF_8))
        val paddedContainer = byteArrayOf(0x01, 0x02) + zlibDeflated + byteArrayOf(0x03, 0x04)

        val inflatedSlice = PayloadCodec.inflateZlibUtf8(
            bytes = paddedContainer,
            offset = 2,
            length = zlibDeflated.size,
            maxBytes = 4096,
        )
        assertEquals("zTXt metadata payload".repeat(50), inflatedSlice)

        // Enforce strict maxBytes cap against oversized / ZIP-bomb payloads
        assertNull(
            PayloadCodec.inflateZlibUtf8(
                bytes = zlibDeflated,
                maxBytes = 64,
            ),
        )
        // Corrupt/truncated zlib returns null cleanly
        assertNull(PayloadCodec.inflateZlibUtf8(bytes = zlibDeflated.copyOf(4)))
    }

    @Test
    fun percentDecodeHandlesUtf8AndPlusBehavior() {
        assertEquals("hello world!", PayloadCodec.percentDecode("hello+world%21", decodePlusAsSpace = true))
        assertEquals("a+b=c", PayloadCodec.percentDecode("a+b%3Dc", decodePlusAsSpace = false))
        assertEquals("café", PayloadCodec.percentDecode("caf%C3%A9", decodePlusAsSpace = false))
    }

    private fun compressZlib(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, false)
        return try {
            deflater.setInput(input)
            deflater.finish()
            val buf = ByteArray(1024)
            val bos = ByteArrayOutputStream()
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n > 0) bos.write(buf, 0, n) else if (deflater.needsInput()) break
            }
            bos.toByteArray()
        } finally {
            deflater.end()
        }
    }
}
