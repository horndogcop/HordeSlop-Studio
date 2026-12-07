package net.hordeslop.studio

import android.content.Context
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppSettingsBackupDto
import net.hordeslop.studio.data.local.AssetFavoriteEntity
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.remote.ActiveModelDto
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.CivitaiImageItemDto
import net.hordeslop.studio.data.remote.CivitaiImagesResponseDto
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelFileDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiSearchResponseDto
import net.hordeslop.studio.data.remote.GenerationCheckDto
import net.hordeslop.studio.data.remote.GenerationStatusDto
import net.hordeslop.studio.data.remote.*
import net.hordeslop.studio.data.repository.HordecraftRepository
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiImageMetadataParser
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CivitaiModelFilterDefaults
import net.hordeslop.studio.domain.CivitaiModelHelper
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.domain.TriStateNsfwFilter
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CivitaiBrowserAndMetadataTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private lateinit var context: Context
    private lateinit var database: HordecraftDatabase
    private lateinit var fakeCivitaiApi: FakeCivitaiApiService
    private lateinit var repository: HordecraftRepository

    private fun hordeModel(name: String, baseline: String): HordeModel = HordeModel(
        name = name,
        baseline = baseline,
        workers = 1,
        queued = 0,
        etaSeconds = 10,
        defaultSteps = 20,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 10,
        suggestedMaxSteps = 40,
        suggestedMinCfg = 3f,
        suggestedMaxCfg = 10f,
        suggestedWidth = 512,
        suggestedHeight = 512,
    )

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
        override suspend fun getPublicUser(id: Long, apiKey: String): HordeUserDto = getUser(id)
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

    private class FakeCivitaiApiService : CivitaiApiService {
        var lastNsfwParam: Boolean? = null
        var lastBaseModels: List<String>? = null
        var lastLimit: Int? = null
        var searchItems: List<CivitaiModelDto> = emptyList()
        var imagesResponse: CivitaiImagesResponseDto = CivitaiImagesResponseDto()

        override suspend fun searchModels(
            authHeader: String?,
            query: String?,
            type: String,
            baseModels: List<String>?,
            limit: Int,
            sort: String,
            nsfw: Boolean,
        ): CivitaiSearchResponseDto {
            lastNsfwParam = nsfw
            lastBaseModels = baseModels
            lastLimit = limit
            return CivitaiSearchResponseDto(items = searchItems)
        }

        override suspend fun getModelById(authHeader: String?, id: Long): CivitaiModelDto =
            searchItems.firstOrNull { it.id == id } ?: CivitaiModelDto()

        override suspend fun getModelVersionById(authHeader: String?, id: Long): CivitaiModelVersionDto =
            CivitaiModelVersionDto()

        override suspend fun getImages(
            authHeader: String?,
            imageId: Long?,
            modelVersionId: Long?,
            limit: Int,
            nsfw: String?,
        ): CivitaiImagesResponseDto = imagesResponse
    }

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication() as HordecraftApp
        context = app
        database = Room.inMemoryDatabaseBuilder(context, HordecraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeCivitaiApi = FakeCivitaiApiService()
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
            civitaiApi = fakeCivitaiApi,
            modelRefRepo = ModelReferenceRepository(okHttp, json),
            storageManager = WebpStorageManager(context),
            downloadOkHttpClient = okHttp,
            json = json,
            assetFavoriteDao = database.assetFavoriteDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun defaultLoraStrengthIsOneForDomainAndSearchMapping() = runBlocking {
        val domainDefault = AttachedLora(
            id = "1",
            modelId = 10L,
            name = "Demo",
            versionName = "v1",
            modelVersionId = 100L,
        )
        assertEquals(1.0f, domainDefault.strengthModel)
        assertEquals(1.0f, domainDefault.strengthClip)

        fakeCivitaiApi.searchItems = listOf(
            CivitaiModelDto(
                id = 55L,
                name = "DefaultStrengthLora",
                type = "LORA",
                nsfw = false,
                modelVersions = listOf(
                    CivitaiModelVersionDto(
                        id = 5501L,
                        name = "v1.0",
                        baseModel = "SDXL 1.0",
                        files = listOf(CivitaiModelFileDto(sizeKB = 150_000.0, primary = true)),
                    ),
                ),
            ),
        )

        val results = repository.searchCivitaiLoras(
            query = "",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.BOTH,
        )
        assertEquals(1, results.size)
        assertEquals(1.0f, results.first().strengthModel)
        assertEquals(1.0f, results.first().strengthClip)
    }

    @Test
    fun modelFilterDefaultsResolveFluxZImageSdxlAndPseudoModels() {
        val models = listOf(
            hordeModel(name = "Flux.1-dev fp8", baseline = "flux_1"),
            hordeModel(name = "Z-Image Turbo", baseline = "z_image"),
            hordeModel(name = "AlbedoBase XL (SDXL)", baseline = "stable_diffusion_xl"),
            hordeModel(name = "Pony Diffusion V6 XL", baseline = "pony"),
        )

        val fluxLora = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("Flux.1-dev fp8"), models, "lora")
        assertFalse(fluxLora.allModels)
        assertEquals(setOf("flux1_s", "flux1_d"), fluxLora.selectedGroupIds)

        val zImageLora = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("Z-Image Turbo"), models, "lora")
        assertFalse(zImageLora.allModels)
        assertEquals(setOf("z_image", "z_image_turbo"), zImageLora.selectedGroupIds)

        val sdxlLora = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("AlbedoBase XL (SDXL)"), models, "lora")
        assertEquals(setOf("sdxl_all"), sdxlLora.selectedGroupIds)

        val sdxlTi = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("AlbedoBase XL (SDXL)"), models, "ti")
        assertEquals(setOf("sdxl"), sdxlTi.selectedGroupIds)

        val pseudoFallback = CivitaiModelFilterDefaults.resolveDefaultFilters(
            listOf(PseudoModel.LET_HORDE_DECIDE.displayName),
            models,
            "lora",
        )
        assertTrue(pseudoFallback.allModels)
        assertTrue(pseudoFallback.selectedGroupIds.isEmpty())
    }

    @Test
    fun animaBaselineFilterIsPresentResolvesWithoutFalsePositivesAndQueriesCivitaiApi() = runBlocking {
        val animaGroup = HordeConstants.CIVITAI_LORA_GROUPS.firstOrNull { it.id == "anima" }
        assertNotNull(animaGroup)
        assertEquals("Anima", animaGroup?.label)
        assertEquals(listOf("Anima"), animaGroup?.apiValues)

        val models = listOf(
            hordeModel(name = "Anima-Turbo-v1.1", baseline = "Anima"),
            hordeModel(name = "Animagine XL", baseline = "stable_diffusion_xl"),
            hordeModel(name = "Rev Animated", baseline = "stable diffusion 1"),
        )
        val animaLora = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("Anima-Turbo-v1.1"), models, "lora")
        assertFalse(animaLora.allModels)
        assertEquals(setOf("anima"), animaLora.selectedGroupIds)

        val animagineLora = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("Animagine XL"), models, "lora")
        assertEquals(setOf("sdxl_all"), animagineLora.selectedGroupIds)

        val revAnimatedLora = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("Rev Animated"), models, "lora")
        assertEquals(setOf("sd1x_all"), revAnimatedLora.selectedGroupIds)

        repository.searchCivitaiLoras(
            query = "anime",
            allModels = false,
            selectedGroupIds = setOf("anima"),
        )
        assertEquals(listOf("Anima"), fakeCivitaiApi.lastBaseModels)
    }

    @Test
    fun triStateNsfwSearchAndFavoritesFilteringWorkCorrectly() = runBlocking {
        fakeCivitaiApi.searchItems = listOf(
            CivitaiModelDto(
                id = 1L,
                name = "SafeLora",
                type = "LORA",
                nsfw = false,
                modelVersions = listOf(CivitaiModelVersionDto(id = 11L, name = "v1")),
            ),
            CivitaiModelDto(
                id = 2L,
                name = "MatureLora",
                type = "LORA",
                nsfw = true,
                modelVersions = listOf(CivitaiModelVersionDto(id = 22L, name = "v1")),
            ),
        )

        val nsfwOnly = repository.searchCivitaiLoras(
            query = "",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.NSFW,
        )
        assertEquals(true, fakeCivitaiApi.lastNsfwParam)
        assertEquals(listOf(2L), nsfwOnly.map { it.modelId })

        val sfwOnly = repository.searchCivitaiLoras(
            query = "",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.SFW,
        )
        assertEquals(false, fakeCivitaiApi.lastNsfwParam)
        assertEquals(listOf(1L), sfwOnly.map { it.modelId })

        val both = repository.searchCivitaiLoras(
            query = "",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.BOTH,
        )
        assertEquals(true, fakeCivitaiApi.lastNsfwParam)
        assertEquals(listOf(1L, 2L), both.map { it.modelId })

        val favSafe = AssetFavorite.Lora("f1", 1L, 11L, "SafeFav", "SafeLora", "v1", isNsfw = false)
        val favNsfw = AssetFavorite.TextualInversion("f2", 2L, 22L, "MatureFav", "MatureTI", "v1", isNsfw = true)
        val favs = listOf(favSafe, favNsfw)
        assertEquals(listOf("f2"), AssetFavoritePolicy.filterFavorites(favs, nsfwFilter = TriStateNsfwFilter.NSFW).map { it.id })
        assertEquals(listOf("f1"), AssetFavoritePolicy.filterFavorites(favs, nsfwFilter = TriStateNsfwFilter.SFW).map { it.id })
        assertEquals(listOf("f1", "f2"), AssetFavoritePolicy.filterFavorites(favs, nsfwFilter = TriStateNsfwFilter.BOTH).map { it.id })
    }

    @Test
    fun versionSpecificPreviewsAndSizesAndOversizedDetectionAreAccurate() {
        val v1Preview = CivitaiPreview(url = "https://img/v1.png", isMature = false)
        val v2Preview = CivitaiPreview(url = "https://img/v2.png", isMature = false)
        val v1 = CivitaiVersion(
            id = 101L,
            name = "Small",
            baseModel = "SDXL 1.0",
            sizeKb = 122_880.0, // 120.0 MB
            previews = listOf(v1Preview),
        )
        val v2 = CivitaiVersion(
            id = 202L,
            name = "Huge",
            baseModel = "Flux.1 D",
            sizeKb = 460_800.0, // 450.0 MB (> 400 MB)
            previews = listOf(v2Preview),
        )
        val lora = AttachedLora(
            id = "lora_1",
            modelId = 50L,
            name = "MultiVerLora",
            versionName = "Small",
            modelVersionId = 101L,
            versions = listOf(v1, v2),
            previews = listOf(v1Preview),
        )

        assertEquals(listOf(v1Preview), lora.previewsForSelectedVersion())
        assertEquals(listOf(v2Preview), lora.copy(modelVersionId = 202L).previewsForSelectedVersion())

        val ti = AttachedTi(
            id = "ti_1",
            modelId = 60L,
            modelVersionId = 301L,
            name = "MultiVerTi",
            versionLabel = "v1",
            versions = listOf(
                CivitaiVersion(id = 301L, name = "v1", baseModel = "SD 1.5", previews = listOf(v1Preview)),
                CivitaiVersion(id = 302L, name = "v2", baseModel = "SD 1.5", previews = listOf(v2Preview)),
            ),
        )
        assertEquals(listOf(v1Preview), ti.previewsForDisplay())
        assertEquals(listOf(v2Preview), ti.copy(modelVersionId = 302L).previewsForDisplay())

        assertFalse(CivitaiModelHelper.isOversized(v1.sizeKb))
        assertTrue(CivitaiModelHelper.isOversized(v2.sizeKb))
        assertEquals("120.0 MB – 450.0 MB", CivitaiModelHelper.formatMinMaxSizes(listOf(v1, v2)))
        assertEquals("120.0 MB", CivitaiModelHelper.formatMinMaxSizes(listOf(v1)))
        assertEquals("<p>Hi</p>".let { CivitaiModelHelper.formatDescription(it) }, "Hi")
        assertEquals("https://civitai.com/models/50?modelVersionId=101", CivitaiModelHelper.modelUrl(50L, 101L))
    }

    @Test
    fun civitaiImageMetadataParserAndLazyFetchHandleRichAndEmptyMetadata() = runBlocking {
        val metaObj = buildJsonObject {
            put("prompt", "cyberpunk fox, <lora:neon_fur:0.8>")
            put("negativePrompt", "blurry, deformed")
            put("Model", "AlbedoBase XL")
            put("Version", "v2.1")
            put("sampler", "DPM++ 2M")
            put("Schedule type", "Karras")
            put("steps", 28)
            put("cfgScale", 6.5)
            put("clipSkip", 2)
            put("seed", "987654321")
            put("Size", "832x1216")
            put(
                "civitaiResources",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("type", "checkpoint")
                            put("modelName", "AlbedoBase")
                            put("modelVersionId", 4444L)
                        },
                    )
                },
            )
            put("Hires upscale", "1.5")
        }

        val parsed = CivitaiImageMetadataParser.parse(metaObj)
        assertNotNull(parsed)
        assertEquals("cyberpunk fox, <lora:neon_fur:0.8>", parsed!!.prompt)
        assertEquals("blurry, deformed", parsed.negativePrompt)
        assertEquals("AlbedoBase XL", parsed.model)
        assertEquals("v2.1", parsed.version)
        assertEquals("DPM++ 2M", parsed.sampler)
        assertEquals("Karras", parsed.scheduler)
        assertEquals(28, parsed.steps)
        assertEquals(6.5f, parsed.cfgScale)
        assertEquals(2, parsed.clipSkip)
        assertEquals("987654321", parsed.seed)
        assertEquals("832 × 1216", parsed.dimensionsLabel)
        assertTrue(parsed.resources.any { it.name == "AlbedoBase" && it.type == "checkpoint" })
        assertTrue(parsed.resources.any { it.name == "neon_fur" && it.type == "lora" && it.weight == 0.8f })
        assertEquals("1.5", parsed.extraFields["Hires upscale"])

        assertNull(CivitaiImageMetadataParser.parse(null))
        assertNull(CivitaiImageMetadataParser.parse(JsonObject(emptyMap())))

        fakeCivitaiApi.imagesResponse = CivitaiImagesResponseDto(
            items = listOf(
                CivitaiImageItemDto(
                    id = 999L,
                    url = "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/abc/sample.jpeg",
                    width = 832,
                    height = 1216,
                    meta = metaObj,
                ),
            ),
        )
        val fetched = repository.fetchCivitaiImageMetadata(
            imageId = 999L,
            modelVersionId = 101L,
            imageUrl = "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/abc/sample.jpeg",
        )
        assertNotNull(fetched)
        assertEquals(999L, fetched!!.imageId)
        assertEquals("DPM++ 2M", fetched.metadata?.sampler)
        assertEquals(
            "https://civitai.com/images/999",
            CivitaiModelHelper.imagePageUrl(
                CivitaiPreview(url = "https://example.com/a.jpg", isMature = false, imageId = 999L),
                modelId = 50L,
                modelVersionId = 101L,
            ),
        )
    }

    @Test
    fun backupRoundtripPreservesIsNsfwAndCivitaiLinkPreference() {
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            assetFavorites = listOf(
                AssetFavoriteEntity(
                    id = "fav_nsfw",
                    type = AssetFavoriteType.LORA.name,
                    modelId = 77L,
                    modelVersionId = 88L,
                    name = "MatureStyle",
                    strengthModel = 1.0f,
                    strengthClip = 1.0f,
                    isNsfw = true,
                ),
            ),
            settings = AppSettings(civitaiLinkPreference = CivitaiLinkOpenPreference.WEBVIEW),
        )

        val encoded = DatabaseBackupCodec.encodeJson(bundle)
        val decoded = DatabaseBackupCodec.decodeJson(encoded)
        assertEquals(true, decoded.assetFavorites.first().isNsfw)
        assertEquals(CivitaiLinkOpenPreference.WEBVIEW.storageKey, decoded.appSettings?.civitaiLinkPreference)

        val merged = DatabaseBackupCodec.mergeSettings(
            dto = AppSettingsBackupDto(civitaiLinkPreference = CivitaiLinkOpenPreference.BROWSER.storageKey),
            current = AppSettings(civitaiLinkPreference = CivitaiLinkOpenPreference.ASK),
        )
        assertEquals(CivitaiLinkOpenPreference.BROWSER, merged.civitaiLinkPreference)
    }

    @Test
    fun migration4To5AddsIsNsfwColumnWithDefaultZero() {
        val dbName = "migration_4_5_test.db"
        context.deleteDatabase(dbName)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `asset_favorites` (
                            `id` TEXT NOT NULL,
                            `type` TEXT NOT NULL,
                            `modelId` INTEGER NOT NULL,
                            `modelVersionId` INTEGER NOT NULL,
                            `name` TEXT NOT NULL,
                            `assetName` TEXT NOT NULL,
                            `versionLabel` TEXT NOT NULL,
                            `baseModel` TEXT NOT NULL,
                            `strengthModel` REAL NOT NULL,
                            `strengthClip` REAL NOT NULL,
                            `triggerText` TEXT NOT NULL,
                            `sourceUrl` TEXT NOT NULL,
                            `createdAtMillis` INTEGER NOT NULL,
                            `sortOrder` INTEGER NOT NULL,
                            `isAvailable` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        INSERT INTO `asset_favorites` VALUES (
                            'fav_1', 'LORA', 12, 34, 'Fav 1', 'Fav', 'v1', 'SDXL 1.0',
                            1.0, 1.0, '', '', 1000, 0, 1
                        )
                        """.trimIndent(),
                    )
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val rawHelper = factory.create(config)
        val rawDb = rawHelper.writableDatabase
        HordecraftDatabase.MIGRATION_4_5.migrate(rawDb)
        rawDb.query("SELECT isNsfw FROM asset_favorites WHERE id = 'fav_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        rawHelper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun databaseMigration5To6AddsPromptHistoryRequestJsonAndBackupRoundTripsIt() {
        val dbName = "migration_5_6_test_${System.nanoTime()}.db"
        val factory = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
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
                    db.execSQL(
                        """
                        INSERT INTO prompt_history VALUES (
                            'hist_1', 'TestStyle', 'sunlit valley', 'blurry', 'Flux.1-dev fp8',
                            28, 7.0, 1, 'k_euler', 'normal', 1000, 0
                        )
                        """.trimIndent(),
                    )
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val rawHelper = factory.create(config)
        val rawDb = rawHelper.writableDatabase
        HordecraftDatabase.MIGRATION_5_6.migrate(rawDb)
        rawDb.query("SELECT requestJson FROM prompt_history WHERE id = 'hist_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("{}", c.getString(0))
        }
        rawHelper.close()
        context.deleteDatabase(dbName)

        val payloadJson = "{\"prompt\":\"sunlit valley\",\"style\":\"style-1\",\"params\":{\"loras\":[{\"name\":\"42\",\"is_version\":true}]}}"
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = listOf(
                net.hordeslop.studio.data.local.PromptHistoryEntity(
                    id = "hist_2",
                    title = "Style",
                    prompt = "sunlit valley",
                    negativePrompt = "",
                    model = "Flux.1-dev fp8",
                    steps = 28,
                    cfg = 7.0f,
                    clipSkip = 1,
                    sampler = "k_euler",
                    scheduler = "normal",
                    timestampMillis = 2000L,
                    isFavorite = true,
                    requestJson = payloadJson,
                ),
            ),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        assertEquals(payloadJson, decoded.promptHistory.single().requestJson)
    }
}
