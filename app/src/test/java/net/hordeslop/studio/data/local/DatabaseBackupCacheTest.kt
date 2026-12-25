package net.hordeslop.studio.data.local

import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.AppContainer
import net.hordeslop.studio.HordecraftApp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseBackupCacheTest {

    private lateinit var app: HordecraftApp
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        tempDir = File(app.cacheDir, "db_backup_cache_unit_test_${System.nanoTime()}").apply {
            mkdirs()
        }
        cleanupTrackedFiles(app.cacheDir)
    }

    @After
    fun tearDown() {
        cleanupTrackedFiles(app.cacheDir)
        tempDir.deleteRecursively()
    }

    private fun cleanupTrackedFiles(dir: File) {
        dir.listFiles()?.forEach { file ->
            if (file.isFile &&
                (
                    file.name.startsWith(DatabaseBackupCache.BACKUP_FILE_PREFIX) ||
                        file.name.startsWith(DatabaseBackupCache.LEGACY_IMPORT_PREFIX)
                    )
            ) {
                file.delete()
            }
        }
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(20L)
        }
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }

    @Test
    fun createTempFile_usesExpectedPrefixAndSuffix() {
        val created = DatabaseBackupCache.createTempFile(tempDir)
        try {
            assertTrue(created.exists())
            assertTrue(created.name.startsWith(DatabaseBackupCache.BACKUP_FILE_PREFIX))
            assertTrue(created.name.endsWith(DatabaseBackupCache.BACKUP_FILE_SUFFIX))
        } finally {
            DatabaseBackupCache.deleteWithSidecars(created)
        }
    }

    @Test
    fun pruneBackupFiles_removesStaleFilesOlderThan24HoursAndKeepsUnrelatedFiles() {
        val now = 200_000_000_000L
        val staleTime = now - DatabaseBackupCache.MAX_AGE_MS - 1_000L
        val recentTime = now - 60_000L

        val staleBackup = File(tempDir, "hordeslop_db_backup_stale.db").apply {
            writeText("stale")
            setLastModified(staleTime)
        }
        val staleWal = File(tempDir, "hordeslop_db_backup_stale.db-wal").apply { writeText("wal") }
        val staleLegacy = File(tempDir, "hordeslop_import_legacy.db").apply {
            writeText("legacy")
            setLastModified(staleTime)
        }
        val orphanShm = File(tempDir, "hordeslop_db_backup_missing.db-shm").apply { writeText("shm") }
        val recentBackup = File(tempDir, "hordeslop_db_backup_recent.db").apply {
            writeText("recent")
            setLastModified(recentTime)
        }
        val unrelatedDb = File(tempDir, "unrelated.db").apply {
            writeText("keep")
            setLastModified(staleTime)
        }

        val pruned = DatabaseBackupCache.pruneBackupFiles(tempDir, nowMillis = now)
        assertTrue(pruned >= 3)
        assertFalse(staleBackup.exists())
        assertFalse(staleWal.exists())
        assertFalse(staleLegacy.exists())
        assertFalse(orphanShm.exists())
        assertTrue(recentBackup.exists())
        assertTrue(unrelatedDb.exists())
    }

    @Test
    fun pruneBackupFiles_capsRetainedSnapshotsAtMaxTwo() {
        val now = 200_000_000_000L
        val oldest = File(tempDir, "hordeslop_db_backup_1.db").apply {
            writeText("1")
            setLastModified(now - 30_000L)
        }
        val middle = File(tempDir, "hordeslop_db_backup_2.db").apply {
            writeText("2")
            setLastModified(now - 20_000L)
        }
        val newest = File(tempDir, "hordeslop_db_backup_3.db").apply {
            writeText("3")
            setLastModified(now - 10_000L)
        }
        val latest = File(tempDir, "hordeslop_db_backup_4.db").apply {
            writeText("4")
            setLastModified(now - 5_000L)
        }
        val oldestJournal = File(tempDir, "hordeslop_db_backup_1.db-journal").apply {
            writeText("j")
        }

        DatabaseBackupCache.pruneBackupFiles(tempDir, nowMillis = now)

        assertFalse(oldest.exists())
        assertFalse(oldestJournal.exists())
        assertFalse(middle.exists())
        assertTrue(newest.exists())
        assertTrue(latest.exists())
    }

    @Test
    fun appContainerStartup_prunesStaleAndExcessRollbackSnapshotsInCacheDir() = runBlocking {
        val now = System.currentTimeMillis()
        val stale = File(app.cacheDir, "hordeslop_db_backup_old.db").apply {
            writeText("old")
            setLastModified(now - DatabaseBackupCache.MAX_AGE_MS - 5_000L)
        }
        val excess1 = File(app.cacheDir, "hordeslop_db_backup_a.db").apply {
            writeText("a")
            setLastModified(now - 30_000L)
        }
        val recent1 = File(app.cacheDir, "hordeslop_db_backup_b.db").apply {
            writeText("b")
            setLastModified(now - 10_000L)
        }
        val recent2 = File(app.cacheDir, "hordeslop_db_backup_c.db").apply {
            writeText("c")
            setLastModified(now - 5_000L)
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            AppContainer(
                context = app,
                isAppInForeground = { false },
                settingsStore = SettingsDataStore(app),
                settingsSourceFlow = MutableSharedFlow(),
                appScope = scope,
            )

            awaitCondition { !stale.exists() && !excess1.exists() }
            assertTrue(recent1.exists())
            assertTrue(recent2.exists())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun importDatabaseFromUri_prunesStaleSnapshotsAndCleansTempFileOnFailure() = runBlocking {
        val now = System.currentTimeMillis()
        val staleBeforeImport = File(app.cacheDir, "hordeslop_db_backup_stale_before_import.db").apply {
            writeText("stale")
            setLastModified(now - DatabaseBackupCache.MAX_AGE_MS - 5_000L)
        }

        // Write invalid payload with SQLite magic header so import enters SQLite path and fails
        val badSqliteFile = File(tempDir, "corrupt_input.db").apply {
            writeBytes("SQLite format 3\u0000not_a_real_sqlite_file".toByteArray(Charsets.UTF_8))
        }

        val beforeCount = app.cacheDir.listFiles()?.count {
            it.name.startsWith(DatabaseBackupCache.BACKUP_FILE_PREFIX)
        } ?: 0
        assertEquals(1, beforeCount)

        var caughtSqlite: SQLiteException? = null
        try {
            app.container.repository.importDatabaseFromUri(
                uri = Uri.fromFile(badSqliteFile),
                replaceExisting = false,
            )
        } catch (e: SQLiteException) {
            caughtSqlite = e
        }
        assertTrue("Expected SQLiteException for corrupt SQLite import", caughtSqlite != null)
        assertFalse("Pre-existing stale snapshot must be pruned before import", staleBeforeImport.exists())

        val remainingTempBackups = app.cacheDir.listFiles()?.filter {
            it.name.startsWith(DatabaseBackupCache.BACKUP_FILE_PREFIX)
        }.orEmpty()
        assertTrue(
            "Transient SQLite working copies must be cleaned up on failure, found: $remainingTempBackups",
            remainingTempBackups.isEmpty(),
        )
    }
}
