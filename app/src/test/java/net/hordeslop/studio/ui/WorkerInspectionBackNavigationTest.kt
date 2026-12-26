package net.hordeslop.studio.ui

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.remote.WorkerDetailsDto
import net.hordeslop.studio.domain.HordeWorker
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
class WorkerInspectionBackNavigationTest {

    private class SingleWorkerApi(private val worker: WorkerDetailsDto) : FakeHordeApiService() {
        override suspend fun getWorkers(type: String?, name: String?): List<WorkerDetailsDto> = listOf(worker)
        override suspend fun getWorker(id: String): WorkerDetailsDto = worker
    }

    private lateinit var app: HordecraftApp
    private lateinit var harness: TestRepositoryHarness
    private lateinit var viewModel: MainViewModel

    private val sampleWorker = HordeWorker(
        id = "worker-nav-1",
        name = "Origin Test Worker",
        type = "image",
        online = true,
    )

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.catalogsLoadedOnce = true
        app.container.sharedStudioState.value = StudioUiState()
        val api = SingleWorkerApi(
            WorkerDetailsDto(
                id = sampleWorker.id,
                name = sampleWorker.name,
                type = sampleWorker.type,
                online = sampleWorker.online,
            ),
        )
        harness = TestRepositoryHarness(app = app, hordeApi = api)
        viewModel = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()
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
    fun inspectFromModalHidesModalAndDismissRestoresIt() {
        viewModel.setWorkersModalVisible(true)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(viewModel.studio.value.showWorkersModal)

        viewModel.inspectWorkerFromModal(sampleWorker)
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(viewModel.studio.value.showWorkersModal)
        assertEquals(sampleWorker.id, viewModel.studio.value.selectedInspectionWorker?.id)
        assertTrue(viewModel.studio.value.workerInspectionFromModal)

        viewModel.dismissWorkerInspection()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(viewModel.studio.value.showWorkersModal)
        assertNull(viewModel.studio.value.selectedInspectionWorker)
        assertFalse(viewModel.studio.value.workerInspectionFromModal)
    }

    @Test
    fun inspectFromWorkersScreenDismissDoesNotOpenModal() {
        viewModel.setWorkersModalVisible(false)
        viewModel.setSelectedInspectionWorker(sampleWorker)
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(viewModel.studio.value.showWorkersModal)
        assertFalse(viewModel.studio.value.workerInspectionFromModal)
        assertEquals(sampleWorker.id, viewModel.studio.value.selectedInspectionWorker?.id)

        viewModel.dismissWorkerInspection()
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(viewModel.studio.value.showWorkersModal)
        assertFalse(viewModel.studio.value.workerInspectionFromModal)
        assertNull(viewModel.studio.value.selectedInspectionWorker)
    }

    @Test
    fun deletingWorkerInspectedFromModalRestoresWorkersModal() = runBlocking {
        viewModel.setWorkersModalVisible(true)
        viewModel.inspectWorkerFromModal(sampleWorker)
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(viewModel.studio.value.showWorkersModal)
        assertTrue(viewModel.studio.value.workerInspectionFromModal)

        viewModel.deleteWorker(sampleWorker)
        awaitCondition {
            viewModel.studio.value.selectedInspectionWorker == null &&
                !viewModel.studio.value.workerInspectionFromModal &&
                viewModel.studio.value.showWorkersModal
        }

        assertNull(viewModel.studio.value.selectedInspectionWorker)
        assertFalse(viewModel.studio.value.workerInspectionFromModal)
        assertTrue(viewModel.studio.value.showWorkersModal)
    }
}
