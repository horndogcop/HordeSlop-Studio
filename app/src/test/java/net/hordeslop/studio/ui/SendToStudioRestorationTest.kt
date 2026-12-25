package net.hordeslop.studio.ui

import android.content.Context
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.Deflater
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.PromptHistoryEntity
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.repository.SubmissionQueueCoordinator
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ImageMetadataExtractor
import net.hordeslop.studio.domain.LiveRemoteGeneration
import net.hordeslop.studio.domain.LoraTriggerMode
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.domain.PromptTarget
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.StudioSubmissionSpec
import net.hordeslop.studio.domain.StyleContractEngine
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.domain.TiInjectMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SendToStudioRestorationTest {

    private val serverStyle = HordeStyle(
        id = "server-cinematic",
        name = "Cinematic API",
        source = "Styles API",
        model = "AlbedoBase XL (SDXL)",
        steps = 30,
        cfg = 6.0f,
        sampler = "k_dpmpp_2m",
        scheduler = "karras",
        clipSkip = 2,
        width = 832,
        height = 1216,
        lockedFields = setOf(StyleFieldLock.CLIP_SKIP),
        inApi = true,
        inRepo = false,
    )

    private val repoStyle = HordeStyle(
        id = "repo-watercolor",
        name = "Watercolor Repo",
        source = "Styles Repo",
        model = "DreamShaper",
        promptTemplate = "{p}, lush watercolor",
        negativeTemplate = "{np}, mud, blurry",
        rawPromptTemplate = "{p}, lush watercolor###{np}, mud, blurry",
        steps = 25,
        cfg = 7.0f,
        sampler = "k_euler_a",
        scheduler = "normal",
        clipSkip = 1,
        width = 768,
        height = 1024,
        inApi = false,
        inRepo = true,
    )

    private val testModels = listOf(
        HordeModel(
            name = "AlbedoBase XL (SDXL)",
            baseline = "SDXL 1.0",
            workers = 10,
            queued = 0,
            etaSeconds = 5,
            defaultSteps = 28,
            defaultSampler = "k_dpmpp_2m",
            defaultScheduler = "karras",
            defaultClipSkip = 2,
            suggestedMinSteps = 15,
            suggestedMaxSteps = 50,
            suggestedMinCfg = 3f,
            suggestedMaxCfg = 12f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "DreamShaper",
            baseline = "SD 1.5",
            workers = 8,
            queued = 0,
            etaSeconds = 4,
            defaultSteps = 25,
            defaultSampler = "k_euler_a",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 15,
            suggestedMaxSteps = 50,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 12f,
            suggestedWidth = 512,
            suggestedHeight = 768,
        ),
    )

    private fun baseState() = StudioUiState(
        models = testModels,
        styles = listOf(HordeStyle(id = "none", name = "Raw Prompt", source = "None")) + serverStyle + repoStyle,
    )

    private fun createValidWebpBytes(): ByteArray = byteArrayOf(
        0x52, 0x49, 0x46, 0x46,
        0x24, 0x00, 0x00, 0x00,
        0x57, 0x45, 0x42, 0x50,
        0x56, 0x50, 0x38, 0x20,
        0x18, 0x00, 0x00, 0x00,
        0x30, 0x01, 0x00, 0x9d.toByte(),
        0x01, 0x2a, 0x01, 0x00,
        0x01, 0x00, 0x02, 0x00,
        0x34, 0x25, 0xa4.toByte(), 0x00,
        0x03, 0x70, 0x00, 0xfe.toByte(),
        0xfb.toByte(), 0x94.toByte(), 0x00, 0x00,
    )

    private fun deflateBase64Url(text: String): String {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        deflater.setInput(text.toByteArray(Charsets.UTF_8))
        deflater.finish()
        val buf = ByteArray(1024)
        val out = ByteArrayOutputStream()
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            out.write(buf, 0, n)
        }
        deflater.end()
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    @Test
    fun applyingSavedImageRestoresServerStyleOverrides() {
        val payloadJson = """
            {
              "prompt": "neon alleyway ### lowres",
              "style": "server-cinematic",
              "models": ["AlbedoBase XL (SDXL)", "DreamShaper"],
              "nsfw": true,
              "censor_nsfw": false,
              "params": {
                "n": 3,
                "steps": 42,
                "cfg_scale": 8.5,
                "sampler_name": "k_dpmpp_2m",
                "scheduler": "karras",
                "width": 1024,
                "height": 1024,
                "hires_fix": true,
                "loras": [
                  {
                    "name": "148291",
                    "model": 0.8,
                    "clip": 0.65,
                    "is_version": true,
                    "inject_trigger": "any",
                    "inject_trigger_target": "negprompt"
                  }
                ],
                "tis": [
                  {
                    "name": "998877",
                    "strength": 0.9,
                    "inject_ti": "prompt"
                  }
                ]
              }
            }
        """.trimIndent()

        val saved = SavedImage(
            id = "img_1",
            requestId = "req_1",
            generationId = "gen_1",
            fileUri = "file:///tmp/1.webp",
            prompt = "neon alleyway",
            negativePrompt = "lowres",
            model = "AlbedoBase XL (SDXL)",
            seed = "918273",
            steps = 42,
            cfg = 8.5f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 1024,
            height = 1024,
            destinationLabel = "Internal",
            isFavorite = false,
            partialFromCancel = false,
            requestJson = payloadJson,
            statusMetadataJson = "{}",
            createdAtMillis = 1000L,
            styleId = "server-cinematic",
            styleName = "Cinematic API",
            rawPrompt = "neon alleyway",
            rawNegativePrompt = "lowres",
        )

        val restored = baseState().applyingSavedImage(saved)
        assertEquals("server-cinematic", restored.selectedStyleId)
        assertEquals("neon alleyway", restored.prompt)
        assertEquals("lowres", restored.negativePrompt)
        assertEquals(listOf("AlbedoBase XL (SDXL)", "DreamShaper"), restored.selectedModels)
        assertTrue(restored.multiModelEnabled)
        assertEquals("918273", restored.seed)
        assertEquals(42, restored.steps)
        assertEquals(8.5f, restored.cfg, 0.01f)
        assertEquals(2, restored.clipSkip)
        assertEquals(1024, restored.width)
        assertEquals(1024, restored.height)
        assertTrue(restored.hasManualSizeOverride)
        assertEquals(3, restored.imageCount)
        assertTrue(restored.hiresFix)
        assertTrue(restored.nsfw)
        assertFalse(restored.censorNsfw)
        assertEquals(1, restored.loras.size)
        assertEquals(148291L, restored.loras[0].modelVersionId)
        assertEquals(0.8f, restored.loras[0].strengthModel, 0.01f)
        assertEquals(0.65f, restored.loras[0].strengthClip, 0.01f)
        assertEquals(LoraTriggerMode.RANDOM, restored.loras[0].triggerMode)
        assertEquals(PromptTarget.NEGPROMPT, restored.loras[0].triggerTarget)
        assertEquals(1, restored.tis.size)
        assertEquals(998877L, restored.tis[0].modelId)
        assertEquals(0.9f, restored.tis[0].strength, 0.01f)
        assertEquals(TiInjectMode.PROMPT, restored.tis[0].injectTi)

        // Loading a second raw image without attachments clears previous LoRAs, TIs, style, and flags
        val plainImage = SavedImage(
            id = "img_2",
            requestId = "req_2",
            generationId = "gen_2",
            fileUri = "file:///tmp/2.webp",
            prompt = "minimal pond",
            negativePrompt = "",
            model = "DreamShaper",
            seed = "42",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 768,
            destinationLabel = "Internal",
            isFavorite = false,
            partialFromCancel = false,
            requestJson = """{"prompt":"minimal pond","models":["DreamShaper"],"nsfw":false,"censor_nsfw":true,"params":{"n":1,"steps":20,"cfg_scale":7.0,"clip_skip":1,"sampler_name":"k_euler","scheduler":"normal","width":512,"height":768}}""",
            statusMetadataJson = "{}",
            createdAtMillis = 2000L,
        )
        val afterPlain = restored.applyingSavedImage(plainImage)
        assertEquals("none", afterPlain.selectedStyleId)
        assertFalse(afterPlain.hasManualSizeOverride)
        assertTrue(afterPlain.loras.isEmpty())
        assertTrue(afterPlain.tis.isEmpty())
        assertFalse(afterPlain.hiresFix)
        assertFalse(afterPlain.nsfw)
        assertTrue(afterPlain.censorNsfw)
        assertEquals(1, afterPlain.imageCount)
        assertFalse(afterPlain.multiModelEnabled)
    }

    @Test
    fun clientRepoStyleRestoresUnexpandedPromptAndOverrides() = runBlocking {
        val spec = StudioSubmissionSpec(
            prompt = "smiling fox",
            negativePrompt = "",
            selectedModels = listOf("DreamShaper"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = repoStyle,
            seed = "777",
            steps = 36,
            cfg = 8.0f,
            clipSkip = 1,
            width = 1024,
            height = 1024,
            sampler = "k_euler_a",
            scheduler = "normal",
            nsfw = true,
            censorNsfw = false,
            imageCount = 2,
            loras = listOf(
                AttachedLora(
                    id = "l1",
                    modelId = 55L,
                    name = "FoxLora",
                    versionName = "v1",
                    modelVersionId = 5501L,
                    strengthModel = 0.75f,
                    strengthClip = 0.75f,
                ),
            ),
            tis = listOf(
                AttachedTi(
                    id = "t1",
                    modelId = 66L,
                    modelVersionId = 0L,
                    name = "BadQualityTI",
                    versionLabel = "v1",
                    strength = 1.1f,
                    injectTi = TiInjectMode.NEGPROMPT,
                ),
            ),
            hiresFix = true,
            hasManualSizeOverride = true,
        )

        val plan = SubmissionQueueCoordinator.planStudioSubmission(spec, nowMillis = 10_000L, idGenerator = { "abc12345" })
        val chunk = StyleContractEngine.buildSubmissionChunks(spec).single()
        // AI Horde payload stays free of client style keys and has expanded prompt
        assertFalse(chunk.payload.containsKey("style"))
        assertFalse(chunk.payload.containsKey("studio_style"))
        assertEquals("smiling fox, lush watercolor ### mud, blurry", chunk.payload["prompt"]?.toString()?.trim('"'))
        assertEquals("repo-watercolor", chunk.styleId)
        assertEquals("Watercolor Repo", chunk.styleName)
        assertEquals("smiling fox", chunk.rawPrompt)
        assertEquals("", chunk.rawNegativePrompt)

        val historyEntity = plan.historyEntries.single()
        val jobEntity = plan.jobs.single()

        // 1. Apply from PromptRecord (History): #421 updates only positive and negative prompt (rawPrompt / rawNegativePrompt)
        val record = PromptRecord(
            id = historyEntity.id,
            title = historyEntity.title,
            prompt = historyEntity.prompt,
            negativePrompt = historyEntity.negativePrompt,
            model = historyEntity.model,
            steps = historyEntity.steps,
            cfg = historyEntity.cfg,
            clipSkip = historyEntity.clipSkip,
            sampler = historyEntity.sampler,
            scheduler = historyEntity.scheduler,
            timestampMillis = historyEntity.timestampMillis,
            isFavorite = false,
            requestJson = historyEntity.requestJson,
            styleId = historyEntity.styleId,
            rawPrompt = historyEntity.rawPrompt,
            rawNegativePrompt = historyEntity.rawNegativePrompt,
        )
        val initialHistoryBase = baseState().copy(negativePrompt = "keep me replaced")
        val fromHistory = initialHistoryBase.applyingHistoryRecord(record)
        assertEquals("smiling fox", fromHistory.prompt)
        assertEquals("", fromHistory.negativePrompt)
        assertEquals(initialHistoryBase.selectedStyleId, fromHistory.selectedStyleId)
        assertEquals(initialHistoryBase.selectedModels, fromHistory.selectedModels)
        assertEquals(initialHistoryBase.hasManualSizeOverride, fromHistory.hasManualSizeOverride)
        assertEquals(initialHistoryBase.width, fromHistory.width)
        assertEquals(initialHistoryBase.height, fromHistory.height)
        assertEquals(initialHistoryBase.steps, fromHistory.steps)
        assertEquals(initialHistoryBase.imageCount, fromHistory.imageCount)
        assertEquals(initialHistoryBase.hiresFix, fromHistory.hiresFix)
        assertEquals(initialHistoryBase.nsfw, fromHistory.nsfw)
        assertEquals(initialHistoryBase.censorNsfw, fromHistory.censorNsfw)
        assertTrue(fromHistory.loras.isEmpty())
        assertTrue(fromHistory.tis.isEmpty())

        // 2. Restore from WebP embedded EXIF round-trip
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storageManager = WebpStorageManager(context)
        val stored = storageManager.saveGeneratedWebp(
            rawBytes = createValidWebpBytes(),
            generationId = "gen_client_1",
            requestId = "req_client_1",
            prompt = jobEntity.prompt,
            negativePrompt = jobEntity.negativePrompt,
            model = "DreamShaper",
            seed = "777",
            steps = jobEntity.steps,
            cfg = jobEntity.cfg,
            clipSkip = jobEntity.clipSkip,
            sampler = jobEntity.sampler,
            scheduler = jobEntity.scheduler,
            width = jobEntity.width,
            height = jobEntity.height,
            settings = AppSettings(keepImagesInInternalStorage = true, embedMetadataOnSave = true),
            requestJson = jobEntity.submittedPayloadJson,
            styleId = jobEntity.styleId,
            styleName = jobEntity.styleName,
            rawPrompt = jobEntity.rawPrompt,
            rawNegativePrompt = jobEntity.rawNegativePrompt,
        )
        val extracted = ImageMetadataExtractor.extractFromBytes(File(Uri.parse(stored.uriString).path!!).readBytes())
        assertEquals("repo-watercolor", extracted.styleId)
        assertEquals("Watercolor Repo", extracted.styleName)
        assertEquals("smiling fox", extracted.rawPrompt)
        assertEquals("", extracted.rawNegativePrompt)

        val fromWebp = baseState().applyingParsedMetadata(extracted)
        assertEquals("repo-watercolor", fromWebp.selectedStyleId)
        assertEquals("smiling fox", fromWebp.prompt)
        assertEquals("", fromWebp.negativePrompt)
        assertEquals(1, fromWebp.loras.size)
        assertEquals(1, fromWebp.tis.size)
        assertTrue(fromWebp.hiresFix)
        assertTrue(fromWebp.hasManualSizeOverride)

        // 3. Legacy fallback without rawPrompt / rawNegativePrompt recovers unexpanded prompt via unexpandClientStylePrompt
        val legacyHistory = PromptRecord(
            id = "legacy_hist",
            title = "Watercolor Repo",
            prompt = "smiling fox, lush watercolor",
            negativePrompt = "ugly, mud, blurry",
            model = "DreamShaper",
            steps = 25,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler_a",
            scheduler = "normal",
            timestampMillis = 5000L,
            isFavorite = false,
            requestJson = "{}",
        )
        val legacyBase = baseState()
        val fromLegacy = legacyBase.applyingHistoryRecord(legacyHistory)
        assertEquals("smiling fox", fromLegacy.prompt)
        assertEquals("ugly", fromLegacy.negativePrompt)
        assertEquals(legacyBase.selectedStyleId, fromLegacy.selectedStyleId)
        assertEquals(legacyBase.selectedModels, fromLegacy.selectedModels)
        assertFalse(fromLegacy.hasManualSizeOverride)
        assertEquals(legacyBase.width, fromLegacy.width)
        assertEquals(legacyBase.height, fromLegacy.height)
        assertEquals(legacyBase.steps, fromLegacy.steps)
    }

    @Test
    fun applyingLiveGenerationAndUrlRestoreStyleTisFlags() {
        val rawLiveJson = """
            {
              "prompt": "clockwork owl ### ugly",
              "style": "server-cinematic",
              "models": ["AlbedoBase XL (SDXL)"],
              "nsfw": true,
              "censor_nsfw": false,
              "params": {
                "n": 4,
                "steps": 30,
                "cfg_scale": 6.0,
                "clip_skip": 2,
                "sampler_name": "k_dpmpp_2m",
                "scheduler": "karras",
                "width": 832,
                "height": 1216,
                "hires_fix": true,
                "seed": "334455",
                "loras": [{"name": "148291", "is_version": true, "model": 0.9, "clip": 0.8}],
                "tis": [{"name": "7701", "strength": 0.85, "inject_ti": "negprompt"}]
              }
            }
        """.trimIndent()
        val live = LiveRemoteGeneration(
            requestId = "live_1",
            prompt = "clockwork owl",
            negativePrompt = "ugly",
            models = listOf("AlbedoBase XL (SDXL)"),
            steps = 30,
            cfg = 6.0f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 832,
            height = 1216,
            seed = "334455",
            imageCount = 4,
            hiresFix = true,
            nsfw = true,
            censorNsfw = false,
            rawRequestJson = rawLiveJson,
        )
        val fromLive = baseState().applyingLiveGeneration(live)
        assertEquals("server-cinematic", fromLive.selectedStyleId)
        assertFalse(fromLive.hasManualSizeOverride)
        assertEquals(1, fromLive.loras.size)
        assertEquals(148291L, fromLive.loras[0].modelVersionId)
        assertEquals(1, fromLive.tis.size)
        assertEquals(7701L, fromLive.tis[0].modelId)
        assertEquals(4, fromLive.imageCount)
        assertTrue(fromLive.hiresFix)
        assertTrue(fromLive.nsfw)
        assertFalse(fromLive.censorNsfw)

        // Packed AI Horde studio link with styleId + TIs + flags + size override
        val studioEnvelope = """{"v":1,"styleId":"server-cinematic","request":{"prompt":"clockwork owl ### ugly","models":["AlbedoBase XL (SDXL)"],"nsfw":true,"censor_nsfw":false,"params":{"n":2,"width":1024,"height":1024,"hires_fix":true,"tis":[{"name":"7701","strength":0.8,"inject_ti":"prompt"}]}}}"""
        val packed = deflateBase64Url(studioEnvelope)
        val parsedUrl = GenerationUrlParser.parseString("https://aihorde.net/studio?r=$packed")!!
        val fromUrl = fromLive.applyingParsedMetadata(parsedUrl.metadata)
        assertEquals("server-cinematic", fromUrl.selectedStyleId)
        assertTrue(fromUrl.hasManualSizeOverride)
        assertEquals(1024, fromUrl.width)
        assertEquals(1024, fromUrl.height)
        assertTrue(fromUrl.loras.isEmpty()) // cleared because link has no LoRAs
        assertEquals(1, fromUrl.tis.size)
        assertEquals(7701L, fromUrl.tis[0].modelId)
        assertEquals(TiInjectMode.PROMPT, fromUrl.tis[0].injectTi)
        assertEquals(2, fromUrl.imageCount)
        assertTrue(fromUrl.hiresFix)
        assertEquals(30, fromUrl.steps) // inherited from matched server style when omitted in params

        // Partial simple link only selecting style preserves existing LoRAs/TIs/prompt
        val simpleStyleParsed = GenerationUrlParser.parseString("https://aihorde.net/studio?style=Watercolor+Repo")!!
        val afterSimple = fromLive.applyingParsedMetadata(simpleStyleParsed.metadata)
        assertEquals("repo-watercolor", afterSimple.selectedStyleId)
        assertEquals("clockwork owl", afterSimple.prompt)
        assertEquals(1, afterSimple.loras.size)
        assertEquals(1, afterSimple.tis.size)
    }

    @Test
    fun migration6To7AndBackupRoundTripPreserveStyleProvenanceColumns() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_6_7_test.db"
        context.deleteDatabase(dbName)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE prompt_history (id TEXT NOT NULL PRIMARY KEY, title TEXT, prompt TEXT NOT NULL, negativePrompt TEXT NOT NULL, model TEXT NOT NULL, steps INTEGER NOT NULL, cfg REAL NOT NULL, clipSkip INTEGER NOT NULL, sampler TEXT NOT NULL, scheduler TEXT NOT NULL, timestampMillis INTEGER NOT NULL, isFavorite INTEGER NOT NULL, requestJson TEXT NOT NULL DEFAULT '{}')")
                    db.execSQL("CREATE TABLE saved_images (id TEXT NOT NULL PRIMARY KEY, requestId TEXT NOT NULL, generationId TEXT NOT NULL, fileUri TEXT NOT NULL, prompt TEXT NOT NULL, negativePrompt TEXT NOT NULL, model TEXT NOT NULL, seed TEXT NOT NULL, steps INTEGER NOT NULL, cfg REAL NOT NULL, clipSkip INTEGER NOT NULL, sampler TEXT NOT NULL, scheduler TEXT NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, destinationLabel TEXT NOT NULL, isFavorite INTEGER NOT NULL, partialFromCancel INTEGER NOT NULL, requestJson TEXT NOT NULL, statusMetadataJson TEXT NOT NULL, createdAtMillis INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE active_jobs (id TEXT NOT NULL PRIMARY KEY, requestId TEXT NOT NULL, prompt TEXT NOT NULL, negativePrompt TEXT NOT NULL, modelsJoined TEXT NOT NULL, status TEXT NOT NULL, waitTimeSeconds INTEGER NOT NULL, queuePosition INTEGER NOT NULL, finished INTEGER NOT NULL, processing INTEGER NOT NULL, total INTEGER NOT NULL, seed TEXT NOT NULL, steps INTEGER NOT NULL, cfg REAL NOT NULL, clipSkip INTEGER NOT NULL, sampler TEXT NOT NULL, scheduler TEXT NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, submittedPayloadJson TEXT NOT NULL, errorMessage TEXT, createdAtMillis INTEGER NOT NULL, dismissed INTEGER NOT NULL DEFAULT 0, dismissedAtFinishedCount INTEGER NOT NULL DEFAULT 0, warningsJson TEXT NOT NULL DEFAULT '[]')")
                    db.execSQL("INSERT INTO prompt_history VALUES ('h1', 'Watercolor Repo', 'p, lush watercolor', '', 'DreamShaper', 25, 7.0, 1, 'k_euler', 'normal', 1000, 0, '{}')")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        try {
            factory.create(config).use { rawHelper ->
                val rawDb = rawHelper.writableDatabase
                HordecraftDatabase.MIGRATION_6_7.migrate(rawDb)
                rawDb.query("SELECT styleId, rawPrompt, rawNegativePrompt FROM prompt_history WHERE id = 'h1'").use { c ->
                    assertTrue(c.moveToFirst())
                    assertNull(c.getString(0))
                    assertNull(c.getString(1))
                    assertNull(c.getString(2))
                }
            }
        } finally {
            context.deleteDatabase(dbName)
        }

        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = listOf(
                PromptHistoryEntity(
                    id = "h2",
                    title = "Watercolor Repo",
                    prompt = "fox, lush watercolor",
                    negativePrompt = "mud, blurry",
                    model = "DreamShaper",
                    steps = 25,
                    cfg = 7.0f,
                    clipSkip = 1,
                    sampler = "k_euler_a",
                    scheduler = "normal",
                    timestampMillis = 2000L,
                    isFavorite = true,
                    requestJson = "{}",
                    styleId = "repo-watercolor",
                    rawPrompt = "fox",
                    rawNegativePrompt = "",
                ),
            ),
            modelDefaults = emptyList(),
            savedImages = listOf(
                SavedImageEntity(
                    id = "s1",
                    requestId = "r1",
                    generationId = "g1",
                    fileUri = "file:///tmp/1.webp",
                    prompt = "fox, lush watercolor",
                    negativePrompt = "mud, blurry",
                    model = "DreamShaper",
                    seed = "123",
                    steps = 25,
                    cfg = 7.0f,
                    clipSkip = 1,
                    sampler = "k_euler_a",
                    scheduler = "normal",
                    width = 768,
                    height = 1024,
                    destinationLabel = "Internal",
                    isFavorite = false,
                    partialFromCancel = false,
                    requestJson = "{}",
                    statusMetadataJson = "{}",
                    createdAtMillis = 2000L,
                    styleId = "repo-watercolor",
                    styleName = "Watercolor Repo",
                    rawPrompt = "fox",
                    rawNegativePrompt = "",
                ),
            ),
            activeJobs = listOf(
                ActiveJobEntity(
                    id = "j1",
                    requestId = "r1",
                    prompt = "fox, lush watercolor",
                    negativePrompt = "mud, blurry",
                    modelsJoined = "DreamShaper",
                    status = "COMPLETED",
                    waitTimeSeconds = 0,
                    queuePosition = 0,
                    finished = 1,
                    processing = 0,
                    total = 1,
                    seed = "123",
                    steps = 25,
                    cfg = 7.0f,
                    clipSkip = 1,
                    sampler = "k_euler_a",
                    scheduler = "normal",
                    width = 768,
                    height = 1024,
                    submittedPayloadJson = "{}",
                    errorMessage = null,
                    createdAtMillis = 2000L,
                    styleId = "repo-watercolor",
                    styleName = "Watercolor Repo",
                    rawPrompt = "fox",
                    rawNegativePrompt = "",
                ),
            ),
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        assertEquals("repo-watercolor", decoded.promptHistory.single().styleId)
        assertEquals("fox", decoded.promptHistory.single().rawPrompt)
        assertEquals("", decoded.promptHistory.single().rawNegativePrompt)
        assertEquals("Watercolor Repo", decoded.savedImages.single().styleName)
        assertEquals("repo-watercolor", decoded.activeJobs.single().styleId)
    }
}
