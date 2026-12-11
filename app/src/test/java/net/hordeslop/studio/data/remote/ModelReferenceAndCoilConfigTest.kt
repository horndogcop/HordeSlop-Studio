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
@Config(sdk = [35])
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

        val repo = ModelReferenceRepository(client, json)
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
}
