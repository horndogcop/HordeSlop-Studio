package net.hordeslop.studio.data.remote

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.domain.EmbeddedSharedKeyLimits
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.JobAuthSource
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.SharedKeyNoticeType
import net.hordeslop.studio.domain.SharedKeyPolicy
import net.hordeslop.studio.domain.SharedKeyValidationResult
import net.hordeslop.studio.domain.StyleContractEngine
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import net.hordeslop.studio.ui.components.AiHordeScriptInjector
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmbeddedSharedKeyTest {

    private lateinit var harness: TestRepositoryHarness
    private lateinit var settingsStore: SettingsDataStore

    private class RecordingApi : FakeHordeApiService() {
        var nextIdCounter = 1
        var sharedKeyHandler: suspend (String, String, String?) -> SharedKeyDto = { id, _, _ ->
            SharedKeyDto(
                id = id,
                name = "Included Key",
                username = "studio",
                kudos = -1,
                expiry = "2026-12-30T00:00:00Z",
                maxImagePixels = 1024L * 1024L,
                maxImageSteps = 40,
            )
        }
        val submittedKeys = mutableListOf<String>()
        var validateCalls = 0

        override suspend fun getSharedKeyWithKey(id: String, apiKey: String, bypassCache: String?): SharedKeyDto {
            validateCalls++
            return sharedKeyHandler(id, apiKey, bypassCache)
        }

        override suspend fun submitAsyncWithKey(payload: JsonObject, apiKey: String): AsyncRequestResponseDto {
            submittedKeys += apiKey
            return AsyncRequestResponseDto(id = "emb-${nextIdCounter++}")
        }

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto {
            submittedKeys += "<default>"
            return AsyncRequestResponseDto(id = "usr-${nextIdCounter++}")
        }
    }

    @Before
    fun setUp() = runBlocking {
        harness = TestRepositoryHarness()
        settingsStore = harness.app.container.settingsStore
        settingsStore.clearUserSharedKey()
        settingsStore.setSharedKeyEnabled(true)
        settingsStore.setSharedKeyAutoOverflow(false)
        settingsStore.setSharedKeyMetadataJson("")
        settingsStore.setSharedKeyNoticeDismissedKey("")
        settingsStore.setEmbeddedSharedKeyStatesJson("")
        settingsStore.setApiBaseUrl(HordeConstants.DEFAULT_API_BASE_URL)
        settingsStore.setOnboardingCompleted(false)
    }

    @After
    fun tearDown() {
        harness.database.close()
    }

    private fun httpError(code: Int): HttpException = HttpException(
        Response.error<SharedKeyDto>(code, "{}".toResponseBody("application/json".toMediaType())),
    )

    @Test
    fun fingerprintClampingRedactionAndWebViewGuard() {
        val fp1 = SharedKeyPolicy.sha256Fingerprint("emb-alpha")
        val fp2 = SharedKeyPolicy.sha256Fingerprint("emb-beta")
        assertEquals(64, fp1.length)
        assertNotEquals(fp1, fp2)
        assertFalse(fp1.contains("emb-alpha"))

        assertEquals(1, SharedKeyPolicy.clampEmbeddedMaxConcurrent(0))
        assertEquals(30, SharedKeyPolicy.clampEmbeddedMaxConcurrent(99))
        assertEquals(5, SharedKeyPolicy.clampEmbeddedMaxConcurrent(5))
        assertEquals(0, SharedKeyPolicy.clampEmbeddedMaxUses(-3))
        assertEquals(10, SharedKeyPolicy.clampEmbeddedMaxUses(10))

        // cURL MUST redact embedded shared key even when maskApiKey = false.
        val payload = buildJsonObject { put("prompt", "sunset") }
        val curl = StyleContractEngine.buildCurlCommand(
            apiBaseUrl = HordeConstants.DEFAULT_API_BASE_URL,
            apiKey = "secret-emb-key",
            payload = payload,
            maskApiKey = false,
            redactedKeys = setOf("secret-emb-key"),
        )
        assertFalse(curl.contains("secret-emb-key"))
        assertTrue(curl.contains("YOUR_HORDE_API_KEY"))

        // WebView localStorage injection blocks embedded key & anonymous key.
        assertFalse(AiHordeScriptInjector.shouldInjectApiKey("secret-emb-key", "secret-emb-key"))
        assertFalse(AiHordeScriptInjector.shouldInjectApiKey(HordeConstants.ANONYMOUS_KEY, "secret-emb-key"))
        assertTrue(AiHordeScriptInjector.shouldInjectApiKey("personal-user-key", "secret-emb-key"))
    }

    @Test
    fun freshInstallOptInAndRotationResetByFingerprint() = runBlocking {
        val api = RecordingApi()
        val now = 1_798_000_000_000L // ~2026-12-23
        var currentEmbedded = "emb-v1"
        val manager = SharedKeyManager(
            settingsStore = settingsStore,
            hordeApi = api,
            embeddedKeyProvider = { currentEmbedded },
            embeddedLimits = EmbeddedSharedKeyLimits(maxConcurrent = 3, maxUses = 5),
            clockMillis = { now },
        )

        manager.validateActiveKeyOnStartup()
        val prompt = manager.status.value.pendingEmbeddedOptIn
        assertNotNull(prompt)
        assertFalse(prompt!!.isUpdateForExistingUser)
        assertEquals(3, prompt.maxConcurrent)
        assertEquals(5, prompt.maxUses)
        assertEquals(5, prompt.remainingUses)
        // Raw embedded key must never be stored in DataStore.
        assertFalse(settingsStore.getEmbeddedSharedKeyStatesJson().contains("emb-v1"))

        manager.respondToEmbeddedOptIn(accept = true)
        assertEquals(JobAuthSource.EMBEDDED_SHARED, manager.status.value.activeSource)
        assertNull(manager.status.value.pendingEmbeddedOptIn)
        assertNotNull(manager.status.value.routineHealthyNotice)
        assertTrue(manager.status.value.routineHealthyNotice!!.contains("up to 3 concurrent"))
        assertTrue(manager.status.value.routineHealthyNotice!!.contains("5/5 uses left"))
        assertFalse(settingsStore.getEmbeddedSharedKeyStatesJson().contains("emb-v1"))

        // Existing user updating to a build with a rotated embedded key sees one-time update prompt.
        settingsStore.setOnboardingCompleted(true)
        currentEmbedded = "emb-v2"
        manager.validateActiveKeyOnStartup()
        val updatePrompt = manager.status.value.pendingEmbeddedOptIn
        assertNotNull(updatePrompt)
        assertTrue(updatePrompt!!.isUpdateForExistingUser)

        // Declining keeps user on personal/anonymous key quietly.
        manager.respondToEmbeddedOptIn(accept = false)
        assertEquals(JobAuthSource.USER, manager.status.value.activeSource)
        assertNull(manager.status.value.pendingEmbeddedOptIn)
        manager.validateActiveKeyOnStartup()
        assertNull(manager.status.value.pendingEmbeddedOptIn)
    }

    @Test
    fun deadUnusedKeyIsSilentWhileUsedDeadKeyNotifiesOnce() = runBlocking {
        val api = RecordingApi()
        api.sharedKeyHandler = { _, _, _ -> throw httpError(404) }
        val managerUnused = SharedKeyManager(
            settingsStore = settingsStore,
            hordeApi = api,
            embeddedKeyProvider = { "dead-unused-key" },
            embeddedLimits = EmbeddedSharedKeyLimits(maxConcurrent = 5, maxUses = 0),
        )
        managerUnused.validateActiveKeyOnStartup()
        assertNull(managerUnused.status.value.pendingEmbeddedOptIn)
        assertNull(managerUnused.status.value.pendingNotice)
        assertEquals(JobAuthSource.USER, managerUnused.status.value.activeSource)

        // Now simulate a key that was accepted & used once before disappearing (404).
        val api2 = RecordingApi()
        val managerUsed = SharedKeyManager(
            settingsStore = settingsStore,
            hordeApi = api2,
            embeddedKeyProvider = { "soon-dead-key" },
            embeddedLimits = EmbeddedSharedKeyLimits(maxConcurrent = 5, maxUses = 0),
        )
        managerUsed.validateActiveKeyOnStartup()
        managerUsed.respondToEmbeddedOptIn(accept = true)
        managerUsed.recordEmbeddedKeyDispatched()

        api2.sharedKeyHandler = { _, _, _ -> throw httpError(404) }
        managerUsed.validateActiveKeyOnStartup()
        assertEquals(SharedKeyNoticeType.INVALIDATED, managerUsed.status.value.pendingNotice?.type)
        assertEquals(JobAuthSource.USER, managerUsed.status.value.activeSource)
        managerUsed.dismissPendingNotice()

        // Subsequent launch must not repeat the removal modal.
        managerUsed.validateActiveKeyOnStartup()
        assertNull(managerUsed.status.value.pendingNotice)
    }

    @Test
    fun concurrencyCapAndMaxUsesEnforcedStrictlyForEmbeddedKey() = runBlocking {
        val api = RecordingApi()
        val manager = SharedKeyManager(
            settingsStore = settingsStore,
            hordeApi = api,
            embeddedKeyProvider = { "emb-capped" },
            embeddedLimits = EmbeddedSharedKeyLimits(maxConcurrent = 1, maxUses = 2),
        )
        val repo = harness.createRepository(hordeApi = api, sharedKeyManager = manager)
        manager.validateActiveKeyOnStartup()
        manager.respondToEmbeddedOptIn(accept = true)

        val job1 = ActiveJobEntity(
            id = "local_1",
            requestId = "",
            prompt = "cat",
            modelsJoined = "Deliberate",
            status = JobStatus.LOCAL_QUEUED.name,
            total = 1,
            width = 512,
            height = 512,
            steps = 20,
            submittedPayloadJson = """{"prompt":"cat","models":["Deliberate"],"params":{"width":512,"height":512,"steps":20,"n":1}}""",
        )
        harness.database.activeJobDao().upsert(job1)
        repo.dispatchLocalQueuedJob(job1)
        assertEquals(listOf("emb-capped"), api.submittedKeys)
        assertEquals(1, manager.status.value.embeddedUsesCount)
        assertEquals(JobAuthSource.EMBEDDED_SHARED.storageKey, harness.database.activeJobDao().findById("emb-1")!!.authSource)

        // Second job while job1 is still QUEUED hits concurrency cap (1) -> held locally when autoOverflow OFF.
        val job2 = job1.copy(id = "local_2")
        harness.database.activeJobDao().upsert(job2)
        repo.dispatchLocalQueuedJob(job2)
        assertEquals(listOf("emb-capped"), api.submittedKeys)
        assertEquals(JobStatus.LOCAL_QUEUED.name, harness.database.activeJobDao().findById("local_2")!!.status)
        assertTrue(harness.database.activeJobDao().findById("local_2")!!.errorMessage.orEmpty().contains("concurrency cap"))

        // Auto-overflow ON dispatches job2 via personal/anonymous key without consuming embedded uses.
        manager.setAutoOverflow(true)
        repo.dispatchLocalQueuedJob(job2)
        assertEquals(listOf("emb-capped", "<default>"), api.submittedKeys)
        assertEquals(1, manager.status.value.embeddedUsesCount)

        // Complete job1 so concurrency frees up; next embedded job consumes 2nd (final) use & emits modal.
        harness.database.activeJobDao().upsert(harness.database.activeJobDao().findById("emb-1")!!.copy(status = JobStatus.COMPLETED.name))
        manager.setAutoOverflow(false)
        val job3 = job1.copy(id = "local_3")
        harness.database.activeJobDao().upsert(job3)
        repo.dispatchLocalQueuedJob(job3)
        assertEquals(listOf("emb-capped", "<default>", "emb-capped"), api.submittedKeys)
        assertEquals(2, manager.status.value.embeddedUsesCount)
        assertEquals(SharedKeyNoticeType.USE_LIMIT_REACHED, manager.status.value.pendingNotice?.type)
        assertEquals(JobAuthSource.USER, manager.status.value.activeSource)
    }

    @Test
    fun customServerNeverValidatesOrSendsEmbeddedKeyAndTransientErrorPreservesState() = runBlocking {
        val api = RecordingApi()
        val manager = SharedKeyManager(
            settingsStore = settingsStore,
            hordeApi = api,
            embeddedKeyProvider = { "emb-official-only" },
            embeddedLimits = EmbeddedSharedKeyLimits(maxConcurrent = 5, maxUses = 0),
        )
        settingsStore.setApiBaseUrl("https://custom.horde.local/api/v2/")
        assertNull(manager.validateActiveKeyOnStartup())
        assertEquals(0, api.validateCalls)
        assertEquals(JobAuthSource.USER, manager.status.value.activeSource)

        settingsStore.setApiBaseUrl(HordeConstants.DEFAULT_API_BASE_URL)
        manager.validateActiveKeyOnStartup()
        manager.respondToEmbeddedOptIn(accept = true)
        api.sharedKeyHandler = { _, _, _ -> throw IOException("timeout") }
        val res = manager.validateActiveKeyOnStartup()
        assertTrue(res is SharedKeyValidationResult.TransientError)
        assertEquals(JobAuthSource.EMBEDDED_SHARED, manager.status.value.activeSource)
    }

    @Test
    fun awaitingFirstRunCheckClearsOnTransientFailureRetriesAndAllowsLaterEnable() = runBlocking {
        val api = RecordingApi()
        api.sharedKeyHandler = { _, _, _ -> throw IOException("offline") }
        val manager = SharedKeyManager(
            settingsStore = settingsStore,
            hordeApi = api,
            embeddedKeyProvider = { "emb-offline-retry" },
            embeddedLimits = EmbeddedSharedKeyLimits(maxConcurrent = 4, maxUses = 8),
        )

        manager.onSettingsChanged(settingsStore.settings.first())
        assertTrue(manager.status.value.hasBundledEmbeddedKey)
        assertTrue(manager.status.value.awaitingFirstRunEmbeddedCheck)

        val offlineRes = manager.validateActiveKeyOnStartup()
        assertTrue(offlineRes is SharedKeyValidationResult.TransientError)
        assertFalse(manager.status.value.awaitingFirstRunEmbeddedCheck)
        assertNull(manager.status.value.pendingEmbeddedOptIn)

        // Foreground retry once network returns surfaces the one-time opt-in prompt.
        api.sharedKeyHandler = { id, _, _ ->
            SharedKeyDto(
                id = id,
                name = "Recovered Starter",
                username = "studio",
                kudos = 5000,
                maxImageSteps = 40,
            )
        }
        val recoveredRes = manager.retryPendingEmbeddedPromptIfNeeded()
        assertTrue(recoveredRes is SharedKeyValidationResult.Valid)
        assertNotNull(manager.status.value.pendingEmbeddedOptIn)
        assertEquals("Recovered Starter", manager.status.value.pendingEmbeddedOptIn?.metadata?.name)

        // User declines initially, then later enables it from SharedKeySettingsDialog.
        manager.respondToEmbeddedOptIn(accept = false)
        assertEquals(JobAuthSource.USER, manager.status.value.activeSource)
        assertFalse(manager.status.value.embeddedOptedIn)

        val reEnabled = manager.enableEmbeddedSharedKey()
        assertTrue(reEnabled is SharedKeyValidationResult.Valid)
        assertEquals(JobAuthSource.EMBEDDED_SHARED, manager.status.value.activeSource)
        assertTrue(manager.status.value.embeddedOptedIn)
    }
}
