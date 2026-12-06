# CRITICAL: ComposeCleanupRule is Mandatory for Robolectric Compose Tests

- **Why it is needed**: Robolectric calls `ShadowPausedLooper.resetLoopers()` between tests, which discards pending Main-Looper and Choreographer callbacks while the static singleton `AndroidUiDispatcher.Main` still retains `scheduledTrampolineDispatch` / `scheduledFrameDispatch` as `true`.
- **Consequence**: Without `ComposeCleanupRule` (or equivalent draining/resetting), subsequent tests hang or throw `AppNotIdleException` after 60 seconds because the dispatcher stays permanently muted.
- **Rule**: Always include `ComposeCleanupRule` via `RuleChain` on any Robolectric test class that uses Jetpack Compose UI testing (`createComposeRule()`).
