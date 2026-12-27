package net.hordeslop.studio.ui

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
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
class AutoUpdateSuggestedModelSizeTest {

    private lateinit var app: HordecraftApp
    private lateinit var harness: TestRepositoryHarness
    private lateinit var viewModel: MainViewModel

    private val sd15ModelA = HordeModel(
        name = "SD 1.5 Alpha",
        baseline = "stable diffusion 1",
        workers = 5,
        suggestedWidth = 512,
        suggestedHeight = 512,
    )

    private val sd15ModelB = HordeModel(
        name = "SD 1.5 Beta",
        baseline = "stable diffusion 1",
        workers = 4,
        suggestedWidth = 512,
        suggestedHeight = 512,
    )

    private val sdxlModel = HordeModel(
        name = "SDXL Prime",
        baseline = "stable_diffusion_xl",
        workers = 6,
        suggestedWidth = 1024,
        suggestedHeight = 1024,
    )

    private val landscapeModel = HordeModel(
        name = "Wide XL",
        baseline = "stable_diffusion_xl",
        workers = 3,
        suggestedWidth = 1216,
        suggestedHeight = 832,
    )

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.catalogsLoadedOnce = true
        app.container.sharedStudioState.value = StudioUiState()
        harness = TestRepositoryHarness(app = app, hordeApi = FakeHordeApiService())
        viewModel = MainViewModel(app, harness.repository)
        seedState(
            StudioUiState(
                models = listOf(sd15ModelA, sd15ModelB, sdxlModel, landscapeModel),
                selectedModels = listOf(sd15ModelA.name),
                width = 512,
                height = 512,
                manualWidth = 512,
                manualHeight = 512,
            ),
        )
    }

    @After
    fun tearDown() {
        app.container.sharedStudioState.value = StudioUiState()
        harness.close()
    }

    private fun seedState(state: StudioUiState) {
        app.container.sharedStudioState.value = state
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun switchingModelsAutoUpdatesSuggestedDimensionsWhenNotCustomized() {
        viewModel.toggleModelSelection(sdxlModel.name)
        shadowOf(Looper.getMainLooper()).idle()

        val afterSdxl = viewModel.studio.value
        assertEquals(1024, afterSdxl.width)
        assertEquals(1024, afterSdxl.height)
        assertEquals(1024, afterSdxl.manualWidth)
        assertEquals(1024, afterSdxl.manualHeight)
        assertFalse(afterSdxl.hasUserCustomizedSize)
        assertFalse(afterSdxl.hasManualSizeOverride)

        viewModel.toggleModelSelection(sd15ModelA.name)
        shadowOf(Looper.getMainLooper()).idle()

        val afterSd15 = viewModel.studio.value
        assertEquals(512, afterSd15.width)
        assertEquals(512, afterSd15.height)
        assertFalse(afterSd15.hasUserCustomizedSize)
    }

    @Test
    fun switchingModelsPreservesManualSizeEdit() {
        viewModel.updateSize(768, 512)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(viewModel.studio.value.hasUserCustomizedSize)

        viewModel.toggleModelSelection(sdxlModel.name)
        shadowOf(Looper.getMainLooper()).idle()

        val after = viewModel.studio.value
        assertEquals(768, after.width)
        assertEquals(512, after.height)
        assertTrue(after.hasUserCustomizedSize)
    }

    @Test
    fun switchingModelsPreservesAspectRatioAndTargetResolutionLocks() {
        viewModel.setAspectRatioLocked(true)
        viewModel.toggleModelSelection(sdxlModel.name)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(512, viewModel.studio.value.width)
        assertEquals(512, viewModel.studio.value.height)

        viewModel.setAspectRatioLocked(false)
        viewModel.setTargetResolutionLocked(true)
        viewModel.toggleModelSelection(landscapeModel.name)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(512, viewModel.studio.value.width)
        assertEquals(512, viewModel.studio.value.height)
    }

    @Test
    fun switchingModelsWithSameSuggestedDimensionsLeavesStateUnchanged() {
        val prev = StudioUiState(
            models = listOf(sd15ModelA, sd15ModelB),
            selectedModels = listOf(sd15ModelA.name),
            width = 512,
            height = 512,
            manualWidth = 512,
            manualHeight = 512,
        )
        val next = prev.copy(selectedModels = listOf(sd15ModelB.name))
        val resolved = MainViewModel.withAutoSuggestedModelSize(prev, next)
        assertEquals(next, resolved)
    }

    @Test
    fun switchingModelsRespectsStyleSizeLockAndDimensions() {
        val styleWithSize = HordeStyle(
            id = "styled-portrait",
            name = "Styled Portrait",
            source = "test",
            width = 640,
            height = 896,
            lockedFields = setOf(StyleFieldLock.SIZE),
        )
        val prev = StudioUiState(
            models = listOf(sd15ModelA, sdxlModel),
            selectedModels = listOf(sd15ModelA.name),
            styles = listOf(styleWithSize),
            selectedStyleId = styleWithSize.id,
            selectedStyleIds = listOf(styleWithSize.id),
            sizeLockEnabled = true,
            width = 640,
            height = 896,
            manualWidth = 640,
            manualHeight = 896,
        )
        val next = prev.copy(selectedModels = listOf(sdxlModel.name))
        val resolved = MainViewModel.withAutoSuggestedModelSize(prev, next)
        assertEquals(640, resolved.width)
        assertEquals(896, resolved.height)
    }

    @Test
    fun applyPrimaryModelDefaultsClearsCustomSizeFlagAndReenablesAutoUpdate() {
        viewModel.updateWidth(768)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(viewModel.studio.value.hasUserCustomizedSize)

        viewModel.applyPrimaryModelDefaults(sdxlModel)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(viewModel.studio.value.hasUserCustomizedSize)
        assertEquals(1024, viewModel.studio.value.width)
        assertEquals(1024, viewModel.studio.value.height)

        viewModel.toggleModelSelection(landscapeModel.name)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1216, viewModel.studio.value.width)
        assertEquals(832, viewModel.studio.value.height)
    }
}
