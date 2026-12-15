package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.ui.ComposeCleanupRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h5000dp-mdpi")
class SeedInputClearButtonUiTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun wideLayoutClearButtonClearsSeedToBlank() {
        val vm = MainViewModel(app)
        vm.updateSeed("987654321")

        composeTestRule.setContent {
            val studioState by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studioState,
                    settings = AppSettings(),
                    history = emptyList(),
                    jobs = emptyList(),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("studio_header_advanced").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("studio_seed_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("987654321").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_seed_clear_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("", vm.studio.value.seed)
        composeTestRule.onNodeWithText("987654321").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h5000dp-mdpi")
    fun compactLayoutClearButtonClearsSeedToBlank() {
        val vm = MainViewModel(app)
        vm.updateSeed("123456789")

        composeTestRule.setContent {
            val studioState by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studioState,
                    settings = AppSettings(),
                    history = emptyList(),
                    jobs = emptyList(),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("studio_header_advanced").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("studio_seed_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("123456789").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_seed_clear_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("", vm.studio.value.seed)
        composeTestRule.onNodeWithText("123456789").assertDoesNotExist()
    }

    @Test
    fun clearButtonIsDisabledAndDoesNotClearWhenPseudoLocked() {
        val vm = MainViewModel(app)
        vm.updateSeed("424242")

        composeTestRule.setContent {
            val studioState by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                StudioScreen(
                    vm = vm,
                    studio = studioState.copy(
                        selectedModels = listOf(PseudoModel.RANDOM_MODEL.displayName),
                    ),
                    settings = AppSettings(),
                    history = emptyList(),
                    jobs = emptyList(),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("studio_header_advanced").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("studio_seed_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_seed_clear_button")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("424242", vm.studio.value.seed)
    }
}
