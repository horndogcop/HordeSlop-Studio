package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.NewsImportance
import net.hordeslop.studio.domain.NewsItem
import net.hordeslop.studio.domain.NewsSource
import net.hordeslop.studio.domain.NewsUiState
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h1600dp-mdpi")
class MainHubNewsUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun studioItem(
        id: String = "studio-1",
        title: String = "Support AI Horde",
        importance: NewsImportance = NewsImportance.INFORMATION,
        date: String = "2026-12-22",
    ): NewsItem = NewsItem(
        id = id,
        source = NewsSource.HORDE_SLOP_STUDIO,
        title = title,
        body = "Consider supporting on [Haidra](https://haidra.net/donate/).",
        datePublishedRaw = date,
        sortEpochDay = 20_809L,
        importanceLabel = importance.displayLabel,
        importance = importance,
        tags = listOf("ai-horde", "support"),
        moreInfoUrls = listOf("https://haidra.net/donate/"),
    )

    private fun hordeCrisisItem(
        id: String = "horde-crisis-1",
        title: String = "Worker outage",
        date: String = "2026-12-23",
    ): NewsItem = NewsItem(
        id = id,
        source = NewsSource.AI_HORDE,
        title = title,
        body = "Investigating elevated latency across image workers.",
        datePublishedRaw = date,
        sortEpochDay = 20_810L,
        importanceLabel = "Crisis",
        importance = NewsImportance.CRISIS,
        tags = listOf("outage"),
    )

    @Test
    fun newsCardRendersBetweenMoreToolsAndPlannedWithBadges() {
        val state = NewsUiState(
            items = listOf(hordeCrisisItem(), studioItem()),
            hasLoadedOnce = true,
        )
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(800.dp).height(1200.dp)) {
                    MainHubScreen(
                        userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                        activeJobs = emptyList(),
                        savedImageCount = 0,
                        apiBaseUrl = "https://aihorde.net/api/v2",
                        onOpenDestination = {},
                        newsState = state,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val moreToolsBounds = composeTestRule.onNodeWithText("More Tools").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val newsBounds = composeTestRule.onNodeWithTag("main_hub_news_card").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val plannedBounds = composeTestRule.onNodeWithTag("main_hub_planned_section").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        assertTrue(newsBounds.top > moreToolsBounds.bottom)
        assertTrue(newsBounds.bottom < plannedBounds.top)

        composeTestRule.onNodeWithText("AI Horde").assertIsDisplayed()
        composeTestRule.onNodeWithText("Crisis").assertIsDisplayed()
        composeTestRule.onNodeWithText("Worker outage").assertIsDisplayed()
        // Tall viewport shows the News card, so the top banner stays hidden.
        composeTestRule.onNodeWithTag("main_hub_news_banner").assertDoesNotExist()
    }

    @Test
    fun offScreenBannerDismissesPerItemAndReappearsForNewLatestItem() {
        var currentState by mutableStateOf(
            NewsUiState(
                items = listOf(studioItem(id = "item-1", title = "First announcement")),
                hasLoadedOnce = true,
            ),
        )
        var dismissedId by mutableStateOf("")

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(340.dp)) {
                    MainHubScreen(
                        userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                        activeJobs = emptyList(),
                        savedImageCount = 0,
                        apiBaseUrl = "https://aihorde.net/api/v2",
                        onOpenDestination = {},
                        newsState = currentState,
                        dismissedNewsItemId = dismissedId,
                        onDismissNewsItem = { id -> dismissedId = id },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("main_hub_news_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("main_hub_news_banner_dismiss").performClick()
        composeTestRule.waitForIdle()

        assertEquals("item-1", dismissedId)
        composeTestRule.onNodeWithTag("main_hub_news_banner").assertDoesNotExist()

        // Updating with a different latest item causes the banner to reappear.
        currentState = NewsUiState(
            items = listOf(
                hordeCrisisItem(id = "item-2", title = "Urgent update"),
                studioItem(id = "item-1", title = "First announcement"),
            ),
            hasLoadedOnce = true,
        )
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("main_hub_news_banner").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Urgent update") and hasAnyAncestor(hasTestTag("main_hub_news_banner")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Crisis") and hasAnyAncestor(hasTestTag("main_hub_news_banner")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun modalSheetFiltersBySourceShowsErrorsAndTriggersForceRefresh() {
        val refreshCalls = mutableListOf<Boolean>()
        val state = NewsUiState(
            items = listOf(hordeCrisisItem(), studioItem()),
            sourceErrors = mapOf(NewsSource.AI_HORDE to "Request timed out"),
            hasLoadedOnce = true,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                NewsFeedModalSheet(
                    newsState = state,
                    onRefresh = { force -> refreshCalls += force },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("news_modal_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("news_modal_source_error").assertIsDisplayed()
        composeTestRule.onNodeWithText("Worker outage").assertIsDisplayed()
        composeTestRule.onNodeWithText("Support AI Horde").assertIsDisplayed()

        composeTestRule.onNodeWithTag("news_filter_horde_slop_studio").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Support AI Horde").assertIsDisplayed()
        composeTestRule.onNodeWithText("Worker outage").assertDoesNotExist()

        composeTestRule.onNodeWithTag("news_filter_ai_horde").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Worker outage").assertIsDisplayed()
        composeTestRule.onNodeWithText("Support AI Horde").assertDoesNotExist()

        composeTestRule.onNodeWithTag("news_modal_refresh_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(true), refreshCalls)
    }
}
