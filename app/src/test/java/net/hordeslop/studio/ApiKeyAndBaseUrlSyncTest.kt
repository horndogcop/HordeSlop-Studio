package net.hordeslop.studio

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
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
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.ui.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApiKeyAndBaseUrlSyncTest {

    private lateinit var app: HordecraftApp

    @Before
    fun setUp(): Unit = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.saveHordeApiKey(HordeConstants.ANONYMOUS_KEY)
        app.container.saveApiBaseUrl(HordeConstants.DEFAULT_API_BASE_URL)
        app.container.settingsStore.setOnboardingCompleted(false)
        app.container.syncSettingsFromStore()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @After
    fun tearDown(): Unit = runBlocking {
        app.container.saveHordeApiKey(HordeConstants.ANONYMOUS_KEY)
        app.container.saveApiBaseUrl(HordeConstants.DEFAULT_API_BASE_URL)
        app.container.settingsStore.setOnboardingCompleted(false)
        app.container.syncSettingsFromStore()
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
    fun appContainer_saveHordeApiKeyAndBaseUrl_updatesInterceptorProvidersAndAwaitsPersist(): Unit =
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
                awaitCondition { fakeStoreFlow.subscriptionCount.value > 0 }
                // Emit initial stale state so settingsStoreInitialized = true
                fakeStoreFlow.emit(
                    AppSettings(
                        hordeApiKey = "stale-initial-key",
                        apiBaseUrl = "https://stale.example.com/api/v2/",
                    ),
                )
                awaitCondition { container.currentHordeApiKey == "stale-initial-key" }

                // Save new API key & custom base URL; both in-memory interceptor providers and
                // DataStore on disk must already be updated when these suspend calls return,
                // even before fakeStoreFlow emits again.
                container.saveHordeApiKey("  fresh-user-api-key  ")
                container.saveApiBaseUrl("https://custom.horde.example/api/v2")

                assertEquals("fresh-user-api-key", container.currentHordeApiKey)
                assertEquals("https://custom.horde.example/api/v2/", container.currentHordeBaseUrl)
                assertEquals("fresh-user-api-key", container.settings.value.hordeApiKey)
                assertEquals("https://custom.horde.example/api/v2/", container.settings.value.apiBaseUrl)

                val persisted = container.settingsStore.settings.first()
                assertEquals("fresh-user-api-key", persisted.hordeApiKey)
                assertEquals("https://custom.horde.example/api/v2/", persisted.apiBaseUrl)

                // A queued stale DataStore emission arriving after persist completes must NOT
                // revert the OkHttp provider values back to the old key or URL.
                fakeStoreFlow.emit(
                    AppSettings(
                        hordeApiKey = "stale-queued-key",
                        apiBaseUrl = "https://stale-queued.example.com/api/v2/",
                        galleryColumns = 4,
                    ),
                )
                awaitCondition { container.settings.value.galleryColumns == 4 }
                assertEquals("fresh-user-api-key", container.currentHordeApiKey)
                assertEquals("https://custom.horde.example/api/v2/", container.currentHordeBaseUrl)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun appContainer_completeOnboarding_persistsKeyAndOnboardingBeforeReturning(): Unit = runBlocking {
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
            container.completeOnboarding("  onboarded-key-123  ")

            assertEquals("onboarded-key-123", container.currentHordeApiKey)
            assertTrue(container.settings.value.onboardingCompleted)

            val persisted = container.settingsStore.settings.first()
            assertEquals("onboarded-key-123", persisted.hordeApiKey)
            assertTrue(persisted.onboardingCompleted)

            awaitCondition { fakeStoreFlow.subscriptionCount.value > 0 }
            // Delayed initial emission with anonymous/incomplete onboarding must preserve completion
            fakeStoreFlow.emit(
                AppSettings(
                    hordeApiKey = HordeConstants.ANONYMOUS_KEY,
                    onboardingCompleted = false,
                    galleryColumns = 3,
                ),
            )
            awaitCondition { container.settings.value.galleryColumns == 3 }
            assertEquals("onboarded-key-123", container.currentHordeApiKey)
            assertTrue(container.settings.value.onboardingCompleted)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun appContainer_changingHordeApiKeyClearsStalePublicWorkersStatusSynchronously(): Unit = runBlocking {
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
            container.saveHordeApiKey("key-alpha")
            container.settingsStore.setPublicWorkersStatus(userId = 42L, enabled = true)
            awaitCondition { fakeStoreFlow.subscriptionCount.value > 0 }
            fakeStoreFlow.emit(
                AppSettings(
                    hordeApiKey = "key-alpha",
                    publicWorkersUserId = 42L,
                    publicWorkersEnabled = true,
                ),
            )
            awaitCondition { container.settings.value.publicWorkersEnabled }

            container.saveHordeApiKey("key-beta")
            assertEquals("key-beta", container.currentHordeApiKey)
            assertEquals(0L, container.settings.value.publicWorkersUserId)
            assertFalse(container.settings.value.publicWorkersEnabled)

            val persisted = container.settingsStore.settings.first()
            assertEquals("key-beta", persisted.hordeApiKey)
            assertEquals(0L, persisted.publicWorkersUserId)
            assertFalse(persisted.publicWorkersEnabled)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun mainViewModel_saveCredentialsAndBaseUrl_synchronouslyUpdatesContainerAndPersists(): Unit = runBlocking {
        val vm = MainViewModel(app)
        app.container.awaitInitialSettingsLoaded()

        vm.saveHordeApiKey("  vm-secret-horde-key  ")
        assertEquals("vm-secret-horde-key", app.container.currentHordeApiKey)
        awaitCondition {
            app.container.settingsStore.settings.first().hordeApiKey == "vm-secret-horde-key"
        }

        vm.saveApiBaseUrl("https://vm-custom.example.org/api/v2")
        assertEquals("https://vm-custom.example.org/api/v2/", app.container.currentHordeBaseUrl)
        awaitCondition {
            app.container.settingsStore.settings.first().apiBaseUrl == "https://vm-custom.example.org/api/v2/"
        }

        vm.completeOnboarding("  vm-onboarding-key  ")
        assertEquals("vm-onboarding-key", app.container.currentHordeApiKey)
        assertTrue(app.container.currentSettings.get().onboardingCompleted)
        awaitCondition {
            val s = app.container.settingsStore.settings.first()
            s.hordeApiKey == "vm-onboarding-key" && s.onboardingCompleted
        }
    }

    @Test
    fun appContainer_maxConcurrentAndServerUrl_dynamicallyUpdateSmartRateBudget(): Unit = runBlocking {
        app.container.saveApiBaseUrl(HordeConstants.DEFAULT_API_BASE_URL)
        app.container.setMaxConcurrentRequests(30)
        assertTrue(app.container.hordeRateLimiter.currentBudget.isOfficialServer)
        assertEquals(300L, app.container.hordeRateLimiter.currentMinIntervalMs)
        assertEquals(8, app.container.hordeRateLimiter.currentBudget.globalCapacity)

        app.container.setMaxConcurrentRequests(15)
        assertEquals(600L, app.container.hordeRateLimiter.currentMinIntervalMs)
        assertEquals(4, app.container.hordeRateLimiter.currentBudget.globalCapacity)
        assertEquals(15, app.container.settings.value.maxConcurrentRequests)

        app.container.setMaxConcurrentRequests(99) // Clamped to 30
        assertEquals(300L, app.container.hordeRateLimiter.currentMinIntervalMs)
        assertEquals(30, app.container.settings.value.maxConcurrentRequests)

        app.container.saveApiBaseUrl("https://custom.horde.test/api/v2/")
        assertFalse(app.container.hordeRateLimiter.currentBudget.isOfficialServer)
        assertEquals(50L, app.container.hordeRateLimiter.currentMinIntervalMs)

        // Reset back to default
        app.container.saveApiBaseUrl(HordeConstants.DEFAULT_API_BASE_URL)
        app.container.setMaxConcurrentRequests(30)
        assertEquals(300L, app.container.hordeRateLimiter.currentMinIntervalMs)
    }
}
