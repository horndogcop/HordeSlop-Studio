package net.hordeslop.studio.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.ActivityDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SingleActivityBackNavigationTest {

    private lateinit var app: Application
    private lateinit var vm: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        vm = MainViewModel(app)
    }

    @Test
    fun singleActivityHistoryPushesAndPopsCorrectly() {
        // Initial state
        assertEquals(ActivityDestination.MAIN, vm.singleActivityDestination.value)
        assertEquals(listOf(ActivityDestination.MAIN), vm.singleActivityHistory.value)

        // Navigate to Image Gen
        vm.setSingleActivityDestination(ActivityDestination.IMAGE_GEN)
        assertEquals(ActivityDestination.IMAGE_GEN, vm.singleActivityDestination.value)
        assertEquals(listOf(ActivityDestination.MAIN, ActivityDestination.IMAGE_GEN), vm.singleActivityHistory.value)

        // Navigate to Gallery
        vm.setSingleActivityDestination(ActivityDestination.GALLERY)
        assertEquals(ActivityDestination.GALLERY, vm.singleActivityDestination.value)
        assertEquals(listOf(ActivityDestination.MAIN, ActivityDestination.IMAGE_GEN, ActivityDestination.GALLERY), vm.singleActivityHistory.value)

        // Pop back -> Image Gen
        val prior1 = vm.popSingleActivityDestination()
        assertEquals(ActivityDestination.IMAGE_GEN, prior1)
        assertEquals(ActivityDestination.IMAGE_GEN, vm.singleActivityDestination.value)

        // Pop back -> Main
        val prior2 = vm.popSingleActivityDestination()
        assertEquals(ActivityDestination.MAIN, prior2)
        assertEquals(ActivityDestination.MAIN, vm.singleActivityDestination.value)

        // Pop when no prior returns null
        val prior3 = vm.popSingleActivityDestination()
        assertNull(prior3)
        assertEquals(ActivityDestination.MAIN, vm.singleActivityDestination.value)
    }

    @Test
    fun pushingExistingDestinationTruncatesForwardHistory() {
        vm.setSingleActivityDestination(ActivityDestination.IMAGE_GEN)
        vm.setSingleActivityDestination(ActivityDestination.GALLERY)
        // Stack: MAIN -> IMAGE_GEN -> GALLERY

        // Navigating back to IMAGE_GEN should truncate GALLERY and set current to IMAGE_GEN
        vm.setSingleActivityDestination(ActivityDestination.IMAGE_GEN)
        assertEquals(ActivityDestination.IMAGE_GEN, vm.singleActivityDestination.value)
        assertEquals(listOf(ActivityDestination.MAIN, ActivityDestination.IMAGE_GEN), vm.singleActivityHistory.value)
    }
}
