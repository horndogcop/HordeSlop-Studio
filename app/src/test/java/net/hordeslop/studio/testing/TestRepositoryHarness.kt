package net.hordeslop.studio.testing

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.serialization.json.Json
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.StyleCacheManager
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.ConditionalHordeStylesService
import net.hordeslop.studio.data.remote.HordeApiService
import net.hordeslop.studio.data.remote.HordeModelStatusService
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.data.remote.SharedKeyManager
import net.hordeslop.studio.data.repository.HordecraftRepository
import okhttp3.OkHttpClient

/**
 * Shared test harness wiring an in-memory [HordecraftDatabase], shared [Json], [WebpStorageManager],
 * and [HordecraftRepository] with overridable fake services.
 */
class TestRepositoryHarness(
    val app: HordecraftApp = ApplicationProvider.getApplicationContext(),
    val json: Json = defaultTestJson(),
    val hordeApi: HordeApiService = FakeHordeApiService(),
    val civitaiApi: CivitaiApiService = FakeCivitaiApiService(),
    val okHttpClient: OkHttpClient = OkHttpClient(),
    val storageManager: WebpStorageManager = WebpStorageManager(app),
    val styleCacheManager: StyleCacheManager = StyleCacheManager(app, json),
    val conditionalStylesApi: ConditionalHordeStylesService? = null,
    val modelStatusService: HordeModelStatusService? = null,
) {
    val context: Context = app

    val database: HordecraftDatabase =
        Room.inMemoryDatabaseBuilder(context, HordecraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    val modelRefRepo: ModelReferenceRepository = ModelReferenceRepository(okHttpClient, json)

    val repository: HordecraftRepository = createRepository()

    fun createRepository(
        hordeApi: HordeApiService = this.hordeApi,
        civitaiApi: CivitaiApiService = this.civitaiApi,
        okHttpClient: OkHttpClient = this.okHttpClient,
        modelRefRepo: ModelReferenceRepository = if (okHttpClient === this.okHttpClient) {
            this.modelRefRepo
        } else {
            ModelReferenceRepository(okHttpClient, json)
        },
        storageManager: WebpStorageManager = this.storageManager,
        styleCacheManager: StyleCacheManager = this.styleCacheManager,
        conditionalStylesApi: ConditionalHordeStylesService? = this.conditionalStylesApi,
        modelStatusService: HordeModelStatusService? = this.modelStatusService,
        sharedKeyManager: SharedKeyManager? = null,
    ): HordecraftRepository = HordecraftRepository(
        context = context,
        database = database,
        settingsStore = app.container.settingsStore,
        promptHistoryDao = database.promptHistoryDao(),
        modelDefaultsDao = database.modelDefaultsDao(),
        savedImageDao = database.savedImageDao(),
        activeJobDao = database.activeJobDao(),
        hordeApi = hordeApi,
        civitaiApi = civitaiApi,
        modelRefRepo = modelRefRepo,
        storageManager = storageManager,
        downloadOkHttpClient = okHttpClient,
        json = json,
        styleCacheManager = styleCacheManager,
        assetFavoriteDao = database.assetFavoriteDao(),
        conditionalStylesApi = conditionalStylesApi,
        modelStatusService = modelStatusService,
        sharedKeyManager = sharedKeyManager,
    )

    fun close() {
        app.container.cancelTrackedScopes()
        database.close()
    }

    companion object {
        fun defaultTestJson(): Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            isLenient = true
        }
    }
}
