<div align="center">

<img src="docs/logo.png" width="120" alt="Kinetix logo"/>

# Kinetix

**Gesture shortcuts for Android: shake or tap the back of your phone to run any action**

Shake, double-tap or triple-tap the back of your phone to toggle the flashlight, open the camera, take a screenshot, launch any app, copy text from the screen with on-device OCR, and more. Fully tunable, open source and with no internet permission.

[**⬇ Download the latest APK**](https://github.com/SANTHOSH-1909/Kinetix/releases/latest)

![Android](https://img.shields.io/badge/Android-10%2B-6366F1?logo=android&logoColor=white&labelColor=1E1B4B)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-6366F1?logo=kotlin&logoColor=white&labelColor=1E1B4B)
![Material 3](https://img.shields.io/badge/Material-3-06B6D4?logo=materialdesign&logoColor=white&labelColor=1E1B4B)
![Privacy](https://img.shields.io/badge/Internet%20permission-none-06B6D4?labelColor=1E1B4B)
![License](https://img.shields.io/badge/License-MIT-06B6D4?labelColor=1E1B4B)

</div>

---

## Table of contents

- [Features](#features)
- [Screenshots](#screenshots)
- [How it works](#how-it-works)
- [Tech stack](#tech-stack)
- [Project structure](#project-structure)
- [Installation](#installation)
- [First-time setup](#first-time-setup)
- [Usage](#usage)
- [Available actions](#available-actions)
- [Tuning model](#tuning-model)
- [Permissions explained](#permissions-explained)
- [Security & privacy](#security--privacy)
- [Troubleshooting](#troubleshooting)
- [Known limitations](#known-limitations)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [License](#license)
- [Author](#author)

---

## Features

- **Three gestures, three independent actions**: shake, double-tap on the back and triple-tap on the back. Each one can run a different action.
- **12 actions**: flashlight, camera, screenshot, open any installed app, copy text from the screen (OCR), play/pause media, lock screen, notification panel, quick settings, recent apps and home.
- **Copy text from screen**: takes a screenshot silently, reads the text with Google ML Kit's on-device model and puts it on your clipboard. Works offline.
- **Tunable sensitivity**: a separate slider for shake and for back tap, so the gesture works the way *you* shake and tap, not the way a fixed threshold decides.
- **Live sensor readout**: the *Test & Tune* card shows the strength of your last movement and last tap, so tuning is guided by numbers instead of guesswork.
- **Pocket guard**: uses the proximity sensor to ignore gestures while the phone is covered in a pocket or bag.
- **Works with the screen off**: runs as a foreground service (optional wake lock).
- **Quick Settings tile**: switch Kinetix on or off from the notification shade.
- **Survives reboots**: restarts automatically after the phone boots.
- **Haptic confirmation**: a short vibration confirms that a gesture was recognised.
- **Modern UI**: Material 3, light and dark mode, adaptive and themed icon (Android 13+).
- **Privacy first**: the app declares **no INTERNET permission**, so it cannot upload anything.

## Screenshots

> Add your screenshots to `docs/screenshots/` using these names.

| Home | Gesture actions |
|---|---|
| ![Home](docs/screenshots/home.png) | ![Actions](docs/screenshots/actions.png) |

| Setup | Test & Tune |
|---|---|
| ![Setup](docs/screenshots/setup.png) | ![Tune](docs/screenshots/tune.png) |

| Dark mode | Quick Settings tile |
|---|---|
| ![Dark](docs/screenshots/dark.png) | ![Tile](docs/screenshots/tile.png) |

## How it works

```
Foreground service (always listening)
      ↓
Accelerometer @ ~200 Hz  →  remove gravity (high-pass filter)
      ↓
Pocket guard (proximity sensor)  →  ignore if the phone is covered
      ↓
 ┌──────────────────────────┬────────────────────────────────────────┐
 │ SHAKE                    │ BACK TAP                               │
 │ 2 strong peaks in 1 s    │ sharp front-to-back spikes             │
 │ (re-arm hysteresis)      │ 2 taps → double · 3 taps → triple      │
 └──────────────────────────┴────────────────────────────────────────┘
      ↓
Action runner
      ↓
Torch / launch intent / media key  ·  Accessibility service (screenshot, lock, OCR…)
```

1. A foreground service keeps the accelerometer running at roughly 200 readings per second.
2. Gravity is filtered out so only real movement remains.
3. A **shake** is two strong peaks within one second. The detector re-arms only after movement calms down, which stops one shake from being counted as many.
4. A **back tap** is a short, sharp spike dominated by the front-to-back axis. Two taps within 450 ms trigger the double-tap action, and a third tap triggers the triple-tap action. Echoes of the same tap are ignored.
5. The chosen action runs through the action runner. Actions that need system privileges go through an Accessibility service.

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Android Views, Material Components 3 (cards, sliders, switches), light/dark theme |
| Sensors | `SensorManager`: accelerometer and proximity |
| Background work | Foreground service (`specialUse`), partial wake lock, boot receiver |
| System actions | `AccessibilityService` global actions, `takeScreenshot` |
| Flashlight | Camera2 `CameraManager.setTorchMode` (no camera permission needed) |
| Text recognition | Google ML Kit Text Recognition (bundled model, on-device) |
| Quick Settings | `TileService` |
| Storage | `SharedPreferences` (local only) |
| Build & CI | Gradle (Kotlin DSL), GitHub Actions builds and publishes the APK |
| Min / target SDK | Android 10 (API 29) / latest |

## Project structure

```
Kinetix/
├── androidApp/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── kotlin/com/example/kinetix/
│       │   ├── MainActivity.kt              # Material 3 settings screen
│       │   ├── ShakeService.kt              # sensors, shake + tap detection
│       │   ├── ActionRunner.kt              # all actions + flashlight controller
│       │   ├── TapAccessibilityService.kt   # screenshot, lock, OCR, global actions
│       │   ├── ServiceTile.kt               # Quick Settings tile
│       │   ├── BootReceiver.kt              # restart after reboot
│       │   └── Prefs.kt                     # saved settings
│       └── res/
│           ├── layout/  drawable/  mipmap-anydpi-v26/
│           ├── values/  values-night/       # colours + themes (light/dark)
│           └── xml/accessibility_service_config.xml
├── gradle/
├── docs/
│   ├── logo.png  logo.svg
│   └── screenshots/
├── .github/workflows/build-apk.yml          # builds the APK, attaches it to releases
├── .gitignore
├── LICENSE
└── README.md
```

## Installation

### Option 1: Install the APK (recommended)

1. Open the [**Releases**](https://github.com/SANTHOSH-1909/Kinetix/releases) page and download `Kinetix-vX.Y.Z.apk` on your phone.
2. Open the file and allow **Install unknown apps** for your browser or file manager when asked.
3. Google Play Protect may warn that the app is unrecognised because it is not on the Play Store. Choose **Install anyway**.
4. Open Kinetix and follow the [first-time setup](#first-time-setup).

### Option 2: Build from source

Prerequisites: **Android Studio** (latest stable) and a phone with USB debugging, or an emulator.

```bash
# 1. Clone
git clone https://github.com/SANTHOSH-1909/Kinetix.git
cd Kinetix

# 2. Build a debug APK
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
# → androidApp/build/outputs/apk/debug/
```

Or open the folder in Android Studio, wait for Gradle sync, select the **androidApp** run configuration and press ▶.

**Requirements:** Android 10 or newer. Copy-text-from-screen needs Android 11 or newer.

## First-time setup

Kinetix needs a few permissions that Android only lets you grant by hand. The **Setup** card in the app shows ✔ or ✘ for each.

1. Switch **Kinetix ON** and allow notifications. Android requires a visible notification so the service can keep listening.
2. **Accessibility**: enable *Kinetix Actions*. This is needed for screenshot, lock screen, OCR and the panel actions.
   If it is greyed out: *Settings → Apps → Kinetix → ⋮ → Allow restricted settings*.
3. **Display over other apps**: allow it so camera and app launches work from the background.
4. **Battery**: set Kinetix to *Unrestricted*. On vivo, Xiaomi, Oppo, Huawei and similar phones, also enable *Autostart* and *Allow high background power consumption*, and lock the app in the recent-apps screen. See [dontkillmyapp.com](https://dontkillmyapp.com).

## Usage

1. Turn on the master switch.
2. In the **Shake** card, enable the gesture and pick its action.
3. In the **Back tap** card, enable it and pick the double-tap and triple-tap actions.
4. Open **Test & Tune**, shake or tap the phone and watch the live numbers. Move a slider right if your gesture reads too low to trigger, or left if it triggers by accident.
5. Optional: enable **Pocket guard**, turn **Work with screen off** on or off, or add the **Kinetix tile** to your Quick Settings.

**Tip:** if you set a triple-tap action, the double-tap action waits about 0.45 s to see whether a third tap follows. Leave the triple tap on *Do nothing* if you want double tap to fire instantly.

## Available actions

| Action | Needs Accessibility |
|---|:---:|
| Toggle flashlight | No |
| Open camera | No |
| Open any app you choose | No |
| Play / pause media | No |
| Take screenshot | Yes |
| Copy text from screen (OCR) | Yes |
| Lock screen | Yes |
| Open notification panel | Yes |
| Open quick settings | Yes |
| Recent apps | Yes |
| Go to home screen | Yes |
| Do nothing | No |

## Tuning model

| Setting | Slider range | Resulting threshold |
|---|---|---|
| Shake sensitivity | 0 → 100 | 26 → 6 m/s² of movement strength |
| Back-tap sensitivity | 0 → 100 | 6 → 1.2 m/s² of front-to-back spike |

| Detection rule | Value |
|---|---|
| Shake | 2 peaks within 1 s, minimum 70 ms apart, re-arm below 60% of the threshold |
| Taps counted | up to 3, each within 450 ms of the previous one |
| Echo guard | spikes within 90 ms of a tap are ignored |
| Cool-down | 1 s after a shake, 0.8 s after a tap gesture |

Defaults are 70 for both sliders. Different phones, cases and hands need different values, so use the live readout.

## Permissions explained

| Permission | Why it is needed |
|---|---|
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps the sensor listener alive in the background |
| `POST_NOTIFICATIONS` | Shows the required "Kinetix is active" notification |
| `WAKE_LOCK` | Optional: keeps sensors running with the screen off |
| `VIBRATE` | Confirmation buzz when a gesture is recognised |
| `RECEIVE_BOOT_COMPLETED` | Restarts the service after the phone reboots |
| `SYSTEM_ALERT_WINDOW` | Lets the app open the camera or other apps from the background |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Asks the system not to kill the service |
| Accessibility service | Screenshot, lock screen, panels, OCR capture |
| Quick Settings tile | The on/off tile in the notification shade |
| **No `INTERNET`** | The app cannot send data anywhere |

## Security & privacy

- **No internet permission.** Kinetix physically cannot upload sensor data, screen content or anything else.
- **On-device processing.** Motion data is analysed in memory and never stored. Text recognition uses ML Kit's bundled model, so no image leaves the phone.
- **Accessibility is used narrowly.** It performs the actions you choose. Screen content is read only when you run *Copy text from screen*, and it is discarded after the text is copied.
- **Local settings only.** Preferences are kept in `SharedPreferences` on your device.
- **Open source.** Every permission and every line of behaviour can be audited in this repository.

## Troubleshooting

| Problem | Fix |
|---|---|
| The first status line shows ✘ while the switch is on | The service is not running. Check notification permission and battery settings, then toggle the switch off and on |
| Gestures stop after a while or when the screen turns off | The phone's battery manager killed the service. Redo step 4 of the setup and lock the app in recents |
| Accessibility option is greyed out | *Settings → Apps → Kinetix → ⋮ → Allow restricted settings* |
| Shake triggers too rarely or too easily | Adjust the Shake slider using the live readout |
| Back tap does not trigger | Raise the Back-tap slider. Thick or soft cases absorb the tap. Hold the phone in your hand |
| Camera or app does not open from the background | Allow *Display over other apps* and, on vivo, *Display pop-ups while running in background* |
| Copy-text says "needs Android 11" | The OCR capture API requires Android 11 or newer |

## Known limitations

- Back tap uses the accelerometer, so it is less precise than hardware-assisted implementations. It improves with tuning but will not match dedicated hardware.
- Some manufacturers aggressively kill background apps even after the settings above.
- Android blocks apps from silently toggling Wi-Fi, Bluetooth and mobile data, so those actions are not offered.
- Letting sensors run with the screen off uses extra battery. You can turn that option off.
- Debug APKs are not on the Play Store, so each update is installed manually from the Releases page.

## Roadmap

- [ ] Context-aware gestures (a different action depending on the foreground app)
- [ ] Tap-position detection (top, bottom, left, right) using the gyroscope
- [ ] Machine-learning tap classifier (TensorFlow Lite) to reduce false triggers
- [ ] Fall detection with an emergency SMS countdown
- [ ] Anti-theft alarm when the phone is picked up
- [ ] Rules engine (IF gesture AND time or app THEN action)
- [ ] Export and import of settings
- [ ] Translations
- [ ] F-Droid release

## Contributing

Contributions are welcome.

1. Fork the repository
2. Create a branch: `git checkout -b feature/your-feature`
3. Commit your changes: `git commit -m "Add your feature"`
4. Push the branch: `git push origin feature/your-feature`
5. Open a pull request describing what changed and why

Please keep the app free of the INTERNET permission, never commit signing secrets, and include the phone model and Android version when reporting a gesture-detection bug.

## License

Released under the [MIT License](LICENSE).

## Author

<div align="center">

**SANTHOSH M**

[![GitHub](https://img.shields.io/badge/GitHub-SANTHOSH--1909-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/SANTHOSH-1909)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-santhosh--m-0A66C2?style=for-the-badge&logo=linkedin&logoColor=white)](https://www.linkedin.com/in/santhosh-m-8b4699325/)
[![Instagram](https://img.shields.io/badge/Instagram-_san___sh-E4405F?style=for-the-badge&logo=instagram&logoColor=white)](https://www.instagram.com/_san___sh)
[![Email](https://img.shields.io/badge/Email-maharajansanthosh1979%40gmail.com-D14836?style=for-the-badge&logo=gmail&logoColor=white)](mailto:maharajansanthosh1979@gmail.com)

</div>