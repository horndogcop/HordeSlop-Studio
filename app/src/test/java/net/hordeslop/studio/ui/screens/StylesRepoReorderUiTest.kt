package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.StyleCacheManager
import net.hordeslop.studio.data.local.toBackupDto
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.StylesRepoListPolicy
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h2200dp-mdpi")
class StylesRepoReorderUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val repoA = HordeConstants.DEFAULT_STYLES_REPO_URL
    private val repoB = "https://example.com/custom-alpha/styles.json"
    private val repoC = "https://example.com/custom-beta/styles.json"

    private fun onlyStylesReposExpanded(): CollapsibleSectionsState = CollapsibleSectionsState(
        settingsAiHordeCollapsed = true,
        settingsInterfaceCollapsed = true,
        settingsCivitaiCollapsed = true,
        settingsStylesReposCollapsed = false,
        settingsStorageCollapsed = true,
        settingsDatabaseCollapsed = true,
        settingsNotificationsCollapsed = true,
        settingsLegalCollapsed = true,
    )

    private fun makeCallbacks(
        onSaveRepos: (List<String>) -> Unit,
    ): SettingsCallbacks = SettingsCallbacks(
        clearToast = {},
        saveHordeApiKey = {},
        saveApiBaseUrl = {},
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
        saveStylesRepoUrls = onSaveRepos,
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

    @Test
    fun policy_movesPromotesAndRespectsBounds() {
        val urls = listOf(repoA, repoB, repoC)

        assertEquals(listOf(repoB, repoA, repoC), StylesRepoListPolicy.moveBy(urls, 1, -1))
        assertEquals(listOf(repoA, repoC, repoB), StylesRepoListPolicy.moveBy(urls, 1, 1))
        assertEquals(listOf(repoC, repoA, repoB), StylesRepoListPolicy.promoteToPrimary(urls, 2))
        assertEquals(urls, StylesRepoListPolicy.moveBy(urls, 0, -1))
        assertEquals(urls, StylesRepoListPolicy.moveBy(urls, 2, 1))
        assertEquals(urls, StylesRepoListPolicy.move(urls, -1, 1))
        assertEquals(urls, StylesRepoListPolicy.move(urls, 1, 99))
        assertEquals(urls, StylesRepoListPolicy.move(urls, 1, 1))
        assertEquals(emptyList<String>(), StylesRepoListPolicy.moveBy(emptyList(), 0, 1))
        assertEquals(listOf(repoA), StylesRepoListPolicy.moveBy(listOf(repoA), 0, -1))
    }

    @Test
    fun multiRepo_showsPrimaryBadgeHelperTextAccessibleControlsAndReordersOnClick() {
        val savedHistory = mutableListOf<List<String>>()
        var currentSettings by mutableStateOf(
            AppSettings(stylesRepoUrls = listOf(repoA, repoB, repoC)),
        )
        val callbacks = makeCallbacks { updated ->
            savedHistory += updated
            currentSettings = currentSettings.copy(stylesRepoUrls = updated)
        }

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(2200.dp)) {
                    SettingsScreen(
                        settings = currentSettings,
                        callbacks = callbacks,
                        sections = onlyStylesReposExpanded(),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Top repository is primary", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoPrimaryBadge(0), useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoPrimaryBadge(1), useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoPrimaryBadge(2), useUnmergedTree = true).assertDoesNotExist()

        // Bounds enabled/disabled state
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveUp(0), useUnmergedTree = true).assertIsNotEnabled()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveDown(0), useUnmergedTree = true).assertIsEnabled()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveUp(1), useUnmergedTree = true).assertIsEnabled()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveDown(1), useUnmergedTree = true).assertIsEnabled()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveUp(2), useUnmergedTree = true).assertIsEnabled()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveDown(2), useUnmergedTree = true).assertIsNotEnabled()

        // Minimum 48dp touch targets on action controls (IconButton reserves 48dp layout bounds around a 40dp inner state layer)
        listOf(
            SettingsTestTags.stylesRepoMoveUp(1),
            SettingsTestTags.stylesRepoMoveDown(1),
            SettingsTestTags.stylesRepoEdit(1),
            SettingsTestTags.stylesRepoRemove(1),
        ).forEach { tag ->
            val node = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
            with(composeTestRule.density) {
                val width = node.layoutInfo.width.toDp()
                val height = node.layoutInfo.height.toDp()
                assertTrue("Expected $tag layout width >= 48.dp (tolerance 0.5.dp), was $width", width >= 47.5.dp)
                assertTrue("Expected $tag layout height >= 48.dp (tolerance 0.5.dp), was $height", height >= 47.5.dp)
            }
        }

        // URL sits above action row on narrow 360dp width
        val urlBounds = composeTestRule.onNodeWithText(repoB, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val actionsBounds = composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveUp(1), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected URL ($urlBounds) to sit above action controls ($actionsBounds) on 360dp width",
            urlBounds.bottom <= actionsBounds.top + 4f,
        )

        // Move repoB up -> promotes repoB to primary (index 0)
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveUp(1), useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(repoB, repoA, repoC), currentSettings.stylesRepoUrls)
        assertEquals(listOf(repoB, repoA, repoC), savedHistory.last())
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoPrimaryBadge(0), useUnmergedTree = true).assertIsDisplayed()

        // Remove primary (repoB) -> promotes repoA back to index 0
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoRemove(0), useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(repoA, repoC), currentSettings.stylesRepoUrls)

        // Remove repoC -> leaves single repo, hides Primary badge and move buttons
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoRemove(1), useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(repoA), currentSettings.stylesRepoUrls)
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoPrimaryBadge(0), useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveUp(0), useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTestTags.stylesRepoMoveDown(0), useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Top repository is primary", substring = true).assertDoesNotExist()
    }

    @Test
    fun backupRoundTrip_preservesCustomRepoOrder() {
        val customOrder = listOf(repoC, repoA, repoB)
        val dto = AppSettings(stylesRepoUrls = customOrder).toBackupDto(includeApiKeys = false)
        val merged = DatabaseBackupCodec.mergeSettings(dto, AppSettings())
        assertEquals(customOrder, merged.stylesRepoUrls)
    }

    @Test
    fun loadRepoStylesFromUrls_swappingPrimaryUpdatesIdsAndKeepsPreviewsOnDefaultRepo() = runBlocking {
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val officialStyles = """{ "Watercolor": { "prompt": "{p}, official###{np}" } }"""
        val customStyles = """{ "Watercolor": { "prompt": "{p}, custom###{np}" } }"""
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                val body = when (url) {
                    repoA -> officialStyles
                    repoB -> customStyles
                    else -> "{}"
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody(null))
                    .build()
            }
            .build()
        val cacheRoot = File(
            System.getProperty("java.io.tmpdir", "/tmp"),
            "issue480_repo_order_${System.nanoTime()}",
        )
        try {
            val cacheManager = StyleCacheManager(json = json, baseCacheDir = cacheRoot)
            val repo = ModelReferenceRepository(client, json)
            val expectedPreview = "https://raw.githubusercontent.com/amiantos/AI-Horde-Styles-Previews/main/watercolor.webp"
            val previews = mapOf(
                "watercolor" to listOf(expectedPreview),
            )

            // Official repo primary -> unprefixed ID gets official preview; custom secondary gets none
            val (officialPrimary, _) = repo.loadRepoStylesFromUrls(
                repoUrls = listOf(repoA, repoB),
                previewsMap = previews,
                styleCacheManager = cacheManager,
                forceRefresh = true,
            )
            val officialWhenPrimary = officialPrimary.first { it.promptTemplate.contains("official") }
            val customWhenSecondary = officialPrimary.first { it.promptTemplate.contains("custom") }
            assertEquals("Watercolor", officialWhenPrimary.id)
            assertEquals(expectedPreview, officialWhenPrimary.previewImageUrl)
            assertTrue(customWhenSecondary.id != "Watercolor")
            assertNull(customWhenSecondary.previewImageUrl)

            // Swap so custom repo is primary -> custom gets unprefixed ID (still no previews),
            // official gets prefixed ID and keeps built-in previews
            val (customPrimary, _) = repo.loadRepoStylesFromUrls(
                repoUrls = listOf(repoB, repoA),
                previewsMap = previews,
                styleCacheManager = cacheManager,
                forceRefresh = true,
            )
            val customWhenPrimary = customPrimary.first { it.promptTemplate.contains("custom") }
            val officialWhenSecondary = customPrimary.first { it.promptTemplate.contains("official") }
            assertEquals("Watercolor", customWhenPrimary.id)
            assertNull(customWhenPrimary.previewImageUrl)
            assertTrue(officialWhenSecondary.id != "Watercolor")
            assertEquals(expectedPreview, officialWhenSecondary.previewImageUrl)
        } finally {
            cacheRoot.deleteRecursively()
        }
    }
}
