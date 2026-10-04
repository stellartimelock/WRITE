# Write — Android

An installable Android documents app that matches the desktop Write product.

## Requirements

- Android Studio Ladybug (2024.1) or newer
- Android SDK 35
- JDK 17

## Building

```bash
cd android
./gradlew assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # signed release APK (configure keystore in app/build.gradle.kts)
./gradlew bundleRelease          # AAB for Play Store upload
```

Or open the `android/` directory in Android Studio and run on a device / emulator.

## Features

- **Dark theme** — matches the desktop/web colour palette exactly
- **Large text** — 18 sp monospace in the editor, 17 sp in the document list
- **Document list** — lists all `.txt` and `.md` files inside `OS/Write/`
- **Editor** — full-screen `BasicTextField` with word count and character count in the status bar
- **New / Save / Rename / Delete** — matches desktop feature parity
- **Save-root picker** — uses Android Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`);
  the chosen tree URI is persisted across restarts
- **Save convention** — files live at `<chosen root>/OS/Write/*.txt` (or `.md`)

## No seed stored

Write never stores a wallet seed or private key.
