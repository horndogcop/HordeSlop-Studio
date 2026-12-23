package net.hordeslop.studio

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.GalleryFilterPreferences
import net.hordeslop.studio.domain.GalleryFilterState
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.GalleryStatusCategory
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.ui.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppContainerPreferenceSyncTest {

    private lateinit var app: HordecraftApp

    @Before
    fun setUp(): Unit = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.settingsStore.setPersistCollapsedSections(true, CollapsibleSectionsState())
        app.container.settingsStore.setStylesPickerFilter(StylesPickerFilterState())
        app.container.settingsStore.setModelsPickerFilter(ModelsPickerFilterState())
        app.container.settingsStore.setGalleryFilter(GalleryFilterPreferences())
        app.container.settingsStore.setLockStyleSize(false)
        app.container.settingsStore.setUseSeparateActivities(true)
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        app.container.updateStylesPickerFilter { StylesPickerFilterState() }
        app.container.updateModelsPickerFilter { ModelsPickerFilterState() }
        app.container.updateGalleryFilter { GalleryFilterPreferences() }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @After
    fun tearDown(): Unit = runBlocking {
        app.container.settingsStore.setPersistCollapsedSections(true, CollapsibleSectionsState())
        app.container.settingsStore.setLockStyleSize(false)
        app.container.settingsStore.setUseSeparateActivities(true)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(20L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }

    @Test
    fun coordinator_mutationsBeforeInitialEmission_preservedAndWrittenBackToStore(): Unit = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val persisted = CopyOnWriteArrayList<StylesPickerFilterState>()
            val coordinator = StartupPreferenceSyncCoordinator(
                initialValue = StylesPickerFilterState(),
                extractFromSettings = { it.stylesPickerFilter },
                shouldRestoreFromSettings = { it.persistCollapsedSections },
                shouldPersistOnStoreResolution = { it.persistCollapsedSections },
                persistValue = { persisted += it },
                scope = scope,
            )

            // Mutate before initial DataStore emission without persisting prematurely
            val expected = StylesPickerFilterState(
                query = "cyberpunk",
                filterApi = true,
                twoColumns = true,
            )
            coordinator.update(shouldPersistImmediately = { false }) { expected }
            assertEquals(expected, coordinator.stateFlow.value)
            assertTrue(persisted.isEmpty())

            // Initial DataStore emission arrives with different stale state
            val staleDiskSettings = AppSettings(
                persistCollapsedSections = true,
                stylesPickerFilter = StylesPickerFilterState(query = "stale-disk", filterRepo = true),
            )
            coordinator.onStoreSettings(staleDiskSettings)

            assertEquals(expected, coordinator.stateFlow.value)
            awaitCondition { persisted.lastOrNull() == expected }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun coordinator_lateStoreEmissions_doNotOverwriteInFlightAdjustments(): Unit = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val gate = CompletableDeferred<Unit>()
            val persisted = CopyOnWriteArrayList<ModelsPickerFilterState>()
            val coordinator = StartupPreferenceSyncCoordinator(
                initialValue = ModelsPickerFilterState(),
                extractFromSettings = { it.modelsPickerFilter },
                persistValue = { value ->
                    gate.await()
                    persisted += value
                },
                scope = scope,
            )

            val firstEdit = ModelsPickerFilterState(query = "flux", filterPseudo = true)
            val secondEdit = ModelsPickerFilterState(query = "sdxl", filterPseudo = false, twoColumns = true)

            // In-flight user adjustments while persist is suspended behind gate
            coordinator.update { firstEdit }
            coordinator.update { secondEdit }

            // Late initial emission and late subsequent emission arrive while writes are in flight
            coordinator.onStoreSettings(
                AppSettings(modelsPickerFilter = ModelsPickerFilterState(query = "old-initial")),
            )
            coordinator.onStoreSettings(
                AppSettings(modelsPickerFilter = ModelsPickerFilterState(query = "old-subsequent")),
            )

            assertEquals(secondEdit, coordinator.stateFlow.value)

            gate.complete(Unit)
            awaitCondition { persisted.isNotEmpty() && persisted.last() == secondEdit }
            assertEquals(secondEdit, coordinator.stateFlow.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun appContainer_mutationsBeforeDelayedInitialDataStoreEmission_preservedAndPersisted(): Unit = runBlocking {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val fakeStoreFlow = MutableSharedFlow<AppSettings>(extraBufferCapacity = 8)
        val container = AppContainer(
            context = app,
            isAppInForeground = { false },
            settingsStore = SettingsDataStore(app),
            settingsSourceFlow = fakeStoreFlow,
            appScope = testScope,
        )
        try {
            val expectedSections = CollapsibleSectionsState(
                studioPromptCollapsed = true,
                settingsAiHordeCollapsed = true,
                galleryRawMetadataExpanded = true,
            )
            val expectedStyles = StylesPickerFilterState(
                query = "pre-init-style",
                filterApi = true,
                twoColumns = true,
            )
            val expectedModels = ModelsPickerFilterState(
                query = "pre-init-model",
                filterPseudo = true,
                twoColumns = true,
            )
            val expectedGallery = GalleryFilterPreferences(
                searchQuery = "pre-init-gallery",
                favoritesOnly = true,
                filterState = GalleryFilterState(
                    selectedCategories = setOf(
                        GalleryStatusCategory.ERRORS,
                        GalleryStatusCategory.COMPLETE_GENERATIONS,
                    ),
                ),
                nsfwDisplayModeKey = GalleryNsfwDisplayMode.SHOW_ALL.storageKey,
            )

            // Mutate all preference slices before DataStore has emitted its initial value
            container.updateCollapsibleSections { expectedSections }
            container.updateStylesPickerFilter { expectedStyles }
            container.updateModelsPickerFilter { expectedModels }
            container.updateGalleryFilter { expectedGallery }

            awaitCondition { fakeStoreFlow.subscriptionCount.value > 0 }
            // Emit delayed initial DataStore snapshot with completely different stored values
            fakeStoreFlow.emit(
                AppSettings(
                    persistCollapsedSections = true,
                    collapsibleSections = CollapsibleSectionsState(studioModelsCollapsed = true),
                    stylesPickerFilter = StylesPickerFilterState(query = "disk-style"),
                    modelsPickerFilter = ModelsPickerFilterState(query = "disk-model"),
                    galleryFilter = GalleryFilterPreferences(searchQuery = "disk-gallery"),
                ),
            )

            awaitCondition {
                val saved = container.settingsStore.settings.first()
                saved.collapsibleSections == expectedSections &&
                    saved.stylesPickerFilter == expectedStyles &&
                    saved.modelsPickerFilter == expectedModels &&
                    saved.galleryFilter == expectedGallery
            }

            assertEquals(expectedSections, container.collapsibleSections.value)
            assertEquals(expectedStyles, container.stylesPickerFilter.value)
            assertEquals(expectedModels, container.modelsPickerFilter.value)
            assertEquals(expectedGallery, container.galleryFilter.value)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun appContainer_persistCollapsedSectionsEnabled_immediatelyPersistsInMemoryAndSurvivesLateEmission(): Unit =
        runBlocking {
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val fakeStoreFlow = MutableSharedFlow<AppSettings>(extraBufferCapacity = 8)
            val container = AppContainer(
                context = app,
                isAppInForeground = { false },
                settingsStore = SettingsDataStore(app),
                settingsSourceFlow = fakeStoreFlow,
                appScope = testScope,
            )
            try {
                container.settingsStore.setPersistCollapsedSections(false, CollapsibleSectionsState())

                val editedSections = CollapsibleSectionsState(
                    studioModelsCollapsed = true,
                    settingsNotificationsCollapsed = true,
                    galleryRawMetadataExpanded = true,
                )
                container.updateCollapsibleSections { editedSections }
                container.setPersistCollapsedSections(true)

                // Immediately updated in memory before DataStore finishes writing
                assertTrue(container.settings.value.persistCollapsedSections)
                assertTrue(container.currentSettings.get().persistCollapsedSections)
                assertEquals(editedSections, container.collapsibleSections.value)

                awaitCondition { fakeStoreFlow.subscriptionCount.value > 0 }
                // Delayed/stale DataStore emission with persistCollapsedSections = false arrives late
                fakeStoreFlow.emit(
                    AppSettings(
                        hordeApiKey = "late-sections-marker",
                        persistCollapsedSections = false,
                        collapsibleSections = CollapsibleSectionsState(),
                    ),
                )
                awaitCondition { container.settings.value.hordeApiKey == "late-sections-marker" }

                assertTrue(container.settings.value.persistCollapsedSections)
                assertEquals(editedSections, container.collapsibleSections.value)
                awaitCondition {
                    val saved = container.settingsStore.settings.first()
                    saved.persistCollapsedSections && saved.collapsibleSections == editedSections
                }
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun appContainer_lateDataStoreEmissions_doNotOverwriteInFlightSettingsAdjustments(): Unit = runBlocking {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val fakeStoreFlow = MutableSharedFlow<AppSettings>(extraBufferCapacity = 8)
        val container = AppContainer(
            context = app,
            isAppInForeground = { false },
            settingsStore = SettingsDataStore(app),
            settingsSourceFlow = fakeStoreFlow,
            appScope = testScope,
        )
        try {
            val persistStarted = CompletableDeferred<Unit>()
            val allowPersistToFinish = CompletableDeferred<Unit>()

            // Register an in-flight settings mutation whose persist is still suspended
            container.mutateSettingsAndPersist(
                transform = {
                    it.copy(
                        lockStyleSize = true,
                        useSeparateActivities = false,
                        globalRateLimitSeconds = 11,
                        maxConcurrentRequests = 9,
                    )
                },
                persist = {
                    persistStarted.complete(Unit)
                    allowPersistToFinish.await()
                },
            )
            persistStarted.await()

            awaitCondition { fakeStoreFlow.subscriptionCount.value > 0 }
            // Late DataStore emission arrives with stale defaults while mutation is in flight
            fakeStoreFlow.emit(
                AppSettings(
                    hordeApiKey = "from-store-key",
                    lockStyleSize = false,
                    useSeparateActivities = true,
                    globalRateLimitSeconds = 3,
                    maxConcurrentRequests = 4,
                ),
            )
            awaitCondition { container.settings.value.hordeApiKey == "from-store-key" }

            val current = container.settings.value
            assertTrue(current.lockStyleSize)
            assertFalse(current.useSeparateActivities)
            assertEquals(11, current.globalRateLimitSeconds)
            assertEquals(9, current.maxConcurrentRequests)

            allowPersistToFinish.complete(Unit)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun mainViewModel_preferenceFlows_areUnifiedWithAppContainer() {
        val vm1 = MainViewModel(app)
        val vm2 = MainViewModel(app)

        assertSame(app.container.settings, vm1.settings)
        assertSame(app.container.settings, vm2.settings)
        assertSame(app.container.collapsibleSections, vm1.collapsibleSections)
        assertSame(app.container.stylesPickerFilter, vm1.stylesPickerFilter)
        assertSame(app.container.modelsPickerFilter, vm1.modelsPickerFilter)
        assertSame(app.container.galleryFilter, vm1.galleryFilter)

        vm1.setLockStyleSize(true)
        assertTrue(vm2.settings.value.lockStyleSize)
        assertTrue(app.container.currentSettings.get().lockStyleSize)

        vm1.setLockStyleSize(false)
        assertFalse(vm2.settings.value.lockStyleSize)
        assertFalse(app.container.currentSettings.get().lockStyleSize)
    }
}
