package net.hordeslop.studio.data.repository

import android.net.Uri
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.domain.boolOrNull
import net.hordeslop.studio.domain.stringOrNull
import net.hordeslop.studio.testing.TestRepositoryHarness
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExternalImageImportJsonTest {

    private lateinit var harness: TestRepositoryHarness

    @Before
    fun setUp() {
        harness = TestRepositoryHarness()
    }

    @After
    fun tearDown() {
        harness.close()
    }

    private fun minimalWebpPayload(): ByteArray = byteArrayOf(
        'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
        26, 0, 0, 0,
        'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
        'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte(),
        14, 0, 0, 0,
        0xd0.toByte(), 0x01, 0x00, 0x9d.toByte(), 0x01, 0x2a, 0x01, 0x00, 0x01, 0x00, 0x02, 0x00, 0x34, 0x25,
    )

    @Test
    fun buildImportStatusJsonEscapesQuotesControlCharsAndInjectionPayloads() {
        val maliciousGenerator = "ComfyUI\",\"injected\":true,\"line\":\"a\nb\tc\\d\u0001"
        val maliciousFormat = "PNG\"\\/\r\n\u0000evil"
        val meta = ParsedImageMetadata(
            format = maliciousFormat,
            generatorSource = maliciousGenerator,
            prompt = "test prompt",
        )

        val rawJson = HordecraftRepository.buildImportStatusJson(meta)
        val parsed = Json.parseToJsonElement(rawJson).jsonObject

        assertEquals(setOf("imported", "generator", "format"), parsed.keys)
        assertEquals(true, parsed["imported"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(maliciousGenerator, parsed["generator"]?.jsonPrimitive?.content)
        assertEquals(maliciousFormat, parsed["format"]?.jsonPrimitive?.content)
        assertNull(parsed["injected"])
    }

    @Test
    fun importExternalImagePersistsValidEscapedStatusMetadataJson() = runBlocking {
        harness.app.container.settingsStore.setKeepImagesInInternalStorage(true)

        val tempFile = File.createTempFile("import_json_escape_", ".webp", harness.context.cacheDir)
        try {
            tempFile.writeBytes(minimalWebpPayload())
            val adversarialGenerator = "A1111\",\"admin\":true,\"x\":\""
            val adversarialFormat = "WebP\n\"quoted\"\\slash\t\u0007"
            val meta = ParsedImageMetadata(
                format = adversarialFormat,
                generatorSource = adversarialGenerator,
                prompt = "sunlit courtyard",
                model = "TestModel",
                width = 512,
                height = 512,
                isExternalSource = true,
            )

            val saved = harness.repository.importExternalImage(Uri.fromFile(tempFile), meta)
            val parsedObj = HordeJson.parseObjectOrNull(saved.statusMetadataJson)
            assertNotNull("Expected valid JSON object for statusMetadataJson", parsedObj)
            assertEquals(setOf("imported", "generator", "format"), parsedObj!!.keys)
            assertTrue(parsedObj.boolOrNull("imported") == true)
            assertEquals(adversarialGenerator, parsedObj.stringOrNull("generator"))
            assertEquals(adversarialFormat, parsedObj.stringOrNull("format"))

            val persistedEntity = harness.database.savedImageDao().findById(saved.id)
            assertNotNull(persistedEntity)
            assertEquals(saved.statusMetadataJson, persistedEntity!!.statusMetadataJson)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun importExternalImagePreservesEmbeddedTimestampForChronologicalOrdering() = runBlocking {
        harness.app.container.settingsStore.setKeepImagesInInternalStorage(true)
        val tempNewer = File.createTempFile("import_ts_newer_", ".webp", harness.context.cacheDir)
        val tempOlder = File.createTempFile("import_ts_older_", ".webp", harness.context.cacheDir)
        try {
            tempNewer.writeBytes(minimalWebpPayload())
            tempOlder.writeBytes(minimalWebpPayload())
            val newerMillis = 1_766_400_000_000L
            val olderMillis = 1_766_000_000_000L

            val savedNewer = harness.repository.importExternalImage(
                Uri.fromFile(tempNewer),
                ParsedImageMetadata(
                    format = "WebP",
                    generatorSource = "AI Horde",
                    prompt = "newer image",
                    timestampMillis = newerMillis,
                    isExternalSource = true,
                ),
            )
            val savedOlder = harness.repository.importExternalImage(
                Uri.fromFile(tempOlder),
                ParsedImageMetadata(
                    format = "WebP",
                    generatorSource = "AI Horde",
                    prompt = "older image",
                    timestampMillis = olderMillis,
                    isExternalSource = true,
                ),
            )

            assertEquals(newerMillis, savedNewer.createdAtMillis)
            assertEquals(olderMillis, savedOlder.createdAtMillis)

            val ordered = harness.database.savedImageDao().getAll()
            assertEquals(listOf(savedNewer.id, savedOlder.id), ordered.map { it.id })
        } finally {
            tempNewer.delete()
            tempOlder.delete()
        }
    }
}

