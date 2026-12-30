package net.hordeslop.studio.ui.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.domain.PickerFilterState
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.components.EXTRA_SINGLE_ACTIVITY_DEST
import net.hordeslop.studio.ui.components.HordeModeScaffold
import net.hordeslop.studio.ui.components.buildIntentForDestination
import net.hordeslop.studio.ui.components.buildSingleActivityIntent
import net.hordeslop.studio.ui.components.launchActivityForDestination
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import net.hordeslop.studio.ui.screens.EXTRA_OPEN_NEWS_MODAL
import net.hordeslop.studio.ui.screens.FutureStubScreen
import net.hordeslop.studio.ui.screens.GalleryScreen
import net.hordeslop.studio.ui.screens.KudosTransferModal
import net.hordeslop.studio.ui.screens.MainHubScreen
import net.hordeslop.studio.ui.screens.SharedKeysModal
import net.hordeslop.studio.ui.screens.ModelsScreen
import net.hordeslop.studio.ui.screens.SettingsScreen
import net.hordeslop.studio.ui.screens.StudioScreen
import net.hordeslop.studio.ui.screens.StylesScreen
import net.hordeslop.studio.ui.screens.TeamsManagementModal
import net.hordeslop.studio.ui.screens.UserLookupModal
import net.hordeslop.studio.ui.screens.UserLookupScreen
import net.hordeslop.studio.ui.screens.UserScreen
import net.hordeslop.studio.ui.screens.WorkerInspectionFromModalHost
import net.hordeslop.studio.ui.screens.WorkersManagementModal
import net.hordeslop.studio.ui.screens.WorkersScreen
import net.hordeslop.studio.ui.theme.HordecraftTheme

abstract class BaseHordeActivity : ComponentActivity() {
    protected abstract val destination: ActivityDestination
    protected val vm: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return MainViewModel(application) as T
            }
        }
    }

    protected fun applySingleActivityIntent(incoming: Intent?) {
        if (this !is MainActivity) return
        if (incoming?.getBooleanExtra(EXTRA_OPEN_NEWS_MODAL, false) == true) {
            incoming.removeExtra(EXTRA_OPEN_NEWS_MODAL)
            vm.setSingleActivityDestination(ActivityDestination.MAIN)
            vm.requestOpenNewsModal()
            return
        }
        val routeKey = incoming?.getStringExtra(EXTRA_SINGLE_ACTIVITY_DEST) ?: return
        val target = ActivityDestination.entries.firstOrNull { it.routeKey == routeKey } ?: return
        vm.setSingleActivityDestination(target)
    }

    protected fun handleIncomingIntent(incoming: Intent?): Boolean {
        val action = incoming?.action
        val data = incoming?.data
        if (action == Intent.ACTION_VIEW && data != null) {
            val parsed = GenerationUrlParser.parse(data)
            if (parsed.hasMetadata) {
                vm.applyParsedImageMetadata(
                    parsed.metadata,
                    toastOverride = "Applied settings from ${parsed.metadata.generatorSource} link",
                )
                val useSeparate = (applicationContext as? net.hordeslop.studio.HordecraftApp)
                    ?.container?.currentSettings?.get()?.useSeparateActivities ?: false
                if (!useSeparate || this is MainActivity) {
                    vm.setSingleActivityDestination(ActivityDestination.IMAGE_GEN)
                } else if (this !is ImageGenActivity) {
                    startActivity(buildIntentForDestination(this, ActivityDestination.IMAGE_GEN))
                }
                return true
            } else {
                val forwarded = GenerationUrlParser.forwardToBrowser(this, data.toString())
                if (!forwarded) {
                    vm.showToast("No external browser available for link")
                }
                if (this is ImageGenActivity && (incoming.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0)) {
                    finish()
                }
            }
        }
        return false
    }

    protected open fun dispatchIncomingIntent(incoming: Intent?): Boolean {
        applySingleActivityIntent(incoming)
        val handledMetadataLink = handleIncomingIntent(incoming)
        if (incoming?.action == Intent.ACTION_SET_WALLPAPER) {
            vm.showToast("Open an image → More → Set as wallpaper")
        }
        return handledMetadataLink
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val handledMetadataLink = dispatchIncomingIntent(intent)
        val useSeparate = (applicationContext as? net.hordeslop.studio.HordecraftApp)
            ?.container?.currentSettings?.get()?.useSeparateActivities ?: false
        if (!useSeparate && this !is MainActivity && !isFinishing && !isDestroyed) {
            val targetDest = if (handledMetadataLink) ActivityDestination.IMAGE_GEN else destination
            vm.setSingleActivityDestination(targetDest)
            startActivity(buildSingleActivityIntent(this, targetDest))
            finishAndRemoveTask()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            dispatchIncomingIntent(intent)
        }
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val settingsReady by vm.initialSettingsReady.collectAsStateWithLifecycle()
            val sharedKeyStatus by vm.sharedKeyStatus.collectAsStateWithLifecycle()
            val studio by vm.studio.collectAsStateWithLifecycle()
            val history by vm.history.collectAsStateWithLifecycle()
            val savedImages by vm.savedImages.collectAsStateWithLifecycle()
            val activeJobs by vm.activeJobs.collectAsStateWithLifecycle()
            val studioJobs by vm.studioJobs.collectAsStateWithLifecycle()
            val pendingGalleryQuery by vm.pendingGallerySearchQuery.collectAsStateWithLifecycle()
            val pendingOpenNewsModal by vm.pendingOpenNewsModal.collectAsStateWithLifecycle()
            val newsState by vm.newsState.collectAsStateWithLifecycle()
            val singleActivityDest by vm.singleActivityDestination.collectAsStateWithLifecycle()

            LaunchedEffect(settings.useSeparateActivities) {
                if (isFinishing || isDestroyed) return@LaunchedEffect
                if (this@BaseHordeActivity !is MainActivity && !settings.useSeparateActivities) {
                    vm.setSingleActivityDestination(destination)
                    startActivity(buildSingleActivityIntent(this@BaseHordeActivity, destination))
                    finishAndRemoveTask()
                } else if (
                    this@BaseHordeActivity is MainActivity &&
                    settings.useSeparateActivities &&
                    singleActivityDest != ActivityDestination.MAIN
                ) {
                    val target = singleActivityDest
                    vm.setSingleActivityDestination(ActivityDestination.MAIN)
                    startActivity(buildIntentForDestination(this@BaseHordeActivity, target))
                }
            }

            val activeDestination = if (this@BaseHordeActivity is MainActivity && !settings.useSeparateActivities) {
                singleActivityDest
            } else {
                destination
            }

            BackHandler(
                enabled = this@BaseHordeActivity is MainActivity &&
                    !settings.useSeparateActivities,
            ) {
                val prior = vm.popSingleActivityDestination()
                if (prior == null) {
                    finish()
                }
            }

            HordecraftTheme {
                HordeModeScaffold(
                    currentDestination = activeDestination,
                    settings = settings,
                    userStats = studio.userStats,
                    activeJobs = activeJobs,
                    queuePaused = studio.queuePaused,
                    onDismissOnboarding = vm::completeOnboarding,
                    onMarkNotificationPromptShown = { vm.setNotificationPromptShown(true) },
                    sharedKeyNotice = sharedKeyStatus.pendingNotice,
                    onDismissSharedKeyNotice = vm::dismissSharedKeyNotice,
                    embeddedSharedKeyOptIn = sharedKeyStatus.pendingEmbeddedOptIn,
                    onRespondEmbeddedSharedKeyOptIn = vm::respondToEmbeddedSharedKeyOptIn,
                    sharedKeyRoutineNotice = sharedKeyStatus.routineHealthyNotice,
                    onDismissSharedKeyRoutineNotice = vm::dismissSharedKeyRoutineNotice,
                    sharedKeyStatus = sharedKeyStatus,
                    settingsLoaded = settingsReady,
                ) {
                    LaunchedEffect(activeDestination, newsState.hasLoadedOnce) {
                        if (activeDestination == ActivityDestination.MAIN && !newsState.hasLoadedOnce) {
                            vm.refreshNews(force = false)
                        }
                    }
                    val modalInspectedWorker = studio.selectedInspectionWorker?.takeIf { studio.workerInspectionFromModal }
                    if (modalInspectedWorker != null) {
                        WorkerInspectionFromModalHost(
                            worker = modalInspectedWorker,
                            studio = studio,
                            vm = vm,
                        )
                        if (studio.showUserLookupModal) {
                            UserLookupModal(
                                studio = studio,
                                vm = vm,
                                onOpenAppSettings = {
                                    launchActivityForDestination(this@BaseHordeActivity, ActivityDestination.SETTINGS)
                                },
                                onOpenStyles = { creatorQuery ->
                                    if (!creatorQuery.isNullOrBlank()) {
                                        vm.updateStylesPickerFilter { current ->
                                            current.copy(
                                                query = creatorQuery,
                                                filterApi = true,
                                                filterRepo = false,
                                                selectedCategory = PickerFilterState.ALL_CATEGORY,
                                            )
                                        }
                                    }
                                    launchActivityForDestination(this@BaseHordeActivity, ActivityDestination.STYLES)
                                },
                            )
                        }
                        if (studio.showKudosModal) {
                            KudosTransferModal(studio = studio, vm = vm)
                        }
                        if (studio.showSharedKeysModal) {
                            SharedKeysModal(studio = studio, vm = vm)
                        }
                    } else when (activeDestination) {
                        ActivityDestination.MAIN -> MainHubScreen(
                            userStats = studio.userStats,
                            activeJobs = activeJobs,
                            savedImageCount = savedImages.size,
                            apiBaseUrl = settings.apiBaseUrl,
                            onOpenDestination = { dest ->
                                launchActivityForDestination(this@BaseHordeActivity, dest)
                            },
                            newsState = newsState,
                            dismissedNewsItemId = settings.dismissedNewsItemId,
                            openNewsModalOnLaunch = pendingOpenNewsModal,
                            onNewsModalHandled = vm::clearPendingOpenNewsModal,
                            onRefreshNews = vm::refreshNews,
                            onDismissNewsItem = vm::dismissNewsItem,
                            onShowToast = vm::showToast,
                        )

                        ActivityDestination.IMAGE_GEN -> StudioScreen(
                            vm = vm,
                            studio = studio,
                            settings = settings,
                            history = history,
                            jobs = studioJobs,
                        )
                        ActivityDestination.GALLERY -> GalleryScreen(
                            vm = vm,
                            images = savedImages,
                            jobs = activeJobs,
                            settings = settings,
                            toastMessage = studio.toastMessage,
                            pendingSearchQuery = pendingGalleryQuery,
                        )
                        ActivityDestination.USER -> UserScreen(
                            vm = vm,
                            studio = studio,
                            settings = settings,
                        )
                        ActivityDestination.SETTINGS -> SettingsScreen(
                            vm = vm,
                            settings = settings,
                            toastMessage = studio.toastMessage,
                        )
                        ActivityDestination.MODELS -> ModelsScreen(
                            vm = vm,
                            studio = studio,
                            settings = settings,
                        )
                        ActivityDestination.STYLES -> StylesScreen(
                            vm = vm,
                            studio = studio,
                            settings = settings,
                        )
                        ActivityDestination.WORKERS -> WorkersScreen(
                            vm = vm,
                            studio = studio,
                        )
                        ActivityDestination.USER_LOOKUP -> UserLookupScreen(
                            vm = vm,
                            studio = studio,
                        )
                        ActivityDestination.TEXT_STYLES_STUB -> FutureStubScreen(
                            title = "Text Styles",
                            description = "Browse text styles coming later.",
                        )
                        ActivityDestination.TEXT_GEN_STUB -> FutureStubScreen(
                            title = "Text",
                            description = "Text and chat generation coming later.",
                        )
                        ActivityDestination.ALCHEMIST_STUB -> FutureStubScreen(
                            title = "Alchemist",
                            description = "Image interrogation and post-processing coming later.",
                        )
                    }
                    val hasScreenLocalAccountModals = activeDestination == ActivityDestination.USER ||
                        activeDestination == ActivityDestination.WORKERS ||
                        activeDestination == ActivityDestination.USER_LOOKUP
                    if (modalInspectedWorker == null && !hasScreenLocalAccountModals) {
                        if (studio.showWorkersModal) {
                            WorkersManagementModal(
                                studio = studio,
                                vm = vm,
                                onOpenFullscreen = {
                                    vm.setWorkersModalVisible(false)
                                    launchActivityForDestination(this@BaseHordeActivity, ActivityDestination.WORKERS)
                                },
                            )
                        }
                        if (studio.showUserLookupModal) {
                            UserLookupModal(
                                studio = studio,
                                vm = vm,
                                onOpenAppSettings = {
                                    launchActivityForDestination(this@BaseHordeActivity, ActivityDestination.SETTINGS)
                                },
                                onOpenStyles = { creatorQuery ->
                                    if (!creatorQuery.isNullOrBlank()) {
                                        vm.updateStylesPickerFilter { current ->
                                            current.copy(
                                                query = creatorQuery,
                                                filterApi = true,
                                                filterRepo = false,
                                                selectedCategory = PickerFilterState.ALL_CATEGORY,
                                            )
                                        }
                                    }
                                    launchActivityForDestination(this@BaseHordeActivity, ActivityDestination.STYLES)
                                },
                            )
                        }
                        if (studio.showKudosModal) {
                            KudosTransferModal(studio = studio, vm = vm)
                        }
                        if (studio.showSharedKeysModal) {
                            SharedKeysModal(studio = studio, vm = vm)
                        }
                        if (studio.showTeamsModal) {
                            TeamsManagementModal(studio = studio, vm = vm)
                        }
                    }
                }
            }
        }
    }
}

class MainActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.MAIN
}

class ImageGenActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.IMAGE_GEN
}

class GalleryActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.GALLERY
}

class UserActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.USER
}

class SettingsActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.SETTINGS
}

class ModelsActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.MODELS
}

class StylesActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.STYLES
}

class WorkersActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.WORKERS
}

class UserLookupActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.USER_LOOKUP
}

class TextStylesActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.TEXT_STYLES_STUB
}

class TextGenActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.TEXT_GEN_STUB
}

class AlchemistActivity : BaseHordeActivity() {
    override val destination = ActivityDestination.ALCHEMIST_STUB
}
