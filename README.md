<div align="center">

<img src="app/src/main/res/drawable-nodpi/balloon_logo.webp" alt="Balloon Logo" width="110" />

# Balloon

**A pure-OLED native Android AI chat & personal knowledge-vault app powered directly by the Google Gemini API.**

[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue?style=flat-square)](LICENSE)

*Bring your own Google AI Studio key. Zero backend. Zero slop. Locked 60/120fps OLED Liquid Glass.*

</div>

---

## Why Balloon?

Most AI chat apps bury your best insights in an endless scroll of disposable threads. **Balloon** turns every conversation into an offline-first **personal knowledge vault**—letting you highlight quotes, save LaTeX formulas, clip & annotate live Google searches with on-device OCR, and organize everything into frosted-glass folders that silently feed back into your chat context.

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/quick-google.jpg" alt="Quick-Google Mini-Window" width="23%" />
  <img src="docs/screenshots/clip-edit.jpg" alt="Clip & Edit Studio" width="23%" />
  <img src="docs/screenshots/folder-clips.jpg" alt="Liquid Glass Folder Cards & OCR" width="23%" />
  <img src="docs/screenshots/folder-details.jpg" alt="Dynamic Ambient Folder Details" width="23%" />
</p>

---

## Key Features

### Chat & Reasoning (`Gemini Helium`)
- **Direct SSE Streaming:** Streams directly from Google's Gemini API (`streamGenerateContent?alt=sse`) with 40ms frame-paced coalescing and a Gemini-style progressive fade-in animation.
- **Background Multi-Chat Generation:** Switching to another chat or browsing folders never interrupts an in-flight response.
- **1M Context Window Ring:** Per-chat circular context meter inside the `•••` menu showing active conversation memory against Gemini's 1M-token window, alongside output token limits, persistent folder context toggle, and 10 practical built-in preprompts (plus custom preprompts).
- **Anti-Slop Concise System Prompt:** Engineered to keep answers sharp, direct, and genuinely helpful without filler.
- **Long-Press Edit & Re-Ask:** Edit any previous prompt in-place and re-run from that point.

### Native Math & Code Rendering
- **Custom Canvas LaTeX Engine:** Renders display & inline math (fractions, roots, matrices, integrals, sums, Dirac bra-ket notation, Greek letters, Unicode superscripts/subscripts) natively with zero WebView overhead.
- **Native Dark Syntax-Highlighted Code Blocks:** Clean horizontal scrolling + one-tap Copy (raw markdown backticks never leak into the UI).

### Frosted-Glass Knowledge Vault & Dynamic Ambient Themes
- **Touch-Drag Vault Sidebar:** Swipe right from any chat to slide open your collapsible 2×2 frosted-glass folder grid and recent chats with 1:1 finger tracking.
- **7 Atmospheric Folder Themes:** `Smoke`, `Sakura`, `Midnight`, `Violet`, `Matcha`, `Amber`, and `Ruby`—each driving subtle OLED top/bottom radial ambient glows and tinted Liquid Glass cards (zero per-frame blur lag).
- **Telegram-Style Folder Description Page:** Tap any folder header to edit its name & description, switch themes live, and filter between **Saved Items** and **Clips & Media**.
- **Jump-to-Quote Centering:** Tapping a saved quote jumps straight to the source chat, centers the exact passage on screen, and briefly highlights it in soft selection blue.

### Quick-Google Mini-Window → Clip & Edit → On-Device OCR
- **Text Selection Toolbar:** Highlight any word or phrase in a response to **Google**, **Reply**, **Save**, or **Copy**.
- **Floating Dark Google Mini-Window:** Opens an anchored dark-mode `WebView` right above the selected word without leaving your chat.
- **Full-Screen `Clip & Edit` Studio:** Capture the live page to crop (`Free`, `Original`, `1:1`, `16:9`, `Rotate`), annotate with **Pen**, **Highlighter**, and **Eraser** (with full Undo/Redo), pick a target folder, and save.
- **On-Device ML Kit OCR:** Automatically extracts searchable text from your cropped & annotated clip and renders it as an aspect-aware Liquid Glass media card inside your folder.

---

## Tech Stack & Architecture

| Layer | Technology |
| :--- | :--- |
| **UI** | Kotlin, Jetpack Compose, Material 3, pure `#000000` OLED Liquid Glass |
| **Architecture** | MVVM + Repository Pattern + Kotlin Coroutines & `StateFlow` |
| **Local Storage** | Room (SQLite) with explicit schema migrations (`v3 → v4 → v5`) |
| **Security** | `EncryptedSharedPreferences` + Android Keystore (local BYOK) |
| **Networking** | OkHttp 4 + Server-Sent Events (`streamGenerateContent`) |
| **Web & OCR** | `androidx.webkit` (algorithmic darkening), Chrome Custom Tabs, ML Kit Text Recognition, Coil |

---

## Getting Started

### Prerequisites
- Android Studio Ladybug / Meerkat (or newer) with **JDK 17+**
- Android SDK **Compile SDK 36** (`minSdk 26`, Android 8.0+)
- A free or paid API key from [Google AI Studio](https://aistudio.google.com/apikey)

### Build & Run
```bash
git clone https://github.com/Raimbek-pro/balloon.git
cd balloon

# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build minified release APK
./gradlew assembleRelease
```

### Release Signing (Optional)
For production releases, create a `keystore.properties` file in the project root (gitignored) or set `BALLOON_KEYSTORE_PATH`, `BALLOON_KEYSTORE_PASSWORD`, `BALLOON_KEY_ALIAS`, and `BALLOON_KEY_PASSWORD` in your environment:

```properties
storeFile=/path/to/your-release.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

### Custom Sticker Packs (Optional)
Balloon ships with 9 built-in die-cut icon stickers. To bundle your own local `.webp`/`.png` sticker packs during a personal build, place subdirectories under `app/src/main/assets/stickers/<pack_name>/` (automatically gitignored to keep third-party art out of public forks).

---

## Privacy & Security

- **100% Offline-First:** Chats, folders, clips, and OCR text stay on your device.
- **Bring Your Own Key:** Your Gemini API key is encrypted locally in the Android Keystore and sent only to Google's API endpoint.
- See [SECURITY.md](SECURITY.md) for details.

---

## License

Licensed under the **Apache License 2.0** — see [LICENSE](LICENSE) for full details.
