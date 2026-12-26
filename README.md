# VibeFlow — AI Floating Chat Translator (Android)

Native Kotlin + Jetpack Compose (Material 3) floating chat translator, slang decoder, and smart reply assistant (`minSdk = 26`, `targetSdk = 35`).

## Features

- **1-Tap In-Chat Translation (`FloatingBubbleService` + `ChatTranslateAccessibilityService`)**
  - Draggable `48dp` frosted orb with rotating indigo gradient ring, spring edge-snapping, configurable idle fade/tuck, and drag-to-dismiss zone.
  - Per-app visibility whitelist (auto-shows in selected messaging apps, hides everywhere else).
  - Replaces typed text in-place via `ACTION_SET_TEXT` (with clipboard + `ACTION_PASTE` fallback).
  - 4.5s post-translate floating pill (`Casual` / `Polite` / `Short` / `Undo`) — all 4 tones returned in one JSON call for 0ms switching.
- **Instant Meaning & Slang Decoder (`ProcessTextActivity`)**
  - Highlight any text in any app → tap **"Vibe Meaning"** (`ACTION_PROCESS_TEXT`).
  - Tap the bubble when the chat input is empty (or long-press) to decode clipboard text under Android 10+ window-focus rules.
  - Shows natural meaning (default Hinglish), optional slang/vibe note, and 3 clickable Smart Reply chips (copy + auto-insert when Accessibility is active).
- **Dual-API Engine (`Gemini` + `Groq`)**
  - Routing modes: `Smart Auto (Gemini → Groq)`, `Speed First (Groq → Gemini)`, `Gemini Only`, `Groq Only`.
  - 6-second timeout per attempt, 60-second in-memory cooldown circuit breaker, resilient markdown-fence stripping JSON parser.
  - API keys encrypted on-device with **Android Keystore AES-256-GCM** + DataStore Preferences, and redacted from debug HTTP logs.
- **Local Phrase Cache & Privacy Shield**
  - Room DB (KSP) stores translation history, bookmarked phrases, and SHA-256 keyed offline phrase cache (`0ms` repeat lookups).
  - Pre-API regex Privacy Shield blocks OTPs, passwords, UPI VPAs, phone numbers, and Luhn-valid card numbers before leaving the device.

## Setup & Running in Android Studio

1. Open this folder (`Translator_app`) in **Android Studio Ladybug (2024.2+) or newer**.
2. Wait for **Gradle Sync** (JDK 17, Android SDK 35). If Android Studio prompts to initialize the Gradle wrapper (`gradlew` / `gradle-wrapper.jar`), accept it or run `gradle wrapper` from a terminal with Gradle installed.
3. Run the app on an Android 8.0–15 device or emulator (`app` run configuration).
4. In the 3-step onboarding wizard (or **Settings & API**):
   - Add a free **Gemini API Key** from [Google AI Studio](https://aistudio.google.com/apikey) (`gemini-2.5-flash` default).
   - Optionally add a free **Groq API Key** from [Groq Console](https://console.groq.com/keys) (`llama-3.3-70b-versatile` default, preset for `llama-3.1-8b-instant`).
   - Tap **Test Keys** to verify connectivity.
5. Grant **Display Over Other Apps**, **Accessibility Service**, and **Notifications** (Android 13+).

> **Tip for Android 13–15 Sideloaded APKs:** If the Accessibility toggle is greyed out with *"Restricted setting"*, open **Settings → Apps → VibeFlow → ⋮ (top right) → Allow restricted settings**, then return to Accessibility settings to enable it.

## Running Unit Tests

Once synced in Android Studio (or with Gradle installed):

```bash
./gradlew testDebugUnitTest
```

Includes tests for:
- `PrivacyShieldTest` — OTP, UPI vs. email, phone, password, Luhn card checks, and normal Hinglish chat.
- `DualAiEngineTest` — markdown-fence stripping and resilient JSON extraction.
- `CacheKeyTest` — whitespace/case normalization and target language separation.

## Tech Stack

- Kotlin `2.1.0`, Jetpack Compose BOM `2025.01.01`, Material 3
- Coroutines/Flow, Navigation Compose `2.8.5`
- Retrofit `2.11.0` + OkHttp `4.12.0` + `kotlinx-serialization-json 1.7.3`
- Room `2.6.1` (KSP), DataStore Preferences `1.1.2`, Android Keystore AES-256-GCM
