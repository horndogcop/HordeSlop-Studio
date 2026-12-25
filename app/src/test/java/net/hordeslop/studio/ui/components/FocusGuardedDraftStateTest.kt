package net.hordeslop.studio.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FocusGuardedDraftStateTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun guardsEditsWhileFocusedCommitsOnceOnDoneAndBlurAndNormalizesOnCommit() {
        var externalValue by mutableStateOf("alice")
        var externalCount by mutableStateOf("5")
        val committedNames = mutableListOf<String>()
        val committedCounts = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                val nameState = rememberFocusGuardedDraftState(
                    externalValue = externalValue,
                    onCommit = { committedNames += it },
                )
                val countState = rememberFocusGuardedDraftState(
                    externalValue = externalCount,
                    normalizeBeforeCommit = { raw ->
                        (raw.toIntOrNull()?.coerceIn(1, 30) ?: 5).toString()
                    },
                    onCommit = { committedCounts += it },
                )
                Column {
                    BlurCommitTextField(
                        state = nameState,
                        modifier = Modifier.testTag("name_field"),
                    )
                    BlurCommitTextField(
                        state = countState,
                        modifier = Modifier.testTag("count_field"),
                    )
                    OutlinedTextField(
                        value = "",
                        onValueChange = {},
                        modifier = Modifier.testTag("other_field"),
                    )
                }
            }
        }

        // Unfocused external sync applies immediately
        composeTestRule.runOnIdle { externalValue = "bob" }
        composeTestRule.onNodeWithTag("name_field").assertTextEquals("bob")

        // While focused, upstream updates must not clobber the draft
        composeTestRule.onNodeWithTag("name_field").performClick()
        composeTestRule.onNodeWithTag("name_field").performTextClearance()
        composeTestRule.onNodeWithTag("name_field").performTextInput("charlie")
        composeTestRule.runOnIdle { externalValue = "server-override" }
        composeTestRule.onNodeWithTag("name_field").assertTextEquals("charlie")

        // Focus loss commits once
        composeTestRule.onNodeWithTag("other_field").performClick()
        composeTestRule.runOnIdle { assertEquals(listOf("charlie"), committedNames) }

        // IME Done commits once (no double-commit on focus clear) and normalizes numeric value
        composeTestRule.onNodeWithTag("count_field").performClick()
        composeTestRule.onNodeWithTag("count_field").performTextClearance()
        composeTestRule.onNodeWithTag("count_field").performTextInput("99")
        composeTestRule.onNodeWithTag("count_field").performImeAction()
        composeTestRule.runOnIdle { assertEquals(listOf("30"), committedCounts) }
        composeTestRule.onNodeWithTag("count_field").assertTextEquals("30")
    }
}
