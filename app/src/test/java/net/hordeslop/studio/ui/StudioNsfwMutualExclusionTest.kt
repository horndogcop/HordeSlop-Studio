package net.hordeslop.studio.ui

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.CensorshipRecoveryPolicy
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.StyleContractEngine
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.screens.StudioScreen
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class StudioNsfwMutualExclusionTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.catalogsLoadedOnce = true
        app.container.updateCollapsibleSections {
            CollapsibleSectionsState(studioAdvancedCollapsed = false)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun jobWithPayload(payloadJson: String): HordeJob = HordeJob(
        id = "job_nsfw",
        requestId = "req_nsfw",
        prompt = "test prompt",
        negativePrompt = "",
        models = listOf("Juggernaut XL"),
        status = JobStatus.FAILED,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        submittedPayloadJson = payloadJson,
    )

    @Test
    fun togglingAllowAndCensorNsfwCheckboxesStaysMutuallyExclusive() {
        val vm = MainViewModel(app)
        composeTestRule.setContent {
            val studio by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studio,
                    settings = AppSettings(),
                    history = emptyList(),
                    jobs = emptyList(),
                )
            }
        }
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        val allowNode = composeTestRule.onNodeWithTag("studio_allow_nsfw_checkbox")
        val censorNode = composeTestRule.onNodeWithTag("studio_censor_nsfw_checkbox")

        // Defaults: Allow OFF, Censor ON
        allowNode.performScrollTo().assertIsOff()
        censorNode.performScrollTo().assertIsOn()

        // Enabling Allow NSFW unchecks Censor NSFW
        allowNode.performClick()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        allowNode.assertIsOn()
        censorNode.assertIsOff()
        assertTrue(vm.studio.value.nsfw)
        assertFalse(vm.studio.value.censorNsfw)

        // Enabling Censor NSFW unchecks Allow NSFW
        censorNode.performClick()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        allowNode.assertIsOff()
        censorNode.assertIsOn()
        assertFalse(vm.studio.value.nsfw)
        assertTrue(vm.studio.value.censorNsfw)

        // Unchecking active Censor NSFW leaves both OFF (false/false is allowed)
        censorNode.performClick()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        allowNode.assertIsOff()
        censorNode.assertIsOff()
        assertFalse(vm.studio.value.nsfw)
        assertFalse(vm.studio.value.censorNsfw)

        // Enabling Allow NSFW from false/false turns Allow ON and keeps Censor OFF
        allowNode.performClick()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        allowNode.assertIsOn()
        censorNode.assertIsOff()
        assertTrue(vm.studio.value.nsfw)
        assertFalse(vm.studio.value.censorNsfw)

        // Unchecking active Allow NSFW leaves both OFF (false/false is allowed)
        allowNode.performClick()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        allowNode.assertIsOff()
        censorNode.assertIsOff()
        assertFalse(vm.studio.value.nsfw)
        assertFalse(vm.studio.value.censorNsfw)
    }

    @Test
    fun importingConflictingOrSingleNsfwFlagsNormalizesUiState() {
        val initial = StudioUiState(nsfw = false, censorNsfw = true)

        val bothTrue = initial.applyingJobParameters(
            jobWithPayload("""{"prompt":"p","nsfw":true,"censor_nsfw":true,"params":{}}"""),
        )
        assertEquals(true, bothTrue.nsfw)
        assertEquals(false, bothTrue.censorNsfw)

        val bothFalse = initial.applyingJobParameters(
            jobWithPayload("""{"prompt":"p","nsfw":false,"censor_nsfw":false,"params":{}}"""),
        )
        assertEquals(false, bothFalse.nsfw)
        assertEquals(false, bothFalse.censorNsfw)

        val onlyNsfwTrue = initial.applyingJobParameters(
            jobWithPayload("""{"prompt":"p","nsfw":true,"params":{}}"""),
        )
        assertEquals(true, onlyNsfwTrue.nsfw)
        assertEquals(false, onlyNsfwTrue.censorNsfw)

        val onlyNsfwFalse = StudioUiState(nsfw = true, censorNsfw = false).applyingJobParameters(
            jobWithPayload("""{"prompt":"p","nsfw":false,"params":{}}"""),
        )
        assertEquals(false, onlyNsfwFalse.nsfw)
        assertEquals(false, onlyNsfwFalse.censorNsfw)

        val onlyCensorTrue = StudioUiState(nsfw = true, censorNsfw = false).applyingJobParameters(
            jobWithPayload("""{"prompt":"p","censor_nsfw":true,"params":{}}"""),
        )
        assertEquals(false, onlyCensorTrue.nsfw)
        assertEquals(true, onlyCensorTrue.censorNsfw)

        val onlyCensorFalse = initial.applyingJobParameters(
            jobWithPayload("""{"prompt":"p","censor_nsfw":false,"params":{}}"""),
        )
        assertEquals(false, onlyCensorFalse.nsfw)
        assertEquals(false, onlyCensorFalse.censorNsfw)
    }

    @Test
    fun censorshipRecoveryToggleMatchesNormalizeNsfwFlags() {
        val sfwJob = jobWithPayload("""{"prompt":"p","nsfw":false,"censor_nsfw":true,"params":{}}""")
        val uncensoredSfwJob = jobWithPayload("""{"prompt":"p","nsfw":false,"censor_nsfw":false,"params":{}}""")
        val conflictingJob = jobWithPayload("""{"prompt":"p","nsfw":true,"censor_nsfw":true,"params":{}}""")

        assertEquals(true to false, CensorshipRecoveryPolicy.targetToggledNsfw(sfwJob))
        assertEquals(false, CensorshipRecoveryPolicy.resolveOriginalNsfw(uncensoredSfwJob))
        assertEquals(true to false, CensorshipRecoveryPolicy.targetToggledNsfw(uncensoredSfwJob))
        assertEquals(false to true, CensorshipRecoveryPolicy.targetToggledNsfw(conflictingJob))
        assertEquals(
            StyleContractEngine.normalizeNsfwFlags(nsfw = true, censorNsfw = true),
            CensorshipRecoveryPolicy.resolveOriginalNsfw(conflictingJob).let { it to !it },
        )
    }
}
