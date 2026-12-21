# Security Policy

## Architecture & Data Privacy

Balloon is designed as a **100% local-first, Bring-Your-Own-Key (BYOK)** Android client:

- **API Key Storage:** Your Google AI Studio Gemini API key is stored exclusively on-device using `EncryptedSharedPreferences` backed by the **Android Keystore**. It is never transmitted to any third-party backend—only directly to Google's `generativelanguage.googleapis.com` API over HTTPS (`x-goog-api-key` header).
- **Local Vault:** All chats, folders, preprompts, saved quotes, and clipped images reside strictly inside your app's private SQLite Room database and internal storage (`filesDir/clips/`).
- **On-Device OCR:** Text extraction on web clips runs 100% on-device via ML Kit Text Recognition.
- **Zero Telemetry:** Balloon contains no analytics SDKs, crash-tracking beacons, or external servers.

## Reporting a Vulnerability

If you discover a security issue (for example, improper key handling, WebView security concerns, or data leakage), please open a private security advisory on GitHub or contact the maintainer directly rather than posting exploit details in a public issue.
