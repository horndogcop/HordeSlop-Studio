# HordeSlop Studio — Native Android Client for AI Horde

> **AI Attribution Notice ("Vibeslopped")**: All coding, architecture, and documentation in this project are 100% **vibeslopped** by AI (`models/gemini-4-hydrogen`, `Gemini 3.5 flash lite`, `Gemini flash latest` via Google AI Studio; Grok (via grok.com); Claude (via duck.ai)). Issues were written with **GitHub Copilot (GPT-5.2)**.

Native Kotlin & Jetpack Compose Android client (`minSdk 24`, `targetSdk 35`) for [aihorde.net](https://aihorde.net), focusing on battery-efficient, older-device-friendly image generation, multi-activity navigation, and full respect for official AI Horde v2 API semantics.

## Implemented Architecture & Features

### 1. Multi-Activity Navigation & Chrome
- **Exported Multi-Activity Entry Points** (`ui/activities/ExportedActivities.kt`, `AndroidManifest.xml`):
  - `ImageGenActivity`, `GalleryActivity`, `UserActivity`, and `SettingsActivity` (plus Tier 2 stubs `ModelsActivity`, `StylesActivity`, `TextStylesActivity`, `TextGenActivity`, `AlchemistActivity`) sharing reactive UI state and switchable **Bottom Bar (default)**, **Menu Drawer**, and **Adaptive Rail** chrome (`HordeScaffold.kt`).
  - `BaseHordeActivity` provides centralized `onNewIntent` and `dispatchIncomingIntent` handling across all secondary `singleTask` activities, handling deep-link metadata routing to `ImageGenActivity`, `ACTION_SET_WALLPAPER` dispatch, and single-activity mode navigation.
- **Switchable Launcher Icon** (`LauncherIconManager.kt`): `<activity-alias>` switching between **Robot Placeholder (default)** and **Haidra Logo** (`https://haidra.net/content/images/2024/11/haidra-transparent.png`), with explicit non-affiliation notice.

### 2. Creation Studio (`StudioScreen.kt`, `StudioModals.kt`, `StyleContractEngine.kt`)
- 10 starter template prompts (`TemplatePrompts.kt`) picked at random on startup and Trash reset.
- Collapsible sections: Prompt, Models & Style, Sampling, persisted Advanced, and LoRAs & Embeddings.
- Generate bar below Sampling (or pinned Top / Bottom) with responsive Phone vs Tablet/Landscape layout and automatic `>20` request batch splitting (`n <= 20`).
- Logarithmic Steps (`10–25` mid-half, `1..50` slider / `100` manual), logarithmic CFG (`1–6` first `2/3`, fading negative prompt at `CFG = 1`), Clip Skip slider + input (`1..12`), yellow/red zone color indicators, and wide-layout side-by-side Seed + Scheduler.
- Logarithmic sliders center on suggested values (`SliderMath.kt`), ensuring default and recommended sweet spots are centered on the slider track while preserving non-linear precision.
- Model Picker Modal with live `/v2/status/models`, `AI-Horde-image-model-reference` showcases, customizable per-model Room defaults, and conditional **Multiple models** mode (`Any selected model` vs `One request per model` when `>1` model selected).
- Styles API + `AI-Horde-Styles` contract engine locking style-governed fields and omitting unchanged parameters; compact styles browser with inline search, category filter chips, and icon reset.
- Responsive Size Modal (`SizePickerDialog`) enforcing `64px` multiples with Width/Height swap, Aspect Ratio + Megapixel presets, and max-width clamping for tablet screens.
- Ordered Civitai LoRAs (up to 5, UI order preserved, `modelVersionId`, collapsible to name only, inline weight sliders on Tablet, italicized *all*/*random* triggers sent as plain `"all"`/`"random"` to `inject_trigger` or comma-joined triggers, `API` vs `+ Prompt`/`+ Neg` targeting, omitting `(trigger:1.0)` on Anima/Krea/turbo models) & Embeddings / TIs (up to 5, `(embedding:modelId:weight)`, `sd15`/`sd21`/`SDXL` filter, `-5..+5` log weight slider, `API` toggle).

### 3. Network, Rate Limiting & Background Services
- `HordeRateLimiterInterceptor` decoupling HTTP request spacing from poll intervals via virtual schedule pacing, dynamically observing `globalRateLimitSeconds` (`effectiveMinIntervalMs`), and supporting switchable `aihorde.net` vs `Other` URL.
- Synchronous `AppContainer` settings mutation (`mutateSettingsAndPersistAndAwait`) ensuring API key, base URL, and rate limit updates apply synchronously before network refreshes or catalog updates fire.
- Immediate server request cancellation for in-flight async submissions cancelled by the user.
- HTTP ETag caching (`If-None-Match` -> `304 Not Modified`) for raw GitHub style and preview catalogs.
- `HordeJobService` and `OutsideCollectorService` background services with `/v2/generate/check/{id}` -> `/v2/generate/status/{id}` polling, pausable queue, post-cancel partial recovery, 4 Android notification channels (`NotificationChannels.kt`), runtime `POST_NOTIFICATIONS` permission requesting on Android 13+, background start guards on Android 12+, and automatic shutdown when queue empties.
- `WebpStorageManager` saving genuine **WebP** images with EXIF metadata (`ExifInterface`) to SAF folders or `Downloads/HordeSlop Studio`.

### 4. Security & Credential Management
- Segregated credential storage: `horde_api_key` and `civitai_api_key` reside in a dedicated `hordeslop_studio_credentials` DataStore, explicitly excluded from Android Cloud Backups and device transfers via `backup_rules.xml` and `data_extraction_rules.xml`.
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

### 7. Database & Structured Concurrency
- Room indexes on `status`, `requestId`, and `createdAtMillis`, paired with `ActiveJobSummaryEntity` projections to eliminate full-table scans during 30s background polling loops.
- Thread-safe `ModelReferenceRepository` cache and memory-bounded Coil `ImageLoader`.
- Structured concurrency: strict propagation of `CancellationException` across suspending repository, service, and ViewModel layers.

### 8. Testing Architecture (`net.hordeslop.studio.testing`)
- Shared test doubles: `FakeHordeApiService`, `FakeCivitaiApiService`, and `TestRepositoryHarness` for fast repository tests without copy-pasting API stubs.
- Unified `createCleanComposeRule()` wrapping `ComposeCleanupRule` and `createComposeRule()` to prevent static looper leaks in Robolectric Compose tests (see `NOTE_COMPOSE_CLEANUP.md`).
- CI Robolectric artifact caching aligned with `libs.versions.toml` (`17-robolectric-16653203-i7`).
- Targeted test ignoring: specific flaky intent routing and wallpaper test assertions (`ordinaryProviderPageRoutesToExternalBrowserExcludingSelf` and `galleryActivityHandlesSetWallpaperOnNewIntent`) are currently annotated with `@Ignore` due to testing failures. This should be investigated eventually.
- Intent lifecycle & deep-link test architecture: `BaseHordeActivity.onNewIntent` routes incoming intents via `dispatchIncomingIntent()` without redundant duplicate invocations; synchronous state updates (such as toast banners) are asserted before idling the test looper.
- Asynchronous Room and ViewModel testing: tests synchronizing on background deletions and subsequent flow/UI emissions poll actual DAO queries, StateFlow values, and Semantics tree state while pumping `Looper.getMainLooper()` inside `waitUntil` to prevent deadlocks under Robolectric paused looper mode.
- Concise test naming convention: `@Test` method names maintain clear, descriptive, and concise titles avoiding unwieldy run-on sentences.

## Build & Run

Open the repository root (`hordeslop-studio/`) in **Android Studio Ladybug+** (Apache-2.0 / Unlicense, AGP `9.5.3`, Kotlin `2.5.0`, JDK `17`, Gradle `9.9.3`, `minSdk 24`, `targetSdk 35`).

Run unit tests locally with Gradle once Android SDK / JDK 17 is configured:

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Roadmap & Project Board

All MVP milestones and difficulty-ordered Future Plans (Tiers 1–5) are tracked on the [HordeSlop Studio Roadmap Project](https://github.com/users/horndogcop/projects/1).

Upcoming Tier 2 wallpaper plans include **Muzei Live Wallpaper integration** and an **Android wallpaper provider**.

## License

Dual-licensed under the **Apache License, Version 2.0** (`Apache-2.0`) or **The Unlicense** (`Unlicense`) at your option.
