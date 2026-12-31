# Stagg EKG Remote

A lightweight, zero-dependency Android app for controlling a **Fellow Stagg EKG Pro** kettle locally over **Wi-Fi** — with **Bluetooth Low Energy (BLE)** fallback and BLE-only support.

No cloud account, no third-party libraries, and no Gradle required.

> **Disclaimer:** "Fellow", "Stagg", and "EKG" are trademarks of Fellow Industries, Inc. This project is unofficial and is not affiliated with or endorsed by Fellow Industries, Inc.

## Features

- **Local Wi-Fi control:** live water temperature, target temperature dial and `−`/`+` steppers, Heat/Stop, hold duration, and °C/°F display.
- **Presets & Favourites:** save up to 8 presets (name, target temperature, optional hold duration, favourite star) with quick-start buttons on both **Prepare** and **Presets**, plus swipe-to-delete.
- **Scheduling:** create, view, edit, and cancel One-time or Daily kettle schedules (defaulting to **Start at**).
- **Live hold countdown:** shows remaining hold time in both the app and the ongoing Android notification once a hold transition is observed.
- **History:** logs completed/stopped heating runs with boil curves (filters out very short/negligible runs while keeping safety warnings).
- **Safety watchdog:** stops monitoring and alerts you when the kettle is lifted, loses contact while heating, or runs dry.
- **Themes & polish:** Light, Dark, and AMOLED coffee-inspired themes, optional monochrome temperature bar, adjustable text scale (80%–120%), portrait-locked layout, and optional 15-minute idle disconnect.
- **BLE support:**
  - **BLE fallback:** switches to Bluetooth if Wi-Fi fails twice in a row, and switches back automatically when Wi-Fi returns.
  - **BLE-only mode:** connect directly over Bluetooth (`B1`/`B4`/`B5`/`B6`/`B7`) with live status, target temp, hold duration, schedule readback/editing (on legacy CLI firmware), and serialized GATT writes.

## Firmware Compatibility

| Firmware | Status |
|---|---|
| **1.2.5CL** (legacy CLI) | Primary tested hardware. Full Wi-Fi control, schedules, hold duration, and BLE control (`ss S_StartupToTempr` / `ss S_Off`, `B5` target/settings/schedule readback). |
| **1.2.26** (native HTTP / BLE) | Supported per protocol specification for native HTTP `/temp` & `/api` settings and BLE status/target/hold/power toggle (`2\n`). Scheduling over BLE/native HTTP is not yet wired up for 1.2.26. |
| **1.2.24** | Read-only (muted CLI, no validated writes in upstream references). |


## Requirements

- Android 8.0+ (`minSdkVersion 26`, `targetSdkVersion 34`)
- Local Wi-Fi access to the kettle (and Bluetooth permissions only if enabling BLE toggles)

## Building from Source

This project compiles directly with Android SDK command-line tools (`javac`, `d8`, `aapt2`, `zipalign`, `apksigner`):

1. Install JDK 8+ and Android SDK Platform 34 (`android.jar`) + Build-Tools 34 (`d8`, `aapt2`, `zipalign`, `apksigner`).
2. Generate your own signing keystore (do **not** commit it to git):
   ```sh
   keytool -genkeypair -keystore key.jks -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname CN=stagg
   ```
3. Compile, package, align, and sign:
   ```sh
   javac -nowarn --release 8 -cp android34.jar -d build_out/classes src/app/stagg/*.java
   java -cp d8.jar com.android.tools.r8.D8 --min-api 26 --lib android34.jar --output build_out/dex $(find build_out/classes -name '*.class')
   aapt2 compile --dir res -o build_out/res.zip
   aapt2 link -I android34.jar --manifest AndroidManifest.xml -o build_out/unsigned.apk build_out/res.zip
   # Add build_out/dex/classes.dex to build_out/unsigned.apk, then zipalign & apksigner sign
   ```

## License & Credits

Licensed under the [GNU General Public License v3.0 (GPLv3)](LICENSE) — Copyright (c) 2026 hedmark8.

Anyone may use, modify, and redistribute this project under the GPLv3, provided modified versions are also released under the GPLv3 with full source code available.

Protocol knowledge and inspiration come from several open-source MIT projects — see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for full credits and copyright notices.

Design and layout inspired by [KTTL](https://apps.apple.com/ca/app/kttl-kettle-control/id6834007818) on iOS.

Built with AI assistance from Gemini and Claude.
