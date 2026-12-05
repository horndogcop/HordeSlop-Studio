package net.hordeslop.studio.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AssetFavoriteDao
import net.hordeslop.studio.data.local.AssetFavoriteEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.local.toDomain
import net.hordeslop.studio.data.remote.ActiveModelDto
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.CivitaiImagesResponseDto
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiSearchResponseDto
import net.hordeslop.studio.data.remote.GenerationCheckDto
import net.hordeslop.studio.data.remote.GenerationStatusDto
import net.hordeslop.studio.data.remote.HordeApiService
import net.hordeslop.studio.data.remote.HordePerformanceDto
import net.hordeslop.studio.data.remote.HordeStyleDto
import net.hordeslop.studio.data.remote.HordeUserDto
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.data.remote.SharedKeyDto
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.SliderMath
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AssetFavoritesTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private lateinit var context: Context
    private lateinit var database: HordecraftDatabase
    private lateinit var dao: AssetFavoriteDao
    private lateinit var repository: HordecraftRepository

    private class NoOpHordeApiService : HordeApiService {
        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto = error("Unused")
        override suspend fun checkGeneration(id: String): GenerationCheckDto = error("Unused")
        override suspend fun getGenerationStatus(id: String): GenerationStatusDto = error("Unused")
        override suspend fun getImageRequestParameters(id: String): JsonObject = error("Unused")
        override suspend fun cancelGeneration(id: String): GenerationStatusDto = error("Unused")
        override suspend fun getModels(type: String): List<ActiveModelDto> = emptyList()
        override suspend fun getImageStyles(page: Int): List<HordeStyleDto> = emptyList()
        override suspend fun getSamplerConstraints(): JsonObject = JsonObject(emptyMap())
        override suspend fun getPerformance(): HordePerformanceDto = HordePerformanceDto()
        override suspend fun findUser(): HordeUserDto = HordeUserDto()
        override suspend fun getUser(id: Long): HordeUserDto = HordeUserDto(id = id)
        override suspend fun updateUser(id: Long, body: JsonObject): ModifyUserDto = ModifyUserDto()
        override suspend fun deleteUser(id: Long): SimpleResponseDto = SimpleResponseDto()
        override suspend fun transferKudos(body: JsonObject): KudosTransferredDto = KudosTransferredDto()
        override suspend fun createSharedKey(body: JsonObject): SharedKeyDto = SharedKeyDto()
        override suspend fun getSharedKey(id: String): SharedKeyDto = SharedKeyDto()
        override suspend fun updateSharedKey(id: String, body: JsonObject): SharedKeyDto = SharedKeyDto(id = id)
        override suspend fun deleteSharedKey(id: String): SimpleResponseDto = SimpleResponseDto()
        override suspend fun getMyWorkers(limit: Int?, cursor: String?): WorkerPageDto = WorkerPageDto()
        override suspend fun getWorkers(type: String?, name: String?): List<WorkerDetailsDto> = emptyList()
        override suspend fun getWorker(id: String): WorkerDetailsDto = WorkerDetailsDto(id = id)
        override suspend fun updateWorker(id: String, body: JsonObject): ModifyWorkerDto = ModifyWorkerDto()
        override suspend fun deleteWorker(id: String): DeletedWorkerDto = DeletedWorkerDto(deletedId = id)
        override suspend fun getWorkerMessages(userId: Long?, workerId: String?, validity: String?, page: Int?): List<WorkerMessageDto> = emptyList()
        override suspend fun postWorkerMessage(body: JsonObject): WorkerMessageDto = WorkerMessageDto()
        override suspend fun deleteWorkerMessage(id: String): SimpleResponseDto = SimpleResponseDto()
        override suspend fun getTeams(): List<TeamDetailsDto> = emptyList()
        override suspend fun getTeam(id: String): TeamDetailsDto = TeamDetailsDto(id = id)
        override suspend fun createTeam(body: JsonObject): ModifyTeamDto = ModifyTeamDto()
        override suspend fun updateTeam(id: String, body: JsonObject): ModifyTeamDto = ModifyTeamDto(id = id)
        override suspend fun deleteTeam(id: String): DeletedTeamDto = DeletedTeamDto(deletedId = id)
    }

    private class NoOpCivitaiApiService : CivitaiApiService {
        override suspend fun searchModels(
            authHeader: String?,
            query: String?,
            type: String,
            baseModels: List<String>?,
            limit: Int,
            sort: String,
            nsfw: Boolean,
        ): CivitaiSearchResponseDto = CivitaiSearchResponseDto()

        override suspend fun getModelById(authHeader: String?, id: Long): CivitaiModelDto =
            CivitaiModelDto()

        override suspend fun getModelVersionById(authHeader: String?, id: Long): CivitaiModelVersionDto =
            CivitaiModelVersionDto()

        override suspend fun getImages(
            authHeader: String?,
            imageId: Long?,
            modelVersionId: Long?,
            limit: Int,
            nsfw: String?,
        ): CivitaiImagesResponseDto = CivitaiImagesResponseDto()
    }

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication() as HordecraftApp
        context = app
        database = Room.inMemoryDatabaseBuilder(context, HordecraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.assetFavoriteDao()

        val okHttp = OkHttpClient()
        repository = HordecraftRepository(
            context = context,
            database = database,
            settingsStore = app.container.settingsStore,
            promptHistoryDao = database.promptHistoryDao(),
            modelDefaultsDao = database.modelDefaultsDao(),
            savedImageDao = database.savedImageDao(),
            activeJobDao = database.activeJobDao(),
            hordeApi = NoOpHordeApiService(),
            civitaiApi = NoOpCivitaiApiService(),
            modelRefRepo = ModelReferenceRepository(okHttp, json),
            storageManager = WebpStorageManager(context),
            downloadOkHttpClient = okHttp,
            json = json,
            assetFavoriteDao = dao,
        )
    }

    @After
    fun tearDown() {
        database.close()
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
            val favA2 = repository.saveLoraFavorite(loraA, customName = "Alpha Renamed", strengthModel = 0.6f)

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
            val helper = helperFactory.create(config)
            val v3Db = helper.writableDatabase
            HordecraftDatabase.MIGRATION_3_4.migrate(v3Db)
            v3Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='asset_favorites'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("asset_favorites", cursor.getString(0))
            }
            v3Db.close()
        } finally {
            dbFile.delete()
        }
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
            repository.saveLoraFavorite(lora, customName = "First Favorite")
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
                assertEquals("Second Favorite", restored[1].name)
                assertEquals("bak_ti", (restored[1] as AssetFavorite.TextualInversion).triggerText)
            } finally {
                backupFile.delete()
            }
        }
    }
}
