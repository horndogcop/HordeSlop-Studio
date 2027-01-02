package net.hordeslop.studio.data.local

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.StyleFieldLock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StyleCacheManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private lateinit var cacheDir: File
    private lateinit var cacheManager: StyleCacheManager

    @Before
    fun setUp() {
        cacheDir = File(tempFolder.root, "styles")
        cacheManager = StyleCacheManager(
            json = json,
            baseCacheDir = cacheDir,
            defaultTtlMs = 60_000L, // 1 minute
        )
    }

    @After
    fun tearDown() {
        cacheDir.deleteRecursively()
    }

    @Test
    fun apiStylesAreCachedAfterSuccessfulSaveAndRetrieved() : Unit = runBlocking {
        val sampleStyles = listOf(
            HordeStyle(
                id = "style_1",
                name = "Cyberpunk Neon",
                source = "Styles API",
                model = "SDXL 1.0",
                steps = 30,
                cfg = 7.5f,
                lockedFields = setOf(StyleFieldLock.STEPS, StyleFieldLock.SIZE),
                categories = listOf("Sci-Fi", "Cyberpunk"),
                inApi = true,
            ),
            HordeStyle(
                id = "style_2",
                name = "Anime Watercolor",
                source = "Styles API",
                model = "Anime Diffusion",
                steps = 25,
                inApi = true,
            ),
        )

        // Initial cache is empty
        val initial = cacheManager.getCachedApiBundle()
        assertNull(initial)

        // Save to cache
        val saved = cacheManager.saveCachedApiBundle(sampleStyles)
        assertEquals("api", saved.sourceType)
        assertEquals(2, saved.styles.size)
        assertEquals(StyleCacheManager.SCHEMA_VERSION, saved.schemaVersion)

        // Read back from cache
        val loaded = cacheManager.getCachedApiBundle()
        assertNotNull(loaded)
        assertEquals(2, loaded!!.styles.size)
        val first = loaded.styles[0].toHordeStyle()
        assertEquals("Cyberpunk Neon", first.name)
        assertEquals(30, first.steps)
        assertEquals(7.5f, first.cfg)
        assertTrue(first.lockedFields.contains(StyleFieldLock.STEPS))
        assertTrue(first.lockedFields.contains(StyleFieldLock.SIZE))
        assertEquals(listOf("Sci-Fi", "Cyberpunk"), first.categories)
        assertTrue(first.inApi)
    }

    @Test
    fun repositoryStylesAreCachedByKeyAndRetrieved() : Unit = runBlocking {
        val repoUrl = "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-Styles/main/styles.json"
        val sampleStyles = listOf(
            HordeStyle(
                id = "repo_style_1",
                name = "Oil Painting",
                source = "Styles repo",
                promptTemplate = "{p}, rich oil painting on canvas###{np}",
                inRepo = true,
            ),
        )
        val categories = mapOf("oil painting" to listOf("Traditional Art"))

        // Save
        cacheManager.saveCachedRepoBundle(repoUrl, sampleStyles, categories)

        // Retrieve
        val loaded = cacheManager.getCachedRepoBundle(repoUrl)
        assertNotNull(loaded)
        assertEquals("repository", loaded!!.sourceType)
        assertEquals(1, loaded.styles.size)
        assertEquals("Oil Painting", loaded.styles[0].name)
        assertEquals(listOf("Traditional Art"), loaded.categories["oil painting"])
        val restored = loaded.styles.first().toHordeStyle(defaultRepositoryUrl = loaded.sourceUrl)
        assertEquals(repoUrl, restored.repositoryUrl)
    }

    @Test
    fun legacyRepositoryBundleStillRestoresItsSourceUrl() : Unit = runBlocking {
        val repoUrl = "https://example.com/custom/styles.json"
        cacheManager.saveCachedRepoBundle(repoUrl, listOf(HordeStyle(
            id = "legacy_style",
            name = "Legacy Style",
            source = "Styles repo",
            inRepo = true,
        )), emptyMap())

        val freshManager = StyleCacheManager(json = json, baseCacheDir = cacheDir)
        val cached = freshManager.getCachedRepoBundle(repoUrl)
        assertNotNull(cached)
        val restored = cached!!.styles.first().toHordeStyle(defaultRepositoryUrl = cached.sourceUrl)
        assertEquals(repoUrl, restored.repositoryUrl)
    }

    @Test
    fun expiredEntriesAreDetected() : Unit = runBlocking {
        val now = 1_000_000L
        val expiredBundle = cacheManager.saveCachedApiBundle(
            styles = listOf(HordeStyle(id = "s1", name = "S1", source = "api")),
            ttlMs = 1000L,
            now = now,
        )
        assertTrue(expiredBundle.isExpired(now = now + 2000L))
        assertFalse(expiredBundle.isExpired(now = now + 500L))
    }

    @Test
    fun corruptedCacheFileIsIgnoredAndDeleted() : Unit = runBlocking {
        cacheDir.mkdirs()
        val file = File(cacheDir, StyleCacheManager.API_CACHE_FILENAME)
        file.writeText("{ this is definitely not valid json !!! }", Charsets.UTF_8)

        // Reading should safely return null and evict the corrupted file
        val result = cacheManager.getCachedApiBundle()
        assertNull(result)
        assertFalse(file.exists())
    }

    @Test
    fun incompatibleSchemaVersionIsIgnoredAndEvicted() : Unit = runBlocking {
        cacheDir.mkdirs()
        val file = File(cacheDir, StyleCacheManager.API_CACHE_FILENAME)
        val outdatedJson = """
            {
                "schema_version": 9999,
                "source_type": "api",
                "fetched_at": 1000,
                "expires_at": 999999,
                "styles": []
            }
        """.trimIndent()
        file.writeText(outdatedJson, Charsets.UTF_8)

        val result = cacheManager.getCachedApiBundle()
        assertNull(result)
        assertFalse(file.exists())
    }

    @Test
    fun manualClearingRemovesOnlyStylesCacheFiles() : Unit = runBlocking {
        // Place files inside styles cache dir
        cacheManager.saveCachedApiBundle(listOf(HordeStyle(id = "1", name = "Test", source = "api")))
        val repoUrl = "https://example.com/custom/styles.json"
        cacheManager.saveCachedRepoBundle(repoUrl, emptyList(), emptyMap())

        // Place a file outside styles cache dir (in parent dir)
        val parentDir = tempFolder.root
        val outsideFile = File(parentDir, "important_database.db")
        outsideFile.writeText("critical app data", Charsets.UTF_8)

        // Verify styles dir has files
        assertTrue((cacheDir.listFiles()?.size ?: 0) >= 2)

        // Clear cache
        val cleared = cacheManager.clearCache()
        assertTrue(cleared)

        // Styles dir is now empty
        assertEquals(0, cacheDir.listFiles()?.size ?: 0)
        assertNull(cacheManager.getCachedApiBundle())
        assertNull(cacheManager.getCachedRepoBundle(repoUrl))

        // Outside file remains completely untouched!
        assertTrue(outsideFile.exists())
        assertEquals("critical app data", outsideFile.readText())
    }

    @Test
    fun clearingHandlesMissingCacheDirectorySafely() : Unit = runBlocking {
        // Ensure cacheDir does not exist
        if (cacheDir.exists()) cacheDir.deleteRecursively()
        assertFalse(cacheDir.exists())

        val result = cacheManager.clearCache()
        assertTrue(result)
    }

    @Test
    fun cacheSurvivesManagerRestart() : Unit = runBlocking {
        cacheManager.saveCachedApiBundle(listOf(HordeStyle(id = "1", name = "Persisted Style", source = "api")))

        // Create a new manager pointing to same cache directory
        val freshManager = StyleCacheManager(
            json = json,
            baseCacheDir = cacheDir,
            defaultTtlMs = 60_000L,
        )

        val loaded = freshManager.getCachedApiBundle()
        assertNotNull(loaded)
        assertEquals(1, loaded!!.styles.size)
        assertEquals("Persisted Style", loaded.styles[0].name)
    }

    @Test
    fun concurrentReadsAndWritesDoNotCorruptCache() : Unit = runBlocking(Dispatchers.IO) {
        val jobs = (1..20).map { i ->
            async {
                val style = HordeStyle(id = "s_$i", name = "Concurrent Style $i", source = "api")
                cacheManager.saveCachedApiBundle(listOf(style))
                val read = cacheManager.getCachedApiBundle()
                assertNotNull(read)
            }
        }
        jobs.awaitAll()

        val finalResult = cacheManager.getCachedApiBundle()
        assertNotNull(finalResult)
        assertTrue(finalResult!!.styles.isNotEmpty())
    }

    @Test
    fun mergeLiveAndCachedStylesGivesLivePrecedenceAndKeepsCacheOnly() {
        val cached = listOf(
            HordeStyle(id = "1", name = "Style Alpha", source = "cached", cfg = 5.0f),
            HordeStyle(id = "2", name = "Style Beta", source = "cached", cfg = 7.0f),
        )
        val live = listOf(
            HordeStyle(id = "1", name = "Style Alpha", source = "live", cfg = 9.0f), // updated
            HordeStyle(id = "3", name = "Style Gamma", source = "live", cfg = 8.0f), // new
        )

        val merged = ModelReferenceRepository.mergeLiveAndCachedStyles(liveStyles = live, cachedStyles = cached)

        // Should contain 3 styles: Style Alpha (live), Style Gamma (live), and Style Beta (cache-only)
        assertEquals(3, merged.size)
        val alpha = merged.first { it.name == "Style Alpha" }
        assertEquals("live", alpha.source)
        assertEquals(9.0f, alpha.cfg)

        val beta = merged.first { it.name == "Style Beta" }
        assertEquals("cached", beta.source)
        assertEquals(7.0f, beta.cfg)

        val gamma = merged.first { it.name == "Style Gamma" }
        assertEquals("live", gamma.source)
    }

    @Test
    fun mergeCategoriesCombinesLiveAndCachedWithoutDuplicates() {
        val live = mapOf(
            "style1" to listOf("Cat A", "Cat B"),
            "style2" to listOf("Cat C"),
        )
        val cached = mapOf(
            "style1" to listOf("Cat B", "Cat D"),
            "style3" to listOf("Cat E"),
        )

        val merged = ModelReferenceRepository.mergeCategories(live, cached)
        assertEquals(listOf("Cat A", "Cat B", "Cat D"), merged["style1"])
        assertEquals(listOf("Cat C"), merged["style2"])
        assertEquals(listOf("Cat E"), merged["style3"])
    }

    @Test
    fun deterministicRepoCacheKeys() {
        val urlA = "https://github.com/Haidra-Org/AI-Horde-Styles/blob/main/styles.json"
        val urlB = "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-Styles/main/styles.json"
        // Both normalize to the same URL
        assertEquals(
            StyleCacheManager.repoCacheKey(urlA),
            StyleCacheManager.repoCacheKey(urlB),
        )
    }

    @Test
    fun mergeLiveAndCachedStylesPreservesDistinctIdsSharingSameName() {
        val cached = listOf(
            HordeStyle(id = "uuid-1", name = "Duplicate", source = "Styles API", categories = listOf("old"), inApi = true),
            HordeStyle(id = "uuid-2", name = "Duplicate", source = "Styles API", categories = listOf("cached-only"), inApi = true),
        )
        val live = listOf(
            HordeStyle(id = "uuid-1", name = "Duplicate", source = "Styles API", categories = listOf("live-updated"), inApi = true),
            HordeStyle(id = "uuid-3", name = "Duplicate", source = "Styles API", categories = listOf("live-new"), inApi = true),
        )

        val merged = ModelReferenceRepository.mergeLiveAndCachedStyles(liveStyles = live, cachedStyles = cached)
        assertEquals(3, merged.size)
        assertEquals(listOf("live-updated"), merged.first { it.id == "uuid-1" }.categories)
        assertEquals(listOf("cached-only"), merged.first { it.id == "uuid-2" }.categories)
        assertEquals(listOf("live-new"), merged.first { it.id == "uuid-3" }.categories)
    }

    @Test
    fun cachedApiStyleStripsDisallowedPreviewUrlsOnRead() {
        val allowed = "https://raw.githubusercontent.com/Efreak/AI-Horde-Styles/main/preview.webp"
        val disallowed = "https://example.com/untrusted.webp"
        val dtoWithUntrusted = CachedStyleDto(
            id = "api-1",
            name = "Test",
            source = "Styles API",
            previewImageUrl = disallowed,
            previewImageUrls = listOf(disallowed, allowed),
            inApi = true,
        )
        val style = dtoWithUntrusted.toHordeStyle()
        assertEquals(listOf(allowed), style.previewImageUrls)
        assertEquals(allowed, style.previewImageUrl)
    }
}
