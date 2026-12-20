package net.hordeslop.studio.ui

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.toBackupDto
import net.hordeslop.studio.data.remote.WorkerDetailsDto
import net.hordeslop.studio.data.remote.WorkerPageDto
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerSortOption
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import org.junit.After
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
class WorkersPaginationViewModelTest {

    private class PagedWorkersApi : FakeHordeApiService() {
        val requestedCursors = mutableListOf<String?>()
        val requestedSorts = mutableListOf<String?>()
        val requestedOnline = mutableListOf<Boolean?>()

        private fun pageFor(cursor: String?): WorkerPageDto = when (cursor) {
            null -> WorkerPageDto(
                workers = (1..2).map { i -> WorkerDetailsDto(id = "p1-$i", name = "Page1Worker$i", type = "image", online = true) },
                nextCursor = "cursor-p2",
                total = 5,
            )
            "cursor-p2" -> WorkerPageDto(
                workers = (1..2).map { i -> WorkerDetailsDto(id = "p2-$i", name = "Page2Worker$i", type = "image", online = true) },
                nextCursor = "cursor-p3",
                total = 5,
            )
            "cursor-p3" -> WorkerPageDto(
                workers = listOf(WorkerDetailsDto(id = "p3-1", name = "Page3Worker1", type = "image", online = true)),
                nextCursor = null,
                total = 5,
            )
            else -> WorkerPageDto(workers = emptyList(), nextCursor = null, total = 5)
        }

        override suspend fun getWorkersPage(
            limit: Int?,
            cursor: String?,
            type: String?,
            nameContains: String?,
            online: Boolean?,
            ownerId: Long?,
            teamId: String?,
            model: String?,
            sort: String?,
        ): WorkerPageDto {
            if (limit == 100 && cursor == null && nameContains == null && ownerId == null && teamId == null && model == null && sort == null) {
                return WorkerPageDto(workers = emptyList(), nextCursor = null, total = 0)
            }
            requestedCursors += cursor
            requestedSorts += sort
            requestedOnline += online
            return pageFor(cursor)
        }
    }

    private lateinit var app: HordecraftApp
    private lateinit var harness: TestRepositoryHarness
    private lateinit var api: PagedWorkersApi

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.catalogsLoadedOnce = true
        app.container.sharedStudioState.value = StudioUiState()
        api = PagedWorkersApi()
        harness = TestRepositoryHarness(app = app, hordeApi = api)
    }

    @After
    fun tearDown() {
        app.container.sharedStudioState.value = StudioUiState()
        harness.close()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(15L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }

    @Test
    fun pagedNavigationUsesCursorHistoryAndCachesVisitedPages() = runBlocking {
        val vm = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()
        api.requestedCursors.clear()

        vm.setWorkersPagedMode(true)
        vm.prepareWorkersBrowser(scope = WorkerDirectoryScope.ALL_WORKERS)
        awaitCondition { api.requestedCursors.size == 1 && !vm.studio.value.workersLoading }
        assertEquals(1, vm.studio.value.workersPager.pageNumber)
        assertFalse(vm.studio.value.workersPager.hasPrevious)
        assertEquals(listOf("p1-1", "p1-2"), vm.studio.value.workersDirectoryList.map { it.id })
        assertEquals("cursor-p2", vm.studio.value.workersNextCursor)

        // Advance to page 2 -> fetches cursor-p2
        vm.goToNextWorkersPage()
        awaitCondition { api.requestedCursors.size == 2 && !vm.studio.value.workersLoading }
        assertEquals("cursor-p2", api.requestedCursors[1])
        assertEquals(2, vm.studio.value.workersPager.pageNumber)
        assertTrue(vm.studio.value.workersPager.hasPrevious)
        assertEquals(listOf("p2-1", "p2-2"), vm.studio.value.workersDirectoryList.map { it.id })
        assertEquals(3, vm.studio.value.workersPager.pageRangeStart())

        // Go back to page 1 -> served from cache without network call
        vm.goToPreviousWorkersPage()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, api.requestedCursors.size)
        assertEquals(1, vm.studio.value.workersPager.pageNumber)
        assertFalse(vm.studio.value.workersPager.hasPrevious)
        assertEquals(listOf("p1-1", "p1-2"), vm.studio.value.workersDirectoryList.map { it.id })

        // Return to page 2 -> served from cache without network call
        vm.goToNextWorkersPage()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, api.requestedCursors.size)
        assertEquals(2, vm.studio.value.workersPager.pageNumber)
        assertEquals(listOf("p2-1", "p2-2"), vm.studio.value.workersDirectoryList.map { it.id })

        // Advance to final page 3 -> fetches cursor-p3 and clears nextCursor
        vm.goToNextWorkersPage()
        awaitCondition { api.requestedCursors.size == 3 && !vm.studio.value.workersLoading }
        assertEquals("cursor-p3", api.requestedCursors[2])
        assertEquals(3, vm.studio.value.workersPager.pageNumber)
        assertEquals(listOf("p3-1"), vm.studio.value.workersDirectoryList.map { it.id })
        assertEquals(5, vm.studio.value.workersPager.pageRangeStart())
        assertNull(vm.studio.value.workersNextCursor)
    }

    @Test
    fun filterSortAndRefreshResetPagerStateAndCache() = runBlocking {
        val vm = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()
        api.requestedCursors.clear()
        api.requestedSorts.clear()
        api.requestedOnline.clear()

        vm.setWorkersPagedMode(true)
        vm.prepareWorkersBrowser(scope = WorkerDirectoryScope.ALL_WORKERS)
        awaitCondition { api.requestedCursors.size == 1 && !vm.studio.value.workersLoading }

        vm.goToNextWorkersPage()
        awaitCondition { api.requestedCursors.size == 2 && !vm.studio.value.workersLoading }
        assertEquals(2, vm.studio.value.workersPager.pageNumber)

        vm.setWorkersSort(WorkerSortOption.KUDOS_REWARDS)
        awaitCondition { api.requestedCursors.size == 3 && !vm.studio.value.workersLoading }
        assertNull(api.requestedCursors[2])
        assertEquals(WorkerSortOption.KUDOS_REWARDS.apiValue, api.requestedSorts[2])
        assertEquals(1, vm.studio.value.workersPager.pageNumber)
        assertFalse(vm.studio.value.workersPager.hasPrevious)
        assertEquals(1, vm.studio.value.workersPager.cachedPages.size)

        vm.goToNextWorkersPage()
        awaitCondition { api.requestedCursors.size == 4 && !vm.studio.value.workersLoading }
        assertEquals(2, vm.studio.value.workersPager.pageNumber)

        vm.setWorkersFilter(WorkerFilterChip.ONLINE)
        awaitCondition { api.requestedCursors.size == 5 && !vm.studio.value.workersLoading }
        assertNull(api.requestedCursors[4])
        assertEquals(true, api.requestedOnline[4])
        assertEquals(1, vm.studio.value.workersPager.pageNumber)

        vm.refreshActiveWorkers()
        awaitCondition { api.requestedCursors.size == 6 && !vm.studio.value.workersLoading }
        assertNull(api.requestedCursors[5])
        assertEquals(1, vm.studio.value.workersPager.pageNumber)
    }

    @Test
    fun togglingBetweenScrollAndPagedReusesCachedPagesWithoutRefetch() = runBlocking {
        val vm = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()
        api.requestedCursors.clear()

        vm.setWorkersPagedMode(false)
        vm.prepareWorkersBrowser(scope = WorkerDirectoryScope.ALL_WORKERS)
        awaitCondition { api.requestedCursors.size == 1 && !vm.studio.value.workersLoading }

        vm.loadMoreAllWorkers()
        awaitCondition { api.requestedCursors.size == 2 && !vm.studio.value.workersLoadingMore }
        assertEquals(listOf("p1-1", "p1-2", "p2-1", "p2-2"), vm.studio.value.workersDirectoryList.map { it.id })

        // Switch to Paged -> shows page 1 without refetching
        vm.setWorkersPagedMode(true)
        awaitCondition { harness.repository.settingsStore.settings.first().workersPagedMode }
        assertEquals(2, api.requestedCursors.size)
        assertEquals(1, vm.studio.value.workersPager.pageNumber)
        assertEquals(listOf("p1-1", "p1-2"), vm.studio.value.workersDirectoryList.map { it.id })

        // Next serves page 2 from cache without refetching
        vm.goToNextWorkersPage()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, api.requestedCursors.size)
        assertEquals(2, vm.studio.value.workersPager.pageNumber)
        assertEquals(listOf("p2-1", "p2-2"), vm.studio.value.workersDirectoryList.map { it.id })

        // Switch back to Scroll -> combines contiguous cached pages and restores cursor-p3
        vm.setWorkersPagedMode(false)
        awaitCondition { !harness.repository.settingsStore.settings.first().workersPagedMode }
        assertEquals(2, api.requestedCursors.size)
        assertEquals(listOf("p1-1", "p1-2", "p2-1", "p2-2"), vm.studio.value.workersDirectoryList.map { it.id })
        assertEquals("cursor-p3", vm.studio.value.workersNextCursor)
    }

    @Test
    fun workersPagedModeRoundTripsThroughDatabaseBackup() {
        val enabled = AppSettings(workersPagedMode = true)
        val dto = enabled.toBackupDto(includeApiKeys = false)
        assertTrue(dto.workersPagedMode)

        val merged = DatabaseBackupCodec.mergeSettings(dto, AppSettings(workersPagedMode = false))
        assertTrue(merged.workersPagedMode)
    }
}
