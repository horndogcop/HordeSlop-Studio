package net.hordeslop.studio.data.remote

import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.local.ModelCacheManager
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelsAiHordeApiTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private fun jsonResponse(request: Request, code: Int, body: String, etag: String? = null): Response {
        val builder = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 304) "Not Modified" else "OK")
            .body(body.toResponseBody("application/json".toMediaType()))
        if (etag != null) builder.header("ETag", etag)
        return builder.build()
    }

    @Test
    fun parseV2ImageGeneration_extractsDownloadFileClipSkipAndMetadata() {
        val payload = """
            {
              "Hassaku XL": {
                "baseline": "stable_diffusion_xl",
                "description": "Anime Illustrious checkpoint",
                "homepage": "https://civitai.com/models/123",
                "version": "2.2",
                "nsfw": true,
                "inpainting": false,
                "style": "anime",
                "tags": ["anime", "xl"],
                "trigger": ["hassaku", "masterpiece"],
                "showcases": ["https://example.com/1.webp"],
                "requirements": { "clip_skip": 2 },
                "config": {
                  "download": [
                    { "file_name": "hassakuXLIllustrious_v22.safetensors", "file_url": "https://example.com/model" }
                  ]
                }
              },
              "Flux.1-Schnell": {
                "baseline": "flux_1",
                "description": "Fast distilled Flux",
                "inpainting": null,
                "trigger": [],
                "requirements": { "clip_skip": 2 },
                "config": {
                  "download": [
                    { "file_name": "flux1-schnell.safetensors" }
                  ]
                }
              }
            }
        """.trimIndent()

        val repo = ModelReferenceRepository(OkHttpClient(), json)
        val parsed = repo.parseModelReferenceJson(payload)

        val hassaku = parsed["Hassaku XL"]
        assertNotNull(hassaku)
        assertEquals("Illustrious", hassaku!!.normalizedBaseline)
        assertEquals(2, hassaku.defaultClipSkip)
        assertEquals("https://civitai.com/models/123", hassaku.homepage)
        assertEquals("2.2", hassaku.version)
        assertTrue(hassaku.nsfw)
        assertFalse(hassaku.inpainting)
        assertEquals(listOf("hassaku", "masterpiece"), hassaku.triggers)
        assertEquals(listOf("hassakuXLIllustrious_v22.safetensors"), hassaku.configFilePaths)

        val flux = parsed["Flux.1-Schnell"]
        assertNotNull(flux)
        assertEquals("Flux.1", flux!!.normalizedBaseline)
        // Flux does not support clip_skip, so requirements.clip_skip is ignored.
        assertEquals(1, flux.defaultClipSkip)
        assertFalse(flux.inpainting)
    }

    @Test
    fun loadModelReference_usesLastUpdatedProbeAndEtagToSkipRedownloadWhenUnchanged() = runBlocking {
        val clock = AtomicLong(1_000_000L)
        val refBodyCalls = AtomicInteger(0)
        val ref304Calls = AtomicInteger(0)
        val lastUpdatedCalls = AtomicInteger(0)
        val remoteTimestamp = AtomicLong(1_700_000_000L)
        val currentEtag = java.util.concurrent.atomic.AtomicReference("\"v1\"")
        val cacheDir = File(tempFolder.root, "models_ts_cache")
        val cacheManager = ModelCacheManager(json = json, baseCacheDir = cacheDir)

        val v2PayloadV1 = """{"Model A":{"baseline":"stable_diffusion_1","version":"1.0"}}"""
        val v2PayloadV2 = """{"Model A":{"baseline":"stable_diffusion_1","version":"2.0"}}"""

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                when {
                    url.contains("last_updated") -> {
                        lastUpdatedCalls.incrementAndGet()
                        jsonResponse(chain.request(), 200, """{"last_updated":${remoteTimestamp.get()}}""")
                    }
                    url.contains("/v2/image_generation") -> {
                        val inm = chain.request().header("If-None-Match")
                        if (inm != null && inm == currentEtag.get()) {
                            ref304Calls.incrementAndGet()
                            jsonResponse(chain.request(), 304, "", etag = currentEtag.get())
                        } else {
                            val n = refBodyCalls.incrementAndGet()
                            val body = if (n == 1) v2PayloadV1 else v2PayloadV2
                            jsonResponse(chain.request(), 200, body, etag = currentEtag.get())
                        }
                    }
                    else -> jsonResponse(chain.request(), 404, "{}")
                }
            }
            .build()

        val repo = ModelReferenceRepository(
            rawOkHttpClient = client,
            json = json,
            modelCacheManager = cacheManager,
            refTtlMs = 1_000L,
            nowMs = { clock.get() },
        )

        // Cold load: single request to v2 (no last_updated probe)
        val first = repo.loadModelReference()
        assertEquals("1.0", first["Model A"]?.version)
        assertEquals(1, refBodyCalls.get())
        assertEquals(0, ref304Calls.get())
        assertEquals(0, lastUpdatedCalls.get())

        // First TTL expiry: probes last_updated, revalidates with If-None-Match -> 304, records timestamp
        clock.addAndGet(5_000L)
        val second = repo.loadModelReference()
        assertEquals("1.0", second["Model A"]?.version)
        assertEquals(1, refBodyCalls.get())
        assertEquals(1, ref304Calls.get())
        assertEquals(1, lastUpdatedCalls.get())

        // Second TTL expiry with unchanged timestamp -> skips v2 request completely
        clock.addAndGet(5_000L)
        val third = repo.loadModelReference()
        assertEquals("1.0", third["Model A"]?.version)
        assertEquals(1, refBodyCalls.get())
        assertEquals(1, ref304Calls.get())
        assertEquals(2, lastUpdatedCalls.get())

        // Advance remote timestamp + ETag -> downloads v2 payload
        clock.addAndGet(5_000L)
        remoteTimestamp.addAndGet(60L)
        currentEtag.set("\"v2\"")
        val fourth = repo.loadModelReference()
        assertEquals("2.0", fourth["Model A"]?.version)
        assertEquals(2, refBodyCalls.get())
        assertEquals(1, ref304Calls.get())
        assertEquals(3, lastUpdatedCalls.get())
    }

    @Test
    fun loadModelReference_fallsBackToLegacyGithubAndDiskCache() = runBlocking {
        val cacheDir = File(tempFolder.root, "models_fallback_cache")
        val cacheManager = ModelCacheManager(json = json, baseCacheDir = cacheDir)
        val legacyCalls = AtomicInteger(0)
        val legacyPayload = """{"Deliberate":{"baseline":"stable_diffusion_1","description":"Legacy raw"}}"""

        val legacyFallbackClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                if (url.contains("raw.githubusercontent.com")) {
                    legacyCalls.incrementAndGet()
                    jsonResponse(chain.request(), 200, legacyPayload)
                } else {
                    throw IOException("models.aihorde.net unreachable")
                }
            }
            .build()

        val repo = ModelReferenceRepository(
            rawOkHttpClient = legacyFallbackClient,
            json = json,
            modelCacheManager = cacheManager,
        )
        val loaded = repo.loadModelReference()
        assertEquals(1, legacyCalls.get())
        assertEquals("Legacy raw", loaded["Deliberate"]?.description)

        // New repository instance with completely offline client restores from disk cache.
        val offlineClient = OkHttpClient.Builder()
            .addInterceptor { throw IOException("Completely offline") }
            .build()
        val offlineRepo = ModelReferenceRepository(
            rawOkHttpClient = offlineClient,
            json = json,
            modelCacheManager = cacheManager,
        )
        val restored = offlineRepo.loadCachedReferenceFromDisk()
        assertEquals("Legacy raw", restored["Deliberate"]?.description)
    }

    @Test
    fun loadBaselines_supportsEtag304AndSuppliesUnknownBaselineMetadata() = runBlocking {
        val clock = AtomicLong(10_000L)
        val baselineCalls = AtomicInteger(0)
        val seenIfNoneMatch = mutableListOf<String?>()
        val cacheDir = File(tempFolder.root, "models_baseline_cache")
        val cacheManager = ModelCacheManager(json = json, baseCacheDir = cacheDir)

        val baselinesPayload = """
            {
              "items": [
                {
                  "name": "future_arch_v1",
                  "display_name": "Future Arch V1",
                  "native_resolution": 1536,
                  "alternative_names": ["future_v1"],
                  "capabilities": {
                    "controlnet": false,
                    "transparent": true,
                    "qr_code": false,
                    "remix": true,
                    "flow_matching": true
                  }
                }
              ],
              "total": 1
            }
        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                if (url.contains("/baselines/")) {
                    baselineCalls.incrementAndGet()
                    val inm = chain.request().header("If-None-Match")
                    seenIfNoneMatch += inm
                    if (inm == "W/\"image-baselines-2\"") {
                        jsonResponse(chain.request(), 304, "", etag = "W/\"image-baselines-2\"")
                    } else {
                        jsonResponse(chain.request(), 200, baselinesPayload, etag = "W/\"image-baselines-2\"")
                    }
                } else {
                    jsonResponse(chain.request(), 404, "{}")
                }
            }
            .build()

        val repo = ModelReferenceRepository(
            rawOkHttpClient = client,
            json = json,
            modelCacheManager = cacheManager,
            baselinesTtlMs = 1_000L,
            nowMs = { clock.get() },
        )

        val first = repo.loadBaselines()
        assertEquals("Future Arch V1", first["future_arch_v1"]?.displayName)
        assertEquals(1536, first["future_arch_v1"]?.nativeResolution)
        assertTrue(first["future_arch_v1"]!!.isFlowMatching)
        assertTrue(first["future_arch_v1"]!!.supportsTransparent)
        assertEquals(1, baselineCalls.get())

        clock.addAndGet(2_000L)
        val second = repo.loadBaselines()
        assertEquals("Future Arch V1", second["future_arch_v1"]?.displayName)
        assertEquals(2, baselineCalls.get())
        assertEquals("W/\"image-baselines-2\"", seenIfNoneMatch.last())

        // Verify mergeModels overrides default 1024 with canonical native_resolution for unrecognized baselines.
        val merged = repo.mergeModels(
            activeModels = listOf(ActiveModelDto(name = "MysteryModel", count = 2, type = "image")),
            referenceMap = mapOf(
                "MysteryModel" to ModelRefEntry(
                    baseline = "future_arch_v1",
                    suggestedWidth = 1024,
                    suggestedHeight = 1024,
                    homepage = "https://example.com/mystery",
                    version = "1.2",
                    nsfw = true,
                    inpainting = true,
                    triggers = listOf("myst"),
                    isPending = true,
                ),
            ),
            savedDefaults = emptyMap(),
            baselines = second,
        )
        val model = merged.single()
        assertEquals("Future Arch V1", model.baseline)
        assertEquals(1536, model.suggestedWidth)
        assertEquals("https://example.com/mystery", model.homepage)
        assertEquals("1.2", model.version)
        assertTrue(model.nsfw)
        assertTrue(model.inpainting)
        assertEquals(listOf("myst"), model.triggers)
        assertTrue(model.isPending)
    }

    @Test
    fun loadPendingModels_tolerates401WithoutSpammingAndCanonicalWinsOnMerge() = runBlocking {
        val clock = AtomicLong(50_000L)
        val pendingCalls = AtomicInteger(0)

        val unauthClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                pendingCalls.incrementAndGet()
                jsonResponse(chain.request(), 401, """{"detail":"Unauthorized"}""")
            }
            .build()

        val unauthRepo = ModelReferenceRepository(
            rawOkHttpClient = unauthClient,
            json = json,
            pendingTtlMs = 60_000L,
            nowMs = { clock.get() },
        )
        assertTrue(unauthRepo.loadPendingModels().isEmpty())
        assertTrue(unauthRepo.loadPendingModels().isEmpty())
        assertEquals(1, pendingCalls.get())

        val okClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                jsonResponse(
                    chain.request(),
                    200,
                    """
                        {
                          "Juggernaut XL": {"baseline":"stable_diffusion_xl","description":"pending copy"},
                          "BetaNewModel": {"baseline":"anima","description":"beta model"}
                        }
                    """.trimIndent(),
                )
            }
            .build()
        val okRepo = ModelReferenceRepository(rawOkHttpClient = okClient, json = json)
        val pending = okRepo.loadPendingModels()
        assertTrue(pending["BetaNewModel"]!!.isPending)

        val primary = mapOf(
            "juggernaut xl" to ModelRefEntry(
                baseline = "stable_diffusion_xl",
                description = "canonical v2 copy",
                isPending = false,
            ),
        )
        val merged = ModelReferenceRepository.mergeReferenceAndPending(primary, pending)
        assertEquals(2, merged.size)
        assertEquals("canonical v2 copy", merged["juggernaut xl"]?.description)
        assertFalse(merged["juggernaut xl"]!!.isPending)
        assertTrue(merged["BetaNewModel"]!!.isPending)
    }

    @Test
    fun fetchModelsOutcome_mergesWithStatsWithoutDroppingCatalogOrLoweringWorkerCounts() = runBlocking {
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                when {
                    url.contains("/v2/image_generation/baselines/") ->
                        jsonResponse(chain.request(), 200, """{"items":[],"total":0}""")
                    url.contains("/v2/image_generation/pending") ->
                        jsonResponse(chain.request(), 401, """{"detail":"Unauthorized"}""")
                    url.contains("/v2/image_generation") ->
                        jsonResponse(
                            chain.request(),
                            200,
                            """
                                {
                                  "OfflineCatalogModel": {"baseline":"stable_diffusion_1","description":"Offline"},
                                  "ActiveModel": {"baseline":"stable_diffusion_xl","homepage":"https://example.com"}
                                }
                            """.trimIndent(),
                        )
                    url.contains("/statistics/image_generation/with-stats") ->
                        jsonResponse(
                            chain.request(),
                            200,
                            """
                                {
                                  "ActiveModel": {
                                    "worker_count": 3,
                                    "queued_jobs": 2,
                                    "queued": 4.0,
                                    "eta": 18,
                                    "performance": 12.5,
                                    "usage_stats": {"day": 10, "month": 200, "total": 5000},
                                    "observed_at": 1790000000
                                  },
                                  "StatsOnlyModel": {
                                    "worker_count": 2,
                                    "queued": 1.0,
                                    "eta": 9,
                                    "performance": 8.0
                                  }
                                }
                            """.trimIndent(),
                        )
                    else -> jsonResponse(chain.request(), 404, "{}")
                }
            }
            .build()

        val harness = TestRepositoryHarness(okHttpClient = mockClient)
        try {
            val statusService = object : HordeModelStatusService {
                override suspend fun getModels(type: String, modelState: String): List<ActiveModelDto> = listOf(
                    ActiveModelDto(name = "ActiveModel", count = 5, queued = 1.0, eta = 30, type = "image"),
                )
            }
            val repo = harness.createRepository(
                hordeApi = FakeHordeApiService(),
                modelStatusService = statusService,
            )
            val outcome = repo.fetchModelsOutcome()
            assertTrue(outcome.fromLiveStatus)
            assertTrue(outcome.fromLiveStats)
            assertTrue(outcome.hasLiveAvailability)

            val byName = outcome.models.associateBy { it.name }
            // Keeps higher status worker count (5 vs stats 3) while taking better ETA (18 vs 30) and higher queue (4 vs 1)
            val active = byName["ActiveModel"]!!
            assertEquals(5, active.workers)
            assertEquals(4, active.queued)
            assertEquals(18, active.etaSeconds)
            assertEquals("https://example.com", active.homepage)
            assertTrue(active.availabilityKnown)

            // Includes stats-only live model
            val statsOnly = byName["StatsOnlyModel"]!!
            assertEquals(2, statsOnly.workers)
            assertTrue(statsOnly.availabilityKnown)

            // Does not drop offline catalog model
            val offline = byName["OfflineCatalogModel"]!!
            assertEquals(0, offline.workers)
            assertTrue(offline.availabilityKnown)

            // Disk cache round-trip preserves new HordeModel fields
            val cached: List<HordeModel>? = repo.modelCacheManager.getCachedModels()
            assertNotNull(cached)
            assertEquals("https://example.com", cached!!.first { it.name == "ActiveModel" }.homepage)
        } finally {
            harness.close()
        }
    }
}
