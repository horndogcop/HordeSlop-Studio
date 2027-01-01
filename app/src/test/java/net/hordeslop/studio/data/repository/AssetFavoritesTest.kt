package net.hordeslop.studio.data.repository

import android.content.Context
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.data.local.AssetFavoriteDao
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.AssetFavoriteEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.toDomain
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.SliderMath
import net.hordeslop.studio.testing.TestRepositoryHarness
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssetFavoritesTest {

    private lateinit var harness: TestRepositoryHarness
    private val context: Context get() = harness.context
    private val database: HordecraftDatabase get() = harness.database
    private val dao: AssetFavoriteDao get() = database.assetFavoriteDao()
    private val repository: HordecraftRepository get() = harness.repository

    @Before
    fun setUp() {
        harness = TestRepositoryHarness()
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun saveAndRetrieveLoraFavoritePreservesVersionAndWeights() {
        runBlocking {
            val lora = AttachedLora(
                id = "lora_12345_67890",
                modelId = 12345L,
                name = "Test Lora",
                versionName = "v1.0",
                modelVersionId = 67890L,
                strengthModel = 0.8f,
                strengthClip = 0.7f,
                baseModel = "SDXL 1.0",
            )

            val saved = repository.saveLoraFavorite(lora, customName = "My Fav Lora")
            assertEquals("My Fav Lora", saved.name)
            assertEquals(12345L, saved.modelId)
            assertEquals(67890L, saved.modelVersionId)
            assertEquals("v1.0", saved.versionLabel)
            assertEquals(0.8f, saved.strengthModel)
            assertEquals(0.7f, saved.strengthClip)

            val all = repository.assetFavoritesFlow.first()
            assertEquals(1, all.size)
            assertTrue(all.first() is AssetFavorite.Lora)
            assertEquals("My Fav Lora", all.first().name)
            assertFalse(all.first().displayInStudio)
        }
    }

    @Test
    fun saveAndRetrieveTiFavoritePreservesTriggerTextAndWeight() {
        runBlocking {
            val ti = AttachedTi(
                id = "ti_9999_555",
                modelId = 9999L,
                modelVersionId = 555L,
                name = "BadDream",
                versionLabel = "v2.0 (SD 1.5)",
                baseModel = "SD 1.5",
                strength = 1.2f,
            )

            val saved = repository.saveTiFavorite(ti, customName = "Embedding Fav", triggerText = "bad-dream")
            assertEquals("Embedding Fav", saved.name)
            assertEquals(9999L, saved.modelId)
            assertEquals(555L, saved.modelVersionId)
            assertEquals("bad-dream", saved.triggerText)
            assertEquals(1.2f, saved.strength)

            val all = repository.assetFavoritesFlow.first()
            assertEquals(1, all.size)
            assertTrue(all.first() is AssetFavorite.TextualInversion)
            assertFalse(all.first().displayInStudio)
        }
    }

    @Test
    fun saveTwiceUpsertsWithoutDuplicateAndReorderingPersistsOrder() {
        runBlocking {
            val loraA = AttachedLora(id = "l1", modelId = 101L, modelVersionId = 1001L, name = "Alpha", versionName = "v1.0")
            val loraB = AttachedLora(id = "l2", modelId = 102L, modelVersionId = 1002L, name = "Beta", versionName = "v1.0")
            val favA1 = repository.saveLoraFavorite(loraA)
            val favB = repository.saveLoraFavorite(loraB)
            // Saving same (type, modelId, modelVersionId) updates existing instead of creating duplicate
            repository.updateAssetFavorite(favA1.copy(displayInStudio = true))
            val favA2 = repository.saveLoraFavorite(loraA, customName = "Alpha Renamed", strengthModel = 0.6f)

            assertTrue(favA2.displayInStudio)
            assertTrue(repository.findAssetFavorite(favA2.id)!!.displayInStudio)
            repository.markAssetFavoriteAvailability(favA2.id, false)
            assertTrue(repository.findAssetFavorite(favA2.id)!!.displayInStudio)
            assertEquals(favA1.id, favA2.id)
            assertEquals(2, repository.getAssetFavorites().size)
            assertEquals(listOf("Alpha Renamed", "Beta"), repository.getAssetFavorites().map { it.name })

            // Move Beta up -> Beta, Alpha Renamed
            repository.moveAssetFavorite(favB.id, -1)
            assertEquals(listOf("Beta", "Alpha Renamed"), repository.getAssetFavorites().map { it.name })

            // Boundary moves are safe no-ops
            repository.moveAssetFavorite(favB.id, -1)
            assertEquals(listOf("Beta", "Alpha Renamed"), repository.getAssetFavorites().map { it.name })
        }
    }

    @Test
    fun updateValidatesNameAndRejectsOutOfRangeOrNonFiniteWeights() {
        runBlocking {
            val lora = AttachedLora(id = "l1", modelId = 100L, modelVersionId = 200L, name = "Lora X", versionName = "v1.0")
            val saved = repository.saveLoraFavorite(lora)

            val updated = saved.copy(
                name = "  Updated Lora Name  ",
                strengthModel = 1.25f,
                strengthClip = -0.5f,
            )
            repository.updateAssetFavorite(updated)

            val fetched = repository.findAssetFavorite(saved.id) as AssetFavorite.Lora
            assertEquals("Updated Lora Name", fetched.name)
            assertEquals(1.25f, fetched.strengthModel)
            assertEquals(-0.5f, fetched.strengthClip)

            val outOfRange = fetched.copy(strengthModel = SliderMath.STRENGTH_SLIDER_MAX + 1f)
            assertTrue(AssetFavoritePolicy.validate(outOfRange).isFailure)

            val nonFinite = fetched.copy(strengthClip = Float.NaN)
            assertTrue(AssetFavoritePolicy.validate(nonFinite).isFailure)

            val blankName = fetched.copy(name = "   ")
            assertTrue(AssetFavoritePolicy.validate(blankName).isFailure)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankNameThrowsOnSave() {
        runBlocking {
            val lora = AttachedLora(id = "l1", modelId = 100L, modelVersionId = 200L, name = "Lora X", versionName = "v1.0")
            repository.saveLoraFavorite(lora, customName = "   ")
        }
    }

    @Test
    fun malformedDatabaseEntityIsSanitizedSafely() {
        val corrupted = AssetFavoriteEntity(
            id = "bad_row",
            type = AssetFavoriteType.LORA.name,
            modelId = 777L,
            modelVersionId = 888L,
            name = "   ",
            assetName = "Fallback Asset",
            versionLabel = "v1",
            baseModel = "SDXL 1.0",
            strengthModel = Float.NaN,
            strengthClip = 42.0f,
            triggerText = "",
            sourceUrl = "",
            createdAtMillis = 1L,
            sortOrder = 0,
            isAvailable = true,
        )
        val domain = corrupted.toDomain() as AssetFavorite.Lora
        assertEquals("Fallback Asset", domain.name)
        assertEquals(0.75f, domain.strengthModel)
        assertEquals(SliderMath.STRENGTH_SLIDER_MAX, domain.strengthClip)
    }

    @Test
    fun deduplicateRemovesDuplicateAssetIdentitiesKeepingFirst() {
        val first = AssetFavorite.Lora(
            id = "id_1",
            modelId = 55L,
            modelVersionId = 550L,
            name = "First",
            assetName = "Asset",
            versionLabel = "v1",
        )
        val dup = first.copy(id = "id_2", name = "Duplicate")
        val otherVersion = first.copy(id = "id_3", modelVersionId = 551L, name = "Other Version")

        val result = AssetFavoritePolicy.deduplicate(listOf(first, dup, otherVersion))
        assertEquals(listOf("First", "Other Version"), result.map { it.name })
    }

    @Test
    fun displayFilterAndPreviewModesStayIndependentOfAssetSafety() {
        val lora = AssetFavorite.Lora(
            id = "display_lora",
            modelId = 1L,
            modelVersionId = 2L,
            name = "Displayed",
            assetName = "Asset",
            versionLabel = "v1",
            baseModel = "SDXL 1.0",
            isNsfw = true,
            displayInStudio = true,
        )
        val ti = AssetFavorite.TextualInversion(
            id = "hidden_ti",
            modelId = 3L,
            modelVersionId = 4L,
            name = "Modal only",
            assetName = "Embedding",
            baseModel = "SD 1.5",
        )
        val sdxlGroup = net.hordeslop.studio.domain.HordeConstants.CIVITAI_LORA_GROUPS
            .first { it.apiValues.contains("SDXL 1.0") }
        val displayed = AssetFavoritePolicy.filterFavorites(
            favorites = listOf(lora, ti),
            displayInStudioOnly = true,
            allBaseModels = false,
            baseModelGroupIds = setOf(sdxlGroup.id),
            baseModelGroups = listOf(sdxlGroup),
        )
        assertEquals(listOf<AssetFavorite>(lora), displayed)
        assertEquals(2, AssetFavoritePolicy.filterFavorites(listOf(lora, ti)).size)

        val safe = CivitaiPreview(url = "https://img/safe.png", isMature = false)
        val mature = CivitaiPreview(url = "https://img/mature.png", isMature = true)
        val previews = listOf(safe, mature)
        assertEquals(previews, net.hordeslop.studio.domain.CivitaiPreviewDisplayPolicy.visiblePreviews(previews, net.hordeslop.studio.domain.GalleryNsfwDisplayMode.SHOW_ALL))
        assertEquals(previews, net.hordeslop.studio.domain.CivitaiPreviewDisplayPolicy.visiblePreviews(previews, net.hordeslop.studio.domain.GalleryNsfwDisplayMode.BLUR))
        assertEquals(listOf(safe), net.hordeslop.studio.domain.CivitaiPreviewDisplayPolicy.visiblePreviews(previews, net.hordeslop.studio.domain.GalleryNsfwDisplayMode.HIDE))
        assertFalse(net.hordeslop.studio.domain.CivitaiPreviewDisplayPolicy.shouldBlur(safe, net.hordeslop.studio.domain.GalleryNsfwDisplayMode.BLUR, emptySet()))
        assertTrue(net.hordeslop.studio.domain.CivitaiPreviewDisplayPolicy.shouldBlur(mature, net.hordeslop.studio.domain.GalleryNsfwDisplayMode.BLUR, emptySet()))
        assertFalse(net.hordeslop.studio.domain.CivitaiPreviewDisplayPolicy.shouldBlur(mature, net.hordeslop.studio.domain.GalleryNsfwDisplayMode.BLUR, setOf(mature.url)))
    }

    @Test
    fun deleteByIdAndByAssetRemoveFavorite() {
        runBlocking {
            val lora = AttachedLora(id = "l1", modelId = 300L, modelVersionId = 400L, name = "Del Lora", versionName = "v1.0")
            val saved = repository.saveLoraFavorite(lora)
            assertEquals(1, repository.assetFavoritesFlow.first().size)

            repository.deleteAssetFavoriteByAsset(AssetFavoriteType.LORA, 300L, 400L)
            assertTrue(repository.assetFavoritesFlow.first().isEmpty())
            assertFalse(repository.isAssetFavorite(AssetFavoriteType.LORA, 300L, 400L))
            // Repeating deleteById on absent ID is a safe no-op
            repository.deleteAssetFavorite(saved.id)
        }
    }

    @Test
    fun applyFavoriteToStudioStateRestoresAssetsAndPreservesUnrelatedSettings() {
        val initial = StudioUiState(
            prompt = "astronaut in garden",
            negativePrompt = "low quality",
            selectedModels = listOf("Juggernaut XL"),
            seed = "98765",
            steps = 28,
            cfg = 6.5f,
            clipSkip = 2,
            width = 832,
            height = 1216,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
        )

        val loraFav = AssetFavorite.Lora(
            id = "fav_l1",
            modelId = 2001L,
            modelVersionId = 3001L,
            name = "Detail Enhancer",
            assetName = "Detail Enhancer Raw",
            versionLabel = "v3",
            baseModel = "SDXL 1.0",
            strengthModel = 0.65f,
            strengthClip = 0.55f,
        )

        val afterLora = MainViewModel.applyFavoriteToState(initial, loraFav)
        assertEquals(1, afterLora.loras.size)
        val attached = afterLora.loras.first()
        assertEquals(2001L, attached.modelId)
        assertEquals(3001L, attached.modelVersionId)
        assertEquals(0.65f, attached.strengthModel)
        assertEquals(0.55f, attached.strengthClip)
        assertEquals(initial.prompt, afterLora.prompt)
        assertEquals(initial.negativePrompt, afterLora.negativePrompt)
        assertEquals(initial.selectedModels, afterLora.selectedModels)
        assertEquals(initial.seed, afterLora.seed)
        assertEquals(initial.steps, afterLora.steps)
        assertEquals(initial.cfg, afterLora.cfg)
        assertEquals(initial.clipSkip, afterLora.clipSkip)
        assertEquals(initial.width, afterLora.width)
        assertEquals(initial.height, afterLora.height)
        assertEquals(initial.sampler, afterLora.sampler)
        assertEquals(initial.scheduler, afterLora.scheduler)

        val tiFav = AssetFavorite.TextualInversion(
            id = "fav_ti1",
            modelId = 4001L,
            modelVersionId = 5001L,
            name = "FastNegative",
            assetName = "FastNegativeV2",
            versionLabel = "v2",
            baseModel = "SD 1.5",
            triggerText = "fastneg_token",
            strength = 0.9f,
        )

        val afterTi = MainViewModel.applyFavoriteToState(afterLora, tiFav)
        assertEquals(1, afterTi.tis.size)
        assertEquals(4001L, afterTi.tis.first().modelId)
        assertEquals(0.9f, afterTi.tis.first().strength)
        assertTrue(afterTi.prompt.contains("fastneg_token"))
        // Applying again does not duplicate trigger token
        val afterTiAgain = MainViewModel.applyFavoriteToState(afterTi, tiFav)
        assertEquals(afterTi.prompt, afterTiAgain.prompt)
    }

    @Test
    fun unavailableFavoriteIsBlockedWithoutSilentVersionSubstitution() {
        val initial = StudioUiState(
            civitaiResultsLoras = listOf(
                AttachedLora(
                    id = "lora_2001_9999",
                    modelId = 2001L,
                    name = "Detail Enhancer",
                    versionName = "v9",
                    modelVersionId = 9999L,
                    versions = listOf(CivitaiVersion(id = 9999L, name = "v9", baseModel = "SDXL 1.0")),
                ),
            ),
        )
        val missingVersionFav = AssetFavorite.Lora(
            id = "fav_missing",
            modelId = 2001L,
            modelVersionId = 3001L, // Removed from catalog versions
            name = "Old Detail v3",
            assetName = "Detail Enhancer",
            versionLabel = "v3",
        )

        assertFalse(AssetFavoritePolicy.isAvailableInCatalog(missingVersionFav, initial.civitaiResultsLoras))
        val result = MainViewModel.applyFavoriteToState(initial, missingVersionFav)
        assertTrue(result.loras.isEmpty())
        assertTrue(result.toastMessage?.contains("unavailable", ignoreCase = true) == true)

        val markedUnavailable = missingVersionFav.copy(modelVersionId = 9999L, isAvailable = false)
        assertFalse(AssetFavoritePolicy.isAvailableInCatalog(markedUnavailable, initial.civitaiResultsLoras))
        val markedResult = MainViewModel.applyFavoriteToState(initial, markedUnavailable)
        assertTrue(markedResult.loras.isEmpty())
    }

    @Test
    fun roomMigration3To4CreatesAssetFavoritesTable() {
        val dbFile = File.createTempFile("migration_3_4_", ".db", context.cacheDir)
        try {
            val helperFactory = FrameworkSQLiteOpenHelperFactory()
            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(3) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS prompt_history (
                                    id TEXT NOT NULL PRIMARY KEY,
                                    title TEXT,
                                    prompt TEXT NOT NULL,
                                    negativePrompt TEXT NOT NULL,
                                    model TEXT NOT NULL,
                                    steps INTEGER NOT NULL,
                                    cfg REAL NOT NULL,
                                    clipSkip INTEGER NOT NULL,
                                    sampler TEXT NOT NULL,
                                    scheduler TEXT NOT NULL,
                                    timestampMillis INTEGER NOT NULL,
                                    isFavorite INTEGER NOT NULL
                                )
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build()
            helperFactory.create(config).use { helper ->
                val v3Db = helper.writableDatabase
                HordecraftDatabase.MIGRATION_3_4.migrate(v3Db)
                v3Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='asset_favorites'").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("asset_favorites", cursor.getString(0))
                }
            }
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun roomMigration11To12DefaultsExistingFavoritesToHiddenInStudio() {
        val dbFile = File.createTempFile("migration_11_12_", ".db", context.cacheDir)
        try {
            val factory = FrameworkSQLiteOpenHelperFactory()
            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(11) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE asset_favorites (
                                    id TEXT NOT NULL PRIMARY KEY,
                                    type TEXT NOT NULL,
                                    modelId INTEGER NOT NULL,
                                    modelVersionId INTEGER NOT NULL,
                                    name TEXT NOT NULL,
                                    assetName TEXT NOT NULL,
                                    versionLabel TEXT NOT NULL,
                                    baseModel TEXT NOT NULL,
                                    strengthModel REAL NOT NULL,
                                    strengthClip REAL NOT NULL,
                                    triggerText TEXT NOT NULL,
                                    sourceUrl TEXT NOT NULL,
                                    createdAtMillis INTEGER NOT NULL,
                                    sortOrder INTEGER NOT NULL DEFAULT 0,
                                    isAvailable INTEGER NOT NULL DEFAULT 1,
                                    isNsfw INTEGER NOT NULL DEFAULT 0
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                INSERT INTO asset_favorites VALUES (
                                    'existing', 'LORA', 1, 2, 'Existing', 'Asset', 'v1', 'SDXL 1.0',
                                    1.0, 1.0, '', '', 0, 0, 1, 0
                                )
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build()
            factory.create(config).use { helper ->
                val db = helper.writableDatabase
                HordecraftDatabase.MIGRATION_11_12.migrate(db)
                db.query("SELECT displayInStudio FROM asset_favorites WHERE id = 'existing'").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(0, cursor.getInt(0))
                }
            }
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun olderJsonBackupDefaultsDisplayInStudioToFalse() {
        val bundle = DatabaseBackupCodec.decodeJson(
            """{"assetFavorites":[{"id":"old","type":"LORA","modelId":1,"name":"Old favorite"}]}""",
        )
        assertFalse(bundle.assetFavorites.single().displayInStudio)
    }

    @Test
    fun databaseBackupExportAndImportRoundTripPreservesFavoritesAndOrder() {
        runBlocking {
            val lora = AttachedLora(
                id = "l_bak",
                modelId = 500L,
                modelVersionId = 600L,
                name = "Backup Lora",
                versionName = "v1.2",
                strengthModel = 0.9f,
                strengthClip = 0.85f,
            )
            val ti = AttachedTi(
                id = "t_bak",
                modelId = 700L,
                modelVersionId = 800L,
                name = "Backup TI",
                versionLabel = "v1",
                strength = 1.1f,
            )
            val first = repository.saveLoraFavorite(lora, customName = "First Favorite")
            repository.updateAssetFavorite(first.copy(displayInStudio = true))
            repository.saveTiFavorite(ti, customName = "Second Favorite", triggerText = "bak_ti")
            assertEquals(2, repository.assetFavoritesFlow.first().size)

            val backupFile = File.createTempFile("hordeslop_backup_", ".json", context.cacheDir)
            try {
                val uri = Uri.fromFile(backupFile)
                val exportedCounts = repository.exportDatabaseToUri(uri)
                assertEquals(2, exportedCounts.assetFavoritesCount)

                dao.deleteAll()
                assertTrue(repository.assetFavoritesFlow.first().isEmpty())

                val importedCounts = repository.importDatabaseFromUri(uri, replaceExisting = true)
                assertEquals(2, importedCounts.assetFavoritesCount)

                val restored = repository.assetFavoritesFlow.first()
                assertEquals(2, restored.size)
                assertEquals("First Favorite", restored[0].name)
                assertEquals(0.9f, (restored[0] as AssetFavorite.Lora).strengthModel)
            assertTrue(restored[0].displayInStudio)
            assertFalse(restored[1].displayInStudio)
                assertEquals("Second Favorite", restored[1].name)
                assertEquals("bak_ti", (restored[1] as AssetFavorite.TextualInversion).triggerText)
            } finally {
                backupFile.delete()
            }
        }
    }
}
