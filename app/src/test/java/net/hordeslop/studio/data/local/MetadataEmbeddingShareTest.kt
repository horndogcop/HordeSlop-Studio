package net.hordeslop.studio.data.local

import androidx.core.content.FileProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import net.hordeslop.studio.domain.ImageMetadataExtractor
import net.hordeslop.studio.domain.ImageMetadataStripper
import net.hordeslop.studio.domain.ImageMetadataTimestamp
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.ShareMetadataPreference
import net.hordeslop.studio.ui.screens.ShareMetadataDialog
import net.hordeslop.studio.ui.screens.ShareMetadataDialogTags
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MetadataEmbeddingShareTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var context: Context
    private lateinit var storageManager: WebpStorageManager

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        clearFileProviderCache()
        storageManager = WebpStorageManager(context)
    }

    private fun clearFileProviderCache() {
        val cacheField = FileProvider::class.java.getDeclaredField("sCache")
        cacheField.isAccessible = true

        @Suppress("UNCHECKED_CAST")
        val cache = cacheField.get(null) as MutableMap<String, Any>

        cache.clear()
    }

    private fun createValidWebpBytes(): ByteArray = byteArrayOf(
        'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
        26, 0, 0, 0,
        'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
        'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte(),
        14, 0, 0, 0,
        0xd0.toByte(), 0x01, 0x00, 0x9d.toByte(), 0x01, 0x2a, 0x01, 0x00, 0x01, 0x00, 0x02, 0x00, 0x34, 0x25,
    )

    private fun sampleSavedImage(generationId: String, uriString: String): SavedImage = SavedImage(
        id = "img_$generationId",
        requestId = "req_$generationId",
        generationId = generationId,
        fileUri = uriString,
        prompt = "misty pine forest at dawn",
        negativePrompt = "blurry, watermark",
        model = "Juggernaut XL",
        seed = "98765",
        steps = 28,
        cfg = 7.5f,
        clipSkip = 2,
        sampler = "k_dpmpp_2m",
        scheduler = "karras",
        width = 16,
        height = 16,
        destinationLabel = "App Storage/images",
        isFavorite = false,
        partialFromCancel = false,
        requestJson = "{}",
        statusMetadataJson = "{}",
        createdAtMillis = 1_000L,
    )

    private fun resolveSharedFileFromIntent(intent: Intent): File {
        val streamUri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            ?: error("Missing EXTRA_STREAM in share intent")
        assertTrue(
            "Expected FileProvider URI for shared copy, got $streamUri",
            streamUri.authority == "${context.packageName}.fileprovider",
        )
        // FileProvider path maps /shared_cache/ -> cacheDir/shared_images/
        val fileName = streamUri.lastPathSegment ?: error("Missing filename on $streamUri")
        val file = File(File(context.cacheDir, "shared_images"), fileName)
        assertTrue("Expected shared cache file to exist at ${file.absolutePath}", file.exists())
        return file
    }

    @Test
    fun saveGeneratedWebpRespectsEmbedMetadataSettingAndStripperCleansWebp() = runBlocking {
        val rawWebp = createValidWebpBytes()
        assertFalse(ImageMetadataStripper.hasEmbeddedMetadata(rawWebp))

        // 1. Save with embedding enabled -> metadata present
        val embeddedStored = storageManager.saveGeneratedWebp(
            rawBytes = rawWebp,
            generationId = "gen_embed_on",
            requestId = "req_1",
            prompt = "misty pine forest at dawn",
            negativePrompt = "blurry, watermark",
            model = "Juggernaut XL",
            seed = "98765",
            steps = 28,
            cfg = 7.5f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 16,
            height = 16,
            settings = AppSettings(
                keepImagesInInternalStorage = true,
                embedMetadataOnSave = true,
            ),
        )

        val embeddedBytes = File(Uri.parse(embeddedStored.uriString).path!!).readBytes()
        assertTrue(ImageMetadataStripper.hasEmbeddedMetadata(embeddedBytes))
        assertTrue(storageManager.hasEmbeddedMetadata(embeddedStored.uriString))
        val parsedEmbedded = ImageMetadataExtractor.extractFromBytes(embeddedBytes)
        assertEquals("HordeSlop Studio", parsedEmbedded.rawFields["Software"])
        assertEquals("misty pine forest at dawn", parsedEmbedded.rawFields["Description"])
        assertTrue(parsedEmbedded.hasMeaningfulMetadata)

        // 2. Stripping embedded bytes removes metadata while keeping valid RIFF WebP container
        val strippedBytes = ImageMetadataStripper.stripMetadata(embeddedBytes)
        assertFalse(ImageMetadataStripper.hasEmbeddedMetadata(strippedBytes))
        val parsedAfterStrip = ImageMetadataExtractor.extractFromBytes(strippedBytes)
        assertFalse(parsedAfterStrip.hasMeaningfulMetadata)
        assertTrue(parsedAfterStrip.rawFields.isEmpty())
        assertTrue(strippedBytes.size >= 12)
        assertEquals('R'.code.toByte(), strippedBytes[0])
        assertEquals('W'.code.toByte(), strippedBytes[8])

        // 3. Save with embedding disabled -> even if input bytes already have metadata, saved file is clean
        val noEmbedStored = storageManager.saveGeneratedWebp(
            rawBytes = embeddedBytes,
            generationId = "gen_embed_off",
            requestId = "req_2",
            prompt = "should not embed",
            negativePrompt = "",
            model = "Juggernaut XL",
            seed = "111",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 16,
            height = 16,
            settings = AppSettings(
                keepImagesInInternalStorage = true,
                embedMetadataOnSave = false,
            ),
        )
        assertFalse(storageManager.hasEmbeddedMetadata(noEmbedStored.uriString))
        val noEmbedBytes = File(Uri.parse(noEmbedStored.uriString).path!!).readBytes()
        assertFalse(ImageMetadataExtractor.extractFromBytes(noEmbedBytes).hasMeaningfulMetadata)
    }

    @Test
    fun createShareIntentStripsAndEmbedsWithoutMutatingArchivedImage() = runBlocking {
        val rawWebp = createValidWebpBytes()

        // Archived image WITH metadata
        val embeddedStored = storageManager.saveGeneratedWebp(
            rawBytes = rawWebp,
            generationId = "gen_share_strip",
            requestId = "req_s1",
            prompt = "misty pine forest at dawn",
            negativePrompt = "blurry, watermark",
            model = "Juggernaut XL",
            seed = "98765",
            steps = 28,
            cfg = 7.5f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 16,
            height = 16,
            settings = AppSettings(keepImagesInInternalStorage = true, embedMetadataOnSave = true),
        )
        val embeddedImage = sampleSavedImage("gen_share_strip", embeddedStored.uriString)

        val strippedShareIntent = storageManager.createShareIntent(
            embeddedImage,
            ShareMetadataAction.STRIP_METADATA,
        )!!
        val strippedSharedFile = resolveSharedFileFromIntent(strippedShareIntent)
        assertFalse(ImageMetadataStripper.hasEmbeddedMetadata(strippedSharedFile.readBytes()))
        // Original archive file retains its metadata
        assertTrue(storageManager.hasEmbeddedMetadata(embeddedStored.uriString))

        // Archived image WITHOUT metadata
        val cleanStored = storageManager.saveGeneratedWebp(
            rawBytes = rawWebp,
            generationId = "gen_share_embed",
            requestId = "req_s2",
            prompt = "misty pine forest at dawn",
            negativePrompt = "blurry, watermark",
            model = "Juggernaut XL",
            seed = "98765",
            steps = 28,
            cfg = 7.5f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 16,
            height = 16,
            settings = AppSettings(keepImagesInInternalStorage = true, embedMetadataOnSave = false),
        )
        val cleanImage = sampleSavedImage("gen_share_embed", cleanStored.uriString)
        assertFalse(storageManager.hasEmbeddedMetadata(cleanStored.uriString))

        val embeddedShareIntent = storageManager.createShareIntent(
            cleanImage,
            ShareMetadataAction.INCLUDE_METADATA,
        )!!
        val embeddedSharedFile = resolveSharedFileFromIntent(embeddedShareIntent)
        val sharedMeta = ImageMetadataExtractor.extractFromBytes(embeddedSharedFile.readBytes())
        assertTrue(sharedMeta.hasMeaningfulMetadata)
        assertEquals("HordeSlop Studio", sharedMeta.rawFields["Software"])
        assertEquals("misty pine forest at dawn", sharedMeta.rawFields["Description"])
        // Original clean file in archive stays clean
        assertFalse(storageManager.hasEmbeddedMetadata(cleanStored.uriString))
    }

    @Test
    fun saveGeneratedWebpEmbedsFullServerPayloadIncludingLorasTisStyleAndResponse() = runBlocking {
        val rawWebp = createValidWebpBytes()
        val fullRequestJson = """
            {
              "prompt": "sunlit temple ### ugly, blurry",
              "style": "cinematic-v2",
              "models": ["Flux.1-dev fp8"],
              "nsfw": true,
              "censor_nsfw": false,
              "params": {
                "n": 1,
                "steps": 30,
                "cfg_scale": 5.5,
                "clip_skip": 2,
                "sampler_name": "k_dpmpp_2m",
                "scheduler": "karras",
                "width": 832,
                "height": 1216,
                "hires_fix": true,
                "loras": [
                  {
                    "name": "9901",
                    "is_version": true,
                    "model": 0.85,
                    "clip": 0.75,
                    "inject_trigger": "temple_glow"
                  }
                ],
                "tis": [
                  {
                    "name": "7701",
                    "strength": 1.0,
                    "inject_ti": "negprompt"
                  }
                ]
              }
            }
        """.trimIndent()
        val statusMeta = """{"id":"gen_full_1","img":"https://r2.example.com/huge-signed","seed":"555444","model":"Flux.1-dev fp8","worker_name":"fast-gpu"}"""

        val stored = storageManager.saveGeneratedWebp(
            rawBytes = rawWebp,
            generationId = "gen_full_1",
            requestId = "req_full_1",
            prompt = "sunlit temple",
            negativePrompt = "ugly, blurry",
            model = "Flux.1-dev fp8",
            seed = "555444",
            steps = 30,
            cfg = 5.5f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 832,
            height = 1216,
            settings = AppSettings(keepImagesInInternalStorage = true, embedMetadataOnSave = true),
            requestJson = fullRequestJson,
            statusMetadataJson = statusMeta,
        )

        val savedBytes = File(Uri.parse(stored.uriString).path!!).readBytes()
        val extracted = ImageMetadataExtractor.extractFromBytes(savedBytes)
        assertEquals("sunlit temple", extracted.prompt)
        assertEquals("ugly, blurry", extracted.negativePrompt)
        assertEquals("Flux.1-dev fp8", extracted.model)
        assertEquals("555444", extracted.seed)
        assertEquals(30, extracted.steps)
        assertEquals(832, extracted.width)
        assertEquals(1216, extracted.height)
        assertEquals(1, extracted.loraSpecs.size)
        assertEquals("9901", extracted.loraSpecs[0].name)
        assertEquals(0.85f, extracted.loraSpecs[0].strengthModel, 0.001f)
        assertEquals(0.75f, extracted.loraSpecs[0].strengthClip, 0.001f)
        assertEquals("temple_glow", extracted.loraSpecs[0].injectTrigger)
        assertNotNull(extracted.rawPayloadJson)
        val rawComment = extracted.rawFields["UserComment"].orEmpty()
        assertTrue(rawComment.contains("\"style\": \"cinematic-v2\"") || rawComment.contains("\"style\":\"cinematic-v2\""))
        assertTrue(rawComment.contains("\"hires_fix\": true") || rawComment.contains("\"hires_fix\":true"))
        assertTrue(rawComment.contains("\"tis\""))
        assertTrue(rawComment.contains("\"worker_name\""))
        assertFalse(rawComment.contains("https://r2.example.com/huge-signed"))
    }

    @Test
    fun settingsDataStorePersistsAndClearsSharePreferenceWhenAutoEmbedChanges() = runBlocking {
        val store = SettingsDataStore(context)
        store.setEmbedMetadataOnSave(true)
        store.setShareMetadataPreference(ShareMetadataPreference.ASK)

        val initial = store.settings.first()
        assertTrue(initial.embedMetadataOnSave)
        assertEquals(ShareMetadataPreference.ASK, initial.shareMetadataPreference)

        // Setting a "never ask" choice persists it
        store.setShareMetadataPreference(ShareMetadataPreference.ALWAYS_STRIP)
        assertEquals(ShareMetadataPreference.ALWAYS_STRIP, store.settings.first().shareMetadataPreference)

        // Calling setEmbedMetadataOnSave with same value (no change) keeps share preference
        store.setEmbedMetadataOnSave(true)
        assertEquals(ShareMetadataPreference.ALWAYS_STRIP, store.settings.first().shareMetadataPreference)

        // Changing automatic embedding setting clears never-ask back to ASK
        store.setEmbedMetadataOnSave(false)
        val afterDisable = store.settings.first()
        assertFalse(afterDisable.embedMetadataOnSave)
        assertEquals(ShareMetadataPreference.ASK, afterDisable.shareMetadataPreference)

        // Setting ALWAYS_INCLUDE and toggling embedMetadataOnSave back on clears never-ask too
        store.setShareMetadataPreference(ShareMetadataPreference.ALWAYS_INCLUDE)
        assertEquals(ShareMetadataPreference.ALWAYS_INCLUDE, store.settings.first().shareMetadataPreference)
        store.setEmbedMetadataOnSave(true)
        val afterReEnable = store.settings.first()
        assertTrue(afterReEnable.embedMetadataOnSave)
        assertEquals(ShareMetadataPreference.ASK, afterReEnable.shareMetadataPreference)
    }

    @Test
    fun backupRoundTripPreservesMetadataPreferences() {
        val original = AppSettings(
            embedMetadataOnSave = false,
            shareMetadataPreference = ShareMetadataPreference.ALWAYS_STRIP,
        )
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = original,
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        val merged = DatabaseBackupCodec.mergeSettings(decoded.appSettings!!, AppSettings())

        assertFalse(merged.embedMetadataOnSave)
        assertEquals(ShareMetadataPreference.ALWAYS_STRIP, merged.shareMetadataPreference)
    }

    @Test
    fun shareMetadataDialogOffersStripWhenMetadataPresentAndPersistsNeverAsk() {
        val choices = mutableListOf<Pair<ShareMetadataAction, Boolean>>()
        var dismissed = false

        composeTestRule.setContent {
            HordecraftTheme {
                ShareMetadataDialog(
                    hasEmbeddedMetadata = true,
                    onChoose = { action, neverAsk -> choices += action to neverAsk },
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ShareMetadataDialogTags.DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText("Strip metadata").assertIsDisplayed()
        composeTestRule.onNodeWithText("Keep metadata").assertIsDisplayed()
        composeTestRule.onNodeWithText("Never ask again").assertIsDisplayed()

        composeTestRule.onNodeWithTag(ShareMetadataDialogTags.PRIMARY_BUTTON).performClick()
        assertEquals(listOf(ShareMetadataAction.STRIP_METADATA to false), choices)

        composeTestRule.onNodeWithTag(ShareMetadataDialogTags.NEVER_ASK_CHECKBOX).performClick()
        composeTestRule.onNodeWithTag(ShareMetadataDialogTags.SECONDARY_BUTTON).performClick()
        assertEquals(ShareMetadataAction.INCLUDE_METADATA to true, choices.last())

        composeTestRule.onNodeWithTag(ShareMetadataDialogTags.CANCEL_BUTTON).performClick()
        assertTrue(dismissed)
    }

    @Test
    fun shareMetadataDialogOffersEmbedWhenMetadataMissingAndPersistsNeverAsk() {
        val choices = mutableListOf<Pair<ShareMetadataAction, Boolean>>()

        composeTestRule.setContent {
            HordecraftTheme {
                ShareMetadataDialog(
                    hasEmbeddedMetadata = false,
                    onChoose = { action, neverAsk -> choices += action to neverAsk },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Embed metadata").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share without metadata").assertIsDisplayed()

        composeTestRule.onNodeWithTag(ShareMetadataDialogTags.NEVER_ASK_CHECKBOX).performClick()
        composeTestRule.onNodeWithTag(ShareMetadataDialogTags.PRIMARY_BUTTON).performClick()
        assertEquals(listOf(ShareMetadataAction.INCLUDE_METADATA to true), choices)
    }

    @Test
    fun saveGeneratedWebpEmbedsTimestampInJsonAndExifAndRoundTrips() = runBlocking {
        val rawWebp = createValidWebpBytes()
        val expectedMillis = 1_766_399_445_789L // 2025-12-22T10:30:45.789Z

        val stored = storageManager.saveGeneratedWebp(
            rawBytes = rawWebp,
            generationId = "gen_ts_1",
            requestId = "req_ts_1",
            prompt = "frozen lighthouse at twilight",
            negativePrompt = "",
            model = "SDXL 1.0 Base",
            seed = "42",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "karras",
            width = 512,
            height = 512,
            settings = AppSettings(keepImagesInInternalStorage = true, embedMetadataOnSave = true),
            createdAtMillis = expectedMillis,
        )

        val savedBytes = File(Uri.parse(stored.uriString).path!!).readBytes()
        val extracted = ImageMetadataExtractor.extractFromBytes(savedBytes)
        assertEquals(expectedMillis, extracted.timestampMillis)
        assertEquals(
            ImageMetadataTimestamp.formatExifDateTime(expectedMillis),
            extracted.rawFields["DateTime"],
        )
    }

    @Test
    fun buildEmbeddedMetadataJsonPreservesValidTimestampAndReplacesZero() {
        val existingMillis = 1_766_300_000_123L
        val fallbackMillis = 1_766_400_000_456L

        val preserved = WebpStorageManager.buildEmbeddedMetadataJson(
            generationId = "g1",
            requestId = "r1",
            prompt = "forest",
            negativePrompt = "",
            model = "SDXL",
            seed = "1",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "karras",
            width = 512,
            height = 512,
            requestJson = """{"prompt":"forest","created_at_millis":$existingMillis,"params":{"steps":20}}""",
            createdAtMillis = fallbackMillis,
        )
        assertEquals(
            existingMillis,
            preserved[ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS]?.jsonPrimitive?.longOrNull,
        )

        val replaced = WebpStorageManager.buildEmbeddedMetadataJson(
            generationId = "g2",
            requestId = "r2",
            prompt = "forest",
            negativePrompt = "",
            model = "SDXL",
            seed = "1",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "karras",
            width = 512,
            height = 512,
            requestJson = """{"prompt":"forest","created_at_millis":0,"params":{"steps":20}}""",
            createdAtMillis = fallbackMillis,
        )
        assertEquals(
            fallbackMillis,
            replaced[ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS]?.jsonPrimitive?.longOrNull,
        )
    }
}

