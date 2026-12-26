package net.hordeslop.studio.data.repository

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.local.ModelDefaultsEntity
import net.hordeslop.studio.data.remote.ActiveModelDto
import net.hordeslop.studio.data.remote.HordeModelStatusService
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.data.remote.WorkerDetailsDto
import net.hordeslop.studio.data.remote.WorkerPageDto
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeModelAvailability
import net.hordeslop.studio.data.remote.ModelRefEntry
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import net.hordeslop.studio.ui.MainViewModel
import java.io.IOException
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelAvailabilityRepositoryTest {

    private lateinit var harness: TestRepositoryHarness
    private val json: Json get() = harness.json

    @Before
    fun setUp() {
        harness = TestRepositoryHarness()
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun activeModelDtoSerializer_toleratesFloatNumericCountsEtaAndWhitespace() {
        val rawJson = """
            [
              {"name": "  SDXL 1.0 Base  ", "count": 14.8, "queued": 3.2, "eta": 18.9, "performance": 4.5, "type": "IMAGE"},
              {"name": "Dreamshaper", "count": null, "type": null}
            ]
        """.trimIndent()
        val parsed = json.decodeFromString<List<ActiveModelDto>>(rawJson)
        assertEquals(2, parsed.size)

        val first = parsed[0]
        assertEquals("SDXL 1.0 Base", first.name)
        assertEquals(15, first.count)
        assertEquals(3.2, first.queued, 0.01)
        assertEquals(19, first.eta)
        assertEquals(4.5, first.performance, 0.01)
        assertEquals("image", first.type)

        val second = parsed[1]
        assertEquals("Dreamshaper", second.name)
        assertEquals(0, second.count)
        assertEquals("image", second.type)
    }

    private fun offlineModelRefRepo(): ModelReferenceRepository {
        val offlineClient = OkHttpClient.Builder()
            .addInterceptor { throw IOException("Offline in unit test") }
            .build()
        return ModelReferenceRepository(
            rawOkHttpClient = offlineClient,
            json = json,
            legacyModelRefUrl = "",
            lastUpdatedUrl = "",
            baselinesUrl = "",
            pendingUrl = "",
        )
    }

    @Test
    fun mergeModels_matchesCaseInsensitivelyTrimsAndIncludesUnservedReferenceModels() {
        val modelRefRepo = ModelReferenceRepository(OkHttpClient(), json)
        val activeModels = listOf(
            ActiveModelDto(name = "  juggernaut xl  ", count = 5, type = "image"),
            ActiveModelDto(name = "flux.1 schnell", count = 3, type = "image"),
        )
        val refMap = mapOf(
            "Juggernaut XL" to ModelRefEntry(
                baseline = "stable_diffusion_xl",
                description = "Photorealistic SDXL",
                suggestedWidth = 1024,
                suggestedHeight = 1024,
            ),
            "FLUX.1 schnell" to ModelRefEntry(
                baseline = "flux",
                description = "Fast Flux model",
            ),
            "Unserved Model" to ModelRefEntry(
                baseline = "stable_diffusion",
                description = "Model with no active workers currently",
            ),
        )
        val savedDefaults = mapOf(
            "JUGGERNAUT XL" to ModelDefaultsEntity(
                modelName = "JUGGERNAUT XL",
                steps = 35,
                sampler = "k_dpmpp_2m",
                scheduler = "karras",
                clipSkip = 2,
            ),
        )

        val merged = modelRefRepo.mergeModels(
            activeModels = activeModels,
            referenceMap = refMap,
            savedDefaults = savedDefaults,
            availabilityKnown = true,
        )

        // 3 total models: 2 active with workers > 0, 1 unserved with workers = 0 sorted after active
        assertEquals(3, merged.size)

        val juggernaut = merged.first { it.name.equals("Juggernaut XL", ignoreCase = true) }
        assertEquals("Juggernaut XL", juggernaut.name)
        assertEquals(5, juggernaut.workers)
        assertEquals(35, juggernaut.defaultSteps)
        assertEquals("k_dpmpp_2m", juggernaut.defaultSampler)
        assertEquals("karras", juggernaut.defaultScheduler)
        assertEquals(2, juggernaut.defaultClipSkip)
        assertTrue(juggernaut.availabilityKnown)

        val unserved = merged.first { it.name.equals("Unserved Model", ignoreCase = true) }
        assertEquals(0, unserved.workers)
        assertTrue(unserved.availabilityKnown)
        assertEquals("Unserved Model", merged.last().name)
    }

    @Test
    fun mergeModels_emitsFallbackSeedsWhenBothActiveAndReferenceAreEmpty() {
        val modelRefRepo = ModelReferenceRepository(OkHttpClient(), json)
        val merged = modelRefRepo.mergeModels(
            activeModels = emptyList(),
            referenceMap = emptyMap(),
            savedDefaults = emptyMap(),
            availabilityKnown = true,
        )
        assertEquals(HordeConstants.FALLBACK_SEED_MODELS.size, merged.size)
        assertTrue(merged.all { !it.availabilityKnown && it.workers == 0 })
    }

    @Test
    fun fetchModelsOutcome_overridesZeroWorkerCountUsingLiveWorkers() = runBlocking {
        val statusService = object : HordeModelStatusService {
            override suspend fun getModels(type: String, modelState: String): List<ActiveModelDto> = listOf(
                ActiveModelDto(name = "SDXL 1.0 Base", count = 0, type = "image"),
                ActiveModelDto(name = "Deliberate", count = 2, type = "image"),
            )
        }
        val apiService = object : FakeHordeApiService() {
            override suspend fun getWorkersPage(
                limit: Int?,
                cursor: String?,
                type: String?,
                nameContains: String?,
                online: Boolean?,
                ownerId: Long?,
                teamId: String?,
                model: String?,
                sort: String?,
            ): WorkerPageDto = WorkerPageDto(
                workers = listOf(
                    WorkerDetailsDto(
                        id = "w1",
                        name = "OnlineWorker1",
                        type = "image",
                        online = true,
                        maintenanceMode = false,
                        paused = false,
                        models = listOf("SDXL 1.0 Base", "Omitted Worker Model"),
                    ),
                    WorkerDetailsDto(
                        id = "w2",
                        name = "OnlineWorker2",
                        type = "image",
                        online = true,
                        maintenanceMode = false,
                        paused = false,
                        models = listOf("SDXL 1.0 Base"),
                    ),
                    WorkerDetailsDto(
                        id = "w3_offline",
                        name = "OfflineWorker",
                        type = "image",
                        online = false,
                        models = listOf("SDXL 1.0 Base"),
                    ),
                    WorkerDetailsDto(
                        id = "w4_paused",
                        name = "PausedWorker",
                        type = "image",
                        online = true,
                        paused = true,
                        models = listOf("SDXL 1.0 Base"),
                    ),
                ),
            )
        }

        val repo = harness.createRepository(
            hordeApi = apiService,
            modelStatusService = statusService,
            modelRefRepo = offlineModelRefRepo(),
        )

        val outcome = repo.fetchModelsOutcome()
        assertTrue(outcome.fromLiveStatus)
        assertTrue(outcome.fromLiveWorkers)
        assertTrue(outcome.hasLiveAvailability)

        val sdxl = outcome.models.firstOrNull { it.name.equals("SDXL 1.0 Base", ignoreCase = true) }
        assertNotNull(sdxl)
        // Overrides 0 count from status with 2 online non-paused/non-maintenance workers
        assertEquals(2, sdxl!!.workers)
        assertTrue(sdxl.availabilityKnown)

        val omitted = outcome.models.firstOrNull { it.name.equals("Omitted Worker Model", ignoreCase = true) }
        assertNotNull(omitted)
        assertEquals(1, omitted!!.workers)
        assertTrue(omitted.availabilityKnown)
    }

    @Test
    fun fetchModelsOutcome_preservesDiskCacheWorkerCountsOnTransientFailure() = runBlocking {
        val repo = harness.createRepository()
        val cachedLiveModels = listOf(
            HordeModel(
                name = "Live Cached Model",
                baseline = "Standard SDXL",
                workers = 8,
                queued = 2,
                etaSeconds = 20,
                availabilityKnown = true,
            ),
        )
        repo.modelCacheManager.saveCachedModels(cachedLiveModels)

        val failingRepo = harness.createRepository(
            hordeApi = object : FakeHordeApiService() {
                override suspend fun getModels(type: String): List<ActiveModelDto> =
                    throw RuntimeException("Network down")

                override suspend fun getWorkersPage(
                    limit: Int?,
                    cursor: String?,
                    type: String?,
                    nameContains: String?,
                    online: Boolean?,
                    ownerId: Long?,
                    teamId: String?,
                    model: String?,
                    sort: String?,
                ): WorkerPageDto = throw RuntimeException("Workers API down")
            },
            modelStatusService = object : HordeModelStatusService {
                override suspend fun getModels(type: String, modelState: String): List<ActiveModelDto> =
                    throw RuntimeException("Model status down")
            },
            modelRefRepo = offlineModelRefRepo(),
        )

        val outcome = failingRepo.fetchModelsOutcome()
        assertFalse(outcome.hasLiveAvailability)
        assertFalse(outcome.fromLiveStatus)
        assertFalse(outcome.fromLiveWorkers)
        assertNotNull(outcome.errorMessage)

        val preserved = outcome.models.firstOrNull { it.name == "Live Cached Model" }
        assertNotNull(preserved)
        assertEquals(8, preserved!!.workers)
        assertFalse(preserved.availabilityKnown)
    }

    @Test
    fun mainViewModelRefreshCatalogs_doesNotOverwriteExistingModelsOnFailure() = runBlocking {
        val vm = MainViewModel(harness.app)
        val initialLiveModel = HordeModel(
            name = "Initial Live Model",
            baseline = "Standard SDXL",
            workers = 12,
            availabilityKnown = true,
        )
        harness.app.container.sharedStudioState.value = harness.app.container.sharedStudioState.value.copy(
            models = listOf(initialLiveModel),
            modelsAvailabilityStale = false,
        )

        // Trigger refresh with failing endpoint
        val failingApi = object : FakeHordeApiService() {
            override suspend fun getModels(type: String): List<ActiveModelDto> =
                throw RuntimeException("Temporary timeout")

            override suspend fun getWorkersPage(
                limit: Int?,
                cursor: String?,
                type: String?,
                nameContains: String?,
                online: Boolean?,
                ownerId: Long?,
                teamId: String?,
                model: String?,
                sort: String?,
            ): WorkerPageDto = throw RuntimeException("Temporary timeout")
        }
        val failingRepo = harness.createRepository(hordeApi = failingApi, modelRefRepo = offlineModelRefRepo())

        // Outcome on failure preserves cached/existing models and marks availability stale
        val outcome = failingRepo.fetchModelsOutcome()
        assertFalse(outcome.hasLiveAvailability)

        vm.refreshCatalogs(force = true)
        // Wait briefly for coroutines to complete
        kotlinx.coroutines.delay(100)

        val stateAfter = vm.studio.value
        assertTrue(stateAfter.models.any { it.name == "Initial Live Model" && it.workers == 12 })
    }

    @Test
    fun fetchAllWorkersPage_forwardsModelTeamIdAndSortParams() = runBlocking {
        var capturedModel: String? = null
        var capturedTeamId: String? = null
        var capturedSort: String? = null

        val repo = harness.createRepository(
            hordeApi = object : FakeHordeApiService() {
                override suspend fun getWorkersPage(
                    limit: Int?,
                    cursor: String?,
                    type: String?,
                    nameContains: String?,
                    online: Boolean?,
                    ownerId: Long?,
                    teamId: String?,
                    model: String?,
                    sort: String?,
                ): WorkerPageDto {
                    capturedModel = model
                    capturedTeamId = teamId
                    capturedSort = sort
                    return WorkerPageDto(workers = emptyList(), total = 0)
                }
            },
        )

        repo.fetchAllWorkersPage(
            cursor = null,
            type = "image",
            model = "SDXL 1.0 Base",
            teamId = "team_alpha",
            sort = "requests_fulfilled",
        )

        assertEquals("SDXL 1.0 Base", capturedModel)
        assertEquals("team_alpha", capturedTeamId)
        assertEquals("requests_fulfilled", capturedSort)
    }
}
