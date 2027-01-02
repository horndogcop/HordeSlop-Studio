package net.hordeslop.studio.ui

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.remote.ModifyUserDto
import net.hordeslop.studio.data.remote.UpdateUserRequestDto
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.UserStatsSummary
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
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UserProfileViewModelTest {

    private data class UpdateCall(
        val userId: Long,
        val body: UpdateUserRequestDto,
    )

    private class RecordingProfileApi : FakeHordeApiService() {
        val updateCalls = CopyOnWriteArrayList<UpdateCall>()

        override suspend fun updateUser(id: Long, body: UpdateUserRequestDto): ModifyUserDto {
            updateCalls += UpdateCall(userId = id, body = body)
            return ModifyUserDto(
                username = body.username,
                contact = body.contact,
                publicWorkers = body.publicWorkers,
            )
        }
    }

    private lateinit var app: HordecraftApp
    private lateinit var api: RecordingProfileApi
    private lateinit var harness: TestRepositoryHarness
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.catalogsLoadedOnce = true
        app.container.sharedStudioState.value = StudioUiState()
        api = RecordingProfileApi()
        harness = TestRepositoryHarness(app = app, hordeApi = api)
        viewModel = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()
        app.container.sharedStudioState.value = app.container.sharedStudioState.value.copy(
            userStats = UserStatsSummary(
                authMode = AuthMode.USER_KEY,
                userId = 547884L,
                username = "researcher#547884",
            ),
        )
        api.updateCalls.clear()
    }

    @After
    fun tearDown() {
        app.container.sharedStudioState.value = StudioUiState()
        harness.close()
    }

    private suspend fun awaitProfileUpdate() {
        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (api.updateCalls.isNotEmpty() && !viewModel.studio.value.profileSaving) return
            delay(15L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Profile update did not finish within 3000ms", !viewModel.studio.value.profileSaving)
    }

    @Test
    fun updateUserProfileFieldsStripsNumericSuffixBeforeRepositoryUpdate() = runBlocking {
        viewModel.updateUserProfileFields(username = "new_researcher#547884")
        awaitProfileUpdate()

        assertEquals(1, api.updateCalls.size)
        val update = api.updateCalls.single()
        assertEquals(547884L, update.userId)
        assertEquals("new_researcher", update.body.username)
    }

    @Test
    fun updateUserProfileFieldsSkipsRepositoryUpdateForUnchangedNormalizedUsername() {
        viewModel.updateUserProfileFields(username = "  researcher#547884  ")
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(viewModel.studio.value.profileSaving)
        assertTrue(api.updateCalls.isEmpty())
    }
}
