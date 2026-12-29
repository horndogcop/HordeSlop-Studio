package net.hordeslop.studio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.hordeslop.studio.data.local.AppSettings

/**
 * Coordinates startup synchronization and in-flight user mutations for a preference slice
 * backed by DataStore.
 *
 * - Mutations made prior to DataStore's initial emission are preserved in memory and written
 *   back to DataStore once startup resolves (if persistence is enabled).
 * - Late or subsequent DataStore emissions do not overwrite resolved or in-flight user edits.
 */
class StartupPreferenceSyncCoordinator<T>(
    initialValue: T,
    private val extractFromSettings: (AppSettings) -> T,
    private val shouldRestoreFromSettings: (AppSettings) -> Boolean = { true },
    private val shouldPersistOnStoreResolution: (AppSettings) -> Boolean = { true },
    private val persistValue: suspend (T) -> Unit,
    private val scope: CoroutineScope,
) {
    private val lock = Any()
    private val writeMutex = Mutex()
    private val _state = MutableStateFlow(initialValue)
    val stateFlow: StateFlow<T> = _state.asStateFlow()

    private var startupResolved: Boolean = false
    private var mutatedBeforeInit: Boolean = false
    private var pendingPersistCount: Int = 0

    val isStartupResolved: Boolean
        get() = synchronized(lock) { startupResolved }

    fun update(
        shouldPersistImmediately: () -> Boolean = { true },
        transform: (T) -> T,
    ): T {
        val persistNow: Boolean
        val updated: T
        synchronized(lock) {
            updated = _state.updateAndGet(transform)
            if (!startupResolved) {
                mutatedBeforeInit = true
            }
            persistNow = shouldPersistImmediately()
            if (persistNow) {
                pendingPersistCount++
            }
        }
        if (persistNow) {
            launchSerializedPersist()
        }
        return updated
    }

    fun persistCurrentState() {
        synchronized(lock) {
            pendingPersistCount++
        }
        launchSerializedPersist()
    }

    fun resetInMemory(value: T) {
        synchronized(lock) {
            _state.value = value
        }
    }

    fun onStoreSettings(settings: AppSettings) {
        val shouldPersistAfterResolution: Boolean
        synchronized(lock) {
            if (!startupResolved) {
                startupResolved = true
                if (mutatedBeforeInit) {
                    shouldPersistAfterResolution = shouldPersistOnStoreResolution(settings)
                    if (shouldPersistAfterResolution) {
                        pendingPersistCount++
                    }
                } else {
                    shouldPersistAfterResolution = false
                    if (shouldRestoreFromSettings(settings)) {
                        _state.value = extractFromSettings(settings)
                    }
                }
            } else {
                // Late DataStore emissions must not overwrite resolved or in-flight user edits.
                shouldPersistAfterResolution = false
            }
        }
        if (shouldPersistAfterResolution) {
            launchSerializedPersist()
        }
    }

    private fun launchSerializedPersist() {
        scope.launch {
            writeMutex.withLock {
                try {
                    val snapshot = synchronized(lock) { _state.value }
                    persistValue(snapshot)
                } finally {
                    synchronized(lock) {
                        pendingPersistCount = (pendingPersistCount - 1).coerceAtLeast(0)
                    }
                }
            }
        }
    }
}
