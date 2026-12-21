# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Stack
delegated: Native Android — Kotlin, Jetpack Compose, Material 3 (pure OLED dark mode), MVVM + Repository + manual DI, Room (SQLite), EncryptedSharedPreferences / Android Keystore, OkHttp SSE streaming against Google Gemini API (`gemini-helium`).

## Users
Knowledge workers, students, engineers, researchers, and writers on Android who want a fast, zero-lag personal AI chat and structured offline knowledge vault powered by their own Google AI Studio Gemini API key.

## Product Purpose
Balloon pairs direct streaming conversations with `gemini-helium` and an offline-first categorized vault ("inflated knowledge folders") so users can save full answers, selected excerpts, code blocks, and rendered mathematical formulas into themed frosted-glass folders and reuse those folders as persistent background context in future chats.

## Positioning
100% local-first Android vault with zero external backend, bring-your-own Keystore-protected Gemini API key, adaptive folder views (List View for snippets/chats vs. 2-column native LaTeX Formula Grid), per-chat token/context/preprompt controls, and 60/120fps OLED craft.

## Capabilities and Constraints
- Android-only native app; pure OLED `#000000` palette and consistent extra-rounded (`28.dp` / `CircleShape`) input pills and `24.dp`–`28.dp` sheets/popovers.
- Sole model: `gemini-helium` via `generativelanguage.googleapis.com/v1beta`.
- Offline SQLite persistence via Room (`chats`, `messages`, `folders`, `saved_cards`, `preprompts`).
- No `SYSTEM_ALERT_WINDOW` or `AccessibilityService` overlays.
- All heavy parsing, database, and streaming work offloaded from the UI thread with 30–50ms SSE UI throttling.

## Product Principles
1. Zero-lag 60/120fps responsiveness across streaming, scrolling, and animations.
2. Strict visual fidelity to the Balloon OLED aesthetic and pill-corner geometry.
3. Context-aware intelligence without UI clutter: attached folder knowledge and saved excerpts inform the chat silently via structured system context rather than noisy inline quoting.
4. Absolute local privacy: user API keys live exclusively in Android Keystore-backed encrypted storage, and all knowledge lives locally in SQLite.
