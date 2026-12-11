package net.hordeslop.studio.ui.screens

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.domain.ImageMetadataExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GalleryIoOperationsTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun buildPngWithMetadata(prompt: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) // PNG header

        fun writeChunk(type: String, data: ByteArray) {
            val typeBytes = type.toByteArray(Charsets.US_ASCII)
            out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(data.size).array())
            out.write(typeBytes)
            out.write(data)
            val crc = CRC32()
            crc.update(typeBytes)
            crc.update(data)
            out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc.value.toInt()).array())
        }

        // IHDR
        val ihdr = ByteBuffer.allocate(13).order(ByteOrder.BIG_ENDIAN)
            .putInt(512).putInt(512).put(8).put(6).put(0).put(0).put(0).array()
        writeChunk("IHDR", ihdr)

        // tEXt with prompt and parameters
        val textPayload = "parameters\u0000$prompt\nSteps: 25, CFG scale: 7.5, Seed: 12345".toByteArray(Charsets.UTF_8)
        writeChunk("tEXt", textPayload)

        // IDAT
        writeChunk("IDAT", byteArrayOf(1, 2, 3, 4))

        // IEND
        writeChunk("IEND", ByteArray(0))

        return out.toByteArray()
    }

    @Test
    fun saveJsonExportToUri_writesValidJsonOnIoDispatcher() = runBlocking {
        val targetFile = File.createTempFile("hordeslop_export_", ".json", context.cacheDir)
        targetFile.deleteOnExit()

        val jsonContent = """
            {
              "prompt": "cyberpunk city, neon lights",
              "model": "SDXL 1.0",
              "seed": 987654
            }
        """.trimIndent()

        val result = saveJsonExportToUri(context, Uri.fromFile(targetFile), jsonContent)
        assertTrue("Expected saveJsonExportToUri to succeed", result.isSuccess)
        assertEquals(jsonContent, targetFile.readText(Charsets.UTF_8))
    }

    @Test
    fun saveJsonExportToUri_unwritableUri_returnsFailureInsteadOfSwallowing() = runBlocking {
        // Attempting to write to an unhandled content scheme returns failure Result with error details
        val invalidUri = Uri.parse("content://net.hordeslop.studio.unhandled/test.json")

        val result = saveJsonExportToUri(context, invalidUri, """{"test": true}""")
        assertTrue("Expected saveJsonExportToUri to fail for unwritable URI", result.isFailure)
        assertNotNull(result.exceptionOrNull())
    }

    @Test
    fun extractFromUri_readsAndExtractsMetadataOnIoDispatcher() = runBlocking {
        val prompt = "a majestic robotic dragon flying over snowy mountains"
        val pngBytes = buildPngWithMetadata(prompt)

        val imageFile = File.createTempFile("test_meta_", ".png", context.cacheDir)
        imageFile.deleteOnExit()
        imageFile.writeBytes(pngBytes)

        val metadata = ImageMetadataExtractor.extractFromUri(context, Uri.fromFile(imageFile))
        assertEquals("PNG", metadata.format)
        assertTrue(metadata.prompt.contains("robotic dragon"))
        assertEquals(25, metadata.steps)
        assertEquals("12345", metadata.seed)
    }

    @Test
    fun extractFromUri_missingOrInaccessibleUri_returnsSafeUnknownMetadata() = runBlocking {
        val missingUri = Uri.parse("content://net.hordeslop.studio.unhandled/missing.png")

        val metadata = ImageMetadataExtractor.extractFromUri(context, missingUri)
        assertEquals("Unknown", metadata.format)
        assertEquals("None", metadata.generatorSource)
        assertEquals("Unable to read file", metadata.rawMetadataText)
    }
}
