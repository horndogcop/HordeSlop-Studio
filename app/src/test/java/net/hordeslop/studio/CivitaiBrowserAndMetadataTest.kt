package net.hordeslop.studio

import android.content.Context
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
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
import net.hordeslop.studio.data.remote.CivitaiImageDto
import net.hordeslop.studio.data.remote.CivitaiImagesMetadataDto
import net.hordeslop.studio.data.remote.CivitaiImagesResponseDto
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelFileDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiSearchResponseDto
import net.hordeslop.studio.data.remote.CivitaiVersionParentModelDto
import net.hordeslop.studio.data.repository.HordecraftRepository
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiImageMetadataParser
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CivitaiMetadataFetchResult
import net.hordeslop.studio.domain.CivitaiModelFilterDefaults
import net.hordeslop.studio.domain.CivitaiModelHelper
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.domain.TriStateNsfwFilter
import net.hordeslop.studio.testing.FakeCivitaiApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CivitaiBrowserAndMetadataTest {

    private lateinit var harness: TestRepositoryHarness
    private lateinit var fakeCivitaiApi: RecordingCivitaiApiService
    private val json: Json get() = harness.json
    private val context: Context get() = harness.context
    private val database: HordecraftDatabase get() = harness.database
    private val repository: HordecraftRepository get() = harness.repository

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

    private data class ImageRequest(
        val imageId: Long?,
        val modelVersionId: Long?,
        val limit: Int,
        val nsfw: String?,
        val browsingLevel: Int?,
        val withMeta: Boolean?,
        val cursor: String?,
    )

    private class RecordingCivitaiApiService : FakeCivitaiApiService() {
        var lastTypes: List<String>? = null
        var lastNsfwParam: Boolean? = null
        var lastBaseModels: List<String>? = null
        var lastLimit: Int? = null
        var lastCursor: String? = null
        var lastPage: Int? = null
        var searchItems: List<CivitaiModelDto> = emptyList()
        var modelsById: Map<Long, CivitaiModelDto> = emptyMap()
        var versionLookup: CivitaiModelVersionDto = CivitaiModelVersionDto()
        var imagesResponse: CivitaiImagesResponseDto = CivitaiImagesResponseDto()
        var imagesHandler: (suspend (
            imageId: Long?,
            modelVersionId: Long?,
            limit: Int,
            nsfw: String?,
            browsingLevel: Int?,
            withMeta: Boolean?,
            cursor: String?,
        ) -> CivitaiImagesResponseDto)? = null
        val imageRequests = mutableListOf<ImageRequest>()

        override suspend fun searchModels(
            authHeader: String?,
            query: String?,
            types: List<String>,
            baseModels: List<String>?,
            limit: Int,
            sort: String,
            nsfw: Boolean,
            cursor: String?,
            page: Int?,
        ): CivitaiSearchResponseDto {
            lastTypes = types
            lastNsfwParam = nsfw
            lastBaseModels = baseModels
            lastLimit = limit
            lastCursor = cursor
            lastPage = page
            return CivitaiSearchResponseDto(items = searchItems)
        }

        override suspend fun getModelById(authHeader: String?, id: Long): CivitaiModelDto =
            modelsById[id] ?: searchItems.firstOrNull { it.id == id } ?: CivitaiModelDto()

        override suspend fun getModelVersionById(authHeader: String?, id: Long): CivitaiModelVersionDto =
            versionLookup

        override suspend fun getImages(
            authHeader: String?,
            imageId: Long?,
            modelVersionId: Long?,
            limit: Int,
            nsfw: String?,
            browsingLevel: Int?,
            withMeta: Boolean?,
            cursor: String?,
        ): CivitaiImagesResponseDto {
            imageRequests += ImageRequest(
                imageId = imageId,
                modelVersionId = modelVersionId,
                limit = limit,
                nsfw = nsfw,
                browsingLevel = browsingLevel,
                withMeta = withMeta,
                cursor = cursor,
            )
            return imagesHandler?.invoke(
                imageId,
                modelVersionId,
                limit,
                nsfw,
                browsingLevel,
                withMeta,
                cursor,
            ) ?: imagesResponse
        }
    }

    @Before
    fun setUp() {
        fakeCivitaiApi = RecordingCivitaiApiService()
        harness = TestRepositoryHarness(civitaiApi = fakeCivitaiApi)
    }

    @After
    fun tearDown() {
        harness.close()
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
            hordeModel(name = "Animagine XL", baseline = "SDXL"),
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
    fun modelFilterDefaultsResolveHiddenIllustriousNoobAiKreaAndBaselinePseudoModels() {
        val models = listOf(
            hordeModel(name = "Hassaku XL", baseline = "stable_diffusion_xl"),
            hordeModel(name = "Mistoon Anime", baseline = "stable_diffusion_xl"),
            hordeModel(name = "Krea2-Turbo_fp8", baseline = "Krea"),
        )

        val hassakuLora = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("Hassaku XL"), models, "lora")
        assertEquals(setOf("illustrious"), hassakuLora.selectedGroupIds)

        val mistoonTi = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("Mistoon Anime"), models, "ti")
        assertEquals(setOf("noobai"), mistoonTi.selectedGroupIds)

        val kreaLora = CivitaiModelFilterDefaults.resolveDefaultFilters(listOf("Krea2-Turbo_fp8"), models, "lora")
        assertEquals(setOf("krea2"), kreaLora.selectedGroupIds)

        val pseudoIllustriousLora = CivitaiModelFilterDefaults.resolveDefaultFilters(
            listOf(PseudoModel.ILLUSTRIOUS.displayName),
            models,
            "lora",
        )
        assertEquals(setOf("illustrious"), pseudoIllustriousLora.selectedGroupIds)

        val pseudoSd2Ti = CivitaiModelFilterDefaults.resolveDefaultFilters(
            listOf(PseudoModel.SD_2X.displayName),
            models,
            "ti",
        )
        assertEquals(setOf("sd21"), pseudoSd2Ti.selectedGroupIds)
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
                CivitaiImageDto(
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
    fun backupRoundtripPreservesDisplayFlagAndIndependentCivitaiPreviewPreference() {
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
                    displayInStudio = true,
                ),
            ),
            settings = AppSettings(
                civitaiLinkPreference = CivitaiLinkOpenPreference.WEBVIEW,
                civitaiPreviewNsfwDisplayMode = net.hordeslop.studio.domain.GalleryNsfwDisplayMode.HIDE,
            ),
        )

        val encoded = DatabaseBackupCodec.encodeJson(bundle)
        val decoded = DatabaseBackupCodec.decodeJson(encoded)
        assertEquals(true, decoded.assetFavorites.first().isNsfw)
        assertEquals(true, decoded.assetFavorites.first().displayInStudio)
        assertEquals(
            net.hordeslop.studio.domain.GalleryNsfwDisplayMode.HIDE.storageKey,
            decoded.appSettings?.civitaiPreviewNsfwDisplayMode,
        )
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

        try {
            factory.create(config).use { rawHelper ->
                val rawDb = rawHelper.writableDatabase
                HordecraftDatabase.MIGRATION_4_5.migrate(rawDb)
                rawDb.query("SELECT isNsfw FROM asset_favorites WHERE id = 'fav_1'").use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals(0, c.getInt(0))
                }
            }
        } finally {
            context.deleteDatabase(dbName)
        }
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

        try {
            factory.create(config).use { rawHelper ->
                val rawDb = rawHelper.writableDatabase
                HordecraftDatabase.MIGRATION_5_6.migrate(rawDb)
                rawDb.query("SELECT requestJson FROM prompt_history WHERE id = 'hist_1'").use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals("{}", c.getString(0))
                }
            }
        } finally {
            context.deleteDatabase(dbName)
        }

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

    @Test
    fun searchCivitaiTisResolvesNumericVersionIdDeduplicatesAndFiltersNsfw() = runBlocking {
        val pinnedParent = CivitaiModelDto(
            id = 700L,
            name = "EasyNegative",
            type = "TextualInversion",
            nsfw = false,
            modelVersions = listOf(
                CivitaiModelVersionDto(id = 7001L, modelId = 700L, name = "v1", baseModel = "SD 1.5"),
                CivitaiModelVersionDto(id = 7002L, modelId = 700L, name = "XL", baseModel = "SDXL 1.0"),
            ),
        )
        val nsfwTi = CivitaiModelDto(
            id = 800L,
            name = "MatureEmbedding",
            type = "TextualInversion",
            nsfw = true,
            modelVersions = listOf(
                CivitaiModelVersionDto(id = 8001L, modelId = 800L, name = "v1", baseModel = "Pony"),
            ),
        )
        fakeCivitaiApi.modelsById = mapOf(700L to pinnedParent)
        fakeCivitaiApi.versionLookup = CivitaiModelVersionDto(
            id = 7002L,
            modelId = 700L,
            name = "XL",
            baseModel = "SDXL 1.0",
            model = CivitaiVersionParentModelDto(name = "EasyNegative", type = "TextualInversion", nsfw = false),
        )
        fakeCivitaiApi.searchItems = listOf(pinnedParent, nsfwTi)

        val byVersion = repository.searchCivitaiTis(
            query = "7002",
            allModels = false,
            selectedGroupIds = setOf("sdxl"),
            nsfwFilter = TriStateNsfwFilter.BOTH,
        )
        assertEquals("TextualInversion", fakeCivitaiApi.lastTypes?.singleOrNull())
        assertEquals(listOf(700L, 800L), byVersion.map { it.modelId })
        assertEquals(7002L, byVersion.first().modelVersionId)
        assertEquals("XL (SDXL 1.0)", byVersion.first().versionLabel)

        val nsfwOnly = repository.searchCivitaiTis(
            query = "",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.NSFW,
        )
        assertEquals(40, fakeCivitaiApi.lastLimit)
        assertEquals(listOf(800L), nsfwOnly.map { it.modelId })
    }

    @Test
    fun civitaiImageDtoIsMatureHandlesLevelsStringsIndependentlyOfModelNsfw() {
        assertFalse(CivitaiImageDto(nsfwLevel = "None").isMature())
        assertFalse(CivitaiImageDto(nsfwLevel = "Soft").isMature())
        assertFalse(CivitaiImageDto(nsfwLevel = "Soft", nsfw = "true").isMature())
        assertFalse(CivitaiImageDto(nsfwLevel = "2", nsfw = "None").isMature())
        assertFalse(CivitaiImageDto(nsfw = "Soft").isMature())
        assertFalse(CivitaiImageDto(nsfw = "None").isMature())
        assertTrue(CivitaiImageDto(nsfwLevel = "4").isMature())
        assertTrue(CivitaiImageDto(nsfwLevel = "8").isMature())
        assertTrue(CivitaiImageDto(nsfwLevel = "16").isMature())
        assertTrue(CivitaiImageDto(nsfwLevel = "32").isMature())
        assertTrue(CivitaiImageDto(nsfwLevel = "Mature").isMature())
        assertTrue(CivitaiImageDto(nsfwLevel = "X").isMature())
        assertTrue(CivitaiImageDto(nsfwLevel = "Blocked").isMature())
        assertTrue(CivitaiImageDto(nsfw = "Mature").isMature())
        assertTrue(CivitaiImageDto(nsfw = "X").isMature())
        assertTrue(CivitaiImageDto(nsfw = "Blocked").isMature())
        assertTrue(CivitaiImageDto(nsfw = "XXX").isMature())
        assertTrue(CivitaiImageDto(nsfw = "R").isMature())
        // Parent-model NSFW is an asset filter concern, never an image maturity override.
        assertFalse(CivitaiImageDto(nsfwLevel = "None").isMature())
    }

    @Test
    fun parentModelNsfwDoesNotOverrideIndividualPreviewMaturity() = runBlocking {
        fakeCivitaiApi.searchItems = listOf(
            CivitaiModelDto(
                id = 77L,
                name = "NSFW asset with mixed previews",
                type = "LORA",
                nsfw = true,
                modelVersions = listOf(
                    CivitaiModelVersionDto(
                        id = 770L,
                        name = "v1",
                        baseModel = "SDXL 1.0",
                        images = listOf(
                            CivitaiImageDto(url = "https://img/safe.png", nsfwLevel = "None"),
                            CivitaiImageDto(url = "https://img/mature.png", nsfwLevel = "Mature"),
                        ),
                    ),
                ),
            ),
        )

        val result = repository.searchCivitaiLoras(
            query = "",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.BOTH,
        ).single()

        assertTrue(result.isNsfw)
        assertEquals(listOf(false, true), result.previews.map { it.isMature })
    }

    @Test
    fun civitaiImageAndModelDtoDeserializeTextNumericAndBooleanNsfwLevels() {
        val json = HordeJson.lenient
        val textSoft = json.decodeFromString(
            CivitaiImageDto.serializer(),
            """{"id":1,"url":"https://img/soft.png","nsfwLevel":"Soft","nsfw":false}""",
        )
        assertEquals("Soft", textSoft.nsfwLevel)
        assertEquals("None", textSoft.nsfw)
        assertFalse(textSoft.isMature())

        val textMature = json.decodeFromString(
            CivitaiImageDto.serializer(),
            """{"id":2,"url":"https://img/mature.png","nsfwLevel":"Mature","nsfw":true}""",
        )
        assertEquals("Mature", textMature.nsfwLevel)
        assertEquals("Mature", textMature.nsfw)
        assertTrue(textMature.isMature())

        val textBlocked = json.decodeFromString(
            CivitaiImageDto.serializer(),
            """{"id":3,"url":"https://img/blocked.png","nsfwLevel":"Blocked"}""",
        )
        assertEquals("Blocked", textBlocked.nsfwLevel)
        assertTrue(textBlocked.isMature())

        val numericPreview = json.decodeFromString(
            CivitaiImageDto.serializer(),
            """{"id":4,"url":"https://img/pg13.png","nsfwLevel":2}""",
        )
        assertEquals("2", numericPreview.nsfwLevel)
        assertFalse(numericPreview.isMature())

        val numericMature = json.decodeFromString(
            CivitaiImageDto.serializer(),
            """{"id":5,"url":"https://img/r.png","nsfwLevel":4}""",
        )
        assertEquals("4", numericMature.nsfwLevel)
        assertTrue(numericMature.isMature())

        val modelDto = json.decodeFromString(
            CivitaiModelDto.serializer(),
            """{"id":99,"name":"MixedPreviews","type":"LoCon","nsfw":false,"nsfwLevel":15}""",
        )
        assertEquals(15, modelDto.nsfwLevel)
        assertFalse(modelDto.nsfw)
    }

    @Test
    fun civitaiMetadataParserHandlesNestedExtraComfyAndA1111Shapes() {
        val nestedAndExtra = buildJsonObject {
            put(
                "meta",
                buildJsonObject {
                    put("positive", "sunlit forest temple")
                    put("negative", "watermark")
                    put("checkpoint", "DreamShaperXL")
                },
            )
            put(
                "extraMetadata",
                """{"steps":30,"cfgScale":5.5,"sampler":"euler_a","scheduler":"karras","seed":42,"size":"1024 × 1024","resources":[{"title":"ForestLora","modelType":"lora","strength":0.7,"versionId":909}]}""",
            )
            put("comfy", """{"1":{}}""")
        }
        val parsedNested = CivitaiImageMetadataParser.parse(nestedAndExtra)
        assertNotNull(parsedNested)
        assertEquals("sunlit forest temple", parsedNested!!.prompt)
        assertEquals("watermark", parsedNested.negativePrompt)
        assertEquals("DreamShaperXL", parsedNested.model)
        assertEquals(30, parsedNested.steps)
        assertEquals(5.5f, parsedNested.cfgScale)
        assertEquals("euler_a", parsedNested.sampler)
        assertEquals("karras", parsedNested.scheduler)
        assertEquals("42", parsedNested.seed)
        assertEquals("1024 × 1024", parsedNested.dimensionsLabel)
        assertTrue(parsedNested.resources.any { it.name == "ForestLora" && it.type == "lora" && it.weight == 0.7f && it.modelVersionId == 909L })
        assertFalse(parsedNested.extraFields.containsKey("comfy"))

        val a1111Meta = buildJsonObject {
            put(
                "parameters",
                """golden meadow, <lora:meadow_style:0.65>
Negative prompt: blurry, low quality
Steps: 22, Sampler: DPM++ 2M Karras, CFG scale: 7, Seed: 123456, Size: 768x1024, Model: JuggernautXL""",
            )
        }
        val parsedA1111 = CivitaiImageMetadataParser.parse(a1111Meta)
        assertNotNull(parsedA1111)
        assertTrue(parsedA1111!!.prompt.contains("golden meadow"))
        assertEquals("blurry, low quality", parsedA1111.negativePrompt)
        assertEquals(22, parsedA1111.steps)
        assertEquals(7f, parsedA1111.cfgScale)
        assertEquals("123456", parsedA1111.seed)
        assertEquals("768 × 1024", parsedA1111.dimensionsLabel)
        assertEquals("JuggernautXL", parsedA1111.model)
        assertTrue(parsedA1111.resources.any { it.name == "meadow_style" && it.type == "lora" })

        val comfyMeta = buildJsonObject {
            put(
                "prompt",
                """{
                    "1": {"class_type": "CheckpointLoaderSimple", "inputs": {"ckpt_name": "flux1-dev.safetensors"}},
                    "2": {"class_type": "CLIPTextEncode", "inputs": {"text": "misty mountain dawn"}},
                    "3": {"class_type": "CLIPTextEncode", "inputs": {"text": "oversaturated"}},
                    "4": {"class_type": "KSampler", "inputs": {"seed": 777, "steps": 20, "cfg": 4.0, "sampler_name": "euler", "scheduler": "simple", "positive": ["2", 0], "negative": ["3", 0]}}
                }""",
            )
        }
        val parsedComfy = CivitaiImageMetadataParser.parse(comfyMeta)
        assertNotNull(parsedComfy)
        assertEquals("misty mountain dawn", parsedComfy!!.prompt)
        assertEquals("oversaturated", parsedComfy.negativePrompt)
        assertEquals("flux1-dev.safetensors", parsedComfy.model)
        assertEquals(20, parsedComfy.steps)
        assertEquals(4.0f, parsedComfy.cfgScale)
        assertEquals("euler", parsedComfy.sampler)
        assertEquals("simple", parsedComfy.scheduler)
        assertEquals("777", parsedComfy.seed)
    }

    @Test
    fun extractImageIdAndUrlsMatchHandleDomainsQueryParamsAndMediaUuids() {
        assertEquals(12345L, CivitaiModelHelper.extractImageId(null, "https://civitai.com/images/12345"))
        assertEquals(67890L, CivitaiModelHelper.extractImageId(null, "https://civitai.red/images/67890?modelVersionId=10"))
        assertEquals(24680L, CivitaiModelHelper.extractImageId(null, "https://www.civitai.green/models/5?imageId=24680"))

        val thumb = "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/11111111-2222-3333-4444-555555555555/width=450"
        val orig = "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/11111111-2222-3333-4444-555555555555/original=true/image.png"
        val other = "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee/original=true/image.png"
        assertTrue(CivitaiModelHelper.urlsMatch(thumb, orig))
        assertFalse(CivitaiModelHelper.urlsMatch(orig, other))
        assertTrue(
            CivitaiModelHelper.urlsMatch(
                "https://cdn.example.com/a/width=450/sample.webp",
                "https://cdn.example.com/b/original=true/sample.webp",
            ),
        )
        assertFalse(
            CivitaiModelHelper.urlsMatch(
                "https://cdn.example.com/a/width=450",
                "https://cdn.example.com/b/width=450",
            ),
        )
    }

    @Test
    fun fetchCivitaiImageMetadataResultHandlesErrorsFallbackPaginationAndNoMeta() = runBlocking {
        // 1. Transient failure returns Error instead of NotAvailable.
        fakeCivitaiApi.imagesHandler = { _, _, _, _, _, _, _ -> throw RuntimeException("timeout") }
        val errorResult = repository.fetchCivitaiImageMetadataResult(
            imageId = 555L,
            modelVersionId = 101L,
            imageUrl = "https://image.civitai.com/acct/11111111-2222-3333-4444-555555555555/width=450",
        )
        assertTrue(errorResult is CivitaiMetadataFetchResult.Error)
        assertEquals("timeout", (errorResult as CivitaiMetadataFetchResult.Error).message)
        assertTrue(fakeCivitaiApi.imageRequests.first().withMeta == true)
        assertEquals(31, fakeCivitaiApi.imageRequests.first().browsingLevel)

        // 2. Mismatched imageId falls back to paginated modelVersionId lookup and matches by UUID.
        fakeCivitaiApi.imageRequests.clear()
        val targetUuid = "99999999-8888-7777-6666-555555555555"
        fakeCivitaiApi.imagesHandler = { imageId, modelVersionId, _, _, _, _, cursor ->
            when {
                imageId == 404L -> CivitaiImagesResponseDto(
                    items = listOf(
                        CivitaiImageDto(
                            id = 999L,
                            url = "https://image.civitai.com/acct/aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee/original=true/image.png",
                            meta = buildJsonObject { put("prompt", "wrong image") },
                        ),
                    ),
                )
                modelVersionId == 202L && cursor == null -> CivitaiImagesResponseDto(
                    items = listOf(
                        CivitaiImageDto(
                            id = 1L,
                            url = "https://image.civitai.com/acct/00000000-0000-0000-0000-000000000001/original=true/image.png",
                        ),
                    ),
                    metadata = CivitaiImagesMetadataDto(nextCursor = "page-2"),
                )
                modelVersionId == 202L && cursor == "page-2" -> CivitaiImagesResponseDto(
                    items = listOf(
                        CivitaiImageDto(
                            id = 404L,
                            url = "https://image.civitai.com/acct/$targetUuid/original=true/image.png",
                            width = 896,
                            height = 1152,
                            meta = buildJsonObject {
                                put("prompt", "found on page 2")
                                put("steps", 25)
                            },
                        ),
                    ),
                )
                else -> CivitaiImagesResponseDto()
            }
        }
        val paginatedResult = repository.fetchCivitaiImageMetadataResult(
            imageId = 404L,
            modelVersionId = 202L,
            imageUrl = "https://image.civitai.com/acct/$targetUuid/width=450",
        )
        assertTrue(paginatedResult is CivitaiMetadataFetchResult.Found)
        val foundPreview = (paginatedResult as CivitaiMetadataFetchResult.Found).preview
        assertEquals(404L, foundPreview.imageId)
        assertEquals("found on page 2", foundPreview.metadata?.prompt)
        assertFalse(foundPreview.metaUnavailable)
        assertTrue(fakeCivitaiApi.imageRequests.any { it.cursor == "page-2" })

        // 3. Matched item with null meta returns Found with metaUnavailable = true.
        fakeCivitaiApi.imagesHandler = { _, _, _, _, _, _, _ ->
            CivitaiImagesResponseDto(
                items = listOf(
                    CivitaiImageDto(
                        id = 777L,
                        url = "https://image.civitai.com/acct/$targetUuid/original=true/image.png",
                        meta = null,
                    ),
                ),
            )
        }
        val noMetaResult = repository.fetchCivitaiImageMetadataResult(
            imageId = 777L,
            modelVersionId = null,
            imageUrl = null,
        )
        assertTrue(noMetaResult is CivitaiMetadataFetchResult.Found)
        val noMetaPreview = (noMetaResult as CivitaiMetadataFetchResult.Found).preview
        assertNull(noMetaPreview.metadata)
        assertTrue(noMetaPreview.metaUnavailable)
    }

    @Test
    fun searchCivitaiLorasQueriesLoraLoconAndDoraTypesAndMapsResults() = runBlocking {
        fakeCivitaiApi.searchItems = listOf(
            CivitaiModelDto(
                id = 101L,
                name = "StandardLora",
                type = "LORA",
                nsfw = false,
                modelVersions = listOf(CivitaiModelVersionDto(id = 1011L, name = "v1")),
            ),
            CivitaiModelDto(
                id = 102L,
                name = "ConvLocon",
                type = "LoCon",
                nsfw = false,
                modelVersions = listOf(CivitaiModelVersionDto(id = 1021L, name = "v1")),
            ),
            CivitaiModelDto(
                id = 103L,
                name = "WeightDora",
                type = "DoRA",
                nsfw = true,
                modelVersions = listOf(CivitaiModelVersionDto(id = 1031L, name = "v1")),
            ),
        )

        val all = repository.searchCivitaiLoras(
            query = "detail",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.BOTH,
        )
        assertEquals(listOf("LORA", "LoCon", "DoRA"), fakeCivitaiApi.lastTypes)
        assertEquals(listOf(101L, 102L, 103L), all.map { it.modelId })

        val sfw = repository.searchCivitaiLoras(
            query = "detail",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.SFW,
        )
        assertEquals(listOf(101L, 102L), sfw.map { it.modelId })

        repository.searchCivitaiTis(
            query = "hands",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.BOTH,
        )
        assertEquals(listOf("TextualInversion"), fakeCivitaiApi.lastTypes)
    }
}
