# WristCharge

**WristCharge** is an open-source, privacy-first Android + Wear OS companion app that monitors your Wear OS watch battery level and sends local notifications to your paired Android phone when the battery drops below configurable thresholds (defaults: **50%**, **30%**, and **15%**) or reaches **80%** while charging.

- **Privacy-First (No Developer Servers):** Zero analytics, zero tracking, and no developer backend or `INTERNET` permission. Alerts and settings sync between watch and phone over Google's Wearable Data Layer API (`CapabilityClient`, `MessageClient`, and `DataClient`), with `allowBackup="false"`. When your devices aren't nearby, Google Play services may relay sync through Google's servers.
- **Configurable Alerts & Snooze:** Customize low-battery thresholds on the phone, enable the **80% Charge Alert** to protect battery health, snooze low-battery alerts for **30m** or **1h** (automatically cancelled once charging starts), and optionally enable **Critical DND Bypass (≤ 15%)**.
- **Battery-Friendly & Expected Latency:** Watch checks run every 15 minutes via `WorkManager` while on battery (no persistent foreground service on the watch; Android wakes `WearableListenerService` on the phone on demand). Because `WorkManager` enforces a 15-minute minimum periodic interval and Wear OS Doze can defer background work, low-battery alerts may arrive up to ~15 minutes (or longer under Doze) after crossing a threshold. While charging below 80% with the high-charge alert enabled, the watch schedules 3-minute follow-up checks so the 80% alert arrives promptly.
- **Sleep & Doze Resilience:**
  - **Phone-Initiated Watch Pings:** Every 30 minutes, `WatchHealthPingWorker` on the phone sends `/battery_ping` over the Wearable Data Layer to wake `WearSettingsListenerService` on the watch, trigger an immediate battery check, and sync `/watch_health` status back to the phone.
  - **Immediate OS Broadcast Triggers:** `BatteryEventReceiver` on the watch listens for `ACTION_BATTERY_LOW`, `ACTION_POWER_CONNECTED`, and `ACTION_POWER_DISCONNECTED` so low-battery warnings and charging transitions fire without waiting on `WorkManager`.
  - **Staleness Detection & Guidance:** If a connected watch stops checking in for 2+ hours while monitoring is enabled, the phone highlights **Watch Background** in the **Permissions Health** card (with tailored Galaxy Watch or generic Wear OS steps) and posts a rate-limited notification (at most once every 24 hours) that auto-clears as soon as the watch checks in again.
- **Hysteresis Protection:** Includes a 5% recovery buffer and charging reset so small 1–2% battery fluctuations never spam duplicate alerts.

### Where Settings Live
- **Phone (`:mobile`):** Low-battery thresholds (synced to watch), theme mode, and Critical DND Bypass (≤ 15%).
- **Watch (`:wear`):** Battery monitoring on/off toggle.
- **Both (`:mobile` ↔ `:wear`):** 80% Charge Alert toggle (synced bidirectionally with last-write-wins timestamps).

---

## Architecture

```mermaid
flowchart LR
    W["BatteryCheckWorker & BatteryEventReceiver (:wear)\n15m periodic, 3m charging, OS power/low broadcasts"] --> E["ThresholdEvaluator (:shared)\nConfigurable low + 80% high + 5% hysteresis"]
    E -->|CapabilityClient + MessageClient| M["Wearable Data Layer\n/battery_alert, /high_charge_alert,\n/charging_started, /test_alert"]
    M --> L["BatteryAlertListenerService (:mobile)\nWearableListenerService"]
    L --> N["NotificationHelper & SnoozeScheduler (:mobile)\nAlerts, DND bypass, snooze, & watch health"]
    S["Phone & Watch Settings / Health\n/settings, /thresholds, /watch_health (DataClient)"] <-->|Last-write-wins & health sync| W
    P["WatchHealthPingWorker (:mobile)\n30m /battery_ping + 2h staleness check"] -->|MessageClient /battery_ping| W
```

| Module | Role | SDK Targets |
| --- | --- | --- |
| `:shared` | Pure Kotlin protocol (`AlertProtocol`), hysteresis evaluator (`ThresholdEvaluator`), and staleness evaluator (`WatchStalenessEvaluator`) + JUnit 5 tests | JVM 17 |
| `:wear` | Watch app: `WorkManager` battery monitor, `BatteryEventReceiver`, `WatchHealthSync`, DataStore state, `BootReceiver`, Wear Compose Material 3 UI | `minSdk 30`, `targetSdk 35`, `compileSdk 36` |
| `:mobile` | Phone app: `WearableListenerService`, `WatchHealthPingWorker`, `MobileBootReceiver`, notification channels (battery & watch health), Material 3 status & permission UI | `minSdk 26`, `targetSdk 36`, `compileSdk 36` |

> **Pairing requirement:** Both `:mobile` and `:wear` share the exact same `applicationId` (`io.github.danielcristeaa.wristcharge`) and must be signed with the same keystore so the Wearable Data Layer API delivers messages between watch and phone.

---

## Prerequisites

- **JDK 17+** (tested with Temurin 17)
- **Android SDK** with:
  - Android 16 (API 36) Platform & Build-Tools `36.0.0+`
  - Android 15 (API 35) Platform
  - Android SDK Platform-Tools (`adb`)
- Paired Android phone + Wear OS 3+ watch (tested target: Samsung Galaxy S24 Ultra + Samsung Galaxy Watch 7)

---

## Building & Testing

Ensure `JAVA_HOME` points to JDK 17+ and `ANDROID_HOME` (or `local.properties` `sdk.dir`) points to your Android SDK:

```bash
# Run unit tests across all modules (release lint also runs without signing secrets)
./gradlew :shared:test :mobile:testDebugUnitTest :wear:testDebugUnitTest
./gradlew :mobile:lintRelease :wear:lintRelease

# Build debug APKs for both phone and watch
./gradlew :mobile:assembleDebug :wear:assembleDebug
```

Generated APKs:
- `mobile/build/outputs/apk/debug/mobile-debug.apk`
- `wear/build/outputs/apk/debug/wear-debug.apk`

---

## Sideloading via ADB

Both APKs are built with the same local debug keystore so they pair automatically over the Wearable Data Layer.

### 1. Install on Phone (USB Debugging)
1. Enable **Developer Options → USB Debugging** on your phone and connect via USB.
2. Verify it appears in `adb devices`, then install:
   ```bash
   ./gradlew :mobile:installDebug
   ```
   *(Or if both phone and watch are connected to `adb` at the same time, target the phone serial explicitly: `adb -s <PHONE_SERIAL> install -r mobile/build/outputs/apk/debug/mobile-debug.apk`.)*

### 2. Install on Watch (Wireless ADB)
1. On the watch, enable **Developer Options → ADB Debugging → Wireless Debugging**.
2. Pair and connect from your computer:
   ```bash
   adb pair <WATCH_IP>:<PAIR_PORT>
   adb connect <WATCH_IP>:<CONNECT_PORT>
   ```
3. Install the Wear OS APK:
   ```bash
   adb -s <WATCH_IP>:<CONNECT_PORT> install -r wear/build/outputs/apk/debug/wear-debug.apk
   ```

### 3. Verify End-to-End
1. Open **WristCharge** on your phone and grant notification permission.
2. Open **WristCharge** on your watch and tap **Send Test Alert**.
3. Confirm the high-priority test notification arrives on your phone and updates **Last Received Alert**.

---

## Release Builds & Play Store Signing

Both `:mobile` and `:wear` share the same `applicationId` and **must be signed with the exact same upload keystore** so Wearable Data Layer messaging works in production. Release builds also enable R8 code and resource shrinking and derive distinct Play-safe `versionCode`s from `WRISTCHARGE_VERSION_CODE` and `WRISTCHARGE_VERSION_NAME` in `gradle.properties` (`mobile = base * 10 + 1`, `wear = base * 10 + 2`).

1. **Generate a single upload keystore** (PKCS12 `.jks`, RSA 2048, 10000-day validity):
   ```bash
   keytool -genkeypair -v \
     -keystore wristcharge-upload.jks \
     -storetype PKCS12 \
     -keyalg RSA \
     -keysize 2048 \
     -validity 10000 \
     -alias upload
   ```
   Back up `wristcharge-upload.jks` and its passwords in a password manager (if lost, Play App Signing recovery requires Google support). Never commit `.jks` or `keystore.properties` to git.

2. **Configure signing credentials** by copying `keystore.properties.example` to `keystore.properties` (gitignored) and filling in your keystore path, alias, and passwords (or set `WRISTCHARGE_STORE_FILE`, `WRISTCHARGE_STORE_PASSWORD`, `WRISTCHARGE_KEY_ALIAS`, and `WRISTCHARGE_KEY_PASSWORD` as environment variables).

3. **Build both Play Store `.aab` bundles:**
   ```bash
   ./gradlew :mobile:bundleRelease :wear:bundleRelease
   ```
   Generated bundles:
   - `mobile/build/outputs/bundle/release/mobile-release.aab`
   - `wear/build/outputs/bundle/release/wear-release.aab`

4. **Smoke-test before uploading:** Build signed release APKs (`./gradlew :mobile:assembleRelease :wear:assembleRelease`) and install them on your paired phone and watch to verify alerts and R8-shrunk code end-to-end before publishing to Google Play Console.

---

## Troubleshooting

- **Delayed or missing alerts (Sleeping Apps / Battery Optimization):**
  - **Phone:** In the WristCharge phone app, tap **Background Battery** in **Permissions Health** → **Battery → Unrestricted**.
  - **Samsung Galaxy Watch:** Open the **Galaxy Wearable** app on your phone → **Watch settings → Battery → Background usage limits → Never sleeping apps → Add WristCharge**. (One UI Watch does not expose a per-app Unrestricted toggle inside the watch's App Info screen.)
  - **Other Wear OS watches:** On the watch, open **Settings → Apps → WristCharge → Battery → Unrestricted** (or tap **Allow Background** in the WristCharge watch app).
- **Test alert says "No phone connected":** Confirm both devices are Bluetooth/Wi-Fi paired in the Galaxy Wearable / Wear OS companion app and that both `:mobile` and `:wear` APKs were built on the same machine (same debug keystore).

---

## Privacy Policy

WristCharge collects zero personal data and operates no developer servers. See the [Privacy Policy](https://danielcristeaa.github.io/wristcharge/privacy-policy.html) (source in [`docs/privacy-policy.html`](docs/privacy-policy.html)).

---

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
