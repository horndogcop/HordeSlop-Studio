package net.hordeslop.studio.data.repository

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.DatabaseBackupCodec.toEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.remote.GenerationCheckDto
import net.hordeslop.studio.domain.JobStatus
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudioErrorRetentionTest {

    private lateinit var harness: TestRepositoryHarness
    private lateinit var api: RecordingCheckHordeApi

    private class RecordingCheckHordeApi : FakeHordeApiService() {
        val checkResponses = mutableMapOf<String, Result<GenerationCheckDto>>()

        override suspend fun checkGeneration(id: String): GenerationCheckDto =
            checkResponses[id]?.getOrThrow()
                ?: GenerationCheckDto(finished = 0, processing = 0, done = true, isPossible = true)
    }

    @Before
    fun setUp() {
        api = RecordingCheckHordeApi()
        harness = TestRepositoryHarness(hordeApi = api)
    }

    @After
    fun tearDown() {
        harness.close()
    }

    private fun jobEntity(
        id: String,
        status: JobStatus,
        finished: Int = 0,
        total: Int = 1,
        errorMessage: String? = null,
        createdAtMillis: Long = 1_000L,
    ): ActiveJobEntity = ActiveJobEntity(
        id = id,
        requestId = id,
        prompt = "prompt-$id",
        negativePrompt = "",
        modelsJoined = "Juggernaut XL",
        status = status.name,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = finished,
        processing = 0,
        total = total,
        seed = "42",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 512,
        submittedPayloadJson = """{"prompt":"prompt-$id","models":["Juggernaut XL"]}""",
        errorMessage = errorMessage,
        createdAtMillis = createdAtMillis,
    )

    private fun http404(): HttpException = HttpException(
        Response.error<Any>(404, """{"message":"Request not found"}""".toResponseBody("application/json".toMediaType())),
    )

    @Test
    fun migration9To10AddsStudioDismissedColumnPreservingExistingRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_9_10_test.db"
        context.deleteDatabase(dbName)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(9) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE active_jobs (id TEXT NOT NULL PRIMARY KEY, requestId TEXT NOT NULL, prompt TEXT NOT NULL, negativePrompt TEXT NOT NULL, modelsJoined TEXT NOT NULL, status TEXT NOT NULL, waitTimeSeconds INTEGER NOT NULL, queuePosition INTEGER NOT NULL, finished INTEGER NOT NULL, processing INTEGER NOT NULL, total INTEGER NOT NULL, seed TEXT NOT NULL, steps INTEGER NOT NULL, cfg REAL NOT NULL, clipSkip INTEGER NOT NULL, sampler TEXT NOT NULL, scheduler TEXT NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, submittedPayloadJson TEXT NOT NULL, errorMessage TEXT, createdAtMillis INTEGER NOT NULL, dismissed INTEGER NOT NULL DEFAULT 0, dismissedAtFinishedCount INTEGER NOT NULL DEFAULT 0, warningsJson TEXT NOT NULL DEFAULT '[]', styleId TEXT, styleName TEXT, rawPrompt TEXT, rawNegativePrompt TEXT)",
                    )
                    db.execSQL(
                        "INSERT INTO active_jobs VALUES ('err-old', 'err-old', 'dragon', '', 'Deliberate', 'FAILED', 0, 0, 0, 0, 1, '42', 20, 7.0, 1, 'k_euler', 'normal', 512, 512, '{}', 'Censored NSFW', 1000, 0, 0, '[]', NULL, NULL, NULL, NULL)",
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        try {
            factory.create(config).use { helper ->
                val rawDb = helper.writableDatabase
                HordecraftDatabase.MIGRATION_9_10.migrate(rawDb)
                rawDb.query("SELECT id, dismissed, studioDismissed FROM active_jobs WHERE id = 'err-old'").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("err-old", cursor.getString(0))
                    assertEquals(0, cursor.getInt(1))
                    assertEquals(0, cursor.getInt(2))
                }
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun clearCompletedJobsClearsCompletedFromStudioWhileKeepingFailedAndExpiredInGallery() = runBlocking {
        val dao = harness.database.activeJobDao()
        val repo = harness.repository

        dao.upsertAll(
            listOf(
                jobEntity("completed-1", JobStatus.COMPLETED, finished = 2, total = 2, createdAtMillis = 5_000L),
                jobEntity("partial-1", JobStatus.CANCELLED_PARTIAL, finished = 1, total = 2, createdAtMillis = 4_000L),
                jobEntity("failed-1", JobStatus.FAILED, errorMessage = "Censored NSFW", createdAtMillis = 3_000L),
                jobEntity("expired-1", JobStatus.EXPIRED, errorMessage = "Expired from API", createdAtMillis = 2_000L),
                jobEntity("queued-1", JobStatus.QUEUED, createdAtMillis = 1_000L),
            ),
        )

        repo.clearCompletedJobs()

        val studioIds = repo.studioJobsFlow.first().map { it.id }
        assertEquals(listOf("queued-1"), studioIds)

        val galleryIds = repo.activeJobsFlow.first().map { it.id }
        assertEquals(listOf("failed-1", "expired-1", "queued-1"), galleryIds)

        val completedRow = dao.findById("completed-1")!!
        assertTrue(completedRow.dismissed)
        assertTrue(completedRow.studioDismissed)
        assertEquals(2, completedRow.dismissedAtFinishedCount)

        val partialRow = dao.findById("partial-1")!!
        assertTrue(partialRow.dismissed)
        assertTrue(partialRow.studioDismissed)
        assertEquals(1, partialRow.dismissedAtFinishedCount)

        val failedRow = dao.findById("failed-1")!!
        assertFalse(failedRow.dismissed)
        assertTrue(failedRow.studioDismissed)

        val expiredRow = dao.findById("expired-1")!!
        assertFalse(expiredRow.dismissed)
        assertTrue(expiredRow.studioDismissed)

        // Even when the server expires/404s old terminal jobs on dismissed sync,
        // preserved FAILED and EXPIRED rows remain in Gallery Errors.
        api.checkResponses["completed-1"] = Result.failure(http404())
        api.checkResponses["partial-1"] = Result.failure(http404())
        repo.syncDismissedJobs()

        assertNull(dao.findById("completed-1"))
        assertNull(dao.findById("partial-1"))
        assertNotNull(dao.findById("failed-1"))
        assertNotNull(dao.findById("expired-1"))
        assertEquals(listOf("failed-1", "expired-1", "queued-1"), repo.activeJobsFlow.first().map { it.id })
    }

    @Test
    fun dismissJobFromStudioPreservesErrorsInGalleryWhileGalleryDismissRemovesEverywhere() = runBlocking {
        val dao = harness.database.activeJobDao()
        val repo = harness.repository

        dao.upsertAll(
            listOf(
                jobEntity("failed-studio", JobStatus.FAILED, errorMessage = "Kudos insufficient", createdAtMillis = 3_000L),
                jobEntity("expired-studio", JobStatus.EXPIRED, errorMessage = "Expired from API", createdAtMillis = 2_000L),
                jobEntity("completed-studio", JobStatus.COMPLETED, finished = 1, total = 1, createdAtMillis = 1_000L),
            ),
        )

        // Dismissing an error row from Studio hides it only from Studio queue
        repo.dismissJobFromStudio("failed-studio")
        assertEquals(listOf("expired-studio", "completed-studio"), repo.studioJobsFlow.first().map { it.id })
        assertEquals(listOf("failed-studio", "expired-studio", "completed-studio"), repo.activeJobsFlow.first().map { it.id })

        // Dismissing a completed row from Studio hides it from both Studio and Gallery activeJobs
        repo.dismissJobFromStudio("completed-studio")
        assertEquals(listOf("expired-studio"), repo.studioJobsFlow.first().map { it.id })
        assertEquals(listOf("failed-studio", "expired-studio"), repo.activeJobsFlow.first().map { it.id })

        // Explicitly dismissing/deleting the error row from Gallery removes it from both
        repo.dismissJob("failed-studio")
        assertEquals(listOf("expired-studio"), repo.activeJobsFlow.first().map { it.id })
        assertEquals(listOf("expired-studio"), repo.studioJobsFlow.first().map { it.id })
    }

    @Test
    fun backupCodecRoundTripsStudioDismissedFlagAndDefaultsLegacyBackupsToFalse() {
        val entity = jobEntity("err-backup", JobStatus.FAILED, errorMessage = "Censored")
            .copy(studioDismissed = true)
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = listOf(entity),
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        assertTrue(decoded.activeJobs.single().toEntity().studioDismissed)

        val legacyJson = """
            {
              "app": "hordeslop-studio",
              "formatVersion": 2,
              "exportedAtMillis": 1000,
              "activeJobs": [
                {
                  "id": "legacy-err",
                  "requestId": "legacy-err",
                  "prompt": "legacy",
                  "status": "FAILED",
                  "dismissed": false
                }
              ]
            }
        """.trimIndent()
        val legacyDecoded = DatabaseBackupCodec.decodeJson(legacyJson)
        assertFalse(legacyDecoded.activeJobs.single().studioDismissed)
    }
}
