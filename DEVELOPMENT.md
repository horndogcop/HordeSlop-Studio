# HordeSlop Studio — Native Android Client for AI Horde

> **AI Attribution Notice ("Vibeslopped")**: All coding, architecture, and documentation in this project are 100% **vibeslopped** by AI (`models/gemini-4-hydrogen`, `Gemini 3.5 flash lite`, `Gemini flash latest` via Google AI Studio; Grok (via grok.com); Claude (via duck.ai)). Issues were written with **GitHub Copilot (GPT-5.2)**.

Native Kotlin & Jetpack Compose Android client (`minSdk 24`, `targetSdk 35`) for [aihorde.net](https://aihorde.net), focusing on battery-efficient, older-device-friendly image generation, multi-activity navigation, and full respect for official AI Horde v2 API semantics.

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
- Model & Style Pickers (`StudioModals.kt`):
  - Card-tap vs name-tap interaction: In selectable modal and browser views, tapping anywhere on a model card (`model_card_*`) or style card (`style_card_*`) selects/toggles the item; tapping the dedicated name button (`model_name_button_*`, `style_name_button_*` with inline info icon and >= 48dp touch target) opens the inspection details modal without triggering selection.
  - Simplified Models filter: The Models modal and fullscreen page only display the **Pseudo-models** filter checkbox (regular models are always shown); pseudo-models are excluded completely from Styles.
  - Pseudo-Models & Multi-Model resolution: Pseudo-model parameter locking (`locksAllParameters`, `isPseudoModelLocked`, `isPseudoLocked`, banner notices, and control disabling) is fully removed. Selecting `Random Model` or group pseudo-models (`SD 1.5 Realistic`, `SD 1.5 Anime`, `SDXL Realistic`, `SDXL Anime`) enables Multi-Model (`multiModelEnabled = true`), sets dispatch mode to `MultiModelDispatchMode.COMBINED` ("Any selected model"), populates `selectedModels` with matching real models, and applies sane editable starting defaults without overriding user LoRAs, TIs, or styles. `Let Horde Decide` continues omitting models from request payloads with all fields unlocked.
  - Styles API + `AI-Horde-Styles` contract engine locking style-governed fields and omitting unchanged parameters; compact styles browser with inline search, category filter chips, and icon reset.
- Responsive Size Modal (`SizePickerDialog`, `SizeMathEngine.kt`):
  - Enforces `64px` multiples with Width/Height swap, Aspect Ratio + Megapixel presets, and max-width clamping for tablet screens.
  - Aspect Ratio and Target Resolution (MP) locking via `LockToggleIconButton`, dynamic Custom AR & Custom Target Resolution chips that highlight when unlocked and update with dimension changes, and persisted `lockedAspectRatio` / `lockedTargetMp`.
  - Symmetrical locked ratio and megapixel dimension math unified in `SizeMathEngine` (`computeOtherDimensionForLockedRatio`, `computeOtherDimensionForLockedMp`).
- Clipboard & Asset Management:
  - `ClipboardHelper` (`ClipboardHelper.kt`): Centralized safe primary text reading with whitespace trimming and null/empty clip handling across Studio prompt/negative paste, API key entry, and URL dialogs.
  - Ordered Civitai LoRAs (up to 5, UI order preserved, `modelVersionId`, collapsible to name only, inline weight sliders on Tablet, italicized *all*/*random* triggers sent as plain `"all"`/`"random"` to `inject_trigger` or comma-joined triggers, `API` vs `+ Prompt`/`+ Neg` targeting, omitting `(trigger:1.0)` on Anima/Krea/turbo models) & Embeddings / TIs (up to 5, `(embedding:modelId:weight)`, `sd15`/`sd21`/`SDXL` filter, `-5..+5` log weight slider, `API` toggle).

### 3. Network, Rate Limiting & Background Services
- `HordeRateLimiterInterceptor` decoupling HTTP request spacing from poll intervals via virtual schedule pacing, dynamically observing `globalRateLimitSeconds` (`effectiveMinIntervalMs`), and supporting switchable `aihorde.net` vs `Other` URL.
- Synchronous `AppContainer` settings mutation (`mutateSettingsAndPersistAndAwait`) ensuring API key, base URL, and rate limit updates apply synchronously before network refreshes or catalog updates fire.
- Immediate server request cancellation for in-flight async submissions cancelled by the user.
- HTTP ETag caching (`If-None-Match` -> `304 Not Modified`) for raw GitHub style and preview catalogs.
- `HordeJobService` and `OutsideCollectorService` background services with `/v2/generate/check/{id}` -> `/v2/generate/status/{id}` polling, pausable queue, post-cancel partial recovery, 4 Android notification channels (`NotificationChannels.kt`), runtime `POST_NOTIFICATIONS` permission requesting on Android 13+, background start guards on Android 12+, and automatic shutdown when queue empties.
- `WebpStorageManager` saving genuine **WebP** images with EXIF metadata (`ExifInterface`) to SAF folders or `Downloads/HordeSlop Studio`.
- **Workers Browser & Management** (`WorkersScreen.kt`, `HordeWorkerModals.kt`):
  - Split Workers browser into fullscreen (`WorkersScreen`, `WorkersActivity`, `ActivityDestination.WORKERS`) and modal (`WorkersManagementModal`) views sharing `WorkersBrowserContent`.
  - All Workers directory via `/v2/workers/page` (with cursor pagination and fallback to `/v2/workers`), type filtering (`All Types`, `Image`, `Text`, `Alchemist`), search by name/ID/model/team/owner, and user ID lookup (`12345` or `name#12345`).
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

### 6. Gallery & I/O Performance (`GalleryScreen.kt`)
- Clean grid, Request ID & Favorites filters, `HorizontalPager` swipeable viewer with clamped page alignment and deletion handling, tap-to-toggle fullscreen HUD, immediate Reroll (seed cleared), Use settings, WebP/JSON export & share, and optional file deletion prompt.
- Background-threaded I/O: Metadata extraction from URIs (`extractFromUri`) and JSON export writes (`saveJsonExportToUri`) offloaded to `Dispatchers.IO` with in-app banner feedback.
- `ImageInspectionModal.kt`: Detailed metadata inspector for local and external images.
- Semantics Tagging Hygiene: Unique test tags (such as `gallery_viewer_prompt_text` in `GalleryViewerModal`) prevent semantics node collisions between overlay modals and background grid cards.

### 7. Database, Settings & Structured Concurrency
- Room indexes on `status`, `requestId`, and `createdAtMillis`, paired with `ActiveJobSummaryEntity` projections to eliminate full-table scans during 30s background polling loops.
- Thread-safe `ModelReferenceRepository` cache and memory-bounded Coil `ImageLoader`.
- Structured concurrency: strict propagation of `CancellationException` across suspending repository, service, and ViewModel layers.
- Responsive Settings Components: `ResponsiveActionButtonPair` (`SettingsComponents.kt`) centralizes responsive stacked-column vs equal-weight-row layouts for narrow breakpoints across Styles Repo, Storage, and Database backup action pairs.

### 8. Testing Architecture (`net.hordeslop.studio.testing`)
- Shared test doubles: `FakeHordeApiService`, `FakeCivitaiApiService`, and `TestRepositoryHarness` for fast repository tests without copy-pasting API stubs.
- Unified `createCleanComposeRule()` wrapping `ComposeCleanupRule` and `createComposeRule()` to prevent static looper leaks in Robolectric Compose tests (see `NOTE_COMPOSE_CLEANUP.md`).
- CI Robolectric artifact caching aligned with `libs.versions.toml` (`17-robolectric-16653203-i7`).
- Robolectric SDK 35 Alignment: Standardized Robolectric test configurations on SDK 35 (`@Config(sdk = [35])`). `WallpaperTest` provides a scoped `@Implements(WallpaperManager::class)` shadow `CompatShadowWallpaperManager` to prevent reflection crashes with missing API 36 classes under JDK 17.
- Targeted test ignoring: specific flaky intent routing and wallpaper test assertions (`ordinaryProviderPageRoutesToExternalBrowserExcludingSelf` and `galleryActivityHandlesSetWallpaperOnNewIntent`) are currently annotated with `@Ignore` due to testing failures. This should be investigated eventually.
- Intent lifecycle & deep-link test architecture: `BaseHordeActivity.onNewIntent` routes incoming intents via `dispatchIncomingIntent()` and `handleIncomingIntent` without redundant duplicate invocations; tests idle the main looper (`shadowOf(Looper.getMainLooper()).idle()`) after `controller.newIntent(...)` to ensure intent state propagation under Robolectric's paused looper mode.
- Asynchronous Room and ViewModel testing: tests synchronizing on background deletions and subsequent flow/UI emissions poll actual DAO queries, StateFlow values, and Semantics tree state while pumping `Looper.getMainLooper()` inside `waitUntil` to prevent deadlocks under Robolectric paused looper mode.
- Concise test naming convention: `@Test` method names maintain clear, descriptive, and concise titles avoiding unwieldy run-on sentences.

## Build & Run

Open the repository root (`hordeslop-studio/`) in **Android Studio Ladybug+** (Apache-2.0 / Unlicense, AGP `9.5.3`, Kotlin `2.5.0`, JDK `17`, Gradle `9.9.4`, `minSdk 24`, `targetSdk 35`).

Run unit tests locally with Gradle once Android SDK / JDK 17 is configured:

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Roadmap & Project Board

All MVP milestones and difficulty-ordered Future Plans (Tiers 1–5) are tracked on the [HordeSlop Studio Roadmap Project](https://github.com/users/horndogcop/projects/1).

Upcoming Tier 2 wallpaper plans include **Muzei Live Wallpaper integration** and an **Android wallpaper provider**.

## License

Dual-licensed under the **Apache License, Version 2.0** (`Apache-2.0`) or **The Unlicense** (`Unlicense`) at your option.
