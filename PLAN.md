# Fork Plan: `android-remote-control-mcp` (Android 11+, No ARC E2E Tunnel, `android-agent` Screen Diffing)

## Goals

1. **Android 11+ Support (`minSdk = 30`)** — Lower minimum SDK from Android 13 (API 33) to Android 11 (API 30) with clean API-level guards and text-input fallback.
2. **Remove Built-in Free E2E HTTPS Tunnel (`ArcTunnel`)** — Remove `arc-tunnel.io` enrollment, certificate/CT monitoring, dial-back, and UI/settings (since custom/forked builds are rejected by the upstream tunnel server anyway). Keep **Cloudflare**, **ngrok**, and direct HTTP/HTTPS (for **Tailscale** / **NetBird** / **`cloudflared-android`**).
3. **Add `android-agent` Compact Numbered List + Incremental Screen Diffing** — Adopt [`nebigoktug/android-agent`](https://github.com/nebigoktug/android-agent)'s token-saving screen representation: a short numbered list from the accessibility tree, and on subsequent looks in the same app, sending only changed lines.

---

## 1. Android 11+ Support (`minSdk = 30`)

### 1.1 Gradle Configuration
- `app/build.gradle.kts` (line 221): change `minSdk = 33` → `minSdk = 30`.
- `compose-test-app/build.gradle.kts` (line 28): change `minSdk = 33` → `minSdk = 30`.

### 1.2 Accessibility `InputMethod` API (API 33+) & Text Input Fallback
- `app/src/main/res/xml/accessibility_service_config.xml`:
  - Remove `flagInputMethodEditor` from base `res/xml/accessibility_service_config.xml`.
  - Add `app/src/main/res/xml-v33/accessibility_service_config.xml` with `flagInputMethodEditor` included.
- `app/src/main/kotlin/.../services/accessibility/McpAccessibilityService.kt`:
  - Guard `onCreateInputMethod()`, `McpInputMethod`, and `inputMethodInstance` with `@RequiresApi(Build.VERSION_CODES.TIRAMISU)` / `Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU`.
- `app/src/main/kotlin/.../services/accessibility/TypeInputControllerImpl.kt`:
  - Gate `InputMethod` / `SurroundingText` (API 31+) calls so `isReady()` returns `false` on `< API 33`.
- `app/src/main/kotlin/.../mcp/tools/TextInputTools.kt`:
  - When `Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU`, fall back to `AccessibilityNodeInfo.ACTION_SET_TEXT` on the focused/target editable node (already used in `appendCharToFocused` / DEL handling) instead of failing in `awaitInputConnectionReady`.

### 1.3 Storage & Notification Permissions (API 33+)
- `app/src/main/AndroidManifest.xml`:
  - Keep `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`, `READ_MEDIA_VISUAL_USER_SELECTED`, and `POST_NOTIFICATIONS` for Android 13+, and add `READ_EXTERNAL_STORAGE` (`android:maxSdkVersion="32"`) for Android 11–12.
- `BuiltinStorageLocation.kt`, `StorageLocationProviderImpl.kt`, `MediaStoreFileOperationsImpl.kt`, `StorageSettingsScreen.kt`:
  - Gate `READ_MEDIA_*` / `READ_MEDIA_VISUAL_USER_SELECTED` checks behind `Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU`, falling back to `READ_EXTERNAL_STORAGE` on API 30–32.
- Notification permission checks (`PermissionsSettingsScreen` / `ServerScreen`):
  - Treat `POST_NOTIFICATIONS` as automatically granted when `Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU`.

### 1.4 Verification
- Run `./gradlew :app:lintDebug :app:assembleDebug :app:testDebugUnitTest` inside Docker Compose to catch any remaining API 31–32 calls.

---

## 2. Remove Built-in Free E2E HTTPS Tunnel (`ArcTunnel`)

### 2.1 Delete `ArcTunnel` Implementation, UI, Debug Probes & Tests
- `app/src/main/kotlin/.../services/tunnel/arctunnel/` (entire directory)
- `app/src/test/kotlin/.../services/tunnel/arctunnel/` (entire directory)
- `app/src/main/kotlin/.../data/repository/ArcTunnelSettings.kt`
- `app/src/main/kotlin/.../data/repository/ArcTunnelSettingsImpl.kt`
- `app/src/main/kotlin/.../ui/components/ArcTunnelRenewalBlock.kt`
- `app/src/main/kotlin/.../ui/screens/settings/ArcTunnelSettingsSection.kt`
- `app/src/main/kotlin/.../ui/viewmodels/ArcTunnelRenewalViewModel.kt`
- `app/src/main/kotlin/.../ui/viewmodels/ArcTunnelViewModel.kt`
- `app/src/debug/kotlin/.../debug/E2EArcTunnel*.kt` (3 files)
- `app/src/test/kotlin/.../data/repository/ArcTunnelSettingsImplTest.kt`
- `app/src/test/kotlin/.../ui/screens/settings/ArcTunnelSettingsContentTest.kt`
- `app/src/test/kotlin/.../ui/viewmodels/ArcTunnelRenewalViewModelTest.kt`
- `app/src/test/kotlin/.../ui/viewmodels/ArcTunnelViewModelTest.kt`

### 2.2 Update Core Models, DI, Repositories, Services & UI
- `TunnelProviderType.kt`: remove `ARC_TUNNEL` (keep `CLOUDFLARE`, `NGROK`).
- `ServerConfig.kt`: default `tunnelProvider = TunnelProviderType.CLOUDFLARE`, remove `arcTunnel*` fields & `DEFAULT_ARC_TUNNEL_BASE_ADDRESS`.
- `SettingsRepository.kt` / `SettingsRepositoryImpl.kt`: remove `ArcTunnelSettings` inheritance/delegation and `ARC_TUNNEL_*` DataStore keys; default to `CLOUDFLARE`.
- `di/AppModule.kt`: remove all `ArcTunnel*` Hilt bindings.
- `services/tunnel/TunnelManager.kt` & `TunnelProvider.kt`: remove `arcTunnelProviderFactory` and `ARC_TUNNEL` branch.
- `McpApplication.kt`: remove `ArcTunnelServiceAlertsImpl.clearLeftover(this)` and `ARC_TUNNEL_*` notification channels.
- `mcp/ClientIpSource.kt`, `mcp/McpListenerRulesImpl.kt`, `mcp/oauth/OAuthHttpFetcher.kt`: remove `ArcTunnel` host/listener special cases.
- `services/mcp/AdbConfigHandler.kt`, `AdbConfigReceiver.kt`, `AdbServiceTrampolineActivity.kt`, `debug/E2EConfigReceiver.kt`: remove `arcTunnel` extras/flags.
- `ui/components/ConnectionInfoCard.kt`, `ui/screens/MainScreen.kt`, `ServerScreen.kt`, `ServerTabScreen.kt`, `SettingsScreen.kt`, `ui/screens/settings/TunnelSettingsScreen.kt`: remove `ArcTunnelSettingsSection`, `ArcTunnelRenewalBlock`, and `ArcTunnelViewModel` wiring.
- Update affected unit tests (`ServerConfigTest`, `TunnelProviderTypeTest`, `SettingsRepository*Test`, `TunnelManagerTest`, `AdbConfigHandlerTest`, `ConnectionInfoCardTest`, etc.).

---

## 3. Add `android-agent` Compact Numbered List + Incremental Screen Diffing

### 3.1 How `android-agent` Works
- Instead of sending a full TSV + `hierarchy:` block (or screenshot) on every turn, format kept UI elements into a short numbered list:
  ```text
  com.android.settings | portrait | 15 items
  [0] button "Search settings" (n12)
  [1] button "Wi-Fi · HomeNetwork" (n15)
  [2] toggle "Bluetooth" (on) (n18)
  ```
- Cache the previous `{packageName, lines}` in a singleton `CompactScreenDiffCache`.
- On subsequent calls (`full = false`, same `packageName`, and previous lines exist):
  - Compute `changed = lines.filter { it !in prevLinesSet }`.
  - If `changed.isEmpty()`: return `"$packageName | $orientation | no change"`.
  - If `changed.size < lines.size * 0.6`: return `"$packageName | $orientation | ${lines.size} items | ${changed.size} changed:\n" + changed.joinToString("\n")`.
  - Otherwise (first look, app switched, `full = true`, or `>= 60%` changed): return the full numbered list and update the cache.

### 3.2 Integration into `android-remote-control-mcp`
- **New `CompactDiffFormatter` & `CompactScreenDiffCache`** (under `services/accessibility/`):
  - Reuses the existing `AccessibilityNodeData` tree (after `WebViewNodeMerger` and `PrivacyToolGate.tree()` so PII redaction still applies).
  - Maps each kept node to a concise role (`button`, `toggle`, `input`, `text`, `image`, `list`) + label (`text` / `contentDescription` / position fallback) + state flags (`on`/`off`, `disabled`, `offscreen`) + `node_id` (so existing `android_tap_element(node_id=...)` works directly, or optionally also resolve `[index]` via the cache).
- **Expose in `ScreenIntrospectionTools.kt` (`get_screen_state`):**
  - Add optional parameters to `android_get_screen_state`:
    - `format`: `"tsv"` (existing default, or `"compact_diff"` as new default — configurable)
    - `full`: `Boolean = false` (forces full numbered list instead of diff)
  - Or expose a dedicated `android_get_screen_diff` tool alongside `android_get_screen_state` so existing clients keep working while agents can opt into ultra-low-token diffing.
- **Unit Tests:**
  - Test first-call full output, identical-screen `"no change"`, `< 60%` incremental diff, `>= 60%` fallback to full output, package-change reset, and `full = true` override.
