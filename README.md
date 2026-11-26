# Android Remote Control MCP

An Android application that runs an on-device **MCP (Model Context Protocol)** server over Streamable HTTP/HTTPS, enabling AI agents to inspect and control Android devices via Accessibility Services and MediaProjection screen capture.

This repository is a fork of **[Android Remote Control MCP](https://github.com/danielealbano/android-remote-control-mcp)** adapted for **Android 11+ (API 30+)** devices, streamlined connectivity, and token-efficient incremental screen diffing inspired by **[android-agent](https://github.com/nebigoktug/android-agent)**.

## Credits & Attribution

This project builds directly on the work of two original open-source projects:

- **[Android Remote Control MCP](https://github.com/danielealbano/android-remote-control-mcp)** by **Daniele Salvatore Albano** (GPLv3+) — The foundation and upstream codebase providing the on-device Ktor/Netty Streamable HTTP/HTTPS MCP server, Accessibility & MediaProjection automation tools, OAuth 2.1 / Bearer token authentication, Cloudflare tunnel support, Jetpack Compose UI, and the `:privacy` on-device PII redaction core.
- **[android-agent](https://github.com/nebigoktug/android-agent)** by **nebigoktug** — The inspiration and design for the compact numbered accessibility-tree list and incremental line-diffing representation (`<package> | <orientation> | ...`, `no change`, and `< 60%` changed-lines diffing) adopted to significantly reduce LLM token usage across turns.

## What Changed in This Fork

### 1. Android 11+ Support (`minSdk = 30`, lowered from API 33)

- **Split Accessibility Config**: Moved `flagInputMethodEditor` into `app/src/main/res/xml-v33/accessibility_service_config.xml` while keeping the base `res/xml/accessibility_service_config.xml` compatible with API 30+.
- **API-Level Guards & Permissions**: Guarded API 31–33+ APIs (`InputMethod`, `SurroundingText`, `READ_MEDIA_*`, `POST_NOTIFICATIONS`, `NEARBY_WIFI_DEVICES`) with `Build.VERSION.SDK_INT` checks and added `READ_EXTERNAL_STORAGE` (`android:maxSdkVersion="32"`) for Android 11–12.
- **Text Input Fallback**: Added an `AccessibilityNodeInfo.ACTION_SET_TEXT` fallback on Android 11–12 (API 30–32) when the API 33+ Accessibility `InputMethod` is unavailable.

### 2. Compact Numbered List + Incremental Screen Diffing (`compact_diff`)

- **Pipeline Integration**: Added `CompactDiffFormatter` and `CompactScreenDiffCache` running after `WebViewNodeMerger` and `PrivacyToolGate` so on-device PII masking remains intact.
- **Default Format**: `android_get_screen_state` now defaults to `format="compact_diff"` (`full=false`), returning a short numbered list with role, label, state flags, and `node_id`:

  ```text
  com.android.settings | portrait | 15 items
  [0] button "Search settings" (n12)
  [1] button "Wi-Fi · HomeNetwork" (n15)
  [2] toggle "Bluetooth" (on) (n18)
  ```

- **Incremental Updates**: Subsequent lookups in the same app return `no change` when identical, only changed lines when `< 60%` of lines changed, or a full refresh on app switch, `>= 60%` change, or `full=true`.
- **TSV Fallback**: Preserved the original `tsv` format via `format="tsv"`.

### 3. Streamlined Connectivity & Single FOSS Build

- **Removed `ArcTunnel`**: Removed built-in `arc-tunnel.io` enrollment, CT/certificate monitoring, UI, and tests (custom/forked builds are rejected by the upstream tunnel server).
- **Removed `ngrok` & `gms` Flavor**: Removed the `ngrok` tunnel provider and collapsed the `gms`/`foss` flavors into a single FOSS-only build with no Google Play Services dependency.
- **Kept Core Connectivity**: Direct HTTP/HTTPS (LAN, Tailscale, NetBird, `cloudflared-android`) and Cloudflare Quick Tunnels with Bearer token and OAuth 2.1 authentication remain supported.

## Project Structure

- `:app` — Android application, Ktor/Netty MCP server, accessibility & capture services, Compose UI
- `:privacy` — Pure-JVM on-device PII detection core

## Building & Testing

Run Gradle checks and builds inside Docker:

```bash
docker compose run --rm android-build ./gradlew :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest :app:assembleDebug
```

## License

Licensed under GPLv3 or later. Original copyright belongs to Daniele Salvatore Albano. See [LICENSE.md](LICENSE.md) and [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
