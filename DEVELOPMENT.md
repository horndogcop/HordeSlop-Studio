# HordeSlop Studio — Native Android Client for AI Horde

> **AI Attribution Notice ("Vibeslopped")**: All coding, architecture, and documentation in this project are 100% **vibeslopped** by AI (`models/gemini-4-hydrogen`, `Gemini 3.5 flash lite`, `Gemini flash latest` via Google AI Studio; Grok (via grok.com); Claude (via duck.ai)). Issues were written with **GitHub Copilot (GPT-5.2)**.

Native Kotlin & Jetpack Compose Android client (`minSdk 24`, `targetSdk 35`) for [aihorde.net](https://aihorde.net), focusing on battery-efficient, older-device-friendly image generation, multi-activity navigation, and full respect for official AI Horde v2 API semantics.

> **Current Snapshot (`main`)**: `versionName` `0.9.1-beta` (latest release tag `v0.9.0-beta`), Room DB schema `v10` (`MIGRATION_1_2`–`MIGRATION_9_10`), 75 Kotlin source files in `app/src/main/java`, and 97 test files (595 `@Test` methods) in `app/src/test/java`.

## Implemented Architecture & Features

### 1. Multi-Activity Navigation & Chrome
- **Exported Multi-Activity Entry Points** (`ui/activities/ExportedActivities.kt`, `AndroidManifest.xml`):
  - `ImageGenActivity`, `GalleryActivity`, `UserActivity`, `SettingsActivity`, and `WorkersActivity` (plus Tier 2 stubs `ModelsActivity`, `StylesActivity`, `TextStylesActivity`, `TextGenActivity`, `AlchemistActivity`) sharing reactive UI state and switchable **Bottom Bar (default)**, **Menu Drawer**, and **Adaptive Rail** chrome (`HordeScaffold.kt`).
  - `BaseHordeActivity` provides centralized `onNewIntent` handling that invokes both `handleIncomingIntent` and `dispatchIncomingIntent` across all secondary `singleTask` activities, handling deep-link metadata routing to `ImageGenActivity`, `ACTION_SET_WALLPAPER` dispatch, and single-activity mode navigation (**default**, `useSeparateActivities = false`, with optional separate-window launching in Settings). Secondary activities use an explicit `ViewModelProvider.Factory` bound to the activity's `application` instance.
- **Switchable Launcher Icon** (`LauncherIconManager.kt`): `<activity-alias>` switching between **Robot Placeholder (default)**, **Haidra Logo**, and 10 custom adaptive icons (Crystal Orb, Slime Cube, Slime Pencil, Skull Bucket, Prism Slime, Slime Camera, Cloud Frame, Sunset Gear, Paint Frame, Cauldron) with explicit non-affiliation notice. All 12 foreground drawables are strictly sized within the 66dp safe-zone circle on the 108dp x 108dp canvas per Android adaptive icon guidelines.
- **Shared Intent Chooser & URL Sanitization** (`IntentChooserHelper.kt`, `GenerationUrlParser.kt`): `IntentChooserHelper` encapsulates `PackageManager` activity querying, self-package exclusion (`Intent.EXTRA_EXCLUDE_COMPONENTS` on API 24+), and chooser intent building. Defunct and unrelated domains (`stableui.org`, `stableui.net`) are excluded from manifest intent-filters and parser detection while retaining active AI Horde and GitHub Pages origins.

### 2. Creation Studio (`StudioScreen.kt`, `StudioModals.kt`, `StyleContractEngine.kt`)
- 10 starter template prompts (`TemplatePrompts.kt`) picked at random on startup and Trash reset.
- Collapsible sections: Prompt, Models & Style, Sampling, persisted Advanced, and LoRAs & Embeddings.
- Generate bar below Sampling (or pinned Top / Bottom) with responsive Phone vs Tablet/Landscape layout and automatic `>20` request batch splitting (`n <= 20`).
- Logarithmic Steps (`1..50` slider centered on `suggestedMinSteps..suggestedMaxSteps`, `100` manual), logarithmic CFG (`1..20` slider centered on `suggestedMinCfg..suggestedMaxCfg`, fading negative prompt at `CFG = 1`), Clip Skip slider + input (`1..12`), yellow/red zone color indicators, wide-layout side-by-side Seed + Scheduler, and linear `Face Fixer Strength` (`0.00..1.00`, `0.05` step).
- Logarithmic sliders dynamically center on active suggested value ranges (`SliderMath.kt`: model-specific `suggestedMinSteps..suggestedMaxSteps` and `suggestedMinCfg..suggestedMaxCfg`, plus default `0.0..1.5` LoRA/TI strength bounds, safely clamping edge/inverted bounds), keeping recommended sweet spots centered on the slider track while preserving non-linear precision.
- **Prompt History & Favorites** (`HistoryFavoritesDialog`, `MainViewModel.kt`): Applying a history record (`applyingHistoryRecord` / `applyHistoryRecord`) updates only `prompt` and `negativePrompt` (preferring `rawPrompt`/`rawNegativePrompt` and unexpanding legacy client styles without changing active Studio styles or settings), skipping `hydrateAttachedLoras()`, with search, preview, and `>= 48.dp` touch accessibility (`#421`).
- **Model & Style Pickers** (`StudioModals.kt`, `ModelBaselines.kt`, `PseudoModels.kt`):
  - Card-tap vs name-tap interaction: In selectable modal and browser views, tapping anywhere on a model card (`model_card_*`) or style card (`style_card_*`) selects/toggles the item; tapping the dedicated name button (`model_name_button_*`, `style_name_button_*` with inline info icon and `>= 48.dp` touch target) opens the inspection details modal without triggering selection.
  - Auto-dismiss on single selection: `ModelPickerDialog` closes automatically when selecting a model or pseudo-model with multi-model mode disabled (matching `StylesPickerDialog`), while remaining open in multi-model mode (`#424`).
  - Simplified Models filter: The Models modal and fullscreen page only display the **Pseudo-models** filter checkbox (regular models are always shown); pseudo-models are excluded completely from Styles.
  - **True Baseline Classification & Pseudo-Models** (`#419`, `#381`):
    - `ModelBaselines` (`ModelBaselineKind`) classifies models across `SD 1.5`, `SD 2.x`, `Standard SDXL`, `Pony`, `Illustrious`, `NoobAI`, `Flux.1`, `Stable Cascade`, `Z-Image Turbo`, `Qwen-Image`, `Anima`, `Krea`, `MOSS-Image`, and `Other`, including hidden Illustrious/NoobAI checkpoints and unreferenced Horde models.
    - `PseudoModel` replaces legacy style-based entries with baseline selectors: `Let Horde Decide`, `Random Model`, `SD 1.5`, `SD 2.x`, `SDXL`, `Pony`, `Illustrious`, and `NoobAI` (with MP-locked starting resolutions, Clip Skip `2` defaults for Pony/Illustrious/NoobAI, and legacy alias resolution).
    - Studio hides Clip Skip controls and omits `clip_skip` from request JSON whenever all selected models exclude Clip Skip.
    - Persisted `pinNonSdModels` setting under `Settings -> Interface & Controls` (and portable backups) pins non-SD architectures below pseudo-models.
  - **Model Availability & Offline Caching** (`ModelCacheManager.kt`, `HordeModelAvailability`, `ModelReferenceRepository.kt`, `HordeApiService.kt`) (`#426`):
    - Cross-checks `/v2/status/models` (`HordeModelStatusService`) with active online workers from `/v2/workers` (`getWorkersPage`).
    - Tolerant `ActiveModelDtoSerializer` handles float numeric counts/ETA, whitespace trimming, and lowercase `type` normalization.
    - `ModelCacheManager` persists and restores model catalog snapshots on offline or transient failures without clobbering live/cached worker counts; `availabilityKnown` distinguishes unknown/stale availability from confirmed `0` active workers.
    - Zero-worker models remain selectable, inspectable, and requestable. `StudioScreen` displays selected-model availability with a retry affordance when stale, and pseudo-model summaries distinguish active model count from total worker count.
  - Styles API + `AI-Horde-Styles` contract engine locking style-governed fields and omitting unchanged parameters; compact styles browser with inline search, category filter chips, and icon reset.
- **Responsive Size Modal** (`SizePickerDialog`, `SizeMathEngine.kt`):
  - Enforces `64px` multiples with Width/Height swap, Aspect Ratio + Megapixel presets, and max-width clamping for tablet screens.
  - Aspect Ratio and Target Resolution (MP) locking via `LockToggleIconButton`, dynamic Custom AR & Custom Target Resolution chips that highlight when unlocked and update with dimension changes, and persisted `lockedAspectRatio` / `lockedTargetMp`.
  - Symmetrical locked ratio and megapixel dimension math unified in `SizeMathEngine` (`computeOtherDimensionForLockedRatio`, `computeOtherDimensionForLockedMp`).
- **Clipboard & Asset Management**:
  - `ClipboardHelper` (`ClipboardHelper.kt`): Centralized safe primary text reading with whitespace trimming and null/empty clip handling across Studio prompt/negative paste, API key entry, and URL dialogs.
  - Ordered Civitai LoRAs (up to 5, UI order preserved, `modelVersionId`, collapsible to name only, inline weight sliders on Tablet, italicized *all*/*random* triggers sent as plain `"all"`/`"random"` to `inject_trigger` or comma-joined triggers, `API` vs `+ Prompt`/`+ Neg` targeting, omitting `(trigger:1.0)` on Anima/Krea/turbo models) & Embeddings / TIs (up to 5, `(embedding:modelId:weight)`, `sd15`/`sd21`/`SDXL` filter, `-5..+5` log weight slider, `API` toggle).

### 3. Network, Rate Limiting & Background Services
- **Two-Tier Smart Rate Limiting & Response Caching** (`HordeRateLimitConfig.kt`, `HordeRateLimitGovernor.kt`, `HordeRateLimiter.kt`, `HordeResponseCache.kt`):
  - Endpoint sliding-window buckets (`EndpointBucketId`) paired with a global token bucket (`HordeRateLimitBudget`), scaled proportionally by `maxConcurrentRequests` (custom servers use relaxed automatic limits).
  - Four priority lanes (`PriorityLane`): `CRITICAL_MUTATIONS` (Lane 1, bypasses backpressure), `HARVEST_AND_SUBMIT` (Lane 2, bypasses backpressure), `ACTIVE_JOB_TRACKING` (Lane 3), and `BACKGROUND_METADATA` (Lane 4, shed under backpressure when active jobs are high).
  - Continuous calibration from `X-RateLimit-Limit`, `X-RateLimit-Remaining`, and `X-RateLimit-Reset` response headers, plus `429` circuit-breaker recovery (pausing Lanes 2–4 while keeping Lane 1 open) and exponential retry backoff.
  - `HordeResponseCache` caches eligible HTTP responses to reduce redundant API traffic.
- **Weighted Priority Polling** (`WeightedPollingScheduler.kt`, `HordeJobService.kt`, `OutsideCollectorService.kt`):
  - Single weighted scheduler scores poll candidates with monotonic job age conversion (`SystemClock.elapsedRealtime()`, `#455`) to prevent clock-skew negative ages and ensure reliable reconciliation/fallback polling.
  - Batch reconciliation via `/find_user` and dismissed-job syncing while the visible queue is paused.
- **Deduplicated API & Repository Pipelines** (`#300`):
  - Unified `CivitaiImageDto` with shared `isMature(modelNsfw)` helper, shared `GenerationProgressDto` interface across `GenerationCheckDto` and `GenerationStatusDto`, parameterized Civitai LoRA/TI search & DTO mapping, and shared `pollJob`, `resolveStatusPollTransition`, `callGenerationApi`, and `parseHttpErrorBody` helpers.
- Synchronous `AppContainer` settings mutation (`mutateSettingsAndPersistAndAwait`) ensuring API key, base URL, and concurrency/rate settings apply synchronously before network refreshes or catalog updates fire.
- Immediate server request cancellation for in-flight async submissions cancelled by the user.
- HTTP ETag caching (`If-None-Match` -> `304 Not Modified`) for raw GitHub style and preview catalogs.
- `HordeJobService` and `OutsideCollectorService` background services with `/v2/generate/check/{id}` -> `/v2/generate/status/{id}` polling, pausable queue, post-cancel partial recovery, 4 Android notification channels (`NotificationChannels.kt`), runtime `POST_NOTIFICATIONS` permission requesting on Android 13+, background start guards on Android 12+, and automatic shutdown when queue empties.
- `WebpStorageManager` saving genuine **WebP** images with EXIF metadata (`ExifInterface`) to SAF folders or `Downloads/HordeSlop Studio`.
- **Workers Browser & Management** (`WorkersScreen.kt`, `HordeWorkerModals.kt`) (`#425`):
  - Split Workers browser into fullscreen (`WorkersScreen`, `WorkersActivity`, `ActivityDestination.WORKERS`) and modal (`WorkersManagementModal`) views sharing `WorkersBrowserContent`.
  - All Workers directory forwards AI Horde API query parameters (`type`, `name_contains`, `online`, `owner_id`, `team_id`, `model`, `sort`) to `/v2/workers/page` with cursor pagination, server total counts, and full filter/sort parity in the legacy `/v2/workers` `404` fallback.
  - Supports `WorkerSortOption` (`UPTIME`, `REQUESTS_FULFILLED`, `KUDOS_REWARDS`, `NAME`), exact model filter with dropdown picker, team dropdown filter, owner user ID filter, collapsible filter panel (`CollapsibleSectionHeader`, `>= 48.dp` targets), active filter clear chips, user ID lookup (`12345` or `name#12345`), and `"View Workers"` shortcuts from `TeamsManagementModalContent` and `ModelInfoDialog`.
  - Read-only protection for public workers (`HordeManagementPolicy.canManageWorker`).
  - Interactive `StatTile`s in `HordeStatusCard` route to filtered All Workers (`Image Workers`, `Text Workers`), while `AccountSectionCard` and `UserProfileModal` route to My Workers.
- **Horde Status & Account Screen Cleanliness** (`UserAndStubScreens.kt`, `HordeModals.kt`):
  - Styles and Teams moved to interactive `StatTile`s (`horde_status_styles_tile`, `horde_status_teams_tile`) on `HordeStatusCard`, removing the redundant Workers button and row from `AccountSectionCard`.

### 4. Security & Credential Management
- Segregated credential storage: `horde_api_key` and `civitai_api_key` reside in a dedicated `hordeslop_studio_credentials` DataStore, explicitly excluded from Android Cloud Backups and device transfers via `backup_rules.xml` and `data_extraction_rules.xml`.
- Context-Scoped SettingsDataStore: `SettingsDataStore` instances are thread-safely cached and scoped per `applicationContext` (`ConcurrentHashMap` + `writeMutex`), preventing cross-test DataStore data pollution in Robolectric test suites.
- External Image Import JSON Sanitization: `HordecraftRepository.buildImportStatusJson` uses `kotlinx.serialization.json.buildJsonObject` instead of raw string interpolation, preventing JSON corruption or injection when imported image metadata contains quotes, backslashes, or control characters.
- WebView download sanitization and directory traversal prevention (`resolveContainedFile`) for pre-API 29 `Downloads` and `cacheDir/shared_images`, with JS bridge scoped strictly to trusted HTTPS AI Horde domains.
- Bounded database backup temp and rollback snapshots constrained in `cacheDir`.

### 5. Domain & Container Parsing Architecture (`net.hordeslop.studio.domain`)
- `ImageFormatDetector` & `PayloadCodec`: Centralized binary magic-byte detection, MIME/extension mapping, Base64 codecs, and bounded Deflate/Inflate decompression with 25MB zip-bomb limits and native `Inflater.end()` leak protection.
- `ImageContainerScanner`: Centralized 64-bit bounds/overflow-safe traversal across PNG chunks (IHDR, tEXt, zTXt, iTXt), WebP RIFF chunks (VP8, VP8X, EXIF, XMP), and JPEG segments (COM, SOF0-SOF3, SOS/EOI) used by `ImageMetadataExtractor` and `ImageMetadataStripper`.
- `ImageMetadataExtractor`: Extracts metadata and parses generator parameters for WebP, PNG, and JPEG, supporting AI Horde, Automatic1111 (`parameters`), ComfyUI (`prompt`/`workflow` JSON), and EXIF tags.
- `ImageMetadataStripper`: In-memory container chunk stripping for privacy-first sharing across WebP, PNG, and JPEG.
- `ImageMetadataParameterFormatter`: Formats parsed parameters into clean human-readable summaries or structured JSON.
- `HordeJson`: Centralized shared `Json` configuration singletons (`lenientJson`, `strictJson`) and safe primitive extractors.

### 6. Gallery, Viewer Capabilities & Error Retention (`GalleryScreen.kt`, `GalleryViewerCapabilities.kt`, `CensorshipRecoveryPolicy.kt`)
- Clean grid, Request ID & Favorites filters, `HorizontalPager` swipeable viewer with clamped page alignment and deletion handling, tap-to-toggle fullscreen HUD, immediate Reroll (seed cleared), Use settings, WebP/JSON export & share, and optional file deletion prompt.
- **Persisted Gallery Filter State** (`#409`): `GalleryFilterPreferences` (`searchQuery`, `favoritesOnly`, `filterState`, `nsfwDisplayModeKey`) persisted via `SettingsDataStore` / `AppContainer` so leaving and returning to Gallery preserves active filters and NSFW display mode.
- **NSFW Detection & Manual Override** (`#405`, `#420`): Detects `gen_metadata` `information`/`nsfw` fields during NSFW and censorship evaluation; supports manual per-image NSFW overrides (`apiNsfw`, `nsfwOverride` on `saved_images`, `MIGRATION_8_9`) directly from the Gallery viewer menu.
- **Capability-Driven Viewer Actions & Censorship/CSAM Recovery** (`#406`, `#407`): `GalleryViewerCapabilities` governs viewer menus and pills uniformly for saved images, censored NSFW entries, and CSAM entries; `CensorshipRecoveryPolicy` and `GenerationShareEncoder` expose applicable explanation cards, share/JSON/curl actions, toggled-NSFW reroll/Studio handoff, and eligible `clip_skip = 2` reruns.
- **Studio Queue vs Gallery Error Retention** (`#422`): `studioDismissed` on `active_jobs` (`MIGRATION_9_10`) separates Studio queue dismissal (`studioJobsFlow`) from Gallery error retention (`activeJobsFlow`), so "Clear done" or per-card clear on Studio removes `FAILED`/`EXPIRED` items from Studio while keeping them visible in Gallery Errors until explicitly deleted from Gallery.
- **Expired Metadata Preservation & Viewer Guards** (`#423`): Separates `requestNotFound` and `checkNotFound` flags so a `/generate/request` `404` alongside a live `/generate/check` snapshot never falsely marks a job `EXPIRED`; validates meaningful request payload keys before storing, caching, or enabling JSON/curl/retry/Studio actions; uses a bounded LRU cache for request parameters and batched job loads in `fetchLiveRemoteGenerations`; eliminates synthetic `"Request <id>"` fallback prompts across Gallery UI and Studio imports; preserves `dismissed` state during background metadata backfill and keeps last wait/queue estimate on `EXPIRED` transitions; guards `buildResubmitJob` against empty metadata.
- Background-threaded I/O: Metadata extraction from URIs (`extractFromUri`) and JSON export writes (`saveJsonExportToUri`) offloaded to `Dispatchers.IO` with in-app banner feedback.
- `ImageInspectionModal.kt`: Detailed metadata inspector for local and external images.
- Semantics Tagging Hygiene: Unique test tags (such as `gallery_viewer_prompt_text` in `GalleryViewerModal`) prevent semantics node collisions between overlay modals and background grid cards.

### 7. Database, Settings & Shared UI Primitives
- **Room Database (`v10`)** (`HordecraftDatabase.kt`, `DatabaseBackup.kt`):
  - Full migration chain `MIGRATION_1_2` through `MIGRATION_9_10`, including `MIGRATION_7_8` (indexes on `saved_images` and `active_jobs`), `MIGRATION_8_9` (`saved_images.apiNsfw`, `saved_images.nsfwOverride`), and `MIGRATION_9_10` (`active_jobs.studioDismissed`).
  - `ActiveJobSummary` projections avoid full-table scans during background polling loops.
  - Portable `DatabaseBackup` round-trips `pinNonSdModels`, `apiNsfw`, `nsfwOverride`, and `studioDismissed`.
- **Shared Compose UI Primitives** (`ui/components/HordeCommonComponents.kt`, `#303`):
  - `HordeToastBanner`, `ConfirmDeleteDialog`, `HordeCheckboxRow`, `CollapsibleSectionHeader`, and `ResponsiveTwoColumnGrid` (`>= 48.dp` touch targets) shared across `StudioScreen`, `GalleryScreen`, `SettingsScreen`, `UserScreen`, `HordeModals`, and `HordeWorkerModals`.
- **Settings Screen Layout** (`SettingsScreen.kt`, `SettingsComponents.kt`, `#361`):
  - Removed standalone server selection card and manual rate slider; folded the expandable server address editor (with inline apply and reset-to-default) into `HORDE_KEY_CARD`.
  - Section 1 card order: `API Key` + smart rate-limit info (Row 1), `Max Concurrent Requests` + `Background Collector` (Row 2), `Open Supported Links` (Row 3).
  - `ResponsiveActionButtonPair` centralizes responsive stacked-column vs equal-weight-row layouts for narrow breakpoints across Styles Repo, Storage, and Database backup action pairs.
- Thread-safe `ModelReferenceRepository` cache and memory-bounded Coil `ImageLoader`.
- Structured concurrency: strict propagation of `CancellationException` across suspending repository, service, and ViewModel layers.

### 8. Testing Architecture (`net.hordeslop.studio.testing`)
- Shared test doubles: `FakeHordeApiService`, `FakeCivitaiApiService`, and `TestRepositoryHarness` for fast repository tests without copy-pasting API stubs.
- Unified `createCleanComposeRule()` wrapping `ComposeCleanupRule` and `createComposeRule()` to prevent static looper leaks in Robolectric Compose tests (see `NOTE_COMPOSE_CLEANUP.md`).
- CI Robolectric artifact caching aligned with `libs.versions.toml` (`17-robolectric-16653203-i7`).
- Robolectric SDK 35 Alignment: Standardized Robolectric test configurations on SDK 35 (`@Config(sdk = [35])`). `WallpaperTest` provides a scoped `@Implements(WallpaperManager::class)` shadow `CompatShadowWallpaperManager` to prevent reflection crashes with missing API 36 classes under JDK 17.
- Targeted test ignoring: specific flaky intent routing and wallpaper test assertions (`ordinaryProviderPageRoutesToExternalBrowserExcludingSelf` in `MetadataApplyAndManifestRoutingTest` and `galleryActivityHandlesSetWallpaperOnNewIntent` in `SecondaryActivitiesOnNewIntentTest`) are currently annotated with `@Ignore`.
- Intent lifecycle & deep-link test architecture: `BaseHordeActivity.onNewIntent` routes incoming intents via `dispatchIncomingIntent()` and `handleIncomingIntent` without redundant duplicate invocations; tests idle the main looper (`shadowOf(Looper.getMainLooper()).idle()`) after `controller.newIntent(...)` to ensure intent state propagation under Robolectric's paused looper mode.
- Asynchronous Room and ViewModel testing: tests synchronizing on background deletions and subsequent flow/UI emissions poll actual DAO queries, StateFlow values, and Semantics tree state while pumping `Looper.getMainLooper()` inside `waitUntil` to prevent deadlocks under Robolectric paused looper mode.
- Concise test naming convention: `@Test` method names maintain clear, descriptive, and concise titles avoiding unwieldy run-on sentences.

## Build & Run

Open the repository root (`hordeslop-studio/`) in **Android Studio Ladybug+** (Apache-2.0 / Unlicense, AGP `9.5.3`, Kotlin `2.5.0`, JDK `17`, Gradle wrapper `9.9.4`, `minSdk 24`, `targetSdk 35`).

- `versionName` defaults to `0.9.1-beta`; `versionCode` defaults to `git rev-list --count HEAD + 10` (fallback `360`).
- GitHub Actions workflows (`android-build.yml`, `release.yml`, `run-tests.yml`) run with Gradle `9.9.2`, a 15-minute job timeout, Robolectric artifact caching (`17-robolectric-16653203-i7`), while `app/build.gradle.kts` enables per-test Gradle `testLogging` (`started`, `passed`, `skipped`, `failed`).

Run unit tests locally with Gradle once Android SDK / JDK 17 is configured:

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Roadmap & Project Board

All MVP milestones and difficulty-ordered Future Plans (Tiers 1–5) are tracked on the [HordeSlop Studio Roadmap Project](https://github.com/users/horndogcop/projects/1).

Upcoming Tier 2 wallpaper plans include **Muzei Live Wallpaper integration** and an **Android wallpaper provider**.

## License

Dual-licensed under the **Apache License, Version 2.0** (`Apache-2.0`) or **The Unlicense** (`Unlicense`) at your option.
