package net.hordeslop.studio.data.remote

import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoaderFactory
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.HordeConstants
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelReferenceAndCoilConfigTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    @Test
    fun concurrentLoadModelReference_issuesSingleNetworkRequest() = runBlocking {
        val networkCalls = AtomicInteger(0)
        val payload = """{"Juggernaut XL":{"baseline":"SDXL 1.0","description":"Test XL"}} """.trim()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                networkCalls.incrementAndGet()
                Thread.sleep(60L)
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val repo = ModelReferenceRepository(client, json)
        val results = (1..8).map {
            async(Dispatchers.IO) { repo.loadModelReference() }
        }.awaitAll()

        assertEquals(1, networkCalls.get())
        results.forEach { map ->
            assertEquals("SDXL 1.0", map["Juggernaut XL"]?.baseline)
        }

        // Subsequent call reuses cachedRef without network access
        val cached = repo.loadModelReference()
        assertEquals(1, networkCalls.get())
        assertEquals("SDXL 1.0", cached["Juggernaut XL"]?.baseline)
    }

    @Test
    fun loadModelReference_doesNotCacheEmptyMapOnFailure() = runBlocking {
        val networkCalls = AtomicInteger(0)
        val payload = """{"Deliberate":{"baseline":"SD 1.5"}} """.trim()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val attempt = networkCalls.incrementAndGet()
                if (attempt == 1) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(500)
                        .message("Server Error")
                        .body("".toResponseBody("text/plain".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(payload.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }
            .build()

        val repo = ModelReferenceRepository(client, json, legacyModelRefUrl = "")
        val first = repo.loadModelReference()
        assertTrue(first.isEmpty())

        val second = repo.loadModelReference()
        assertEquals("SD 1.5", second["Deliberate"]?.baseline)

        val third = repo.loadModelReference()
        assertEquals(2, networkCalls.get())
        assertEquals("SD 1.5", third["Deliberate"]?.baseline)
    }

    @Test
    fun hordecraftApp_configuresBoundedCoilImageLoader() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        assertTrue(app is ImageLoaderFactory)

        val loader = Coil.imageLoader(app)
        val memCache = loader.memoryCache
        assertNotNull(memCache)
        assertTrue((memCache?.maxSize ?: 0) > 0)

        val diskCache = loader.diskCache
        assertNotNull(diskCache)
        assertEquals(HordeConstants.IMAGE_DISK_CACHE_DIR_NAME, diskCache?.directory?.name)
        assertEquals(HordeConstants.IMAGE_DISK_CACHE_MAX_BYTES, diskCache?.maxSize)
    }

    @Test
    fun mergeModels_classifiesHiddenIllustriousNoobAiPonyAndUnreferencedNonSdModels() = runBlocking {
        val refPayload = """
            {
              "Juggernaut XL": {"baseline":"stable_diffusion_xl","description":"Photorealistic SDXL"},
              "Hassaku XL": {"baseline":"stable_diffusion_xl","config":{"files":[{"path":"hassakuXLIllustrious_v22.safetensors"}]}},
              "Nova Anime XL": {"baseline":"stable_diffusion_xl","description":"Based on Illustrious-XL"},
              "Ri-Mix": {"baseline":"stable_diffusion_xl","config":{"files":[{"path":"riMixPONYIllustrious_riMixV2.safetensors"}]}},
              "Mistoon Anime": {"baseline":"stable_diffusion_xl","config":{"files":[{"path":"mistoonAnime_v10Noobai.safetensors"}]}},
              "NEW ERA": {"baseline":"stable_diffusion_xl","config":{"files":[{"path":"newErav50NAIEpsilon.safetensors"}]}},
              "NTR MIX IL-Noob XL": {"baseline":"stable_diffusion_xl","description":"Hybrid Illustrious + NoobAI"},
              "Nova Furry Pony": {"baseline":"stable_diffusion_xl","description":"Pony V6 + Illustrious merge"},
              "Pony Diffusion XL": {"baseline":"pony","description":"Pony Diffusion"}
            }
        """.trimIndent()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(refPayload.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val repo = ModelReferenceRepository(client, json)
        val refMap = repo.loadModelReference()

        val activeModels = listOf(
            ActiveModelDto(name = "Juggernaut XL", count = 10, type = "image"),
            ActiveModelDto(name = "Hassaku XL", count = 9, type = "image"),
            ActiveModelDto(name = "Nova Anime XL", count = 8, type = "image"),
            ActiveModelDto(name = "Ri-Mix", count = 7, type = "image"),
            ActiveModelDto(name = "Mistoon Anime", count = 6, type = "image"),
            ActiveModelDto(name = "NEW ERA", count = 5, type = "image"),
            ActiveModelDto(name = "NTR MIX IL-Noob XL", count = 4, type = "image"),
            ActiveModelDto(name = "Nova Furry Pony", count = 3, type = "image"),
            ActiveModelDto(name = "Pony Diffusion XL", count = 3, type = "image"),
            ActiveModelDto(name = "Anima-Turbo-v1.1", count = 2, type = "image"),
            ActiveModelDto(name = "Krea2-Turbo_fp8", count = 2, type = "image"),
            ActiveModelDto(name = "Moss-Image-Base", count = 2, type = "image"),
            ActiveModelDto(name = "Z-Image-Turbo", count = 2, type = "image"),
            ActiveModelDto(name = "Qwen-Image", count = 2, type = "image"),
            ActiveModelDto(name = "BrandNewUnrecognizedArch", count = 1, type = "image"),
        )
        val merged = repo.mergeModels(activeModels, refMap, emptyMap()).associateBy { it.name }

        assertEquals("Standard SDXL", merged["Juggernaut XL"]?.baseline)
        assertEquals(1, merged["Juggernaut XL"]?.defaultClipSkip)

        assertEquals("Illustrious", merged["Hassaku XL"]?.baseline)
        assertEquals(2, merged["Hassaku XL"]?.defaultClipSkip)
        assertEquals("Illustrious", merged["Nova Anime XL"]?.baseline)
        assertEquals("Illustrious", merged["Ri-Mix"]?.baseline)

        assertEquals("NoobAI", merged["Mistoon Anime"]?.baseline)
        assertEquals(2, merged["Mistoon Anime"]?.defaultClipSkip)
        assertEquals("NoobAI", merged["NEW ERA"]?.baseline)
        assertEquals("NoobAI", merged["NTR MIX IL-Noob XL"]?.baseline)

        assertEquals("Pony", merged["Nova Furry Pony"]?.baseline)
        assertEquals(2, merged["Nova Furry Pony"]?.defaultClipSkip)
        assertEquals("Pony", merged["Pony Diffusion XL"]?.baseline)

        assertEquals("Anima", merged["Anima-Turbo-v1.1"]?.baseline)
        assertEquals(6, merged["Anima-Turbo-v1.1"]?.defaultSteps)
        assertEquals(1024, merged["Anima-Turbo-v1.1"]?.suggestedWidth)

        assertEquals("Krea", merged["Krea2-Turbo_fp8"]?.baseline)
        assertEquals(6, merged["Krea2-Turbo_fp8"]?.defaultSteps)
        assertEquals("MOSS-Image", merged["Moss-Image-Base"]?.baseline)
        assertEquals("Z-Image Turbo", merged["Z-Image-Turbo"]?.baseline)
        assertEquals("Qwen-Image", merged["Qwen-Image"]?.baseline)
        assertEquals("Other", merged["BrandNewUnrecognizedArch"]?.baseline)
        assertEquals(1024, merged["BrandNewUnrecognizedArch"]?.suggestedWidth)
    }
}
