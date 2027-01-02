package net.hordeslop.studio.data.local

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.BackgroundCollectorAutoMode
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.GalleryDeleteImagePreference
import net.hordeslop.studio.domain.GalleryFilterPreferences
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.GenerateButtonPlacement
import net.hordeslop.studio.domain.LauncherIconChoice
import net.hordeslop.studio.domain.ListDisplayMode
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.ModelSelectionDispatchMode
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.NavItemStyle
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.PromptExpandMode
import net.hordeslop.studio.domain.ShareMetadataPreference
import net.hordeslop.studio.domain.StorageMode
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.domain.UserModelPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsResetToDefaultsTest {

    private lateinit var app: HordecraftApp
    private lateinit var store: SettingsDataStore

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        store = app.container.settingsStore
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun resetToDefaultsResetsIncludedKeysAndPreservesCredentialsAndDeviceState() = runBlocking {
        assertFalse(
            "Robolectric should skip background startup shared-key network validation so seeded metadata cannot be overwritten",
            app.container.startupSharedKeyValidationEnabled,
        )
        // Seed credentials & device-bound state that must remain preserved
        store.setHordeApiKey("test_horde_key_123")
        store.setCivitaiApiKey("test_civitai_key_456")
        store.setUserSharedKey("shared_override_789")
        store.setPublicWorkersStatus(userId = 42L, enabled = true)
        store.setEmbeddedSharedKeyStatesJson("{\"fp1\":{\"usesCount\":7,\"removed\":true}}")
        store.setSharedKeyMetadataJson("{\"id\":\"k1\"}")
        store.setSharedKeyNoticeDismissedKey("notice_key_1")
        store.setOnboardingCompleted(true)
        store.setNotificationPromptShown(true)
        store.setAiNoticeDismissed(true)
        store.setDismissedNewsItemId("news-10")
        store.setLastNotifiedNewsItemId("news-9")
        store.setLauncherIcon(LauncherIconChoice.ROBOT_PLACEHOLDER)
        store.setStorageSafTree("content://com.example/tree/1", "Custom Folder")
        store.setAppStorageLocation("/storage/1234-5678/Android/data/net.hordeslop.studio/files", "SD Card")

        // Mutate every resettable preference away from defaults
        store.setApiBaseUrl("https://custom.example/api/v2")
        store.setNavLayout(NavLayoutMode.MENU)
        store.setNavDestinations(listOf(ActivityDestination.IMAGE_GEN, ActivityDestination.GALLERY))
        store.setNavItemStyle(NavItemStyle.TEXT_ONLY)
        store.setPromptExpandMode(PromptExpandMode.ALWAYS)
        store.setPromptExpandTipShown(true)
        store.setGenerateButtonPlacement(GenerateButtonPlacement.BOTTOM)
        store.setShowModelPreviews(false)
        store.setPinNonSdModels(true)
        store.setSkipGalleryModalToFullscreen(true)
        store.setAutoClearCompletedQueue(true)
        store.setUseSeparateActivities(true)
        store.setShowRawRequestReview(true)
        store.setStylesRepository(
            urls = listOf("https://example.com/styles.json"),
            names = mapOf("https://example.com/styles.json" to "Example styles"),
        )
        store.setPreventMediaIndexing(true)
        store.setPersistCollapsedSections(false, CollapsibleSectionsState(studioModelsCollapsed = true))
        store.setCollapsibleSections(CollapsibleSectionsState(studioModelsCollapsed = true))
        store.setStylesPickerFilter(StylesPickerFilterState(query = "anime", twoColumns = true))
        store.setModelsPickerFilter(ModelsPickerFilterState(query = "pony", filterPseudo = true))
        store.setGalleryFilter(GalleryFilterPreferences(searchQuery = "sunset", favoritesOnly = true))
        store.setNewsNotificationsEnabled(true)
        store.setGlobalRateLimitSeconds(12)
        store.setMaxConcurrentRequests(5)
        store.setGalleryColumns(4)
        store.setShowGalleryPromptOverlay(false)
        store.setListDisplayMode(ListDisplayMode.PAGED)
        store.setModelSelectionDispatchMode(ModelSelectionDispatchMode.APP_CHOSEN)
        store.upsertModelPreset("Juggernaut XL", UserModelPreset(steps = 40, cfg = 6.0f))
        store.upsertCategoryPreset(ModelBaselineKind.PONY, UserModelPreset(steps = 25, cfg = 5.5f))
        store.setGalleryPagedMode(true)
        store.setWorkersPagedMode(true)
        store.setGalleryNsfwDisplayMode(GalleryNsfwDisplayMode.HIDE)
        store.setCivitaiPreviewNsfwDisplayMode(GalleryNsfwDisplayMode.SHOW_ALL)
        store.setLockStyleSize(true)
        store.setBackgroundCollectorAutoMode(BackgroundCollectorAutoMode.YES)
        store.setBackgroundCollectorLastEnabled(true)
        store.setEmbedMetadataOnSave(false)
        store.setShareMetadataPreference(ShareMetadataPreference.ALWAYS_STRIP)
        store.setGalleryDeleteImagePreference(GalleryDeleteImagePreference.DELETE_FILE)
        store.setConfirmDeleteGalleryError(false)
        store.setCivitaiLinkPreference(CivitaiLinkOpenPreference.BROWSER)
        store.setSharedKeyEnabled(false)
        store.setSharedKeyAutoOverflow(true)

        val reset = app.container.resetSettingsToDefaults(
            includeLauncherIcon = false,
            includeStorage = false,
        )
        val defaults = AppSettings()

        // Verify reset keys match canonical defaults
        assertEquals(defaults.apiBaseUrl, reset.apiBaseUrl)
        assertEquals(defaults.navLayout, reset.navLayout)
        assertEquals(defaults.navDestinations, reset.navDestinations)
        assertEquals(defaults.navItemStyle, reset.navItemStyle)
        assertEquals(defaults.promptExpandMode, reset.promptExpandMode)
        assertEquals(defaults.promptExpandTipShown, reset.promptExpandTipShown)
        assertEquals(defaults.generateButtonPlacement, reset.generateButtonPlacement)
        assertEquals(defaults.showModelPreviews, reset.showModelPreviews)
        assertEquals(defaults.pinNonSdModels, reset.pinNonSdModels)
        assertEquals(defaults.skipGalleryModalToFullscreen, reset.skipGalleryModalToFullscreen)
        assertEquals(defaults.autoClearCompletedQueue, reset.autoClearCompletedQueue)
        assertEquals(defaults.useSeparateActivities, reset.useSeparateActivities)
        assertEquals(defaults.showRawRequestReview, reset.showRawRequestReview)
        assertEquals(defaults.stylesRepoUrls, reset.stylesRepoUrls)
        assertEquals(defaults.stylesRepoNames, reset.stylesRepoNames)
        assertEquals(defaults.preventMediaIndexing, reset.preventMediaIndexing)
        assertEquals(defaults.persistCollapsedSections, reset.persistCollapsedSections)
        assertEquals(CollapsibleSectionsState(), reset.collapsibleSections)
        assertEquals(StylesPickerFilterState(), reset.stylesPickerFilter)
        assertEquals(ModelsPickerFilterState(), reset.modelsPickerFilter)
        assertEquals(GalleryFilterPreferences(), reset.galleryFilter)
        assertFalse(reset.newsNotificationsEnabled)
        assertEquals(defaults.globalRateLimitSeconds, reset.globalRateLimitSeconds)
        assertEquals(defaults.maxConcurrentRequests, reset.maxConcurrentRequests)
        assertEquals(defaults.galleryColumns, reset.galleryColumns)
        assertEquals(defaults.showGalleryPromptOverlay, reset.showGalleryPromptOverlay)
        assertEquals(defaults.listDisplayMode, reset.listDisplayMode)
        assertEquals(defaults.modelSelectionDispatchMode, reset.modelSelectionDispatchMode)
        assertTrue(reset.modelPresets.isEmpty())
        assertTrue(reset.categoryPresets.isEmpty())
        assertFalse(reset.galleryPagedMode)
        assertFalse(reset.workersPagedMode)
        assertEquals(defaults.galleryNsfwDisplayMode, reset.galleryNsfwDisplayMode)
        assertEquals(defaults.civitaiPreviewNsfwDisplayMode, reset.civitaiPreviewNsfwDisplayMode)
        assertFalse(reset.lockStyleSize)
        assertEquals(defaults.backgroundCollectorAutoMode, reset.backgroundCollectorAutoMode)
        assertFalse(reset.backgroundCollectorLastEnabled)
        assertTrue(reset.embedMetadataOnSave)
        assertEquals(defaults.shareMetadataPreference, reset.shareMetadataPreference)
        assertEquals(defaults.galleryDeleteImagePreference, reset.galleryDeleteImagePreference)
        assertTrue(reset.confirmDeleteGalleryError)
        assertEquals(defaults.civitaiLinkPreference, reset.civitaiLinkPreference)
        assertTrue(reset.sharedKeyEnabled)
        assertFalse(reset.sharedKeyAutoOverflow)

        // Verify in-memory coordinators updated immediately
        assertEquals(CollapsibleSectionsState(), app.container.collapsibleSections.value)
        assertEquals(StylesPickerFilterState(), app.container.stylesPickerFilter.value)
        assertEquals(ModelsPickerFilterState(), app.container.modelsPickerFilter.value)
        assertEquals(GalleryFilterPreferences(), app.container.galleryFilter.value)

        // Verify preserved credentials, shared-key state, onboarding, and opt-in device settings
        assertEquals("test_horde_key_123", reset.hordeApiKey)
        assertEquals("test_civitai_key_456", reset.civitaiApiKey)
        assertEquals("shared_override_789", store.getUserSharedKey())
        assertEquals(42L, reset.publicWorkersUserId)
        assertTrue(reset.publicWorkersEnabled)
        assertEquals("{\"fp1\":{\"usesCount\":7,\"removed\":true}}", store.getEmbeddedSharedKeyStatesJson())
        assertEquals("{\"id\":\"k1\"}", reset.sharedKeyMetadataJson)
        assertEquals("notice_key_1", reset.sharedKeyNoticeDismissedKey)
        assertTrue(reset.onboardingCompleted)
        assertTrue(reset.notificationPromptShown)
        assertTrue(reset.aiNoticeDismissed)
        assertEquals("news-10", reset.dismissedNewsItemId)
        assertEquals("news-9", reset.lastNotifiedNewsItemId)
        assertEquals(LauncherIconChoice.ROBOT_PLACEHOLDER, reset.launcherIcon)
        assertEquals(StorageMode.SAF, reset.storageMode)
        assertEquals("content://com.example/tree/1", reset.safTreeUri)
        assertEquals("Custom Folder", reset.safFolderLabel)
        assertTrue(reset.keepImagesInInternalStorage)
        assertEquals("/storage/1234-5678/Android/data/net.hordeslop.studio/files", reset.appStorageVolumePath)
        assertEquals("SD Card", reset.appStorageVolumeLabel)
    }

    @Test
    fun resetToDefaultsOptionallyResetsLauncherIconAndStorage() = runBlocking {
        store.setLauncherIcon(LauncherIconChoice.ROBOT_PLACEHOLDER)
        store.setStorageSafTree("content://com.example/tree/2", "Alt Folder")
        store.setAppStorageLocation("/storage/1234-5678/Android/data/net.hordeslop.studio/files", "SD Card")

        store.resetToDefaults(
            includeLauncherIcon = true,
            includeStorage = true,
        )
        val after = store.settings.first()
        assertEquals(LauncherIconChoice.SLIME_PENCIL, after.launcherIcon)
        assertEquals(StorageMode.DOWNLOADS, after.storageMode)
        assertNull(after.safTreeUri)
        assertEquals("Downloads/HordeSlop Studio", after.safFolderLabel)
        assertFalse(after.keepImagesInInternalStorage)
        assertNull(after.appStorageVolumePath)
        assertNull(after.appStorageVolumeLabel)
    }
}
