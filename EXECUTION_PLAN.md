# Execution Plan: Brand-New Repo Bootstrap & PLAN.md Implementation

**Source Specification**: [PLAN.md](PLAN.md)

---

## 1. Repository Traversal Findings & Confirmed Decisions

- **Current Workspace Layout**:
  - `PLAN.md` and an uninitialized/broken `.git/` at the workspace root.
  - `ARC-MCP/` containing the upstream clone of `danielealbano/android-remote-control-mcp` with its own `.git/`, upstream `docs/plans/`, `.claude/`, `.claude-plugin/`, `agents/`, `channel-plugin/`, upstream release workflows (`edge-release.yml`, `release.yml`), and `vendor/` submodules.
- **Confirmed Decisions**:
  - **`get_screen_state` default format**: `"compact_diff"` is the new default, with `format="tsv"` preserved as an explicit fallback (existing TSV unit tests updated to pass `format="tsv"`).
  - **Minimal clean repository**: Keep only what is required to build and test `:app` and `:privacy` (`app/`, `privacy/`, `gradle/`, `gradlew*`, `build.gradle.kts`, trimmed `settings.gradle.kts`, `gradle.properties`, `.editorconfig`, `.gitignore`, `.gitmodules`, `vendor/`, `scripts/location-db/`, `LICENSE.md`, `THIRD_PARTY_LICENSES.md`, `keystore.properties.example`, `.env.example`, `.github/workflows/ci.yml`), plus a minimal `docker-compose.yml` and concise `README.md`. Drop `compose-test-app/`, `e2e-tests/`, `privacy-benchmark/`, `channel-plugin/`, `docs/`, `.claude/`, `.claude-plugin/`, `agents/`, `scripts/privacy/`, `CONTRIBUTING.md`, `CLAUDE.md`, `Makefile`, and upstream release workflows.
- **Build & Verification Environment**:
  - Host machine has no local `java` or `ANDROID_HOME`, but has **Docker 29.9.2**.
  - All Gradle verification (`ktlintCheck`, `detekt`, `lintGmsDebug`, `testGmsDebugUnitTest`, `assembleGmsDebug`) will run inside a Docker container with cached Gradle and Android SDK volumes.
- **Additional API 33+ & `ArcTunnel` Sites Found During Traversal (Beyond `PLAN.md`)**:
  - `McpAccessibilityService.kt`: `clearCache()` (API 33+) and `AccessibilityServiceInfo.FLAG_INPUT_METHOD_EDITOR` (API 33+) must also be guarded.
  - `TypeInputController.kt` / `TypeInputControllerImpl.kt`: `SurroundingText` is API 31+ (`Build.VERSION_CODES.S`) — guard or wrap with a plain Kotlin data class to avoid API 30 class-loading / lint issues.
  - `AndroidManifest.xml`: remove `ArcTunnelEnrollService` declaration; add `READ_EXTERNAL_STORAGE` (`android:maxSdkVersion="32"`).
  - `app/src/main/res/values/strings.xml`: remove `arc_tunnel*` string resources.
  - Additional `POST_NOTIFICATIONS` / `NEARBY_WIFI_DEVICES` sites: `PermissionUtils.kt`, `MainActivity.kt`, `OAuthApprovalNotifier.kt`, `ElevationApprovalNotifierImpl.kt`, `UpdateNotifier.kt`, `WifiEventListener.kt`.

---

## 2. Execution Strategy (Quota-Conscious Subagents, Atomic Changes, Independent Verifier)

- **Coarse-Grained Atomic Phases (5 Total)**:
  - 1 subagent per phase (no per-file subagent fan-out) to minimize token and quota overhead.
- **Model Tiering**:
  - `flash`: mechanical repo cleanup/flattening (Phase 0) and straightforward file/reference deletion (Phase 1).
  - `inherit`: API 30 fallbacks and guards (Phase 2), `CompactDiffFormatter` + `CompactScreenDiffCache` (Phase 3), and the Independent Verifier (Phase 4).
- **Phase Ordering Optimization**:
  - Execute **Phase 1 (Remove `ArcTunnel`) BEFORE Phase 2 (`minSdk = 30`)** so we do not spend quota fixing API 33+ calls inside `ArcTunnelCtNotifier` or `ArcTunnelServiceAlerts` right before deleting them.
- **Atomic Commits**:
  - Each implementation phase ends with one clean, self-contained git commit on `main`.
- **Independent Verifier**:
  - A separate read-only verifier subagent (that did not author the changes) audits `git diff` against `PLAN.md` and runs the Docker Gradle verification suite, producing a structured PASS/FAIL report.

---

## 3. Phases

### Phase 0: Brand-New Repo Cleanup & Bootstrap
- **Subagent Model**: `flash`
- **Commit Message**: `chore: bootstrap clean repository from boilerplate`
- **Scope**:
  - Move only required files/dirs (`app/`, `privacy/`, `gradle/`, `gradlew`, `gradlew.bat`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `.editorconfig`, `.gitignore`, `.gitmodules`, `vendor/`, `scripts/location-db/`, `LICENSE.md`, `THIRD_PARTY_LICENSES.md`, `keystore.properties.example`, `.env.example`, `.github/workflows/ci.yml`) from `ARC-MCP/` to workspace root (`C:\Users\abdka\Development\android-remote-control-mcp\`).
  - Remove remaining `ARC-MCP/` directory and broken root `.git/`.
  - Trim `settings.gradle.kts` to `include(":app")` and `include(":privacy")`.
  - Add minimal `docker-compose.yml` (JDK 17 + `python3` + Android SDK + persistent Gradle/SDK cache volumes) and a concise `README.md`.
  - Run `git init -b main`, `git add -A`, and `git commit -m "chore: bootstrap clean repository from boilerplate"`.

### Phase 1: Remove Built-in Free E2E HTTPS Tunnel (`ArcTunnel`)
- **Subagent Model**: `flash`
- **Commit Message**: `refactor: remove ArcTunnel implementation, settings, UI, and tests`
- **Scope**:
  - Delete `services/tunnel/arctunnel/` (main & test), `ArcTunnelSettings.kt`, `ArcTunnelSettingsImpl.kt`, `ArcTunnelRenewalBlock.kt`, `ArcTunnelSettingsSection.kt`, `ArcTunnelRenewalViewModel.kt`, `ArcTunnelViewModel.kt`, `debug/E2EArcTunnel*.kt`, and corresponding unit tests.
  - Remove `ArcTunnelEnrollService` from `AndroidManifest.xml` and `arc_tunnel*` strings from `res/values/strings.xml`.
  - Update `TunnelProviderType.kt`, `ServerConfig.kt` (default `CLOUDFLARE`), `SettingsRepository.kt`, `SettingsRepositoryImpl.kt`, `di/AppModule.kt`, `TunnelManager.kt`, `TunnelProvider.kt`, `McpApplication.kt`, `ClientIpSource.kt`, `McpListenerRulesImpl.kt`, `OAuthHttpFetcher.kt`, `AdbConfigHandler.kt`, `AdbConfigReceiver.kt`, `AdbServiceTrampolineActivity.kt`, `E2EConfigReceiver.kt`, `ConnectionInfoCard.kt`, `MainScreen.kt`, `ServerScreen.kt`, `ServerTabScreen.kt`, `SettingsScreen.kt`, `TunnelSettingsScreen.kt`, and update affected unit tests.
  - Verify zero remaining `ArcTunnel` / `ARC_TUNNEL` / `arc_tunnel` / `arcTunnel` references in `app/src/`.

### Phase 2: Android 11+ Support (`minSdk = 30`)
- **Subagent Model**: `inherit`
- **Commit Message**: `feat: add Android 11+ (API 30) support with API guards and text-input fallback`
- **Scope**:
  - Lower `minSdk` from `33` to `30` in `app/build.gradle.kts`.
  - Split `accessibility_service_config.xml`: remove `flagInputMethodEditor` from `res/xml/accessibility_service_config.xml` and add `res/xml-v33/accessibility_service_config.xml` with `flagInputMethodEditor`.
  - Guard `McpAccessibilityService.kt` (`onCreateInputMethod`, `McpInputMethod`, `inputMethodInstance`, `FLAG_INPUT_METHOD_EDITOR`, `clearCache()`).
  - Guard `TypeInputController` / `TypeInputControllerImpl` for API 31 (`SurroundingText`) & API 33 (`InputMethod`) so `isReady()` returns `false` on `< API 33` without leaking `SurroundingText` into API 30 bytecode/lint.
  - Add `AccessibilityNodeInfo.ACTION_SET_TEXT` fallback in `TextInputTools.kt` when `Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU` (with testable `sdkIntProvider`).
  - Add `READ_EXTERNAL_STORAGE` (`android:maxSdkVersion="32"`) to `AndroidManifest.xml`; guard `READ_MEDIA_*` / `READ_MEDIA_VISUAL_USER_SELECTED` in `BuiltinStorageLocation.kt`, `StorageLocationProviderImpl.kt`, `MediaStoreFileOperationsImpl.kt`, `StorageSettingsScreen.kt`.
  - Guard `POST_NOTIFICATIONS` and `NEARBY_WIFI_DEVICES` in `PermissionUtils.kt`, `MainActivity.kt`, `OAuthApprovalNotifier.kt`, `ElevationApprovalNotifierImpl.kt`, `UpdateNotifier.kt`, `WifiEventListener.kt`, `PermissionsSettingsScreen` / `ServerScreen`.
  - Add unit tests for API 30–32 text-input fallback and permission guards.

### Phase 3: `android-agent` Compact Numbered List + Incremental Screen Diffing
- **Subagent Model**: `inherit`
- **Commit Message**: `feat: add compact numbered list and incremental screen diffing`
- **Scope**:
  - Create `CompactScreenDiffCache.kt` (interface + `@Singleton` thread-safe `CompactScreenDiffCacheImpl` caching `{packageName, lines}`) and `CompactDiffFormatter.kt` in `services/accessibility/`.
  - Format kept nodes (after `WebViewNodeMerger` + `PrivacyToolGate.tree()`) into `[idx] role "label" (flags) (node_id)` lines with:
    - Identical screen -> `"$packageName | $orientation | no change"`
    - `< 60%` changed -> `"$packageName | $orientation | ${lines.size} items | ${changed.size} changed:\n..."`
    - First look / app switch / `>= 60%` changed / `full = true` -> full numbered list + cache update.
  - Wire into `ScreenIntrospectionTools.kt` (`get_screen_state` with `format` = `"compact_diff"` default or `"tsv"`, `full` = `false`, preserving `UNTRUSTED_CONTENT_WARNING`) and `di/AppModule.kt`.
  - Add unit tests (`CompactDiffFormatterTest`, `CompactScreenDiffCacheTest`, and `ScreenIntrospectionToolsTest` updates for both `"compact_diff"` default and explicit `format = "tsv"`).

### Phase 4: Independent Verification Gate
- **Subagent Model**: `inherit` (read-only audit + Docker build/test)
- **Scope**:
  - Run Docker Gradle suite:
    `./gradlew :app:ktlintCheck :app:detekt :app:lintGmsDebug :app:testGmsDebugUnitTest :app:assembleGmsDebug`
  - Audit `git log --stat` and `git diff` against `PLAN.md` (zero `ArcTunnel` references, no unguarded API 31–33 calls, `UNTRUSTED_CONTENT_WARNING` & `PrivacyToolGate` preserved, clean atomic commits).
  - Return structured PASS/FAIL report; if FAIL, run one focused fix pass and re-verify.
