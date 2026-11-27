# Android Remote Control MCP

An Android application that runs an on-device **MCP (Model Context Protocol)** server over Streamable HTTP/HTTPS, enabling AI agents to inspect and control Android devices via Accessibility Services and MediaProjection screen capture.

## Highlights

- **Android 11+ Support (API 30+)** — Runs on Android 11 and newer devices with API-level guards and an `ACTION_SET_TEXT` fallback on API 30–32.
- **Flexible Connectivity** — Supports direct HTTP/HTTPS (LAN, Tailscale, NetBird, `cloudflared-android`), Cloudflare Quick Tunnels, and ngrok, with bearer token and OAuth 2.1 authentication.
- **Compact Diff Screen Introspection** — Formats the accessibility tree into a compact numbered list (`compact_diff`) and sends incremental line diffs on subsequent lookups in the same app (with `tsv` format available as an explicit fallback).
- **On-Device Privacy Mode** — Masks detected PII in tool outputs locally via the `:privacy` module before data leaves the device.

## Project Structure

- `:app` — Android application, Ktor/Netty MCP server, accessibility & capture services, Compose UI
- `:privacy` — Pure-JVM on-device PII detection core

## Building & Testing

Run Gradle checks and builds inside Docker:

```bash
docker compose run --rm android-build ./gradlew :app:ktlintCheck :app:detekt :app:lintGmsDebug :app:testGmsDebugUnitTest :app:assembleGmsDebug
```

## License

Licensed under GPLv3 or later. See [LICENSE.md](LICENSE.md) and [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
