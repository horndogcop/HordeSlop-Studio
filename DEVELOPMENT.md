# HordeSlop Studio — Developer Guide

> **AI Attribution Notice ("Vibeslopped")**: All coding, architecture, and documentation in this project are 100% **vibeslopped** by AI (`models/gemini-4-hydrogen`, `Gemini 3.5 flash lite`, `Gemini flash latest` via Google AI Studio; Grok (via grok.com); Claude (via duck.ai)). Issues (and a few PRs/fixes) were written with **GitHub Copilot (GPT-5.2)**.

This guide is a working reference for both human contributors and AI coding agents. It covers project goals, architecture, non-obvious invariants, conventions, and testing practices. For the end-user overview, see [README.md](README.md).

## Goals & Design Principles

- **Battery- & older-device-friendly**: Targets `minSdk 24` through `targetSdk 35` with bounded caches, projection queries for background polling, and adaptive layouts for phones and tablets.
- **Respect AI Horde v2 API semantics**: Honors rate-limit headers, endpoint priorities, `429` recovery, and server-side validation rather than hammering endpoints or faking missing metadata.
- **Privacy & backup hygiene**: Keeps API credentials excluded from cloud backups and device transfers, and strips image metadata on demand when sharing.
- **Predictable, responsive Compose UI**: Reuses shared primitives, maintains `>= 48.dp` touch targets, and preserves user state across app restarts and screen rotations.
- **Code reuse & deduplication**: Extracts and reuses shared helpers, DTOs, math/parsing engines, UI components, and test doubles instead of duplicating logic across screens, modals, repositories, or services.
- **Maintainability & clarity**: Keeps module boundaries clear, changes scoped and easy to review, and invariants documented rather than accumulating ad-hoc workarounds or speculative abstractions.
- **Reliability & fail-safety**: Degrades gracefully on offline states, transient API failures, missing local files, partial responses, and clock skew without corrupting persisted state or fabricating fallback data.
- **Accessibility & ergonomics**: Provides clear content descriptions, tooltips, `>= 48.dp` touch targets, and narrow-to-wide layouts consistently across phone and tablet screens.

## Toolchain & Local Setup

Open the repository root in Android Studio with **JDK 17** and an Android SDK covering API 37.2 (`compileSdk`).

<details>
<summary>Android studio and gradle should take care of this automatically</summary>

| Component | Version / Setting |
| --- | --- |
| Android SDK | `minSdk 24`, `compileSdk 37.2`, `targetSdk 35` |
| JDK / JVM Target | `17` |
| AGP / Kotlin / KSP | `9.5.3` / `2.5.0` / `2.3.15` |
| Gradle (wrapper properties) | `9.9.4` *(no `gradlew` script is checked into the repo root; invoke a compatible `gradle` binary locally; CI workflows read this version directly from `gradle/wrapper/gradle-wrapper.properties`)* |
| Jetpack Compose BOM | `2024.10.01` (`material-icons-extended 1.7.8`) |
| Persistence | Room `2.8.5`, DataStore Preferences `1.3.0` |
| Networking & JSON | Retrofit `3.0.0`, OkHttp `4.12.0`, `kotlinx-serialization-json 1.13.0` |
| Media & Async | Coil `2.7.0`, Coroutines `1.9.0`, WorkManager `2.10.0`, ExifInterface `1.3.7`, DocumentFile `1.1.0` |
| Testing | JUnit `4.13.2`, Robolectric `4.18.1` (`17-robolectric-16653203-i7`) |

</details>

<details>
<summary>Notes from <code>app/build.gradle.kts</code></summary>

- `versionName` defaults to `0.9.1-beta` (debug builds append `-debug`); `versionCode` defaults to `git rev-list --count HEAD + 10` (fallback `360`). Both accept `-PversionName` / `-PversionCode` overrides.
- `BuildConfig` exposes `AI_ATTRIBUTION_MODEL`, `REPO_URL`, `GIT_BRANCH`, `GIT_COMMIT`, and `GIT_TAG`.
- Unit test logging enables `started`, `passed`, `skipped`, and `failed`.

When running locally with a configured Android SDK and Gradle installation:

```bash
gradle testDebugUnitTest assembleDebug
```

</details>

## Architecture & Package Map

<details>
<summary>text version</summary>

```text
┌───────────────────────────────────────────────────────────────────────────────┐
│                                UI Layer (ui/)                                 │
│     Exported Activities | HordeScaffold | Compose Screens | MainViewModel     │
└───────────────────────────────────────────────────────────────────────────────┘
                                        │                                        
                   ┌────────────────────┴────────────────────┐                   
                   v                                         v                   
┌─────────────────────────────────────┐   ┌─────────────────────────────────────┐
│       AppContainer & Services       │   │      Repository & Coordinators      │
│     HordecraftApp | StartupSync     │   │        HordecraftRepository         │
│ HordeJobService | OutsideCollector  │   │   Queue | Persistence | ActiveJob   │
└─────────────────────────────────────┘   └─────────────────────────────────────┘
                   │                                         │                   
                   └────────────────────┬────────────────────┘                   
                                        v                                        
┌───────────────────────────────────────────────────────────────────────────────┐
│                            Domain Layer (domain/)                             │
│     ModelBaselines | PseudoModels | StyleContract | SizeMath | SliderMath     │
│      WeightedPolling | GalleryCapabilities | Image Metadata | HordeJson       │
└───────────────────────────────────────────────────────────────────────────────┘
                                        │                                        
            ┌───────────────────────────┼───────────────────────────┐            
            v                           v                           v            
┌───────────────────────┐   ┌───────────────────────┐   ┌───────────────────────┐
│      Remote APIs      │   │    Local Database     │   │    Prefs & Storage    │
│     data/remote/      │   │      data/local/      │   │      data/local/      │
│    Horde & Civitai    │   │  Room v10 (v1->v10)   │   │   SettingsDataStore   │
│   RateLimitGovernor   │   │   ActiveJobSummary    │   │   Segregated Creds    │
│  HordeResponseCache   │   │  DatabaseBackup JSON  │   │  WebP & Model Cache   │
└───────────────────────┘   └───────────────────────┘   └───────────────────────┘
```

</details>

![arch.svg](https://gist.githubusercontent.com/horndogcop/31577fb476f6106dddf1a8ebaa51a161/raw/6d274780a7071b8ca5587b4174162a79d205ab8a/arch.svg)

### Package Responsibilities

All application Kotlin lives under `app/src/main/java/net/hordeslop/studio/` (plus the bundled `com/hordeslop/lzstring4kotlin/LZString.kt` helper for link encoding/decoding).

- **Root (`HordecraftApp.kt`, `StartupPreferenceSyncCoordinator.kt`)**: Wires dependencies via `AppContainer`, coordinates startup preference sync, and exposes synchronous settings mutation (`mutateSettingsAndPersistAndAwait`).
- **`data/local/`**: Room database and migrations (`HordecraftDatabase.kt`), portable backup JSON (`DatabaseBackup.kt`), preference and credential stores (`SettingsDataStore.kt`), SAF/media helpers (`MediaFileHelper.kt`, `WebpStorageManager.kt`), and offline caches (`ModelCacheManager.kt`, `StyleCacheManager.kt`).
- **Shared-key dual-key routing & write-only policy (`SharedKeyManager.kt`, `SharedKeyModels.kt`)**: User-entered shared keys are stored strictly in the cloud-backup-excluded `credentialsDataStore` (`USER_SHARED_KEY`) and are never surfaced in `AppSettings`, UI state, backups, or logs. Device-bound non-secret shared-key preferences and cached metadata (`sharedKeyEnabled`, `sharedKeyAutoOverflow`, `sharedKeyMetadataJson`, `sharedKeyNoticeDismissedKey`) remain outside portable backup writes and are preserved on replace-mode restores. Validation against `GET /v2/sharedkeys/{id}` runs only against the official AI Horde server (`aihorde.net`) on startup and key entry; transient failures never delete a valid key, while expiry or `401`/`403`/`404` clears the key and raises a notice modal (24-hour warnings are similarly surfaced without modal fatigue for healthy keys). User-entered shared keys always take priority over build-time embedded shared keys, account/worker/kudos/live-generation endpoints remain on the personal/anonymous key, and generation requests exceeding shared-key limits stay locally queued unless `sharedKeyAutoOverflow` (default `false`) is enabled.
- **Build-time embedded shared keys (`scripts/validate_shared_key.py`, `app/build.gradle.kts`)**: Optional build-time embedding supports `HORDE_SHARED_API_KEY`, `HORDE_SHARED_KEY_MAX_CONCURRENT` (default `5`, clamped `1..30`), and `HORDE_SHARED_KEY_MAX_USES` (default `0` = unlimited), emitted as `BuildConfig.EMBEDDED_SHARED_API_KEY`, `BuildConfig.EMBEDDED_SHARED_KEY_MAX_CONCURRENT`, and `BuildConfig.EMBEDDED_SHARED_KEY_MAX_USES`. Local builds resolve values in order `-P` properties → environment variables → gitignored `.env` (documented in `.env.example`; never `local.properties`). Both `android-build.yml` (skipping secret injection on fork PRs) and `release.yml` validate the key via `scripts/validate_shared_key.py` against `GET https://aihorde.net/api/v2/sharedkeys/{id}` with secret masking, emitting `::warning::` and leaving the key empty on failure so builds continue cleanly. The raw embedded key is never persisted in DataStore/Room, exported in database backups or cURL clipboard copies (`redactedKeys`), injected into WebView `localStorage` (`AiHordeScriptInjector.shouldInjectApiKey`), or sent to custom servers. Per-key lifecycle state (`prompted`, `optedIn`, `everUsed`, `usesCount`, `removed`, `removalNotified`) is stored strictly by SHA-256 fingerprint in device-bound `EMBEDDED_SHARED_KEY_STATES_JSON` so rotating the key resets state cleanly; unused dead keys drop silently, used dead keys notify once on next launch/login, healthy launches show a non-blocking limits banner, and valid unseen fingerprints trigger an opt-in dialog before onboarding (or as a one-time update prompt for existing users). Concurrency caps and optional `maxUses` apply strictly to `EMBEDDED_SHARED` jobs (tracked via `ActiveJobSummary.authSource`), holding excess requests locally queued unless `sharedKeyAutoOverflow` is enabled.
- **`data/remote/`**: Retrofit/OkHttp services (`HordeApiService.kt`, `CivitaiApiService.kt`), two-tier rate limiter (`HordeRateLimitConfig.kt`, `HordeRateLimitGovernor.kt`, `HordeRateLimiter.kt`), response caching (`HordeResponseCache.kt`), and model reference caching (`ModelReferenceRepository.kt`).
- **`data/repository/`**: Main data boundary (`HordecraftRepository.kt`) and coordinators for submission queueing (`SubmissionQueueCoordinator.kt`), persistence (`GenerationPersistenceCoordinator.kt`), and active job creation (`ActiveJobFactory.kt`).
- **`domain/`**: Pure business logic, serializers, parsers, and formatters (model baselines, pseudo-models, style contract engine, size/slider math, weighted polling, censorship recovery, gallery viewer capabilities, URL/link parsers, `HordeJson`, and image container scanners/strippers).
- **`service/`**: Background job polling and outside-generation collection (`HordeJobService.kt`, `OutsideCollectorService.kt`), foreground start guards (`ForegroundServiceStarter.kt`), notification channels (`NotificationChannels.kt`), periodic opt-in news checks (`NewsCheckWorker.kt`), notification channels (`NotificationChannels.kt`), and Android 13+ notification permission helpers (`NotificationPermissionHelper.kt`).
- **`ui/`**:
  - `MainViewModel.kt` — shared reactive UI state and actions.
  - `activities/ExportedActivities.kt` — `BaseHordeActivity`, primary/secondary exported activities (`ImageGenActivity`, `GalleryActivity`, `UserActivity`, `SettingsActivity`, `WorkersActivity`), and placeholder/stub activities (`ModelsActivity`, `StylesActivity`, `TextStylesActivity`, `TextGenActivity`, `AlchemistActivity`).
  - `components/` — shared UI primitives (`HordeCommonComponents.kt`), navigation chrome (`HordeScaffold.kt`), tooltips (`HordeTooltips.kt`), API key masking (`SecretApiKeySupport.kt`), URL paste dialog (`PasteGenerationUrlDialog.kt`), and embedded WebView (`AiHordeWebView.kt`).
  - `screens/` — `StudioScreen.kt` / `StudioModals.kt`, `GalleryScreen.kt`, `SettingsScreen.kt` / `SettingsComponents.kt` / `SettingsModals.kt`, `HordeModals.kt`, `HordeWorkerModals.kt`, `WorkersFilterGroupsBar.kt`, and `UserAndStubScreens.kt` *(note: `WorkersScreen` lives inside `UserAndStubScreens.kt`, not a standalone file)*.
  - `theme/HordecraftTheme.kt` — Material 3 theme definitions.

## Core Invariants & Subsystem Guides

### API, Rate Limiting & Polling

- **Two-tier governor (`HordeRateLimitGovernor`)**: Combines per-endpoint sliding windows (`EndpointBucketId`) with a global token bucket (`HordeRateLimitBudget`) scaled by `maxConcurrentRequests`. Custom servers receive relaxed automatic limits.
- **Four priority lanes (`PriorityLane`)**:
  1. `CRITICAL_MUTATIONS` — cancellations and user/worker mutations; stays open during `429` circuit-breaking and bypasses backpressure.
  2. `HARVEST_AND_SUBMIT` — status harvesting and submissions; bypasses backpressure.
  3. `ACTIVE_JOB_TRACKING` — active `/generate/check` tracking.
  4. `BACKGROUND_METADATA` — catalog/metadata fetches; shed under backpressure when active jobs are high.
- **Server calibration & caching**: Continuously calibrate from `X-RateLimit-Limit`, `X-RateLimit-Remaining`, and `X-RateLimit-Reset` headers. Reuse `HordeResponseCache` and ETag (`If-None-Match` -> `304 Not Modified`) caching for catalog downloads.
- **Weighted polling (`WeightedPollingScheduler`)**: Compute job age using monotonic time (`SystemClock.elapsedRealtime()`) rather than wall clock time so clock skew cannot produce negative ages or stall polling.
- **Deduplicated request/poll helpers**: Keep Civitai LoRA/TI searches, `GenerationProgressDto` handling, error body parsing, and status poll transitions shared instead of duplicating HTTP paths.
- **Civitai LoRA search types**: `searchCivitaiLoras` passes `types = listOf("LORA", "LoCon", "DoRA")` to `CivitaiApiService.searchModels` (repeated `types=` query params; comma-separated values return HTTP 400 on `/api/v1/models`), matching `matchesCivitaiAssetType`.
- **Civitai `nsfwLevel` typing**: `CivitaiModelDto.nsfwLevel` is a numeric bitmask (`1`/`2`/`4`/`8`/`16`/`32`) alongside `nsfw: Boolean`, whereas `CivitaiImageDto.nsfwLevel` / `nsfw` use `CivitaiImageNsfwLevelSerializer` to deserialize text enums (`None`, `Soft`, `Mature`, `X`, `Blocked`) from `/api/v1/images` and numeric bitmasks / booleans from model previews. Image maturity treats `None` and `Soft` (`<= 2`) as SFW and `Mature`, `X`, and `Blocked` (`> 2`) as NSFW.
- **Civitai preview metadata resolution**: `CivitaiApiService.getImages` sends `withMeta=true` and `browsingLevel=31` (with `metadata.nextCursor` pagination on `modelVersionId` fallback lookups). Match preview URLs through `CivitaiModelHelper.urlsMatch` / `previewMatches` (media UUID first, skipping CDN transform segments), reuse `ImageMetadataExtractor.interpretFields` for A1111 `parameters` / ComfyUI graph fallbacks, and return `CivitaiMetadataFetchResult` (`Found`, `NotAvailable`, `Error`) so transient failures are never permanently cached as `metaUnavailable = true`.
- **Background service lifecycle**: Guard foreground starts on Android 12+, request `POST_NOTIFICATIONS` on Android 13+, keep queues pausable, support post-cancel partial recovery, and stop services automatically when the queue empties. `HordeModeScaffold` sequences a one-time notification permission rationale and OS prompt after `FirstRunOnboardingDialog` (or once on launch for existing users who lack permission), gated by the device-bound `notificationPromptShown` preference so declined prompts are not repeated automatically while **Settings → Notifications** remains available for manual changes. Opt-in **News Updates** (`newsNotificationsEnabled`, defaulting to `false`) never auto-prompts for permission; toggling ON requests `POST_NOTIFICATIONS` inline if needed, seeds `lastNotifiedNewsItemId` from the latest item, and schedules a 6-hour network-connected `NewsCheckWorker` on the `hordeslop_news` channel that deep-links to Main → `NewsFeedModalSheet` via `EXTRA_OPEN_NEWS_MODAL`.

### Studio, Models, Styles & Workers

- **Styles repository order**: `settings.stylesRepoUrls` order is authoritative for style ID prefixing (index `0` is primary with unprefixed style IDs; subsequent repos get prefixed IDs). Built-in previews come from the fixed, non-user-configurable official previews repo and apply only to the default AI Horde styles repo (`isOfficialStylesRepoUrl`) regardless of its list position; custom repos never receive official previews even when primary. Reorder using `StylesRepoListPolicy` (`DomainModels.kt`); `MainViewModel.saveStylesRepoUrls` persists the order and calls `refreshCatalogs(force = true)` so `ModelReferenceRepository.loadRepoStylesFromUrls` recomputes `isPrimaryRepo`, `idPrefix`, and `allowRepoPreviews`.

- **Baselines & pseudo-models**: `ModelBaselines` classifies models (including hidden checkpoints and unreferenced Horde models) across architectures such as SD 1.5, SD 2.x, SDXL, Pony, Illustrious, NoobAI, Flux.1, Stable Cascade, Z-Image Turbo, Qwen-Image, Anima, Krea, and MOSS-Image. `PseudoModels` exposes baseline selectors (`Let Horde Decide`, `Random Model`, `SD 1.5`, `SD 2.x`, `SDXL`, `Pony`, `Illustrious`, `NoobAI`) with sensible starting resolutions and Clip Skip defaults. Exclude pseudo-models from Styles.
- **Clip Skip omission**: Hide Clip Skip controls and omit `clip_skip` from outbound request JSON whenever all selected models exclude Clip Skip.
- **Model availability & offline safety**: Cross-check `/v2/status/models` with online workers from `/v2/workers`. Track `availabilityKnown` explicitly so unknown/stale availability is never confused with confirmed `0` active workers. Keep zero-worker models selectable, inspectable, and requestable. Keep `ActiveModelDtoSerializer` tolerant of float counts/ETA, whitespace, and mixed-case `type` values.
- **Styles contract**: `StyleContractEngine` locks style-governed fields and omits unchanged parameters from request payloads.
- **NSFW / Censor exclusivity**: Prevent Studio's `nsfw` and `censorNsfw` flags from both being enabled simultaneously (`true to true` normalizes to `true to false`) via `StyleContractEngine.normalizeNsfwFlags` and `normalizeCensorNsfwPayload`, while allowing both to be unchecked (`false to false`) across UI toggles, parameter imports, and outbound payloads.
- **Sizing & sliders**:
  - `SizeMathEngine` enforces `64px` multiples and symmetrical locked aspect-ratio / target-MP math (`computeOtherDimensionForLockedRatio`, `computeOtherDimensionForLockedMp`). Persist `lockedAspectRatio` and `lockedTargetMp`.
  - `SliderMath` centers logarithmic Steps and CFG sliders on active suggested ranges while safely clamping edge or inverted bounds.
- **LoRAs & embeddings**: Preserve UI order (up to 5 LoRAs and 5 embeddings). Support italicized *all*/*random* triggers sent as plain `"all"`/`"random"` to `inject_trigger` or comma-joined triggers, and omit `(trigger:1.0)` on models that disallow weight syntax (e.g., Anima, Krea, turbo models).
- **Prompt history application**: Applying a prompt history record updates only `prompt` and `negativePrompt` (preferring raw prompt fields and unexpanding legacy client styles) without altering active Studio style/settings or re-hydrating attached LoRAs.
- **Workers browser & management**: Keep fullscreen (`WorkersScreen`) and modal (`WorkersManagementModal`) views backed by shared `WorkersBrowserContent`, with ownership, type, and status chips grouped inside `WorkersFilterGroupsBar` (outer responsive `FlowRow` with compact `0.dp` extra vertical padding around `48.dp` chips so all three groups sit inline where space permits and wrap cleanly without exceeding the sort panel's padding budget). Forward API query filters (`type`, `name_contains`, `online`, `owner_id`, `team_id`, `model`, `sort`) with parity in the legacy `/v2/workers` fallback, and enforce read-only protection on public workers via `HordeManagementPolicy.canManageWorker`. Always keep status filter chips count-free (`All`, `Online`, `Offline`, `Maintenance`) across server directory, `My Workers`, and user lookup modes (leaving room for compact merged filter rows), and display `loaded/total` once above multiple/unfiltered groups (`Showing X/Y`) or on the sole group header when a single non-`All` type filter is active in server directory mode. In `TeamsManagementModalContent`, stably pin owned teams first using `HordeManagementPolicy.sortTeamsWithOwnedFirst` derived from `remember(teams, userStats)` rather than mutating `studio.teamsList`. The Workers browser shares `PagedScrollToggleChip` (`HordeCommonComponents.kt`) with `GalleryScreen` to persist `workersPagedMode` (`AppSettings` + `DatabaseBackup`); paged mode navigates `/v2/workers/page` cursors through `WorkerDirectoryPagerState` (in-memory page cache reset on filter/sort/scope/refresh changes) via extracted `WorkersHeaderRow` and `WorkersPaginationBar` helpers.

### Persistence, Settings & Backup Hygiene

- **Room schema (`HordecraftDatabase`, v11)**: Maintain the complete migration chain (`MIGRATION_1_2` through `MIGRATION_10_11`). `ActiveJobEntity.authSource` tags each generation job (`user`, `shared_key`, or `embedded_shared`) so individual polling, harvesting, and cancellation route with the matching key. Use `ActiveJobSummary` projections for background polling loops instead of scanning full job entities.
  - *Note*: `exportSchema = true` is enabled on `@Database`, though `app/schemas/` is not currently committed in the repository.
- **Round-trip rule**: Whenever you add or rename a persisted entity column or `AppSettings` preference (such as `pinNonSdModels`, `apiNsfw`, `nsfwOverride`, or `studioDismissed`), update the Room migration, `AppSettings`, and `DatabaseBackup` import/export together. Device-bound flags (including `onboardingCompleted`, `aiNoticeDismissed`, `notificationPromptShown`, `dismissedNewsItemId`, and `lastNotifiedNewsItemId`) stay excluded from `DatabaseBackup` and must be copied from `current` in replace-mode imports.
- **Credential isolation**: Store `horde_api_key` and `civitai_api_key` exclusively in the segregated `hordeslop_studio_credentials` DataStore. Both `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` exclude `datastore/hordeslop_studio_credentials.preferences_pb` from cloud backup and device transfer — preserve those exclusions.
- **Scoped DataStore instances**: Keep `SettingsDataStore` scoped per `applicationContext` with serialized writes so tests and multi-activity lifecycles do not open duplicate DataStore instances.

### Gallery, Metadata & Error Retention

- **Studio dismissal vs. Gallery errors**: Use `studioDismissed` on `active_jobs` to hide finished/failed/expired items from Studio without deleting them from Gallery Errors (`dismissed`).
- **Expired metadata & live-check guards**: Track `requestNotFound` and `checkNotFound` separately so a `/generate/request` `404` alongside a live `/generate/check` response never falsely marks a job `EXPIRED`. Validate meaningful request payload keys before storing, caching, or enabling retry/JSON/curl actions — do not synthesize `"Request <id>"` fallback prompts. Guard `buildResubmitJob` against empty metadata, and preserve `dismissed` state during background metadata backfill.
- **Viewer capabilities & censorship recovery**: Drive Gallery viewer menus and pills from `GalleryViewerCapabilities` and `CensorshipRecoveryPolicy` so saved images, censored NSFW items, and CSAM items share uniform capability rules. Respect manual per-image NSFW overrides (`apiNsfw`, `nsfwOverride`).
- **Viewer header formatting**: Format the shared `ViewerMetadataHeader` (IDs + seed and model + real style) via `GalleryViewerHeaderFormatter` (`GalleryViewerCapabilities.kt`), resolving error-job seeds through `CensorshipRecoveryPolicy.resolveSeed` and suppressing blank, `"none"`, `"Raw Prompt"`, and `PseudoModels` tokens.
- **Delete confirmation suppression**: Image deletion confirmation in `GalleryViewerModal` persists through `GalleryDeleteImagePreference` (`AppSettings` + `DatabaseBackup`, defaulting to `ASK`), capturing both prompt suppression and the `"Also delete file"` choice only on confirm. Failed-result (error) deletion confirmation uses the separate `confirmDeleteGalleryError` boolean (`AppSettings` + `DatabaseBackup`, defaulting to `true`). Both reuse `ConfirmDeleteDialog`'s optional `showNeverAskAgain` parameters (`HordeCommonComponents.kt`) rather than duplicating checkbox layout.
- **Missing or unreadable image files**: Check `SavedImage.fileUri` readability strictly off the main thread via `ImageUriReadabilityChecker` (`Dispatchers.IO`). Keep `saved_images` rows intact (never silently delete missing records), render the shared `MissingImagePlaceholder` through `GalleryManagedAsyncImage` across grid, viewer, and inspector surfaces, surface missing counts in the Gallery controls bar, and exclude unreadable entries from `GalleryViewerModal`'s pager (showing an empty-missing placeholder if all items are unreadable).
- **Image containers & JSON safety**:
  - Route PNG, WebP, and JPEG inspection and metadata stripping through `ImageContainerScanner`, `ImageFormatDetector`, `PayloadCodec` (keeping the 25 MB decompression guard and `Inflater.end()` cleanup), `ImageMetadataStripper`, and `ImageMetadataTimestamp` (`Locale.US` / UTC strict timestamp parsing and EXIF `TAG_DATETIME` formatting).
  - Always use `HordeJson` singletons and `kotlinx.serialization.json.buildJsonObject` — never build JSON with raw string interpolation.

### Navigation, Intents & Launcher Icons

- **Single-activity default**: `useSeparateActivities = false` is the default; keep secondary `singleTask` activities working when enabled in Settings.
- **Intent routing**: Route incoming intents through `BaseHordeActivity.onNewIntent` -> `handleIncomingIntent` / `dispatchIncomingIntent` without duplicate handling.
- **Chooser & domain safety**: Build external choosers through `IntentChooserHelper` (excluding the app's own package on API 24+).
- **Launcher icons**: All adaptive icon foreground drawables managed by `LauncherIconManager` must stay within the `66dp` safe-zone circle on the `108dp x 108dp` canvas.

### GitHub Pages News Feed & Automation

- **Single shared updater (`scripts/update_pages_news.py`)**: All updates to `github_pages/news.json` and the delimited News block at the top of `github_pages/index.html` (`<!-- NEWS_SECTION_START -->` / `<!-- NEWS_SECTION_END -->`) go through `scripts/update_pages_news.py` (schema matches AI Horde `GET /v2/status/news`: `date_published`, `importance`, `title`, `newspiece`, nullable `tags`, nullable `more_info_urls`). Text is HTML-escaped and links are restricted to `http://`/`https://`.
- **Empty-commit `[news]` workflow (`.github/workflows/update-news.yml`)**: Pushing an **empty** commit to `main` whose subject starts with `[news]` (case-insensitive) appends a new entry (title from subject without `[news]`, body as `newspiece`, optional trailing `importance:`, `tags:`, `url:`, `date:` lines) to `github_pages/news.json` and re-bakes `index.html`.
- **Release news replacement (`.github/workflows/release.yml`)**: The `update_release_news` job runs strictly for **non-draft full releases** (`draft != true` and `is_prerelease != 'true'`), removes all prior `"release"`-tagged entries from `news.json`, inserts the current release announcement linking to the GitHub release page, and re-bakes `index.html`.
- **F-Droid repository publishing (`.github/workflows/fdroid-publish.yml`, `scripts/publish_fdroid_repo.py`)**:
  - Reusable `workflow_call` pipeline shared by `.github/workflows/release.yml` (`publish_fdroid_release` on non-draft releases -> `fdroid/repo`, `net.hordeslop.studio`, retaining up to 4 APKs) and `.github/workflows/android-build.yml` (`publish_fdroid_debug` on `push` to `main` or opt-in `workflow_dispatch` -> `fdroid-debug/repo`, `net.hordeslop.studio.debug`, retaining up to 2 APKs; never runs on pull requests).
  - Reuses the already-signed release or CI debug APK bytes without rebuilding or re-signing so APK signatures remain identical to GitHub Release and CI builds for in-place upgrades.
  - Uses `fdroidserver` (`fdroid update`) with `FDROID_KEYSTORE_BASE64`, `FDROID_KEYSTORE_PASSWORD`, `FDROID_KEY_PASSWORD`, `FDROID_RELEASE_KEY_ALIAS`, and `FDROID_DEBUG_KEY_ALIAS` secrets; keeps `config.yml` (`0600`) and decoded keystores strictly inside `${{ runner.temp }}` with `if: always()` cleanup (never committed to `github_pages`), and updates `fdroid-channels.json` plus the delimited `<!-- FDROID_SECTION_START -->` / `<!-- FDROID_SECTION_END -->` block in `github_pages/index.html`.
- **Preservation & concurrency invariant**: All workflows that push to `github_pages` must share the `github-pages-publish` concurrency group (`cancel-in-progress: false`) with fetch/rebase retry handling, scope `contents: write` strictly to the publishing job, and preserve `.nojekyll`, `.well-known/assetlinks.json`, `inspector/`, `styles.css`, `news.json`, `news.js`, `fdroid/`, `fdroid-debug/`, `fdroid-channels.json`, and both the `<!-- NEWS_SECTION_START -->` / `<!-- NEWS_SECTION_END -->` and `<!-- FDROID_SECTION_START -->` / `<!-- FDROID_SECTION_END -->` blocks in `index.html`.
- **Android news repository (`NewsRepository`, `NewsModels`)**: Fetches `GET /v2/status/news` (via `HordeRateLimitGovernor`, `METADATA_READ` lane, 30-minute `HordeResponseCache`) and `HordeConstants.PAGES_NEWS_URL` (via OkHttp with 30-minute TTL and `ETag`/`If-None-Match` conditional reuse) concurrently with independent error isolation. Item IDs are deterministic SHA-256 digests of `(source, date_published, title, newspiece)`; dates parse without `java.time` for `minSdk 24` compatibility; sorting orders newest-first with same-day `Crisis` then `HordeSlop Studio` tie-breaking and ID deduplication; inline markdown links restrict targets strictly to `http://`/`https://` using the same regex as `scripts/update_pages_news.py`.

## UI, Code, Documentation & Concurrency Conventions

### UI & Accessibility

- Reuse shared primitives in `ui/components/HordeCommonComponents.kt`: `HordeModalDialog`, `HordeAdaptiveModalDialog`, `DetailRow`, `StatTile`, `HordeToastBanner`, `ConfirmDeleteDialog`, `HordeCheckboxRow`, `CollapsibleSectionHeader`, and `ResponsiveTwoColumnGrid`.
- **Edge-to-edge & IME insets**: `HordeModeScaffold` applies `padding(paddingValues).consumeWindowInsets(paddingValues)` on its content row and `imePadding()` on the screen container so pinned bottom controls and active inputs stay above the soft keyboard without double-padding system bars. `HordeAdaptiveModalDialog` uses `decorFitsSystemWindows = false` with `systemBars ∪ displayCutout` + `consumeWindowInsets` + `imePadding()`, and supports an optional `hasUnsavedChanges` dismiss confirmation guard (reusing `ConfirmDeleteDialog`).
- Maintain `>= 48.dp` minimum touch targets on interactive controls, chips, and icon buttons.
- **Favorites & Civitai preview privacy**: `AssetFavorite.displayInStudio` gates only the inline Studio strip (default false for new, migrated, and restored-old-backup favorites); the Favorites browser always retains the complete collection, and its compact Display/Apply controls retain 48.dp targets. Keep asset-level NSFW filtering separate from `AppSettings.civitaiPreviewNsfwDisplayMode` (Reset): individual image `nsfwLevel` / legacy `nsfw` determines thumbnail/background/detail Show all, Blur NSFW, or Hide NSFW treatment, never parent-model NSFW. Use `CivitaiPreviewDisplayPolicy` for filtering and reveal state, and resolve favorite previews from attached/catalog assets or the bounded, deduplicated ViewModel hydration cache rather than storing remote preview URLs in Room.
- **Model/style selection UX**: Tapping a model or style card selects/toggles it; tapping the dedicated name/info button opens inspection details without selecting. Single-selection mode auto-dismisses the picker; multi-model mode keeps it open.
- **Semantics `testTag` hygiene**: Give overlay/modal elements unique `testTag`s distinct from background grid/list cards to prevent semantics node collisions in Compose tests.
- **Settings Section 1 layout**: Keep the server address editor folded inside `HORDE_KEY_CARD` rather than adding a standalone server card or manual rate slider. Use `ResponsiveActionButtonPair` for narrow-breakpoint button pairs.

### Documentation Conventions

- **`README.md` is strictly for human consumption**: Write it in plain, approachable language for everyday users who do not know or care about domain-specific internals. Avoid jargon, excessive technical detail, developer notes, and unwanted AI-oriented output. Put architecture, invariants, and testing details in `DEVELOPMENT.md`.
- **Diagrams**: Do not hand-draw ASCII diagrams — hand-authored box art easily drifts out of alignment across fonts and editors. Generate ASCII diagrams with a CLI script that computes box widths and verifies uniform line lengths, or render an SVG with an existing tool onto a separate assets branch (or a gist) and link to it. *Use mermaid diagrams inside code blocks or external SVG files for user-facing images; for internal LLM/AI use, use whatever's most efficient.*
- **Keep `DEVELOPMENT.md` durable**: Write guides and invariants rather than changelogs, PR/issue number lists, or volatile file/test counts.

### Concurrency & State Mutation

- **Preserve cancellation**: Always rethrow `CancellationException` in `catch` blocks (use `runCatchingCancellable` where appropriate).
- **Offload I/O**: Run URI reads, metadata extraction, and JSON export writes on `Dispatchers.IO`.
- **Mutate core settings synchronously**: Update API key, base URL, and concurrency/rate settings through `AppContainer.mutateSettingsAndPersistAndAwait` before triggering refreshes so subsequent requests observe the new configuration immediately.
- **Clipboard reads**: Go through `ClipboardHelper` for safe trimming and null/empty handling.

## Testing Guide & Robolectric Gotchas

- **Mandatory `createCleanComposeRule()`**: Always use `createCleanComposeRule()` (`net.hordeslop.studio.testing`) instead of bare `createComposeRule()` on Robolectric Compose UI tests. See [NOTE_COMPOSE_CLEANUP.md](NOTE_COMPOSE_CLEANUP.md) for why `AndroidUiDispatcher.Main` otherwise hangs subsequent tests.
- **Paused-looper discipline**: Under Robolectric's paused looper mode, pump `shadowOf(Looper.getMainLooper()).idle()` inside `waitUntil`, after `controller.newIntent(...)`, and when awaiting Room, `StateFlow`, or Compose updates.
- **Isolate background refreshes**: In ViewModel/UI tests that do not test catalog fetching, set `app.container.catalogsLoadedOnce = true` to avoid unexpected background `getWorkersPage` / catalog requests.
- **Observe state properly in Compose tests**: Use `collectAsStateWithLifecycle()` rather than reading `StateFlow.value` directly inside composables under test.
- **Reuse shared test doubles**: Prefer `FakeHordeApiService`, `FakeCivitaiApiService`, and `TestRepositoryHarness` from `net.hordeslop.studio.testing` over one-off inline fakes. Keep `HordeModel` test fixtures realistic rather than relying on bare defaults.
- **SDK configuration**: Tests standardize on `@Config(sdk = [34])`, with two targeted `@Config(sdk = [28])` cases (`MediaFileHelperTest` and `AiHordeWebViewSecurityTest`). `WallpaperTest` uses a scoped `CompatShadowWallpaperManager` shadow to avoid reflection issues under JDK 17.
- **Naming**: Use concise, descriptive `@Test` method names (avoid long run-on sentences).
- **Currently `@Ignore`d tests**:
  - `MetadataApplyAndManifestRoutingTest.ordinaryProviderPageRoutesToExternalBrowserExcludingSelf`
  - `SecondaryActivitiesOnNewIntentTest.galleryActivityHandlesSetWallpaperOnNewIntent`

## Pre-Change Checklist

- [ ] Updated Room migration, `AppSettings`, `DatabaseBackup`, and `SettingsDataStore.resetToDefaults(...)` (explicitly classifying every new preference as **Reset**, **Optional Confirm**, or **Omit**, with matching tests) for any schema or preference change.
- [ ] Preserved `hordeslop_studio_credentials` backup/transfer exclusions.
- [ ] Routed new API calls through `HordeRateLimitGovernor` with the right `EndpointBucketId` and `PriorityLane`.
- [ ] Propagated `CancellationException` and moved file/URI/JSON I/O to `Dispatchers.IO`.
- [ ] Used `HordeJson` / `buildJsonObject`, `ClipboardHelper`, and shared `HordeCommonComponents` (`>= 48.dp` touch targets, unique `testTag`s).
- [ ] Used `createCleanComposeRule()`, paused-looper idling, and shared test doubles for Robolectric Compose tests.
- [ ] Kept `README.md` plain-language and jargon-free if user-facing copy changed; used tooling for any diagram edits.
- [ ] Updated `DEVELOPMENT.md` as necessary when architecture, invariants, conventions, or testing practices changed.

## References & License

- End-user overview: [README.md](README.md)
- Compose cleanup rule details: [NOTE_COMPOSE_CLEANUP.md](NOTE_COMPOSE_CLEANUP.md)
- Project roadmap: [HordeSlop Studio Roadmap](https://github.com/users/horndogcop/projects/1)
- Dual-licensed under **Apache-2.0** or **The Unlicense** at your option (see [LICENSE](LICENSE)).
