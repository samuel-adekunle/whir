# Whir

A tactile focus dial for Android. Wind the weighted dial to set a timer from 1 to 60 minutes, tap the center to start, and keep fidgeting while the ring drains. Switch to Fidget mode for a distraction-free rotor with three feels.

Offline by design: no network permission, no accounts, no analytics. The task text you type stays on your device and is excluded from backups.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01_focus_light.png" width="180" alt="Focus mode in light theme">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02_focus_dark.png" width="180" alt="Focus mode in dark theme">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03_fidget_freewheel.png" width="180" alt="Fidget mode freewheel rotor">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04_fidget_dim.png" width="180" alt="Eyes-Free OLED Dim mode">
</p>

## Features

- **Focus timer (1 to 60 min):** machined rotary dial with magnetic 5-minute stops, optional on-device task label, and a decoupled inner rotor you can fidget while the outer ring drains.
- **Fidget mode:** Click (60-detent dial), Ratchet (12-notch pawl), and Freewheel (3-lobe weighted rotor), plus a pressable mechanical center click-cap.
- **Eyes-Free OLED Dim:** pure-black low-luminance scrub surface with hold-to-exit pill, pixel shifting, and a 5-minute inactivity timeout.
- **Haptics and audio:** API 36+ PWLE envelopes, LRA primitives, and ERM fallback across Off / Soft / Medium / Strong levels, plus optional micro-clicks and a DND-aware completion chime.
- **Off-screen reliability:** exact alarms, `BOOT_COUNT` reboot recovery, Android 16/17 promoted Live Updates with a task-free lock-screen `publicVersion`, and silent-channel completion notifications.
- **Accessibility:** TalkBack spoken durations and polite state-transition announcements, keyboard and mouse-wheel control, system high-contrast palette adaptation, Still mode, and 2x font scaling support.

## Install

Whir needs Android 12 (API 31) or newer.

- **Droid-ify or F-Droid:** open the link on your phone, or scan the QR code on the [project site](https://whir.samuel-adekunle.software), and confirm the repository fingerprint.
  - Repository: `https://whir.samuel-adekunle.software/fdroid/repo`
  - Repository fingerprint (SHA-256): `72E4D198A0EC795EDEA94464D01F7CDCFE7964FD2D8C568718CD1D82925D7ABE`
- **Obtainium:** add `https://github.com/samuel-adekunle/whir` as the source.
- **Direct download:** each [GitHub release](https://github.com/samuel-adekunle/whir/releases) attaches one `whir-vX.Y.Z.apk` and a `SHA256SUMS` file.

### Verify the APK

Every release is signed with the same key. The expected certificate SHA-256 is:

```
8999ee777469422322e70273bb8c624917fbb761f17966c5ee06fd5c3522952c
```

Check it with `apksigner verify --print-certs whir-vX.Y.Z.apk`, or with AppVerifier. The value is also committed in [`signing/apk-cert.sha256`](signing/apk-cert.sha256).

### Battery optimization

Whir uses exact alarms, so you do not need to exempt it from battery optimization. If your phone's vendor still kills background alarms, see [dontkillmyapp.com](https://dontkillmyapp.com).

## Build

With Nix:

```sh
nix develop            # JDK 21, Android SDK 37.1, build-tools 37.0.0, fdroidserver, diffoscope, bun
./gradlew :app:assembleDebug
```

Without Nix you need JDK 21, Android SDK platform `android-37.1`, and build-tools `37.0.0`; everything else is fetched by the Gradle wrapper. Gradle verifies every dependency against `gradle/verification-metadata.xml`.

## Check

```sh
./gradlew spotlessCheck :app:lintRelease :app:testDebugUnitTest :app:verifyRoborazziDebug :app:assembleRelease
bun install && bun run check                  # tooling typecheck, lint, tests
bun scripts/verify_apk.ts app/build/outputs/apk/release/app-release-unsigned.apk "$ANDROID_HOME/build-tools/37.0.0/aapt2"
bun scripts/check_deps.ts
```

Screenshot goldens live in `app/src/test/screenshots`. Record them on Linux only: `./gradlew :app:recordRoborazziDebug`.

## Privacy

- No `INTERNET` permission. A CI gate fails the build if any permission outside an explicit allowlist appears in the release APK.
- No Google Play Services, Firebase, or Play Core. A CI gate fails the build if one appears in the dependency tree.
- Backups carry settings only. The task text and timer state are excluded from cloud backup and device transfer.

## Layout

| Path | Purpose |
| :--- | :--- |
| `app/` | The Android application (Kotlin, Jetpack Compose, Material 3) |
| `scripts/` | Release, key, and verification tooling (Bun + TypeScript) |
| `site/` | Static landing page and F-Droid repository host (Cloudflare Workers Static Assets) |
| `fastlane/`, `metadata/` | Store listing text, icon, and changelogs |
| `signing/` | Public certificate fingerprints and tag-signing allowlist |
| `design/` | Source artwork |

The signed F-Droid repository files live on the orphan `fdroid-repo` branch. `main` holds no prebuilt executables or APKs.

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
