package net.hordeslop.studio.data.local

import android.content.res.XmlResourceParser
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.R
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.testing.TestRepositoryHarness
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.screens.SettingsCallbacks
import net.hordeslop.studio.ui.screens.SettingsScreen
import net.hordeslop.studio.ui.screens.SettingsTestTags
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h5500dp-mdpi")
class BackupCredentialsSecurityTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        tempDir = File(app.cacheDir, "backup_creds_security_test_${System.nanoTime()}").apply {
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private data class BackupRuleEntry(
        val section: String,
        val action: String,
        val domain: String,
        val path: String,
    )

    private fun parseBackupXml(xmlResId: Int): List<BackupRuleEntry> {
        val parser: XmlResourceParser = app.resources.getXml(xmlResId)
        val entries = mutableListOf<BackupRuleEntry>()
        val stack = ArrayDeque<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name
                    if (name == "include" || name == "exclude") {
                        val section = stack.lastOrNull().orEmpty()
                        val domain = parser.getAttributeValue(null, "domain").orEmpty()
                        val path = parser.getAttributeValue(null, "path").orEmpty()
                        entries += BackupRuleEntry(
                            section = section,
                            action = name,
                            domain = domain,
                            path = path,
                        )
                    } else {
                        stack.addLast(name)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name != "include" && parser.name != "exclude" && stack.isNotEmpty()) {
                        stack.removeLast()
                    }
                }
            }
            event = parser.next()
        }
        parser.close()
        return entries
    }

    @Test
    fun backupXmlRulesExcludeCredentialsDataStoreFromCloudAndDeviceTransfer() {
        val expectedExcludedPath = "datastore/${SettingsDataStore.CREDENTIALS_DATASTORE_NAME}.preferences_pb"

        val legacyRules = parseBackupXml(R.xml.backup_rules)
        assertTrue(
            "backup_rules.xml must keep non-secret datastore prefs included",
            legacyRules.any {
                it.section == "full-backup-content" &&
                    it.action == "include" &&
                    it.domain == "file" &&
                    it.path == "datastore"
            },
        )
        assertTrue(
            "backup_rules.xml must exclude credentials datastore file ($expectedExcludedPath)",
            legacyRules.any {
                it.section == "full-backup-content" &&
                    it.action == "exclude" &&
                    it.domain == "file" &&
                    it.path == expectedExcludedPath
            },
        )

        val api31Rules = parseBackupXml(R.xml.data_extraction_rules)
        assertTrue(
            "data_extraction_rules.xml cloud-backup must exclude $expectedExcludedPath",
            api31Rules.any {
                it.section == "cloud-backup" &&
                    it.action == "exclude" &&
                    it.domain == "file" &&
                    it.path == expectedExcludedPath
            },
        )
        assertTrue(
            "data_extraction_rules.xml device-transfer must exclude $expectedExcludedPath",
            api31Rules.any {
                it.section == "device-transfer" &&
                    it.action == "exclude" &&
                    it.domain == "file" &&
                    it.path == expectedExcludedPath
            },
        )
    }

    @Test
    fun settingsDataStoreIsolatesCredentialsAndMigratesLegacyKeys(): Unit = runBlocking {
        val store = app.container.settingsStore

        // Seed legacy keys into the auto-backed-up prefs file to simulate pre-fix state.
        store.seedLegacyCredentialsForTest(
            hordeApiKey = "legacy-horde-secret-999",
            civitaiApiKey = "legacy-civitai-secret-888",
        )

        val migrated = store.settings.first()
        assertEquals("legacy-horde-secret-999", migrated.hordeApiKey)
        assertEquals("legacy-civitai-secret-888", migrated.civitaiApiKey)

        val prefsFile = File(app.filesDir, "datastore/${SettingsDataStore.PREFS_DATASTORE_NAME}.preferences_pb")
        val credsFile = File(app.filesDir, "datastore/${SettingsDataStore.CREDENTIALS_DATASTORE_NAME}.preferences_pb")
        assertTrue("Credentials DataStore file should exist", credsFile.exists())
        assertTrue("Prefs DataStore file should exist", prefsFile.exists())

        val prefsBytes = prefsFile.readText(Charsets.ISO_8859_1)
        val credsBytes = credsFile.readText(Charsets.ISO_8859_1)
        assertFalse("Legacy horde key must be scrubbed from prefs DataStore", prefsBytes.contains("legacy-horde-secret-999"))
        assertFalse("Legacy civitai key must be scrubbed from prefs DataStore", prefsBytes.contains("legacy-civitai-secret-888"))
        assertTrue("Migrated horde key must live in credentials DataStore", credsBytes.contains("legacy-horde-secret-999"))
        assertTrue("Migrated civitai key must live in credentials DataStore", credsBytes.contains("legacy-civitai-secret-888"))

        // Subsequent updates also keep credentials isolated from prefs DataStore
        store.setHordeApiKey("fresh-horde-secret-777")
        store.setCivitaiApiKey("fresh-civitai-secret-666")
        store.setGalleryColumns(4)

        val updated = store.settings.first()
        assertEquals("fresh-horde-secret-777", updated.hordeApiKey)
        assertEquals("fresh-civitai-secret-666", updated.civitaiApiKey)
        assertEquals(4, updated.galleryColumns)

        val updatedPrefsBytes = prefsFile.readText(Charsets.ISO_8859_1)
        assertFalse(updatedPrefsBytes.contains("fresh-horde-secret-777"))
        assertFalse(updatedPrefsBytes.contains("fresh-civitai-secret-666"))
    }

    @Test
    fun exportAndImportDatabaseRespectApiKeyOptIn(): Unit = runBlocking {
        val harness = TestRepositoryHarness(app = app)
        try {
            val store = app.container.settingsStore
            store.setHordeApiKey("export-horde-secret-111")
            store.setCivitaiApiKey("export-civitai-secret-222")
            store.setGalleryColumns(5)

            // 1. Default export excludes API keys
            val safeBackupFile = File(tempDir, "backup_no_keys.json")
            val safeCounts = harness.repository.exportDatabaseToUri(Uri.fromFile(safeBackupFile))
            assertFalse(safeCounts.apiKeysIncluded)

            val safeJson = safeBackupFile.readText()
            assertFalse("Default backup must not contain horde API key", safeJson.contains("export-horde-secret-111"))
            assertFalse("Default backup must not contain civitai API key", safeJson.contains("export-civitai-secret-222"))
            assertFalse("Default backup must omit hordeApiKey field", safeJson.contains("\"hordeApiKey\""))
            assertFalse("Default backup must omit civitaiApiKey field", safeJson.contains("\"civitaiApiKey\""))

            // 2. Opt-in export includes API keys
            val keysBackupFile = File(tempDir, "backup_with_keys.json")
            val keysCounts = harness.repository.exportDatabaseToUri(
                uri = Uri.fromFile(keysBackupFile),
                includeApiKeys = true,
            )
            assertTrue(keysCounts.apiKeysIncluded)

            val keysJson = keysBackupFile.readText()
            assertTrue("Opt-in backup must include horde API key", keysJson.contains("export-horde-secret-111"))
            assertTrue("Opt-in backup must include civitai API key", keysJson.contains("export-civitai-secret-222"))

            // 3. Importing default backup preserves target device API keys
            store.setHordeApiKey("target-device-horde")
            store.setCivitaiApiKey("target-device-civitai")
            store.setGalleryColumns(2)

            val safeImportCounts = harness.repository.importDatabaseFromUri(
                uri = Uri.fromFile(safeBackupFile),
                replaceExisting = true,
            )
            assertTrue(safeImportCounts.settingsApplied)
            assertFalse(safeImportCounts.apiKeysRestored)

            val afterSafeImport = store.settings.first()
            assertEquals("target-device-horde", afterSafeImport.hordeApiKey)
            assertEquals("target-device-civitai", afterSafeImport.civitaiApiKey)
            assertEquals(5, afterSafeImport.galleryColumns)

            // 4. Importing opt-in backup restores included API keys
            val keysImportCounts = harness.repository.importDatabaseFromUri(
                uri = Uri.fromFile(keysBackupFile),
                replaceExisting = false,
            )
            assertTrue(keysImportCounts.settingsApplied)
            assertTrue(keysImportCounts.apiKeysRestored)

            val afterKeysImport = store.settings.first()
            assertEquals("export-horde-secret-111", afterKeysImport.hordeApiKey)
            assertEquals("export-civitai-secret-222", afterKeysImport.civitaiApiKey)
        } finally {
            harness.close()
        }
    }

    @Test
    fun anonymousHordeKeyIsNotWrittenEvenWhenIncludeApiKeysChecked() {
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = AppSettings(
                hordeApiKey = HordeConstants.ANONYMOUS_KEY,
                civitaiApiKey = "",
            ),
            includeApiKeys = true,
        )
        val encoded = DatabaseBackupCodec.encodeJson(bundle)
        assertFalse(encoded.contains(HordeConstants.ANONYMOUS_KEY))
        assertFalse(encoded.contains("\"hordeApiKey\""))
        assertFalse(encoded.contains("\"civitaiApiKey\""))
    }

    @Test
    fun exportDatabaseDialogDisplaysWarningDefaultsUncheckedAndRespectsChoice() {
        val launchedIncludeApiKeys = mutableListOf<Boolean>()
        val callbacks = SettingsCallbacks(
            clearToast = {},
            saveHordeApiKey = {},
            saveApiBaseUrl = {},
            setGlobalRateLimitSeconds = {},
            setNavLayout = {},
            setGenerateButtonPlacement = {},
            setGalleryColumns = {},
            setShowModelPreviews = {},
            setSkipGalleryModalToFullscreen = {},
            setShowGalleryPromptOverlay = {},
            setGalleryPagedMode = {},
            setAutoClearCompletedQueue = {},
            setUseSeparateActivities = {},
            setShowRawRequestReview = {},
            setLauncherIcon = {},
            saveCivitaiApiKey = {},
            saveStylesRepoUrls = {},
            resetStylesRepoUrls = {},
            setStorageDownloads = {},
            setStorageSafTree = { _, _ -> },
            setKeepImagesInInternalStorage = {},
            setPreventMediaIndexing = {},
            moveAllInternalImagesToExternal = {},
            exportDatabase = { _, _ -> },
            importDatabase = { _, _ -> },
            setAiNoticeDismissed = {},
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Box(
                    modifier = Modifier
                        .width(412.dp)
                        .height(1000.dp),
                ) {
                    SettingsScreen(
                        settings = AppSettings(hordeApiKey = "secret-key"),
                        callbacks = callbacks,
                        onLaunchExportPicker = { includeKeys -> launchedIncludeApiKeys += includeKeys },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Clicking Export opens warning dialog with checkbox unchecked by default
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_WARNING_BANNER).assertIsDisplayed()
        composeTestRule.onNodeWithText("unencrypted JSON", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_INCLUDE_API_KEYS_CHECKBOX).assertIsOff()

        // Confirming without checking excludes API keys
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_CONFIRM_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(false), launchedIncludeApiKeys)

        // 2. Re-opening, toggling opt-in checkbox displays explicit plaintext warning & passes true
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_INCLUDE_API_KEYS_CHECKBOX).assertIsOff()
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_INCLUDE_API_KEYS_CHECKBOX).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_INCLUDE_API_KEYS_CHECKBOX).assertIsOn()
        composeTestRule.onNodeWithText("written in plain text", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_CONFIRM_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(false, true), launchedIncludeApiKeys)

        // 3. Re-opening resets checkbox to unchecked
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_INCLUDE_API_KEYS_CHECKBOX).assertIsOff()
    }
}
