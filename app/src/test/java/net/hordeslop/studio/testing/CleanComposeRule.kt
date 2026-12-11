package net.hordeslop.studio.testing

import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import net.hordeslop.studio.ui.ComposeCleanupRule
import org.junit.rules.RuleChain
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * [ComposeContentTestRule] wrapped in [ComposeCleanupRule] via [RuleChain] so Robolectric Compose
 * UI tests always drain and reset `AndroidUiDispatcher.Main` before and after each test without
 * repeating `RuleChain` boilerplate.
 */
class CleanComposeRule(
    private val delegate: ComposeContentTestRule = createComposeRule(),
    private val cleanupRule: ComposeCleanupRule = ComposeCleanupRule(),
) : ComposeContentTestRule by delegate {

    private val chain: RuleChain = RuleChain
        .outerRule(cleanupRule)
        .around(delegate)

    override fun apply(base: Statement, description: Description): Statement =
        chain.apply(base, description)
}

fun createCleanComposeRule(): CleanComposeRule = CleanComposeRule()
