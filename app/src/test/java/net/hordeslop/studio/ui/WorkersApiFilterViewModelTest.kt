package net.hordeslop.studio.ui

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.remote.TeamDetailsLiteDto
import net.hordeslop.studio.data.remote.WorkerDetailsDto
import net.hordeslop.studio.data.remote.WorkerPageDto
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerSortOption
import net.hordeslop.studio.domain.WorkerTypeFilter
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import org.junit.After
import org.junit.Assert.assertEquals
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
class WorkersApiFilterViewModelTest {

    data class RecordedWorkersPageCall(
        val limit: Int?,
        val cursor: String?,
        val type: String?,
        val nameContains: String?,
        val online: Boolean?,
        val ownerId: Long?,
        val teamId: String?,
        val model: String?,
        val sort: String?,
    )

    private class RecordingWorkersApi : FakeHordeApiService() {
        val pageCalls = mutableListOf<RecordedWorkersPageCall>()
        val myWorkerCalls = mutableListOf<Pair<Int?, String?>>()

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
            pageCalls += RecordedWorkersPageCall(
                limit = limit,
                cursor = cursor,
                type = type,
                nameContains = nameContains,
                online = online,
                ownerId = ownerId,
                teamId = teamId,
                model = model,
                sort = sort,
            )
            return WorkerPageDto(
                workers = listOf(
                    WorkerDetailsDto(
                        id = "w-${pageCalls.size}",
                        name = nameContains ?: "Worker-${pageCalls.size}",
                        type = type ?: "image",
                        online = online ?: true,
                        maintenanceMode = false,
                        team = teamId?.let { TeamDetailsLiteDto(id = it, name = "Team") },
                        models = model?.let { listOf(it) } ?: listOf("SDXL 1.0"),
                    ),
                ),
                nextCursor = "cursor-next-${pageCalls.size}",
                total = if (online == false) 14 else 120,
            )
        }

        override suspend fun getMyWorkers(limit: Int?, cursor: String?): WorkerPageDto {
            myWorkerCalls += limit to cursor
            return WorkerPageDto(
                workers = listOf(
                    WorkerDetailsDto(id = "my-1", name = "MyOnlineRig", type = "image", online = true),
                    WorkerDetailsDto(id = "my-2", name = "MyOfflineRig", type = "text", online = false, maintenanceMode = true),
                ),
                total = 2,
            )
        }
    }

    private lateinit var app: HordecraftApp
    private lateinit var harness: TestRepositoryHarness
    private lateinit var api: RecordingWorkersApi

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.catalogsLoadedOnce = true
        app.container.sharedStudioState.value = StudioUiState()
        api = RecordingWorkersApi()
        harness = TestRepositoryHarness(app = app, hordeApi = api)
    }

    @After
    fun tearDown() {
        app.container.sharedStudioState.value = StudioUiState()
        harness.close()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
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
    fun allWorkersFilterChangesForwardApiParamsAndResetPaginationCursor() = runBlocking {
        val vm = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()
        api.pageCalls.clear()

        // 1. Open All Workers directory (page 1)
        vm.prepareWorkersBrowser(scope = WorkerDirectoryScope.ALL_WORKERS)
        awaitCondition { api.pageCalls.size == 1 && !vm.studio.value.workersLoading }
        assertNull(api.pageCalls[0].cursor)
        assertNull(api.pageCalls[0].online)
        assertEquals("uptime", api.pageCalls[0].sort)
        assertEquals(120, vm.studio.value.workersTotalCount)
        assertEquals("cursor-next-1", vm.studio.value.workersNextCursor)

        // Load page 2 -> cursor forwarded
        vm.loadMoreAllWorkers()
        awaitCondition { api.pageCalls.size == 2 && !vm.studio.value.workersLoadingMore }
        assertEquals("cursor-next-1", api.pageCalls[1].cursor)

        // 2. Switching Online chip -> online = true and cursor resets to null
        vm.setWorkersFilter(WorkerFilterChip.ONLINE)
        awaitCondition { api.pageCalls.size == 3 && !vm.studio.value.workersLoading }
        assertNull(api.pageCalls[2].cursor)
        assertEquals(true, api.pageCalls[2].online)

        // 3. Switching Offline chip -> online = false, cursor resets, server total updates
        vm.setWorkersFilter(WorkerFilterChip.OFFLINE)
        awaitCondition { api.pageCalls.size == 4 && !vm.studio.value.workersLoading }
        assertNull(api.pageCalls[3].cursor)
        assertEquals(false, api.pageCalls[3].online)
        assertEquals(14, vm.studio.value.workersTotalCount)

        // 4. Switching Offline -> Maintenance changes API online param back to null and refetches
        vm.setWorkersFilter(WorkerFilterChip.MAINTENANCE)
        awaitCondition { api.pageCalls.size == 5 && !vm.studio.value.workersLoading }
        assertNull(api.pageCalls[4].cursor)
        assertNull(api.pageCalls[4].online)

        // Switching Maintenance -> All keeps online = null and avoids redundant network fetch
        vm.setWorkersFilter(WorkerFilterChip.ALL)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(5, api.pageCalls.size)

        // 5. Type, search, model, team, owner, sort forward to API and reset cursor
        vm.setWorkersTypeFilter(WorkerTypeFilter.IMAGE)
        awaitCondition { api.pageCalls.size == 6 && !vm.studio.value.workersLoading }
        assertEquals("image", api.pageCalls[5].type)
        assertNull(api.pageCalls[5].cursor)

        vm.setWorkersSearchQuery("PixelNode")
        vm.submitWorkersSearch()
        awaitCondition { api.pageCalls.size == 7 && !vm.studio.value.workersLoading }
        assertEquals("PixelNode", api.pageCalls[6].nameContains)
        assertNull(api.pageCalls[6].cursor)

        vm.setWorkersModelFilter("Juggernaut XL")
        awaitCondition { api.pageCalls.size == 8 && !vm.studio.value.workersLoading }
        assertEquals("Juggernaut XL", api.pageCalls[7].model)
        assertNull(api.pageCalls[7].cursor)

        vm.setWorkersTeamFilter("11111111-2222-3333-4444-555555555555", "Team Alpha")
        awaitCondition { api.pageCalls.size == 9 && !vm.studio.value.workersLoading }
        assertEquals("11111111-2222-3333-4444-555555555555", api.pageCalls[8].teamId)
        assertNull(api.pageCalls[8].cursor)

        vm.setWorkersOwnerIdFilter(42L)
        awaitCondition { api.pageCalls.size == 10 && !vm.studio.value.workersLoading }
        assertEquals(42L, api.pageCalls[9].ownerId)
        assertNull(api.pageCalls[9].cursor)

        vm.setWorkersSort(WorkerSortOption.KUDOS_REWARDS)
        awaitCondition { api.pageCalls.size == 11 && !vm.studio.value.workersLoading }
        assertEquals("kudos_rewards", api.pageCalls[10].sort)
        assertNull(api.pageCalls[10].cursor)

        // 6. Clear filters resets everything and refetches unfiltered page 1
        vm.clearWorkersDirectoryFilters()
        awaitCondition { api.pageCalls.size == 12 && !vm.studio.value.workersLoading }
        val cleared = api.pageCalls[11]
        assertNull(cleared.cursor)
        assertNull(cleared.type)
        assertNull(cleared.nameContains)
        assertNull(cleared.online)
        assertNull(cleared.model)
        assertNull(cleared.teamId)
        assertNull(cleared.ownerId)
        assertEquals("uptime", cleared.sort)
    }

    @Test
    fun myWorkersScopeFiltersLocallyWithoutQueryingAllWorkersEndpoint() = runBlocking {
        val vm = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()
        app.container.sharedStudioState.value = app.container.sharedStudioState.value.copy(
            userStats = UserStatsSummary(authMode = AuthMode.USER_KEY, userId = 10L),
        )
        api.pageCalls.clear()
        api.myWorkerCalls.clear()

        vm.prepareWorkersBrowser(scope = WorkerDirectoryScope.MY_WORKERS)
        awaitCondition { api.myWorkerCalls.size == 1 && !vm.studio.value.workersLoading }
        assertEquals(0, api.pageCalls.size)

        vm.setWorkersFilter(WorkerFilterChip.ONLINE)
        vm.setWorkersTypeFilter(WorkerTypeFilter.TEXT)
        vm.setWorkersSort(WorkerSortOption.NAME)
        vm.setWorkersModelFilter("SDXL 1.0")
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, api.pageCalls.size)
        assertEquals(1, api.myWorkerCalls.size)
        assertEquals(WorkerFilterChip.ONLINE, vm.studio.value.workersFilter)
        assertEquals(WorkerTypeFilter.TEXT, vm.studio.value.workersTypeFilter)
        assertEquals(WorkerSortOption.NAME, vm.studio.value.workersSort)
        assertEquals("SDXL 1.0", vm.studio.value.workersModelFilter)
    }
}
