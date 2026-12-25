package net.hordeslop.studio.data.remote

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.JobAuthSource
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.SharedKeyMetadata
import net.hordeslop.studio.domain.SharedKeyNoticeType
import net.hordeslop.studio.domain.SharedKeyPolicy
import net.hordeslop.studio.domain.SharedKeyValidationResult
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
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
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SharedKeyPolicyAndManagerTest {

    private lateinit var harness: TestRepositoryHarness
    private lateinit var settingsStore: SettingsDataStore

    private class RecordingSharedKeyApi : FakeHordeApiService() {
        var sharedKeyHandler: suspend (String, String, String?) -> SharedKeyDto = { id, _, _ ->
            SharedKeyDto(
                id = id,
                name = "Community Key",
                username = "alice",
                kudos = 5_000,
                utilized = 1_000,
                maxImagePixels = 1024L * 1024L,
                maxImageSteps = 40,
                maxTextTokens = 1024,
            )
        }
        val validatedKeys = mutableListOf<Triple<String, String, String?>>()
        val submittedKeys = mutableListOf<String>()
        val checkedKeys = mutableListOf<Pair<String, String>>()
        val statusKeys = mutableListOf<Pair<String, String>>()
        val cancelledKeys = mutableListOf<Pair<String, String>>()

        override suspend fun getSharedKeyWithKey(id: String, apiKey: String, bypassCache: String?): SharedKeyDto {
            validatedKeys += Triple(id, apiKey, bypassCache)
            return sharedKeyHandler(id, apiKey, bypassCache)
        }

        override suspend fun submitAsyncWithKey(payload: JsonObject, apiKey: String): AsyncRequestResponseDto {
            submittedKeys += apiKey
            return AsyncRequestResponseDto(id = "req-shared-1")
        }

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto {
            submittedKeys += "<default>"
            return AsyncRequestResponseDto(id = "req-user-1")
        }

        override suspend fun checkGenerationWithKey(id: String, apiKey: String): GenerationCheckDto {
            checkedKeys += id to apiKey
            return GenerationCheckDto(done = false)
        }

        override suspend fun checkGeneration(id: String): GenerationCheckDto {
            checkedKeys += id to "<default>"
            return GenerationCheckDto(done = false)
        }

        override suspend fun getGenerationStatusWithKey(id: String, apiKey: String): GenerationStatusDto {
            statusKeys += id to apiKey
            return GenerationStatusDto(done = false)
        }

        override suspend fun getGenerationStatus(id: String): GenerationStatusDto {
            statusKeys += id to "<default>"
            return GenerationStatusDto(done = false)
        }

        override suspend fun cancelGenerationWithKey(id: String, apiKey: String): GenerationStatusDto {
            cancelledKeys += id to apiKey
            return GenerationStatusDto(done = true)
        }

        override suspend fun cancelGeneration(id: String): GenerationStatusDto {
            cancelledKeys += id to "<default>"
            return GenerationStatusDto(done = true)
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
        settingsStore.setApiBaseUrl(HordeConstants.DEFAULT_API_BASE_URL)
    }

    @After
    fun tearDown() {
        harness.database.close()
    }

    private fun httpError(code: Int): HttpException = HttpException(
        Response.error<SharedKeyDto>(code, "{}".toResponseBody("application/json".toMediaType())),
    )

    @Test
    fun policyHandlesOfficialEndpointUnlimitedKudosAndLimits() {
        assertTrue(SharedKeyPolicy.isOfficialEndpoint("https://aihorde.net/api/v2/"))
        assertTrue(SharedKeyPolicy.isOfficialEndpoint("https://www.aihorde.net/api/v2"))
        assertFalse(SharedKeyPolicy.isOfficialEndpoint("https://custom.horde.local/api/v2/"))

        val unlimited = SharedKeyMetadata(
            name = "Guild",
            username = "bob",
            remainingKudos = -1L,
            totalKudos = -1L,
            maxImagePixels = 1024L * 1024L,
            maxImageSteps = 30,
        )
        assertTrue(unlimited.isUnlimitedKudos)
        assertEquals("Unlimited", unlimited.remainingKudosDisplay())
        assertNull(SharedKeyPolicy.checkImageRequestLimits(unlimited, width = 1024, height = 1024, steps = 30))

        val violation = SharedKeyPolicy.checkImageRequestLimits(unlimited, width = 1536, height = 1024, steps = 50)
        assertNotNull(violation)
        assertTrue(violation!!.message.contains("exceeds limit"))

        val depleted = unlimited.copy(totalKudos = 100L, remainingKudos = 0L)
        val kudosViolation = SharedKeyPolicy.checkImageRequestLimits(depleted, width = 512, height = 512, steps = 20)
        assertNotNull(kudosViolation)
        assertTrue(kudosViolation!!.message.contains("0 kudos"))
    }

    @Test
    fun policyPrioritizesUserKeyOverEmbeddedAndHonorsAutoOverflow() {
        assertEquals(
            JobAuthSource.SHARED_KEY,
            SharedKeyPolicy.resolveActiveSource(
                userSharedKey = "user-sk",
                embeddedSharedKey = "emb-sk",
                embeddedOptedIn = true,
                enabled = true,
                apiBaseUrl = HordeConstants.DEFAULT_API_BASE_URL,
            ),
        )
        assertEquals(
            JobAuthSource.EMBEDDED_SHARED,
            SharedKeyPolicy.resolveActiveSource(
                userSharedKey = null,
                embeddedSharedKey = "emb-sk",
                embeddedOptedIn = true,
                enabled = true,
                apiBaseUrl = HordeConstants.DEFAULT_API_BASE_URL,
            ),
        )
        assertEquals(
            JobAuthSource.USER,
            SharedKeyPolicy.resolveActiveSource(
                userSharedKey = "user-sk",
                embeddedSharedKey = "emb-sk",
                embeddedOptedIn = true,
                enabled = true,
                apiBaseUrl = "https://custom.example/api/v2/",
            ),
        )
        val violation = SharedKeyPolicy.checkImageRequestLimits(
            SharedKeyMetadata(maxImageSteps = 20, totalKudos = -1L, remainingKudos = -1L),
            width = 512,
            height = 512,
            steps = 35,
        )
        assertNull(SharedKeyPolicy.resolveDispatchAuthSource(JobAuthSource.SHARED_KEY, violation, autoOverflow = false))
        assertEquals(
            JobAuthSource.USER,
            SharedKeyPolicy.resolveDispatchAuthSource(JobAuthSource.SHARED_KEY, violation, autoOverflow = true),
        )
    }

    @Test
    fun managerSavesWriteOnlyKeyAndPreservesOnTransientError() = runBlocking {
        val api = RecordingSharedKeyApi()
        val now = 1_700_000_000_000L
        val manager = SharedKeyManager(
            settingsStore = settingsStore,
            hordeApi = api,
            clockMillis = { now },
        )

        val saveResult = manager.saveUserSharedKey("secret-shared-key-123")
        assertTrue(saveResult is SharedKeyValidationResult.Valid)
        assertEquals("secret-shared-key-123", settingsStore.getUserSharedKey())
        assertEquals(Triple("secret-shared-key-123", "secret-shared-key-123", "1"), api.validatedKeys.single())
        assertTrue(manager.status.value.isActiveForGeneration)
        assertEquals("Community Key — by alice", manager.status.value.metadata?.tooltipText)
        assertNull(manager.status.value.pendingNotice)

        // Simulate transient network failure on next startup check; valid key must NOT be cleared.
        api.sharedKeyHandler = { _, _, _ -> throw IOException("offline") }
        val startupResult = manager.validateActiveKeyOnStartup()
        assertTrue(startupResult is SharedKeyValidationResult.TransientError)
        assertEquals("secret-shared-key-123", settingsStore.getUserSharedKey())
        assertTrue(manager.status.value.hasUserSharedKey)
        assertNotNull(manager.status.value.metadata)
        assertNull(manager.status.value.pendingNotice)
    }

    @Test
    fun managerClearsExpiredOrInvalidatedKeyAndSurfaces24HourWarning() = runBlocking {
        val api = RecordingSharedKeyApi()
        val now = 1_700_000_000_000L // 2023-11-14T22:13:20Z
        var embeddedKey: String? = "embedded-sk"
        val manager = SharedKeyManager(
            settingsStore = settingsStore,
            hordeApi = api,
            embeddedKeyProvider = { embeddedKey },
            embeddedOptedInProvider = { true },
            clockMillis = { now },
        )

        // Expiring in 12 hours -> keeps key active & shows warning modal once.
        api.sharedKeyHandler = { id, _, _ ->
            SharedKeyDto(
                id = id,
                name = "Soon Key",
                username = "carol",
                kudos = 500,
                expiry = "2023-11-15T10:13:20Z",
            )
        }
        val soonResult = manager.saveUserSharedKey("soon-key")
        assertTrue(soonResult is SharedKeyValidationResult.Valid)
        assertTrue((soonResult as SharedKeyValidationResult.Valid).expiringWithin24h)
        assertEquals(SharedKeyNoticeType.EXPIRING_WITHIN_24H, manager.status.value.pendingNotice?.type)
        manager.dismissPendingNotice()
        assertNull(manager.status.value.pendingNotice)
        // Re-validating the same expiring key should not nag repeatedly.
        manager.validateActiveKeyOnStartup()
        assertNull(manager.status.value.pendingNotice)

        // HTTP 404 -> clears user key, emits INVALIDATED notice, and resumes opted-in embedded key.
        api.sharedKeyHandler = { id, _, _ ->
            if (id == "soon-key") throw httpError(404)
            SharedKeyDto(id = id, name = "Embedded Key", username = "studio", kudos = -1)
        }
        val invalidated = manager.validateActiveKeyOnStartup()
        assertTrue(invalidated is SharedKeyValidationResult.Invalidated)
        assertNull(settingsStore.getUserSharedKey())
        assertEquals(JobAuthSource.EMBEDDED_SHARED, manager.status.value.activeSource)
        assertEquals(SharedKeyNoticeType.INVALIDATED, manager.status.value.pendingNotice?.type)

        // Expired embedded key clears notice properly via EXPIRED result.
        embeddedKey = null
        api.sharedKeyHandler = { id, _, _ ->
            SharedKeyDto(id = id, name = "Old Key", username = "dan", expiry = "2023-11-14T20:00:00Z")
        }
        val expiredRes = manager.saveUserSharedKey("old-key")
        assertTrue(expiredRes is SharedKeyValidationResult.Expired)
        assertNull(settingsStore.getUserSharedKey())
        assertEquals(SharedKeyNoticeType.EXPIRED, manager.status.value.pendingNotice?.type)
    }

    @Test
    fun repositoryRoutesJobsByAuthSourceAndHoldsExcessWhenAutoOverflowOff() = runBlocking {
        val api = RecordingSharedKeyApi()
        val manager = SharedKeyManager(settingsStore = settingsStore, hordeApi = api)
        val repo = harness.createRepository(hordeApi = api, sharedKeyManager = manager)
        manager.saveUserSharedKey("sk-live-999")

        // Exceeds maxImageSteps (40) -> held locally queued while autoOverflow == false.
        val excessJob = ActiveJobEntity(
            id = "local_excess",
            requestId = "",
            prompt = "test",
            modelsJoined = "Deliberate",
            status = JobStatus.LOCAL_QUEUED.name,
            total = 1,
            width = 512,
            height = 512,
            steps = 60,
            submittedPayloadJson = """{"prompt":"test","models":["Deliberate"],"params":{"width":512,"height":512,"steps":60,"n":1}}""",
        )
        harness.database.activeJobDao().upsert(excessJob)
        repo.dispatchLocalQueuedJob(excessJob)
        assertTrue(api.submittedKeys.isEmpty())
        val stillQueued = harness.database.activeJobDao().findById("local_excess")!!
        assertEquals(JobStatus.LOCAL_QUEUED.name, stillQueued.status)
        assertTrue(stillQueued.errorMessage.orEmpty().contains("exceeds shared key limits"))

        // Within limits -> submits with shared key and records authSource = shared_key.
        val okJob = excessJob.copy(
            id = "local_ok",
            steps = 25,
            submittedPayloadJson = """{"prompt":"test","models":["Deliberate"],"params":{"width":512,"height":512,"steps":25,"n":1}}""",
        )
        harness.database.activeJobDao().upsert(okJob)
        repo.dispatchLocalQueuedJob(okJob)
        assertEquals(listOf("sk-live-999"), api.submittedKeys)
        val dispatched = harness.database.activeJobDao().findById("req-shared-1")!!
        assertEquals(JobAuthSource.SHARED_KEY.storageKey, dispatched.authSource)

        // Subsequent check/status/cancel route with matching shared key.
        repo.checkJobProgress("req-shared-1")
        repo.fetchFullStatusAndSave(dispatched)
        repo.cancelJobWithPartialRecovery("req-shared-1")
        assertEquals(listOf("req-shared-1" to "sk-live-999"), api.checkedKeys)
        assertEquals(listOf("req-shared-1" to "sk-live-999"), api.statusKeys)
        assertEquals(listOf("req-shared-1" to "sk-live-999"), api.cancelledKeys)

        // With autoOverflow ON, excess request dispatches using personal/anonymous key.
        manager.setAutoOverflow(true)
        repo.dispatchLocalQueuedJob(excessJob)
        assertEquals(listOf("sk-live-999", "<default>"), api.submittedKeys)
        assertEquals(JobAuthSource.USER.storageKey, harness.database.activeJobDao().findById("req-user-1")!!.authSource)
    }

    @Test
    fun migration10To11AddsDefaultUserAuthSource() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_10_11_test.db"
        context.deleteDatabase(dbName)

        try {
            FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE active_jobs (id TEXT NOT NULL PRIMARY KEY, requestId TEXT NOT NULL, prompt TEXT NOT NULL, negativePrompt TEXT NOT NULL, modelsJoined TEXT NOT NULL, status TEXT NOT NULL, waitTimeSeconds INTEGER NOT NULL, queuePosition INTEGER NOT NULL, finished INTEGER NOT NULL, processing INTEGER NOT NULL, total INTEGER NOT NULL, seed TEXT NOT NULL, steps INTEGER NOT NULL, cfg REAL NOT NULL, clipSkip INTEGER NOT NULL, sampler TEXT NOT NULL, scheduler TEXT NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, submittedPayloadJson TEXT NOT NULL, errorMessage TEXT, createdAtMillis INTEGER NOT NULL, dismissed INTEGER NOT NULL DEFAULT 0, dismissedAtFinishedCount INTEGER NOT NULL DEFAULT 0, studioDismissed INTEGER NOT NULL DEFAULT 0, warningsJson TEXT NOT NULL DEFAULT '[]', styleId TEXT, styleName TEXT, rawPrompt TEXT, rawNegativePrompt TEXT)",
                            )
                            db.execSQL(
                                "INSERT INTO active_jobs VALUES ('job-1', 'job-1', 'cat', '', 'Deliberate', 'QUEUED', 0, 0, 0, 0, 1, '1', 20, 7.0, 1, 'k_euler', 'normal', 512, 512, '{}', NULL, 1000, 0, 0, 0, '[]', NULL, NULL, NULL, NULL)",
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build(),
            ).use { helper ->
                val rawDb = helper.writableDatabase
                HordecraftDatabase.MIGRATION_10_11.migrate(rawDb)
                rawDb.query("SELECT id, authSource FROM active_jobs WHERE id = 'job-1'").use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals("job-1", c.getString(0))
                    assertEquals(JobAuthSource.USER.storageKey, c.getString(1))
                }
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
