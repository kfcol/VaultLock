# Allagí

**True Software Lockout for Android** — a strict, privacy-first, 100% offline focus and digital wellbeing app built with Kotlin, Jetpack Compose, and Material 3.

![Version](https://img.shields.io/badge/version-v2.3.0-blue)
![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--36)-3DDC84)
![Stack](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20%2B%20M3-7F52FF)
![Offline](https://img.shields.io/badge/Privacy-100%25%20Offline-success)

*Allagí* (Greek for *change*) enforces distraction-free focus sessions using Android's Accessibility Service and system screen-lock APIs so locked sessions actually hold—without accounts, ads, subscriptions, analytics, or cloud servers.

---

## Key Features

### Lock Enforcement & Schedules
- **Quick Lock (`Lock Now`)**: Start instant timed focus sessions in minutes, hours, or optional extended multi-day mode with customizable presets and an optional pre-lock grace delay.
- **Flexible App Lists**:
  - **Allowlist Mode (Screen Lock)**: Only selected essentials stay usable; opening anything else triggers an instant hardware screen lock (or routes back to your Allowed Apps Drawer).
  - **Blocklist Mode**: Keep your phone open normally while blocking specific distracting apps with either an overlay popup or an instant screen lock.
  - **Organize & Bulk Delete**: Hold any list card to drag it into a custom saved order, or hold and release to select multiple lists and delete them together.
- **Recurring Schedules**: Configure weekday or overnight lockout windows, pre-start reminders, automatic lock start, optional *"wait until current app closes"* delay, optional password protection to disable active schedules, plus long-press drag-to-reorder and multi-select batch delete (safely skipping active running schedules).
- **Widgets & Quick Settings Tile**: Start focus locks directly from your home screen or Android's Quick Settings shade.

### Allowed Apps Drawer
- Dedicated minimal launcher overlay listing only your permitted apps during an active Allowlist session.
- Grid or list layout, drag-and-drop reordering, custom folders, hidden apps toggle, saved **Drawer Layout Profiles**, optional floating drawer button, and fast in-drawer search with highlight navigation.

### Anti-Bypass & Accountability Security
- **Deactivation Password**: Optional one-way salted PBKDF2-hashed password required to cancel active locks early.
- **Accountability Lock**: Separate PBKDF2-hashed password ideal for handing off control to a trusted friend or partner:
  - **App Accountability Lock**: Locks the entire app and all of Advanced Settings whenever opened.
  - **Schedule Accountability Lock**: Protects tagged schedules, their linked app lists, and bypassable security toggles while leaving safe everyday preferences accessible.
  - **Custom Wrong-Attempt Cooldowns**: Typed tiered delays (`Sec` / `Min` / `Hr`) persisted across restarts, up to a 24-hour repeating maximum.
- **Guard Android Settings & Face Unlock Guard**: Prevent tampering with permissions/accessibility settings or accidental instant face unlocks during active sessions.
- **Emergency & Keyboard Exemptions**: Built-in phone dialer/emergency and active IME safety guards so you are never locked out of urgent calls.
- **Lock Event Log**: Expandable forensic timeline of the last 10 lock sessions, showing exact timestamps, triggering apps, enforcement actions, and end reasons.

### Insights, Personalization & Guidance
- **Screen Time & Lock Stats**: Event-accurate usage tracking (`Today` / `7 Days` / `30 Days`), `7d` / `14d` daily lock activity chart, baseline comparisons, persisted timeframe picks, and a **Tracked Apps** exclusion filter.
- **Themes & Custom Icons**: Dynamic Color (Android 12+), Light, Dark, Warm, Sith, and a 5-slot **Custom Theme** palette editor with starter presets. Toggle **Custom Icons** (or tap the mini icon preview next to the switch on *any* theme) to choose from 22 bundled adaptive launcher icons or *Match Active Theme*—with a deferred *Restart / Later* prompt that drops you right back into Cosmetics with App Theme expanded when restarting.
- **Unified Search Across Every Screen**: All 6 search bars (Change Log, In-App Wiki, Settings, App List Editor, Tracked Apps, Allowed Apps Drawer) feature short single-line placeholders, pinned controls while active, two-tier text highlighting, auto-scroll to exact matches, and wrap-around previous/next (`▲` / `▼`) arrows with `X of Y` counters.
- **Built-In 13-Chapter Offline Wiki**: Detailed guide right inside the app (*Settings → App Wiki*) with clickable deep-link pills that jump straight to any referenced setting or tab—and return you right back to your exact spot in the Wiki when you press Back.
- **First-Launch Tutorial & Full Change Log**: Modernized 7-step welcome tour plus a complete searchable release history from `v0.1.0` through `v2.3.0`.
- **Local JSON Backup & Restore**: Export and import lists, schedules (including custom sort order), drawer layouts, and preferences locally (private password hashes are excluded from exports; imports require the Accountability Password when enabled).

---

## Downloading the APK (GitHub Actions)

Every push triggers the **Build Allagi APK** workflow (`.github/workflows/build-apk.yml`), which runs the full JVM unit test suite and publishes a consistently signed debug APK:

1. Open the **Actions** tab in this repository.
2. Select the latest successful **Build Allagi APK** run (e.g., `Allagi v2.3.0`).
3. Scroll to **Artifacts** and download **`Allagi-v2.3.0-debug-apk`**.
4. Extract and install **`Allagi-v2.3.0-debug.apk`** on your Android 7.0+ device.

> **Updating in place:** Because GitHub Actions signs builds using the same persistent keystore (`DEBUG_KEYSTORE_BASE64` secret or `debug.keystore.base64`), newer APKs install cleanly over older versions without wiping your schedules or lists.

---

## Permissions & Privacy

Allagí is **100% offline**. All schedules, app lists, stats preferences, event logs, and salted password hashes stay strictly on your device.

| Permission / System Access | Why It Is Needed | Required? |
| :--- | :--- | :--- |
| **Accessibility Service** | Detects foreground app changes during active lockouts and triggers system screen lock (`GLOBAL_ACTION_LOCK_SCREEN`). | Required for enforcement |
| **Usage Access (`PACKAGE_USAGE_STATS`)** | Powers accurate Screen Time stats, app usage baselines, and *Most Used* sorting. | Recommended |
| **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)** | Renders the Blocklist popup overlay and optional floating Allowed Apps Drawer button. | Optional |
| **Device Admin** | Legacy screen-lock fallback on Android 7.0–8.1 (API 24–27) where Accessibility screen-lock is unavailable. | Android 7–8.1 only |
| **Exact Alarms (`SCHEDULE_EXACT_ALARM`)** | Fires recurring schedules and pre-start reminders on time. | Recommended for schedules |
| **Notifications (`POST_NOTIFICATIONS`)** | Displays active lock session status, countdowns, and schedule start reminders (Android 13+). | Recommended |
| **Query Installed Apps (`QUERY_ALL_PACKAGES`)** | Lists your installed apps so you can build Allowlists, Blocklists, and Drawer folders. | Required |
| **Battery Optimization Exemption** | Prevents aggressive OEM task killers from stopping active lockouts or schedules. | Strongly recommended |

Read the complete in-app disclosures anytime via **Settings → Privacy Policy & Legal**.

---

## First-Time Android Setup Tips

### Android 13+ "Restricted Settings" (Sideloaded APKs)
When enabling Allagí's Accessibility Service on Android 13+, Android may show *"Restricted setting — for your security, this setting is currently unavailable"*:
1. Open **Android Settings → Apps → Allagí**.
2. Tap the **⋮** menu in the top-right corner and choose **Allow restricted settings**.
3. Return to **Accessibility → Installed Apps → Allagí** and turn it on.

### OEM Battery Tips
- **Samsung (One UI):** *App info → Battery → Unrestricted*. Add Allagí to *Never sleeping apps*.
- **Xiaomi / POCO / Redmi (MIUI / HyperOS):** Enable *Autostart*, set *Battery saver → No restrictions*, and lock Allagí in Recents.
- **OnePlus / OPPO / Realme (OxygenOS / ColorOS):** Allow *Background activity* and *Auto-launch*, and turn off battery optimization.

---

## Building & Testing Locally

### Prerequisites
- **JDK 21** (Eclipse Temurin recommended)
- **Android SDK** with Platform API 36 (`ANDROID_SDK_ROOT` / `ANDROID_HOME` configured)
- **Gradle 9.9.3** installed on your `PATH` (use `gradle`, not `./gradlew`)
- A `debug.keystore` file in the project root (generated from `debug.keystore.base64` or via `DEBUG_KEYSTORE_BASE64` in CI)

### Commands

```bash
# Run JVM unit tests (includes Robolectric tests)
gradle :app:testDebugUnitTest

# Build the debug APK
gradle :app:assembleDebug

# Run both (matches CI)
gradle :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### CI Keystore Setup
Store the base64-encoded `debug.keystore` as the **`DEBUG_KEYSTORE_BASE64`** repository secret in GitHub (*Settings → Secrets and variables → Actions*), or place `debug.keystore.base64` at the repository root so every GitHub Actions APK shares the same signing fingerprint.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3, Navigation Compose
- **Persistence:** Room (SQLite, schema v11) with KSP, Jetpack DataStore Preferences
- **Concurrency:** Kotlin Coroutines & Flow
- **Security:** Salted PBKDF2-HMAC-SHA256 one-way password hashing
- **Android Components:** `AccessibilityService`, `ForegroundService`, `TileService`, `AppWidgetProvider`, `UsageStatsManager`, `AlarmManager`, `DeviceAdminReceiver`
- **Testing:** JUnit 4 & Robolectric
