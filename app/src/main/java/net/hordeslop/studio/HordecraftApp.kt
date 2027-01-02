package net.hordeslop.studio

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.Closeable
import java.io.File
import java.util.WeakHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCache
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.ConditionalHordeStylesService
import net.hordeslop.studio.data.remote.HordeApiService
import net.hordeslop.studio.data.remote.HordeModelStatusService
import net.hordeslop.studio.data.remote.HordeRateLimiterInterceptor
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.data.remote.NewsRepository
import net.hordeslop.studio.data.remote.SharedKeyManager
import net.hordeslop.studio.data.repository.HordecraftRepository
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.BackgroundCollectorPolicy
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.ConcurrentRequestPolicy
import net.hordeslop.studio.domain.EmbeddedSharedKeyLimits
import net.hordeslop.studio.domain.GalleryFilterPreferences
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.LauncherIconChoice
import net.hordeslop.studio.domain.LauncherIconManager
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.service.ForegroundServiceStarter
import net.hordeslop.studio.domain.runCatchingCancellable
import net.hordeslop.studio.service.NewsCheckWorker
import net.hordeslop.studio.service.NotificationChannels
import net.hordeslop.studio.service.OutsideCollectorService
import net.hordeslop.studio.ui.StudioUiState
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

private fun isRunningUnderRobolectric(): Boolean =
    "robolectric".equals(Build.FINGERPRINT, ignoreCase = true)

class AppContainer(
    private val context: Application,
    private val isAppInForeground: () -> Boolean = {
        ForegroundServiceStarter.isAppInForeground(context)
    },
    val settingsStore: SettingsDataStore = SettingsDataStore(context),
    settingsSourceFlow: Flow<AppSettings> = settingsStore.settings,
    private val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val enableStartupSharedKeyValidation: Boolean = !isRunningUnderRobolectric(),
) : Closeable {
    private data class PendingSettingsMutation(
        val transform: (AppSettings) -> AppSettings,
        var persistCompleted: Boolean = false,
        var persistedBeforeFirstEmission: Boolean = false,
        var emissionsSeenAfterPersist: Int = 0,
    )

    inner class CurrentSettingsRef {
        fun get(): AppSettings = _settings.value

        fun set(value: AppSettings) {
            synchronized(settingsSyncLock) {
                _settings.value = value
                currentBaseUrl.set(value.apiBaseUrl)
                currentApiKey.set(value.hordeApiKey)
            }
        }
    }

    val json = HordeJson.app

    private val closed = AtomicBoolean(false)
    private val trackedScopesLock = Any()
    private val trackedScopes = WeakHashMap<CoroutineScope, Unit>()

    val database = HordecraftDatabase.build(context)
    val storageManager = WebpStorageManager(context)

    private val currentBaseUrl = AtomicReference(HordeConstants.DEFAULT_API_BASE_URL)
    private val currentApiKey = AtomicReference(HordeConstants.ANONYMOUS_KEY)
    private val activeImageJobsCount = AtomicInteger(0)
    internal val currentHordeApiKey: String
        get() = currentApiKey.get()
    internal val currentHordeBaseUrl: String
        get() = currentBaseUrl.get()
    internal val currentHordeRateLimitSeconds: Int
        get() = currentSettings.get().globalRateLimitSeconds

    private val initialSettingsLoaded = CompletableDeferred<Unit>()
    private val _initialSettingsReady = MutableStateFlow(false)
    val initialSettingsReady: StateFlow<Boolean> = _initialSettingsReady.asStateFlow()
    private val settingsSyncLock = Any()
    private val settingsWriteMutex = Mutex()
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    val currentSettings = CurrentSettingsRef()

    private var settingsStoreInitialized: Boolean = false
    private var persistCollapsedSectionsOverridden: Boolean = false
    private var nextSettingsMutationId: Long = 0L
    private val pendingSettingsMutations = LinkedHashMap<Long, PendingSettingsMutation>()

    val backgroundCollectorEnabled = MutableStateFlow(false)
    @Volatile
    private var collectorStartupResolved: Boolean = false
    @Volatile
    private var collectorMutatedBeforeInit: Boolean = false
    private var lastSyncedNewsNotificationsEnabled: Boolean? = null

    private val sectionsCoordinator = StartupPreferenceSyncCoordinator(
        initialValue = CollapsibleSectionsState(),
        extractFromSettings = { it.collapsibleSections },
        shouldRestoreFromSettings = { it.persistCollapsedSections },
        shouldPersistOnStoreResolution = { it.persistCollapsedSections },
        persistValue = { settingsStore.setCollapsibleSections(it) },
        scope = appScope,
    )

    private val stylesPickerCoordinator = StartupPreferenceSyncCoordinator(
        initialValue = StylesPickerFilterState(),
        extractFromSettings = { it.stylesPickerFilter },
        persistValue = { settingsStore.setStylesPickerFilter(it) },
        scope = appScope,
    )

    private val modelsPickerCoordinator = StartupPreferenceSyncCoordinator(
        initialValue = ModelsPickerFilterState(),
        extractFromSettings = { it.modelsPickerFilter },
        persistValue = { settingsStore.setModelsPickerFilter(it) },
        scope = appScope,
    )

    private val galleryFilterCoordinator = StartupPreferenceSyncCoordinator(
        initialValue = GalleryFilterPreferences(),
        extractFromSettings = { it.galleryFilter },
        persistValue = { settingsStore.setGalleryFilter(it) },
        scope = appScope,
    )

    val collapsibleSections: StateFlow<CollapsibleSectionsState> = sectionsCoordinator.stateFlow
    val stylesPickerFilter: StateFlow<StylesPickerFilterState> = stylesPickerCoordinator.stateFlow
    val modelsPickerFilter: StateFlow<ModelsPickerFilterState> = modelsPickerCoordinator.stateFlow
    val galleryFilter: StateFlow<GalleryFilterPreferences> = galleryFilterCoordinator.stateFlow

    fun updateCollapsibleSections(
        transform: (CollapsibleSectionsState) -> CollapsibleSectionsState,
    ): CollapsibleSectionsState = sectionsCoordinator.update(
        shouldPersistImmediately = {
            synchronized(settingsSyncLock) {
                (settingsStoreInitialized || persistCollapsedSectionsOverridden) &&
                    _settings.value.persistCollapsedSections
            }
        },
        transform = transform,
    )

    fun updateStylesPickerFilter(
        transform: (StylesPickerFilterState) -> StylesPickerFilterState,
    ): StylesPickerFilterState = stylesPickerCoordinator.update(transform = transform)

    fun updateModelsPickerFilter(
        transform: (ModelsPickerFilterState) -> ModelsPickerFilterState,
    ): ModelsPickerFilterState = modelsPickerCoordinator.update(transform = transform)

    fun updateGalleryFilter(
        transform: (GalleryFilterPreferences) -> GalleryFilterPreferences,
    ): GalleryFilterPreferences = galleryFilterCoordinator.update(transform = transform)

    suspend fun awaitInitialSettingsLoaded() {
        initialSettingsLoaded.await()
    }

    suspend fun syncSettingsFromStore() {
        onStoreSettingsEmission(settingsStore.settings.first())
    }

    private fun launchSettingsMutation(
        transform: (AppSettings) -> AppSettings,
        persist: suspend (AppSettings) -> Unit,
    ): Pair<AppSettings, CompletableDeferred<Unit>> {
        val mutationId: Long
        val updated: AppSettings
        val done = CompletableDeferred<Unit>()
        synchronized(settingsSyncLock) {
            mutationId = ++nextSettingsMutationId
            pendingSettingsMutations[mutationId] = PendingSettingsMutation(transform = transform)
            updated = _settings.updateAndGet(transform)
            currentBaseUrl.set(updated.apiBaseUrl)
            currentApiKey.set(updated.hordeApiKey)
        }
        appScope.launch {
            settingsWriteMutex.withLock {
                try {
                    persist(updated)
                    synchronized(settingsSyncLock) {
                        val entry = pendingSettingsMutations[mutationId]
                        if (entry != null) {
                            entry.persistCompleted = true
                            if (!settingsStoreInitialized) {
                                entry.persistedBeforeFirstEmission = true
                            }
                        }
                    }
                    done.complete(Unit)
                } catch (t: Throwable) {
                    synchronized(settingsSyncLock) {
                        pendingSettingsMutations.remove(mutationId)
                    }
                    if (t is CancellationException) {
                        done.cancel(t)
                        throw t
                    }
                    done.completeExceptionally(t)
                }
            }
        }
        return updated to done
    }

    fun mutateSettingsAndPersist(
        transform: (AppSettings) -> AppSettings,
        persist: suspend (AppSettings) -> Unit,
    ): AppSettings = launchSettingsMutation(transform, persist).first

    suspend fun mutateSettingsAndPersistAndAwait(
        transform: (AppSettings) -> AppSettings,
        persist: suspend (AppSettings) -> Unit,
    ): AppSettings {
        val (_, done) = launchSettingsMutation(transform, persist)
        done.await()
        return _settings.value
    }

    suspend fun saveHordeApiKey(key: String): AppSettings {
        val clean = key.trim().ifEmpty { HordeConstants.ANONYMOUS_KEY }
        val keyChanged = currentApiKey.get() != clean
        return mutateSettingsAndPersistAndAwait(
            transform = { prev ->
                if (prev.hordeApiKey != clean) {
                    prev.copy(
                        hordeApiKey = clean,
                        publicWorkersUserId = 0L,
                        publicWorkersEnabled = false,
                    )
                } else {
                    prev.copy(hordeApiKey = clean)
                }
            },
            persist = { settingsStore.setHordeApiKey(clean) },
        ).also {
            if (keyChanged) {
                hordeRateLimiter.invalidateCacheCategory("user")
                hordeRateLimiter.invalidateCacheCategory("users")
                hordeRateLimiter.invalidateCacheCategory("sharedkeys")
                hordeRateLimiter.invalidateCacheCategory("workers")
            }
        }
    }

    suspend fun saveCivitaiApiKey(key: String): AppSettings {
        val clean = key.trim()
        return mutateSettingsAndPersistAndAwait(
            transform = { it.copy(civitaiApiKey = clean) },
            persist = { settingsStore.setCivitaiApiKey(clean) },
        )
    }

    suspend fun saveApiBaseUrl(url: String): AppSettings {
        val normalized = HordeConstants.normalizeBaseUrl(url)
        val urlChanged = currentBaseUrl.get() != normalized
        return mutateSettingsAndPersistAndAwait(
            transform = { it.copy(apiBaseUrl = normalized) },
            persist = { settingsStore.setApiBaseUrl(normalized) },
        ).also {
            if (urlChanged) {
                hordeRateLimiter.clearCache()
            }
        }
    }

    suspend fun completeOnboarding(keyInput: String): AppSettings {
        val clean = keyInput.trim().ifEmpty { HordeConstants.ANONYMOUS_KEY }
        val keyChanged = currentApiKey.get() != clean
        return mutateSettingsAndPersistAndAwait(
            transform = { prev ->
                if (prev.hordeApiKey != clean) {
                    prev.copy(
                        hordeApiKey = clean,
                        onboardingCompleted = true,
                        publicWorkersUserId = 0L,
                        publicWorkersEnabled = false,
                    )
                } else {
                    prev.copy(
                        hordeApiKey = clean,
                        onboardingCompleted = true,
                    )
                }
            },
            persist = { settingsStore.completeOnboarding(clean) },
        ).also {
            if (keyChanged) {
                hordeRateLimiter.invalidateCacheCategory("user")
                hordeRateLimiter.invalidateCacheCategory("users")
                hordeRateLimiter.invalidateCacheCategory("sharedkeys")
                hordeRateLimiter.invalidateCacheCategory("workers")
            }
        }
    }

    fun setNotificationPromptShown(shown: Boolean) {
        mutateSettingsAndPersist(
            transform = { it.copy(notificationPromptShown = shown) },
            persist = { settingsStore.setNotificationPromptShown(shown) },
        )
    }

    fun setDismissedNewsItemId(itemId: String) {
        val clean = itemId.trim()
        mutateSettingsAndPersist(
            transform = { it.copy(dismissedNewsItemId = clean) },
            persist = { settingsStore.setDismissedNewsItemId(clean) },
        )
    }

    suspend fun setLastNotifiedNewsItemIdAwait(itemId: String): AppSettings {
        val clean = itemId.trim()
        return mutateSettingsAndPersistAndAwait(
            transform = { it.copy(lastNotifiedNewsItemId = clean) },
            persist = { settingsStore.setLastNotifiedNewsItemId(clean) },
        )
    }

    fun setNewsNotificationsEnabled(enabled: Boolean) {
        if (!enabled) {
            synchronized(settingsSyncLock) {
                lastSyncedNewsNotificationsEnabled = false
            }
            mutateSettingsAndPersist(
                transform = { it.copy(newsNotificationsEnabled = false) },
                persist = { settingsStore.setNewsNotificationsEnabled(false) },
            )
            NewsCheckWorker.cancel(context)
            return
        }

        val cachedLatestId = newsRepository.uiState.value.latestItem?.id?.trim()?.takeIf { it.isNotEmpty() }
        synchronized(settingsSyncLock) {
            lastSyncedNewsNotificationsEnabled = true
        }
        if (cachedLatestId != null) {
            mutateSettingsAndPersist(
                transform = {
                    it.copy(
                        newsNotificationsEnabled = true,
                        lastNotifiedNewsItemId = cachedLatestId,
                    )
                },
                persist = {
                    settingsStore.setLastNotifiedNewsItemId(cachedLatestId)
                    settingsStore.setNewsNotificationsEnabled(true)
                },
            )
            NewsCheckWorker.schedule(context)
        } else {
            mutateSettingsAndPersist(
                transform = { it.copy(newsNotificationsEnabled = true) },
                persist = { settingsStore.setNewsNotificationsEnabled(true) },
            )
            appScope.launch {
                val fetchedLatestId = runCatchingCancellable {
                    newsRepository.fetchMergedNews(force = false).items.firstOrNull()?.id?.trim()
                }.getOrNull()?.takeIf { it.isNotEmpty() }
                if (!_settings.value.newsNotificationsEnabled) return@launch
                if (fetchedLatestId != null && _settings.value.lastNotifiedNewsItemId.isBlank()) {
                    setLastNotifiedNewsItemIdAwait(fetchedLatestId)
                }
                if (_settings.value.newsNotificationsEnabled) {
                    NewsCheckWorker.schedule(context)
                }
            }
        }
    }

    suspend fun saveStylesRepoUrls(urls: List<String>): AppSettings {
        val clean = urls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return mutateSettingsAndPersistAndAwait(
            transform = { current ->
                current.copy(
                    stylesRepoUrls = clean,
                    stylesRepoNames = net.hordeslop.studio.data.remote.StylesRepositoryNames.pruneNames(
                        current.stylesRepoNames,
                        clean,
                    ),
                )
            },
            persist = { settingsStore.setStylesRepoUrls(clean) },
        )
    }

    /**
     * Atomically replaces or adds one repository and its optional display alias.
     * URL normalization changes only how aliases are associated; the saved URL list remains intact.
     */
    suspend fun saveStylesRepository(
        name: String,
        url: String,
        originalUrl: String?,
    ): AppSettings {
        val trimmedUrl = url.trim()
        val canonicalUrl = net.hordeslop.studio.data.remote.ModelReferenceRepository.normalizeStylesRepoUrl(trimmedUrl)
        if (canonicalUrl.isBlank()) return _settings.value
        val originalCanonical = originalUrl
            ?.let { net.hordeslop.studio.data.remote.ModelReferenceRepository.normalizeStylesRepoUrl(it) }
            .orEmpty()
        val explicitName = name.trim()
        val clearedUrls = mutableSetOf<String>()
        return mutateSettingsAndPersistAndAwait(
            transform = { current ->
                val updatedUrls = current.stylesRepoUrls.toMutableList()
                val updatedNames = current.stylesRepoNames.toMutableMap()
                val targetIndex = if (originalUrl != null) {
                    updatedUrls.indexOfFirst {
                        net.hordeslop.studio.data.remote.ModelReferenceRepository.normalizeStylesRepoUrl(it)
                            .equals(originalCanonical, ignoreCase = true)
                    }
                } else {
                    -1
                }
                if (originalUrl != null && targetIndex < 0) {
                    current
                } else {
                    if (originalUrl != null) {
                        updatedUrls[targetIndex] = trimmedUrl
                        val stillContainsOriginal = updatedUrls.any {
                            net.hordeslop.studio.data.remote.ModelReferenceRepository.normalizeStylesRepoUrl(it)
                                .equals(originalCanonical, ignoreCase = true)
                        }
                        if (!stillContainsOriginal) {
                            clearedUrls += originalCanonical
                            updatedNames.keys.removeAll { it.equals(originalCanonical, ignoreCase = true) }
                        }
                    } else {
                        updatedUrls += trimmedUrl
                    }
                    val normalizedUrls = net.hordeslop.studio.domain.SettingsPolicy.normalizeStylesRepoUrls(updatedUrls)
                    updatedNames.keys.removeAll { it.equals(canonicalUrl, ignoreCase = true) }
                    if (explicitName.isNotEmpty()) {
                        updatedNames[canonicalUrl] = explicitName
                    } else {
                        clearedUrls += canonicalUrl
                    }
                    current.copy(
                        stylesRepoUrls = normalizedUrls,
                        stylesRepoNames = net.hordeslop.studio.data.remote.StylesRepositoryNames.pruneNames(
                            updatedNames,
                            normalizedUrls,
                        ),
                    )
                }
            },
            persist = { updated ->
                settingsStore.setStylesRepository(
                    urls = updated.stylesRepoUrls,
                    names = updated.stylesRepoNames,
                    clearedUrls = clearedUrls.toSet(),
                )
            },
        )
    }

    suspend fun resetStylesRepoUrls(): AppSettings =
        mutateSettingsAndPersistAndAwait(
            transform = { it.copy(
                stylesRepoUrls = listOf(HordeConstants.DEFAULT_STYLES_REPO_URL),
                stylesRepoNames = emptyMap(),
            ) },
            persist = { settingsStore.resetStylesRepoUrls() },
        )

    suspend fun resetSettingsToDefaults(
        includeLauncherIcon: Boolean = false,
        includeStorage: Boolean = false,
    ): AppSettings {
        val previousBaseUrl = currentBaseUrl.get()
        settingsWriteMutex.withLock {
            settingsStore.resetToDefaults(
                includeLauncherIcon = includeLauncherIcon,
                includeStorage = includeStorage,
            )
            val fresh = settingsStore.settings.first()
            synchronized(settingsSyncLock) {
                settingsStoreInitialized = true
                persistCollapsedSectionsOverridden = false
                pendingSettingsMutations.clear()
                _settings.value = fresh
                currentBaseUrl.set(fresh.apiBaseUrl)
                currentApiKey.set(fresh.hordeApiKey)
                lastSyncedNewsNotificationsEnabled = fresh.newsNotificationsEnabled
            }
            sectionsCoordinator.resetInMemory(CollapsibleSectionsState())
            stylesPickerCoordinator.resetInMemory(StylesPickerFilterState())
            modelsPickerCoordinator.resetInMemory(ModelsPickerFilterState())
            galleryFilterCoordinator.resetInMemory(GalleryFilterPreferences())
            if (previousBaseUrl != fresh.apiBaseUrl) {
                hordeRateLimiter.clearCache()
            }
            NewsCheckWorker.cancel(context)
            storageManager.syncNoMediaFiles(fresh)
            if (includeLauncherIcon) {
                LauncherIconManager.applyLauncherIcon(context, LauncherIconChoice.SLIME_PENCIL)
            }
            sharedKeyManager.onSettingsChanged(fresh)
            return fresh
        }
    }

    fun setPersistCollapsedSections(enabled: Boolean) {
        synchronized(settingsSyncLock) {
            persistCollapsedSectionsOverridden = true
        }
        mutateSettingsAndPersist(
            transform = { it.copy(persistCollapsedSections = enabled) },
            persist = {
                val snapshot = sectionsCoordinator.stateFlow.value
                settingsStore.setPersistCollapsedSections(
                    enabled = enabled,
                    currentInMemoryState = snapshot,
                )
            },
        )
    }

    fun setUseSeparateActivities(enabled: Boolean) {
        mutateSettingsAndPersist(
            transform = { it.copy(useSeparateActivities = enabled) },
            persist = { settingsStore.setUseSeparateActivities(enabled) },
        )
    }

    fun setLockStyleSize(enabled: Boolean) {
        mutateSettingsAndPersist(
            transform = { it.copy(lockStyleSize = enabled) },
            persist = { settingsStore.setLockStyleSize(enabled) },
        )
    }

    fun setGlobalRateLimitSeconds(seconds: Int): Int {
        val clamped = seconds.coerceIn(1, 30)
        mutateSettingsAndPersist(
            transform = { it.copy(globalRateLimitSeconds = clamped) },
            persist = { settingsStore.setGlobalRateLimitSeconds(clamped) },
        )
        return clamped
    }

    fun setMaxConcurrentRequests(maxRequests: Int): Int {
        val clamped = ConcurrentRequestPolicy.clampLimit(maxRequests)
        mutateSettingsAndPersist(
            transform = { it.copy(maxConcurrentRequests = clamped) },
            persist = { settingsStore.setMaxConcurrentRequests(clamped) },
        )
        return clamped
    }

    fun setBackgroundCollectorEnabled(enabled: Boolean) {
        synchronized(settingsSyncLock) {
            if (!collectorStartupResolved) {
                collectorMutatedBeforeInit = true
            }
            backgroundCollectorEnabled.value = enabled
        }
        mutateSettingsAndPersist(
            transform = { it.copy(backgroundCollectorLastEnabled = enabled) },
            persist = { settingsStore.setBackgroundCollectorLastEnabled(enabled) },
        )
    }

    private fun onStoreSettingsEmission(storeSettings: AppSettings) {
        val merged: AppSettings
        val shouldStartCollector: Boolean
        val newsScheduleToSync: Boolean?
        synchronized(settingsSyncLock) {
            settingsStoreInitialized = true
            var acc = storeSettings
            val iterator = pendingSettingsMutations.entries.iterator()
            while (iterator.hasNext()) {
                val (_, entry) = iterator.next()
                acc = entry.transform(acc)
                if (entry.persistCompleted) {
                    entry.emissionsSeenAfterPersist++
                    if (entry.persistedBeforeFirstEmission || entry.emissionsSeenAfterPersist >= 2) {
                        iterator.remove()
                    }
                }
            }
            merged = acc
            _settings.value = merged
            currentBaseUrl.set(merged.apiBaseUrl)
            currentApiKey.set(merged.hordeApiKey)
            if (!collectorStartupResolved) {
                collectorStartupResolved = true
                if (!collectorMutatedBeforeInit) {
                    val shouldStart = BackgroundCollectorPolicy.resolveStartupEnabled(
                        autoMode = merged.backgroundCollectorAutoMode,
                        lastEnabled = merged.backgroundCollectorLastEnabled,
                    )
                    backgroundCollectorEnabled.value = shouldStart
                    shouldStartCollector = shouldStart && isAppInForeground()
                } else {
                    shouldStartCollector = false
                }
            } else {
                shouldStartCollector = false
            }
            newsScheduleToSync = if (lastSyncedNewsNotificationsEnabled != merged.newsNotificationsEnabled) {
                lastSyncedNewsNotificationsEnabled = merged.newsNotificationsEnabled
                merged.newsNotificationsEnabled
            } else {
                null
            }
        }
        initialSettingsLoaded.complete(Unit)
        sectionsCoordinator.onStoreSettings(merged)
        stylesPickerCoordinator.onStoreSettings(merged)
        modelsPickerCoordinator.onStoreSettings(merged)
        galleryFilterCoordinator.onStoreSettings(merged)
        if (shouldStartCollector) {
            OutsideCollectorService.start(context, requireForeground = true)
        }
        if (newsScheduleToSync != null) {
            NewsCheckWorker.syncSchedule(context, newsScheduleToSync)
        }
        appScope.launch {
            sharedKeyManager.onSettingsChanged(merged)
            _initialSettingsReady.value = true
        }
    }

    internal val startupSharedKeyValidationEnabled: Boolean
        get() = enableStartupSharedKeyValidation

    fun retryStartupSharedKeyCheckIfNeeded() {
        if (!enableStartupSharedKeyValidation) return
        appScope.launch {
            runCatchingCancellable {
                sharedKeyManager.retryPendingEmbeddedPromptIfNeeded()
            }
        }
    }

    val hordeRateLimiter: HordeRateLimiterInterceptor = HordeRateLimiterInterceptor(
        baseUrlProvider = { currentBaseUrl.get() },
        apiKeyProvider = { currentApiKey.get() },
        maxConcurrentProvider = { currentSettings.get().maxConcurrentRequests },
        activeImageJobsProvider = { activeImageJobsCount.get() },
    )

    private val hordeOkHttp = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .addInterceptor(hordeRateLimiter)
        .build()

    val rawOkHttp = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json".toMediaType()

    private val hordeRetrofit = Retrofit.Builder()
        .baseUrl(HordeConstants.DEFAULT_API_BASE_URL)
        .client(hordeOkHttp)
        .addConverterFactory(json.asConverterFactory(jsonMediaType))
        .build()

    private val civitaiRetrofit = Retrofit.Builder()
        .baseUrl("https://civitai.com/")
        .client(rawOkHttp)
        .addConverterFactory(json.asConverterFactory(jsonMediaType))
        .build()

    val hordeApi: HordeApiService = hordeRetrofit.create(HordeApiService::class.java)
    val conditionalStylesApi: ConditionalHordeStylesService =
        hordeRetrofit.create(ConditionalHordeStylesService::class.java)
    val modelStatusService: HordeModelStatusService =
        hordeRetrofit.create(HordeModelStatusService::class.java)
    val civitaiApi: CivitaiApiService = civitaiRetrofit.create(CivitaiApiService::class.java)
    val styleCacheManager = net.hordeslop.studio.data.local.StyleCacheManager(context, json)
    val modelCacheManager = net.hordeslop.studio.data.local.ModelCacheManager(context, json)
    val modelReferenceRepo = ModelReferenceRepository(
        rawOkHttpClient = rawOkHttp,
        json = json,
        modelCacheManager = modelCacheManager,
    )
    val sharedKeyManager = SharedKeyManager(
        settingsStore = settingsStore,
        hordeApi = hordeApi,
        json = json,
        embeddedKeyProvider = {
            BuildConfig.EMBEDDED_SHARED_API_KEY.trim().takeIf { it.isNotEmpty() }
        },
        embeddedLimits = EmbeddedSharedKeyLimits(
            maxConcurrent = BuildConfig.EMBEDDED_SHARED_KEY_MAX_CONCURRENT,
            maxUses = BuildConfig.EMBEDDED_SHARED_KEY_MAX_USES,
        ),
        onInvalidateCacheCategory = { category -> hordeRateLimiter.invalidateCacheCategory(category) },
    )
    val newsRepository = NewsRepository(
        hordeApi = hordeApi,
        rawOkHttpClient = rawOkHttp,
        json = json,
    )
    val sharedStudioState = MutableStateFlow(StudioUiState())
    val pendingGallerySearchQuery = MutableStateFlow<String?>(null)
    val pendingOpenNewsModal = MutableStateFlow(false)
    val singleActivityDestination = MutableStateFlow(ActivityDestination.MAIN)
    val singleActivityHistory = MutableStateFlow(listOf(ActivityDestination.MAIN))

    fun pushSingleActivityDestination(destination: ActivityDestination) {
        val current = singleActivityDestination.value
        if (current != destination) {
            val history = singleActivityHistory.value.toMutableList()
            val existingIndex = history.lastIndexOf(destination)
            if (existingIndex >= 0) {
                while (history.size > existingIndex + 1) {
                    history.removeAt(history.lastIndex)
                }
            } else {
                history.add(destination)
            }
            singleActivityHistory.value = history
            singleActivityDestination.value = destination
            if (sharedStudioState.value.workerInspectionFromModal) {
                sharedStudioState.value = sharedStudioState.value.copy(
                    selectedInspectionWorker = null,
                    workerInspectionFromModal = false,
                )
            }
        }
    }

    fun popSingleActivityDestination(): ActivityDestination? {
        val history = singleActivityHistory.value.toMutableList()
        if (history.size > 1) {
            history.removeAt(history.lastIndex)
            val prior = history.last()
            singleActivityHistory.value = history
            singleActivityDestination.value = prior
            return prior
        }
        return null
    }
    @Volatile
    var catalogsLoadedOnce: Boolean = false

    val repository = HordecraftRepository(
        context = context,
        database = database,
        settingsStore = settingsStore,
        promptHistoryDao = database.promptHistoryDao(),
        modelDefaultsDao = database.modelDefaultsDao(),
        savedImageDao = database.savedImageDao(),
        activeJobDao = database.activeJobDao(),
        hordeApi = hordeApi,
        civitaiApi = civitaiApi,
        modelRefRepo = modelReferenceRepo,
        storageManager = storageManager,
        downloadOkHttpClient = rawOkHttp,
        json = json,
        styleCacheManager = styleCacheManager,
        assetFavoriteDao = database.assetFavoriteDao(),
        conditionalStylesApi = conditionalStylesApi,
        onInvalidateCacheCategory = { category -> hordeRateLimiter.invalidateCacheCategory(category) },
        modelStatusService = modelStatusService,
        modelCacheManager = modelCacheManager,
        sharedKeyManager = sharedKeyManager,
    )

    init {
        appScope.launch {
            DatabaseBackupCache.pruneBackupFiles(context.cacheDir)
        }
        if (enableStartupSharedKeyValidation) {
            appScope.launch {
                awaitInitialSettingsLoaded()
                runCatchingCancellable {
                    sharedKeyManager.validateActiveKeyOnStartup()
                }
            }
        }
        appScope.launch {
            settingsSourceFlow.collect { s ->
                onStoreSettingsEmission(s)
            }
        }
        appScope.launch {
            database.activeJobDao().observeVisibleSummaries().collect { summaries ->
                val count = summaries.count { summary ->
                    val status = JobStatus.fromStorage(summary.status)
                    !summary.dismissed && status.isRunnable && status != JobStatus.LOCAL_QUEUED
                }
                activeImageJobsCount.set(count)
            }
        }
    }

    internal fun trackScope(scope: CoroutineScope) {
        synchronized(trackedScopesLock) {
            trackedScopes[scope] = Unit
        }
    }

    internal fun untrackScope(scope: CoroutineScope) {
        synchronized(trackedScopesLock) {
            trackedScopes.remove(scope)
        }
    }

    internal fun cancelTrackedScopes() {
        val snapshot = synchronized(trackedScopesLock) {
            trackedScopes.keys.toList().also { trackedScopes.clear() }
        }
        snapshot.forEach { it.cancel() }
    }

    override fun close() {
        cancelTrackedScopes()
        if (!closed.compareAndSet(false, true)) return
        val scopeJob = appScope.coroutineContext[Job]
        scopeJob?.cancel()
        if (scopeJob != null) {
            runBlocking {
                withTimeoutOrNull(500L) {
                    scopeJob.join()
                }
            }
        }
        database.close()
    }
}

class HordecraftApp : Application(), ImageLoaderFactory {
    private val startedActivityCount = AtomicInteger(0)

    lateinit var container: AppContainer
        private set

    fun hasStartedActivity(): Boolean = startedActivityCount.get() > 0

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

                override fun onActivityStarted(activity: Activity) {
                    if (startedActivityCount.getAndIncrement() == 0 && ::container.isInitialized) {
                        if (container.backgroundCollectorEnabled.value && !OutsideCollectorService.isRunning) {
                            OutsideCollectorService.start(activity, requireForeground = true)
                        }
                        container.retryStartupSharedKeyCheckIfNeeded()
                    }
                }

                override fun onActivityResumed(activity: Activity) = Unit

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivityStopped(activity: Activity) {
                    startedActivityCount.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
                }

                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
        net.hordeslop.studio.domain.TemplatePrompts.loadFromContext(this)
        NotificationChannels.createAll(this)
        container = AppContainer(this)
    }

    override fun onTerminate() {
        if (::container.isInitialized) {
            container.close()
        }
        super.onTerminate()
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient(container.rawOkHttp)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(HordeConstants.IMAGE_MEMORY_CACHE_MAX_PERCENT)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, HordeConstants.IMAGE_DISK_CACHE_DIR_NAME))
                    .maxSizeBytes(HordeConstants.IMAGE_DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .build()
}
