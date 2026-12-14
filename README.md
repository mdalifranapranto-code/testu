# FocusGuard — Smart App Usage Controller

FocusGuard is a native Android application built with **Kotlin**, **Jetpack Compose**, and **Material 3** using a Pastel Lavender, Soft Pink, and White glassmorphism interface. It helps reduce smartphone addiction by placing intentional time boundaries on distracting apps.

## Core Features

- **Installed App Manager**: Automatically discovers launchable installed applications via `PackageManager` and reads daily screen-time minutes via `UsageStatsManager`. Toggle individual app controls ON/OFF or mark essential apps as excluded. Emergency dialers, system telecom, launchers, Android Settings, and FocusGuard itself are always protected.
- **Custom Usage Timer**: Before opening a controlled app, FocusGuard prompts you to choose a session duration (`5`, `10`, `15`, `20`, `30`, `45`, `60` minutes, or a `Custom` slider).
- **Automatic Timeout & Home Redirect**: When your session timer expires, `SessionMonitorService` and `FocusAccessibilityService` redirect you to the Android Home Screen, display a session-expired break screen, and post a timeout notification.
- **Mandatory Break Countdown**: Prevents reopening the controlled app during the mandatory break period (5 minutes by default, configurable in Settings) with a live countdown ring.
- **Emergency Admin PIN**: Create a personal 4–8 digit Administrator PIN (salted & hashed locally with `PBKDF2WithHmacSHA256`, zero hardcoded passwords). Entering the PIN grants 5 minutes of emergency access and records every granted/failed attempt in the local audit log.

## Android Security & Platform Compatibility

- **Minimum SDK**: Android 8.0 (API 26) • **Target SDK**: API 36.
- **Explicit User Consent**: FocusGuard never silently enables Accessibility or Usage Access permissions; users grant them manually in Android Settings with clear privacy disclosures.
- **Persistent State Across Reboots**: Session timestamps, break end times, and app settings are persisted locally in **Room** and **DataStore**, and `BootCompletedReceiver` restores active monitors after device reboot.
- **Honest Enforcement Scope**: Restrictions provide strong behavioral friction on standard Android devices. As with non-Device-Owner Android apps, users with full device Settings access can manually disable the Accessibility Service.

## Build & Test Locally

```bash
# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build Debug APK (no secrets required)
./gradlew assembleDebug
```

Output APK path:
`app/build/outputs/apk/debug/app-debug.apk`

## Download APK via GitHub Actions

Every push to `main`, pull request, or manual `workflow_dispatch` runs `.github/workflows/build-apk.yml`:
1. Go to **GitHub Repository → Actions → Build FocusGuard Android APK**
2. Open the latest successful workflow run
3. Download **FocusGuard-Android-APK** from **Artifacts**
