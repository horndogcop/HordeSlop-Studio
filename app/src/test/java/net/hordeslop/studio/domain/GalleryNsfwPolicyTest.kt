package net.hordeslop.studio.domain

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppSettingsBackupDto
import net.hordeslop.studio.data.local.DatabaseBackupBundle
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.data.local.toDomain
import net.hordeslop.studio.data.remote.GeneratedImageDto
import net.hordeslop.studio.data.remote.GenerationMetadataStableDto
import net.hordeslop.studio.data.repository.HordecraftRepository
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
class GalleryNsfwPolicyTest {

    private fun makeImage(
        id: String,
        createdAtMillis: Long = 1_000L,
        isFavorite: Boolean = false,
        requestJson: String = "{}",
        statusMetadataJson: String = "{}",
        apiNsfw: Boolean = false,
        nsfwOverride: Boolean? = null,
    ): SavedImage = SavedImage(
        id = id,
        requestId = "req-$id",
        generationId = "gen-$id",
        fileUri = "file:///tmp/$id.webp",
        prompt = "prompt $id",
        negativePrompt = "",
        model = "Deliberate",
        seed = "12345",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 512,
        destinationLabel = "App Storage/images",
        isFavorite = isFavorite,
        partialFromCancel = false,
        requestJson = requestJson,
        statusMetadataJson = statusMetadataJson,
        createdAtMillis = createdAtMillis,
        apiNsfw = apiNsfw,
        nsfwOverride = nsfwOverride,
    )

    @Test
    fun galleryNsfwDisplayModeDefaultsToBlurAndCyclesInOrder() {
        assertEquals(GalleryNsfwDisplayMode.BLUR, AppSettings().galleryNsfwDisplayMode)
        assertEquals(GalleryNsfwDisplayMode.BLUR, GalleryNsfwDisplayMode.fromKey(null))
        assertEquals(GalleryNsfwDisplayMode.BLUR, GalleryNsfwDisplayMode.fromKey("unknown_future_mode"))
        assertEquals(GalleryNsfwDisplayMode.SHOW_ALL, GalleryNsfwDisplayMode.fromKey("show_all"))
        assertEquals(GalleryNsfwDisplayMode.HIDE, GalleryNsfwDisplayMode.fromKey("hide"))

        assertEquals(GalleryNsfwDisplayMode.HIDE, GalleryNsfwDisplayMode.BLUR.next())
        assertEquals(GalleryNsfwDisplayMode.SHOW_ALL, GalleryNsfwDisplayMode.HIDE.next())
        assertEquals(GalleryNsfwDisplayMode.BLUR, GalleryNsfwDisplayMode.SHOW_ALL.next())
    }

    @Test
    fun apiNsfwDetectionReliesOnApiResultsNotCensorshipTagsOrRequestFlags() {
        val topLevelNsfw = GeneratedImageDto(id = "g1", nsfw = true)
        assertTrue(topLevelNsfw.isApiNsfw())

        val genMetaNsfw = GeneratedImageDto(
            id = "g2",
            genMetadata = listOf(GenerationMetadataStableDto(type = "nsfw", value = "true")),
        )
        assertTrue(genMetaNsfw.isApiNsfw())

        val safetyRatingNsfw = GeneratedImageDto(
            id = "g3",
            genMetadata = listOf(GenerationMetadataStableDto(type = "safety", value = "flagged")),
        )
        assertTrue(safetyRatingNsfw.isApiNsfw())

        val censorshipTagOnly = GeneratedImageDto(
            id = "g4",
            censored = true,
            state = "censored",
            genMetadata = listOf(GenerationMetadataStableDto(type = "censorship", value = "nsfw")),
        )
        assertFalse(censorshipTagOnly.isApiNsfw())

        val explicitSafeMeta = GeneratedImageDto(
            id = "g5",
            nsfw = false,
            genMetadata = listOf(GenerationMetadataStableDto(type = "nsfw", value = "false")),
        )
        assertFalse(explicitSafeMeta.isApiNsfw())

        val requestNsfwOnlyImage = makeImage(
            id = "img-req-only",
            requestJson = """{"nsfw":true,"censor_nsfw":false}""",
            statusMetadataJson = """{"id":"g6","censored":true,"gen_metadata":[{"type":"censorship","value":"nsfw"}]}""",
            apiNsfw = false,
        )
        assertFalse(requestNsfwOnlyImage.effectiveIsNsfw)

        val apiResultJsonNsfw = makeImage(
            id = "img-status-nsfw",
            statusMetadataJson = """{"id":"g7","nsfw":true}""",
            apiNsfw = false,
        )
        assertTrue(apiResultJsonNsfw.effectiveIsNsfw)

        val apiResultGenMetaNsfw = makeImage(
            id = "img-meta-nsfw",
            statusMetadataJson = """{"id":"g8","gen_metadata":[{"type":"rating","value":"r18"}]}""",
            apiNsfw = false,
        )
        assertTrue(apiResultGenMetaNsfw.effectiveIsNsfw)

        val forcedSafe = apiResultJsonNsfw.copy(nsfwOverride = false)
        assertFalse(forcedSafe.effectiveIsNsfw)

        val forcedNsfw = requestNsfwOnlyImage.copy(nsfwOverride = true)
        assertTrue(forcedNsfw.effectiveIsNsfw)

        assertTrue(HordeNsfwDetector.isNsfwGenMetadataEntry("information", "nsfw"))
        assertTrue(HordeNsfwDetector.isNsfwGenMetadataEntry(" Information ", " NSFW "))
        assertFalse(HordeNsfwDetector.isNsfwGenMetadataEntry("information", "true"))
        assertFalse(HordeNsfwDetector.isNsfwGenMetadataEntry("information", "1"))
        assertFalse(HordeNsfwDetector.isNsfwGenMetadataEntry("information", "outpainting"))
        assertFalse(HordeNsfwDetector.isNsfwGenMetadataEntry("information", ""))

        val infoNsfwDto = GeneratedImageDto(
            id = "g-info-nsfw",
            genMetadata = listOf(GenerationMetadataStableDto(type = "information", value = "nsfw", ref = "")),
        )
        assertTrue(infoNsfwDto.isApiNsfw())

        val infoOtherDto = GeneratedImageDto(
            id = "g-info-other",
            genMetadata = listOf(GenerationMetadataStableDto(type = "information", value = "true", ref = "")),
        )
        assertFalse(infoOtherDto.isApiNsfw())

        val savedInfoNsfw = makeImage(
            id = "img-saved-info-nsfw",
            statusMetadataJson = """{"id":"g9","gen_metadata":[{"type":"information","value":"nsfw","ref":""}]}""",
            apiNsfw = false,
        )
        assertTrue(savedInfoNsfw.effectiveIsNsfw)

        val savedInfoUnrelated = makeImage(
            id = "img-saved-info-safe",
            statusMetadataJson = """{"id":"g10","gen_metadata":[{"type":"information","value":"true","ref":""}]}""",
            apiNsfw = false,
        )
        assertFalse(savedInfoUnrelated.effectiveIsNsfw)
    }

    @Test
    fun paginationFiltersOutEffectiveNsfwImagesOnlyInHideMode() {
        val sfw = makeImage(id = "sfw", createdAtMillis = 4_000L, apiNsfw = false)
        val nsfw = makeImage(id = "nsfw", createdAtMillis = 3_000L, apiNsfw = true)
        val infoNsfw = makeImage(
            id = "info-nsfw",
            createdAtMillis = 2_000L,
            statusMetadataJson = """{"id":"g-info","gen_metadata":[{"type":"information","value":"nsfw","ref":""}]}""",
        )
        val censorshipOnly = makeImage(
            id = "censored-tag",
            createdAtMillis = 1_000L,
            statusMetadataJson = """{"censored":true,"gen_metadata":[{"type":"censorship","value":"nsfw"}]}""",
        )
        val all = listOf(sfw, nsfw, infoNsfw, censorshipOnly)

        assertEquals(
            listOf("sfw", "nsfw", "info-nsfw", "censored-tag"),
            GalleryPaginationEngine.filterCompleted(
                images = all,
                searchQuery = "",
                favoritesOnly = false,
                filterState = GalleryFilterState(),
                nsfwDisplayMode = GalleryNsfwDisplayMode.SHOW_ALL,
            ).map { it.id },
        )
        assertEquals(
            listOf("sfw", "nsfw", "info-nsfw", "censored-tag"),
            GalleryPaginationEngine.filterCompleted(
                images = all,
                searchQuery = "",
                favoritesOnly = false,
                filterState = GalleryFilterState(),
                nsfwDisplayMode = GalleryNsfwDisplayMode.BLUR,
            ).map { it.id },
        )
        assertEquals(
            listOf("sfw", "censored-tag"),
            GalleryPaginationEngine.filterCompleted(
                images = all,
                searchQuery = "",
                favoritesOnly = false,
                filterState = GalleryFilterState(),
                nsfwDisplayMode = GalleryNsfwDisplayMode.HIDE,
            ).map { it.id },
        )
    }

    @Test
    fun migration8To9AddsApiNsfwAndNsfwOverrideColumnsPreservingExistingRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_8_9_test.db"
        context.deleteDatabase(dbName)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE saved_images (id TEXT NOT NULL PRIMARY KEY, requestId TEXT NOT NULL, generationId TEXT NOT NULL, fileUri TEXT NOT NULL, prompt TEXT NOT NULL, negativePrompt TEXT NOT NULL, model TEXT NOT NULL, seed TEXT NOT NULL, steps INTEGER NOT NULL, cfg REAL NOT NULL, clipSkip INTEGER NOT NULL, sampler TEXT NOT NULL, scheduler TEXT NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, destinationLabel TEXT NOT NULL, isFavorite INTEGER NOT NULL, partialFromCancel INTEGER NOT NULL, requestJson TEXT NOT NULL, statusMetadataJson TEXT NOT NULL, createdAtMillis INTEGER NOT NULL, styleId TEXT, styleName TEXT, rawPrompt TEXT, rawNegativePrompt TEXT)",
                    )
                    db.execSQL(
                        "INSERT INTO saved_images VALUES ('img-old', 'r1', 'g1', 'file:///1.webp', 'castle', '', 'Deliberate', '42', 20, 7.0, 1, 'k_euler', 'normal', 512, 512, 'App Storage/images', 0, 0, '{}', '{}', 1000, NULL, NULL, NULL, NULL)",
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        try {
            factory.create(config).use { rawHelper ->
                val rawDb = rawHelper.writableDatabase
                HordecraftDatabase.MIGRATION_8_9.migrate(rawDb)
                rawDb.query("SELECT id, apiNsfw, nsfwOverride FROM saved_images WHERE id = 'img-old'").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("img-old", cursor.getString(0))
                    assertEquals(0, cursor.getInt(1))
                    assertTrue(cursor.isNull(2))
                }
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun backupRoundTripAndEntityMappingPreserveGalleryNsfwModeAndFlags() {
        val savedEntity = SavedImageEntity(
            id = "s-nsfw",
            requestId = "r1",
            generationId = "g1",
            fileUri = "file:///tmp/nsfw.webp",
            prompt = "test",
            negativePrompt = "",
            model = "Deliberate",
            seed = "42",
            steps = 25,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            destinationLabel = "App Storage/images",
            isFavorite = false,
            partialFromCancel = false,
            requestJson = "{}",
            statusMetadataJson = """{"nsfw":true}""",
            createdAtMillis = 2000L,
            apiNsfw = true,
            nsfwOverride = false,
        )
        val domain = savedEntity.toDomain()
        assertTrue(domain.apiNsfw)
        assertEquals(false, domain.nsfwOverride)
        assertFalse(domain.effectiveIsNsfw)

        val srcSettings = AppSettings(galleryNsfwDisplayMode = GalleryNsfwDisplayMode.HIDE)
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = listOf(savedEntity),
            activeJobs = emptyList(),
            settings = srcSettings,
        )
        val json = DatabaseBackupCodec.encodeJson(bundle)
        val decoded = DatabaseBackupCodec.decodeJson(json)
        DatabaseBackupCodec.validateBackupBundle(decoded)

        val merged = DatabaseBackupCodec.mergeSettings(decoded.appSettings!!, AppSettings())
        assertEquals(GalleryNsfwDisplayMode.HIDE, merged.galleryNsfwDisplayMode)
        assertEquals(1, decoded.savedImages.size)
        assertTrue(decoded.savedImages.first().apiNsfw)
        assertEquals(false, decoded.savedImages.first().nsfwOverride)

        val futureMerged = DatabaseBackupCodec.mergeSettings(
            AppSettingsBackupDto(galleryNsfwDisplayMode = "future_unknown"),
            AppSettings(galleryNsfwDisplayMode = GalleryNsfwDisplayMode.SHOW_ALL),
        )
        assertEquals(GalleryNsfwDisplayMode.BLUR, futureMerged.galleryNsfwDisplayMode)
    }

    @Test
    fun settingsDataStorePersistsGalleryNsfwDisplayModeWithBlurDefault() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        assertEquals(GalleryNsfwDisplayMode.BLUR, store.settings.first().galleryNsfwDisplayMode)

        store.setGalleryNsfwDisplayMode(GalleryNsfwDisplayMode.SHOW_ALL)
        assertEquals(GalleryNsfwDisplayMode.SHOW_ALL, store.settings.first().galleryNsfwDisplayMode)

        store.setGalleryNsfwDisplayMode(GalleryNsfwDisplayMode.HIDE)
        assertEquals(GalleryNsfwDisplayMode.HIDE, store.settings.first().galleryNsfwDisplayMode)

        store.setGalleryNsfwDisplayMode(GalleryNsfwDisplayMode.BLUR)
        assertEquals(GalleryNsfwDisplayMode.BLUR, store.settings.first().galleryNsfwDisplayMode)
    }

    @Test
    fun importedImageStatusJsonPreservesEmbeddedApiNsfwResponseWithoutUsingRequestFlag() {
        val nsfwExportMeta = ParsedImageMetadata(
            format = "WebP",
            generatorSource = "HordeSlop Studio",
            rawPayloadJson = """
                {
                  "prompt": "test",
                  "nsfw": false,
                  "generation_response": {
                    "id": "gen-1",
                    "nsfw": true,
                    "censored": false,
                    "gen_metadata": []
                  }
                }
            """.trimIndent(),
        )
        val nsfwImportStatus = HordecraftRepository.buildImportStatusJson(nsfwExportMeta)
        assertTrue(HordeNsfwDetector.isNsfwStatusJson(nsfwImportStatus))

        val requestOnlyNsfwMeta = ParsedImageMetadata(
            format = "WebP",
            generatorSource = "AI Horde",
            nsfw = true,
            rawPayloadJson = """
                {
                  "prompt": "test",
                  "nsfw": true,
                  "generation_response": {
                    "id": "gen-2",
                    "censored": true,
                    "gen_metadata": [{"type": "censorship", "value": "nsfw"}]
                  }
                }
            """.trimIndent(),
        )
        val safeImportStatus = HordecraftRepository.buildImportStatusJson(requestOnlyNsfwMeta)
        assertFalse(HordeNsfwDetector.isNsfwStatusJson(safeImportStatus))
    }
}
