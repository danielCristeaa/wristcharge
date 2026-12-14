# WristCharge

**WristCharge** is an open-source, privacy-first Android + Wear OS companion app that monitors your Wear OS watch battery level and sends local notifications to your paired Android phone when the battery drops below configurable thresholds (MVP defaults: **50%**, **30%**, and **15%**).

- **100% Local:** Zero analytics, zero cloud/backend, zero tracking. Alerts travel directly between watch and phone over Google's Wearable Data Layer API.
- **Battery-Friendly:** Watch checks run every 15 minutes via `WorkManager` (no persistent foreground service on the watch, and no wake-lock on the phone—Android wakes `WearableListenerService` on demand).
- **Hysteresis Protection:** Includes a 5% recovery buffer and charging reset so small 1–2% battery fluctuations never spam duplicate alerts.

---

## Architecture

```mermaid
flowchart LR
    W["BatteryCheckWorker (:wear)\n15-min WorkManager check"] --> E["ThresholdEvaluator (:shared)\n50% / 30% / 15% + 5% hysteresis"]
    E -->|Alert triggered| M["MessageClient (:wear)\n/battery_alert or /test_alert"]
    M -->|Wearable Data Layer API| L["BatteryAlertListenerService (:mobile)\nWearableListenerService"]
    L --> N["NotificationHelper (:mobile)\nHigh-priority local alert"]
```

| Module | Role | SDK Targets |
| --- | --- | --- |
| `:shared` | Pure Kotlin protocol (`AlertProtocol`) and hysteresis evaluator (`ThresholdEvaluator`) + JUnit 5 tests | JVM 17 |
| `:wear` | Watch app: `WorkManager` battery monitor, DataStore state, `BootReceiver`, Wear Compose Material 3 UI | `minSdk 30`, `targetSdk 35`, `compileSdk 36` |
| `:mobile` | Phone app: `WearableListenerService`, notification channel, Material 3 status & permission UI | `minSdk 26`, `targetSdk 36`, `compileSdk 36` |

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
# Run shared unit tests
./gradlew :shared:test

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

- **Delayed alerts on Samsung One UI:** Samsung's battery optimization may put companion apps into Deep Sleep. In the WristCharge phone app, tap **Open App Info → Battery → Unrestricted**.
- **Test alert says "No phone connected":** Confirm both devices are Bluetooth/Wi-Fi paired in the Galaxy Wearable / Wear OS companion app and that both `:mobile` and `:wear` APKs were built on the same machine (same debug keystore).

---

## Privacy Policy

WristCharge collects zero personal data and transmits nothing off-device. See the [Privacy Policy](https://danielcristeaa.github.io/wristcharge/privacy-policy.html) (source in [`docs/privacy-policy.html`](docs/privacy-policy.html)).

---

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
