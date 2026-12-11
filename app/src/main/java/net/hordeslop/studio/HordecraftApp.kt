package net.hordeslop.studio

import android.app.Activity
import android.app.Application
import android.os.Bundle
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.HordeApiService
import net.hordeslop.studio.data.remote.HordeRateLimiterInterceptor
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.data.repository.HordecraftRepository
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.BackgroundCollectorPolicy
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.service.ForegroundServiceStarter
import net.hordeslop.studio.service.NotificationChannels
import net.hordeslop.studio.service.OutsideCollectorService
import net.hordeslop.studio.ui.StudioUiState
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class AppContainer(
    context: Application,
    private val isAppInForeground: () -> Boolean = {
        ForegroundServiceStarter.isAppInForeground(context)
    },
) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    val settingsStore = SettingsDataStore(context)
    val database = HordecraftDatabase.build(context)
    val storageManager = WebpStorageManager(context)

    private val currentBaseUrl = AtomicReference(HordeConstants.DEFAULT_API_BASE_URL)
    private val currentApiKey = AtomicReference(HordeConstants.ANONYMOUS_KEY)
    val currentSettings = AtomicReference(AppSettings())
    val backgroundCollectorEnabled = MutableStateFlow(false)
    val collapsibleSections = MutableStateFlow(CollapsibleSectionsState())
    val stylesPickerFilter = MutableStateFlow(StylesPickerFilterState())
    val modelsPickerFilter = MutableStateFlow(ModelsPickerFilterState())
    @Volatile
    private var collectorStartupResolved: Boolean = false
    @Volatile
    private var sectionsStartupResolved: Boolean = false
    @Volatile
    private var sectionsMutatedBeforeInit: Boolean = false
    @Volatile
    private var stylesPickerStartupResolved: Boolean = false
    @Volatile
    private var stylesPickerMutatedBeforeInit: Boolean = false
    @Volatile
    private var modelsPickerStartupResolved: Boolean = false
    @Volatile
    private var modelsPickerMutatedBeforeInit: Boolean = false

    fun updateCollapsibleSections(
        transform: (CollapsibleSectionsState) -> CollapsibleSectionsState,
    ): CollapsibleSectionsState {
        sectionsMutatedBeforeInit = true
        return collapsibleSections.updateAndGet(transform)
    }

    fun updateStylesPickerFilter(
        transform: (StylesPickerFilterState) -> StylesPickerFilterState,
    ): StylesPickerFilterState {
        stylesPickerMutatedBeforeInit = true
        val updated = stylesPickerFilter.updateAndGet(transform)
        appScope.launch {
            settingsStore.setStylesPickerFilter(stylesPickerFilter.value)
        }
        return updated
    }

    fun updateModelsPickerFilter(
        transform: (ModelsPickerFilterState) -> ModelsPickerFilterState,
    ): ModelsPickerFilterState {
        modelsPickerMutatedBeforeInit = true
        val updated = modelsPickerFilter.updateAndGet(transform)
        appScope.launch {
            settingsStore.setModelsPickerFilter(modelsPickerFilter.value)
        }
        return updated
    }

    init {
        appScope.launch {
            settingsStore.settings.collect { s ->
                currentSettings.set(s)
                currentBaseUrl.set(s.apiBaseUrl)
                currentApiKey.set(s.hordeApiKey)
                if (!sectionsStartupResolved) {
                    sectionsStartupResolved = true
                    if (s.persistCollapsedSections) {
                        if (sectionsMutatedBeforeInit) {
                            appScope.launch {
                                settingsStore.setCollapsibleSections(collapsibleSections.value)
                            }
                        } else {
                            collapsibleSections.value = s.collapsibleSections
                        }
                    }
                }
                if (!stylesPickerStartupResolved) {
                    stylesPickerStartupResolved = true
                    if (stylesPickerMutatedBeforeInit) {
                        appScope.launch {
                            settingsStore.setStylesPickerFilter(stylesPickerFilter.value)
                        }
                    } else {
                        stylesPickerFilter.value = s.stylesPickerFilter
                    }
                }
                if (!modelsPickerStartupResolved) {
                    modelsPickerStartupResolved = true
                    if (modelsPickerMutatedBeforeInit) {
                        appScope.launch {
                            settingsStore.setModelsPickerFilter(modelsPickerFilter.value)
                        }
                    } else {
                        modelsPickerFilter.value = s.modelsPickerFilter
                    }
                }
                if (!collectorStartupResolved) {
                    collectorStartupResolved = true
                    val shouldStart = BackgroundCollectorPolicy.resolveStartupEnabled(
                        autoMode = s.backgroundCollectorAutoMode,
                        lastEnabled = s.backgroundCollectorLastEnabled,
                    )
                    backgroundCollectorEnabled.value = shouldStart
                    if (shouldStart && isAppInForeground()) {
                        OutsideCollectorService.start(context, requireForeground = true)
                    }
                }
            }
        }
    }

    private val hordeOkHttp = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .addInterceptor(
            HordeRateLimiterInterceptor(
                baseUrlProvider = { currentBaseUrl.get() },
                apiKeyProvider = { currentApiKey.get() },
                minIntervalMsProvider = { 1_100L },
            ),
        )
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
    val civitaiApi: CivitaiApiService = civitaiRetrofit.create(CivitaiApiService::class.java)
    val modelReferenceRepo = ModelReferenceRepository(rawOkHttp, json)
    val styleCacheManager = net.hordeslop.studio.data.local.StyleCacheManager(context, json)
    val sharedStudioState = MutableStateFlow(StudioUiState())
    val pendingGallerySearchQuery = MutableStateFlow<String?>(null)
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
    )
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
