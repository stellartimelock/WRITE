# Write

**Write** is a free, open-source documents app by [StellarTimeLock](https://stellartimelock.com).
You pick a folder, and Write keeps your documents there as plain files. No account, no ads, no tracking, no internet access.

- Source: <https://github.com/stellartimelock/WRITE>
- Website: <https://stellartimelock.com/write/>
- Privacy policy: <https://stellartimelock.com/write/privacy/>
- License: [MIT](LICENSE)

This repository holds three versions of the same product:

| App | Folder | Stack |
|-----|--------|-------|
| Android (phone) | `android/` | Kotlin, Jetpack Compose. Package `com.stellartimelock.write`. This is the app on Google Play. |
| Desktop | repo root (`src/`) | Electron, plain HTML/CSS/JS. Windows and Linux. |
| Web | `web/` | Vite, React, TypeScript, File System Access API. |

## What the Android app does

- Create, open, edit, rename and delete documents in a folder you choose with Android's folder picker.
- Plain text and Markdown, plus code and config files, and Word (`.docx`), OpenDocument (`.odt`) and Rich Text (`.rtf`) documents with basic formatting.
- Saves to `StellarTimeLock backups/Write/` inside the folder you pick. Before a save replaces a file, the previous version is copied to `Backups/`.
- Other apps can open a document in Write ("Open with").
- Dark theme and large text. Follows your system font size.
- Settings: privacy policy, Send feedback (opens your mail app), About.
- A small StellarTimeLock link at the bottom of the document list. Tapping it opens stellartimelock.com in your browser.

## Build the Android app

You need JDK 17 and the Android SDK (platform 36). Or just open `android/` in Android Studio.

```bash
cd android
./gradlew assembleSideloadDebug    # debug APK for sideloading
```

The APK lands in `android/app/build/outputs/apk/sideload/debug/`.

### Release build (Google Play)

Release builds are signed with a keystore that you provide. It is never stored in this repo. Set four values as environment variables (or in `~/.gradle/gradle.properties`), then build:

```bash
export WRITE_KEYSTORE=/path/to/your.keystore
export WRITE_KEY_ALIAS=your-alias
export WRITE_STORE_PASSWORD=...
export WRITE_KEY_PASSWORD=...
cd android
./gradlew bundlePlayRelease        # AAB for Play  -> app/build/outputs/bundle/playRelease/
./gradlew assemblePlayRelease      # signed APK    -> app/build/outputs/apk/play/release/
```

If any value is missing the build stops. It never falls back to a debug key.

## Run the desktop app

```bash
npm install
npm start
npm run build:win     # Windows installer in dist/
npm run build:linux   # Linux AppImage in dist/
```

The desktop app saves to `OS/Write/` inside the folder you pick.

## Run the web app

```bash
cd web
npm install
npm run dev           # http://localhost:5173
npm run build
```

## Privacy

Write collects nothing. The Android app requests no permissions (not even internet), has no analytics, ads or crash reporting, and your documents never leave your phone. It opens a link only when you tap one, and the feedback button just opens your mail app. Full text: [docs/privacy-policy.md](docs/privacy-policy.md) and the [hosted policy](https://stellartimelock.com/write/privacy/).

## Contributing

Issues and pull requests are welcome at <https://github.com/stellartimelock/WRITE>. Please keep changes small and focused. Never commit a keystore, password, API key or token. Questions: stellartimelock@gmail.com.

## Third-party software

Write uses AndroidX and Jetpack Compose (Apache-2.0), [rtfparserkit](https://github.com/joniles/rtfparserkit) (Apache-2.0), Electron (MIT), React (MIT) and Vite (MIT). See each project for its license.

## License

[MIT](LICENSE). Copyright (c) 2026 Stellar TimeLock LLC. The StellarTimeLock name and logo are trademarks of Stellar TimeLock LLC and are not covered by the MIT license.
