# Dependabot Upgrades & AGP 9.5.3 Toolchain Migration

Bring the project up to date across all five open Dependabot pull requests by merging the two independent green updates first and bundling the major Android Gradle Plugin 9.5.3, Kotlin, KSP, Gradle CI, DataStore 1.3.0, and kotlinx-serialization-json 1.13.0 upgrades into a unified, verified migration.

### User Review & Critical Decisions

> [!IMPORTANT]
> Confirmed Phase 1 choices drive the execution order and PR structure below. One technical note: the GitHub API token is still available in the environment, and the local repository clone will be freshly synced from `main` before applying changes.

- **AGP 9.5.3 Toolchain Upgrade (Confirmed)**: Proceed with upgrading `com.android.application` to `9.5.3` along with compatible Gradle wrapper/CI runner versions, Kotlin, and KSP.
- **Dependency Scope (Confirmed)**: Focus strictly on the five open Dependabot PRs plus only the required toolchain dependencies needed to pass unit tests, debug APK assembly, and Android Lint.
- **PR & Commit Structure (Confirmed)**: Merge passing independent PRs (`#154` Room `2.8.5` and `#156` Retrofit serialization converter `3.0.0`) individually first, then bundle the coupled upgrades (`#155`, `#113`, `#110`, and required Gradle/Kotlin/KSP updates) cleanly with atomic commits.
- **Play & Dependency Compliance**: All six updated dependency coordinates were checked against Google Play SDK restrictions and confirmed allowed.

### 1. Overview & Core Concept

- **What It Does**: Resolves all five open Dependabot pull requests (`#154`, `#156`, `#155`, `#113`, `#110`) so the repository runs on a modern AGP 9.5.3 + Gradle 9.x + Kotlin 2.x + KSP 2.x build pipeline with up-to-date Room, Retrofit converter, DataStore, and Serialization libraries.
- **Target Audience / Persona**: Maintainers and contributors building, testing, and releasing HordeSlop Studio via GitHub Actions and Android Studio.
- **Key Value**: Eliminates failing Dependabot PRs caused by stale Gradle 8.9 CI pinning and AGP 8-era plugin configuration, establishing a clean green baseline on `main`.

### 2. User Experience & Visual Design

- **Key User Flows**: This task updates build tooling and core libraries without altering user-facing screens, navigation, or visual styling. Existing Material 3 layouts, Gallery, Studio, and URL link handling behavior remain unchanged.
- **Runtime Safety & Verification**: Room schema generation, DataStore preferences persistence, Retrofit `kotlinx.serialization` network parsing, and unit tests are verified end-to-end so end users experience zero regressions.

### 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Merge Independent Passing PRs Before Major Migration**
  - *Chosen Approach*: Re-verify and merge `#154` (Room `2.6.1 -> 2.8.5`) and `#156` (Retrofit `kotlinx-serialization` converter `2.11.0 -> 3.0.0`) individually on `main` first.
  - *Why*: Both already pass CI cleanly and have no conflicting toolchain requirements, keeping git history atomic and reversible.
  - *Alternatives Considered*: Folding `#154` and `#156` into one mega-PR, which would obscure independent changelogs and slow troubleshooting.
- **Decision 2 — Bundle Coupled Toolchain & Library Upgrades (`#155`, `#113`, `#110`)**
  - *Chosen Approach*: Combine AGP `9.5.3` (`#155`) with the required Gradle 9.x CI/Release runner update, AGP 9 built-in Kotlin migration (removing legacy `kotlin-android` plugin and deprecated `BuildConfig` Gradle property), compatible Kotlin/KSP versions, `kotlinx-serialization-json` `1.13.0` (`#110`), and `datastore-preferences` `1.3.0` (`#113`), then close superseded individual PRs upon merge.
  - *Why*: CI currently pins Gradle `8.9`, which cannot run AGP 9.x, and `kotlinx-serialization-json` `1.13.0` requires a matching modern Kotlin compiler. Trying to fix `#110`, `#113`, and `#155` independently against an incompatible baseline would fail CI repeatedly.
  - *Alternatives Considered*: Patching CI and Kotlin separately on three separate branches, causing repeated rebase conflicts and duplicate work.
- **Decision 3 — Atomic Commit Cadence with Batched CI**
  - *Chosen Approach*: Make each logical change an atomic commit (Gradle CI/release workflow update, AGP 9 built-in Kotlin + KSP toolchain alignment, coupled library bumps), verify locally with unit tests + lint + debug build, and trigger CI verification cleanly before merging.
  - *Why*: Honors clean commit hygiene and avoids wasted CI runs on intermediate broken states.

### 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Build & PR Integration Flow**:

```
┌───────────────────────────┐      ┌──────────────────────────────────┐
│  Independent Green PRs    │      │  Coupled Toolchain Migration PR  │
│  • #154 Room 2.8.5        │      │  • CI & Release Gradle 9.x       │
│  • #156 Converter 3.0.0   │      │  • AGP 9.5.3 Built-in Kotlin     │
└─────────────┬─────────────┘      │  • Compatible Kotlin & KSP       │
              │                    │  • Serialization 1.13.0 (#110)   │
              ▼                    │  • DataStore 1.3.0 (#113)        │
┌───────────────────────────┐      └─────────────────┬────────────────┘
│   Merged into main        │                        │
└─────────────┬─────────────┘                        │
              └──────────────────►───────────────────▼
                               ┌──────────────────────────────────────┐
                               │  Local & GitHub CI Verification      │
                               │  • Unit tests + Debug APK + Lint     │
                               │  • Close superseded Dependabot PRs   │
                               │  • Sync root applet build check      │
                               └──────────────────────────────────────┘
```

- **Toolchain & Configuration Mapping**:
  - *CI & Release Workflows*: Align the GitHub Actions Gradle setup step with the wrapper's Gradle 9.x distribution (replacing the pinned `8.9` version) and ensure JDK compatibility (JDK 17/21 as required by AGP 9.5.3).
  - *AGP 9 Built-in Kotlin Migration*: Remove the legacy `kotlin-android` plugin declaration and `kotlinOptions` block in favor of AGP 9's built-in Kotlin support and modern JVM toolchain/compiler configuration, update KSP and Kotlin to compatible versions, and remove deprecated `BuildConfig` default flags superseded by explicit build features.
  - *Root Workspace Alignment*: Keep the local AI Studio workspace build cleanly compiling while preserving its required plugin structure and keystore signing configuration.
- **Verification Sequence**:
  - Run `testDebugUnitTest`, `assembleDebug`, and `lintDebug` locally after migration.
  - Confirm GitHub Actions `Android CI Build` passes on the merged PRs and final `main` head, and verify `compile_applet` succeeds in the workspace.
