# Write — Android

An installable Android documents app that matches the desktop Write product.

Package id (locked): `com.stellartimelock.write`
Version: **1.9.1** (`versionCode` 11)

Free and open source (MIT). See the repo root `README.md` and `LICENSE`.

## Requirements

- Android Studio Ladybug (2024.1) or newer
- Android SDK 36
- JDK 17

## Two builds

| What | Command | Result |
|------|---------|--------|
| Phone sideload | `./gradlew assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` |
| Google Play upload | `./gradlew bundlePlayRelease` | `app/build/outputs/bundle/playRelease/app-play-release.aab` |

The sideload debug APK is unchanged for the PC script `build-apk.sh`.

### Play signing (PC only)

The Play file must be signed with your own release (upload) key. Play rejects Android debug keys. Never commit the keystore or any password.

Set these, then run the Play command:

```bash
export WRITE_KEYSTORE=/path/to/house.keystore
export WRITE_KEY_ALIAS=your-alias
export WRITE_STORE_PASSWORD=...
export WRITE_KEY_PASSWORD=...
cd android
./gradlew bundlePlayRelease
```

You can put the same four names in `~/.gradle/gradle.properties` instead of exporting them.

If any of those are missing, the Play build stops with a clear error. It will not sign with a debug key.

## Features

_Summary for 1.4; see the root `README.md` and `MASTER.md` for the current list (docx/odt/rtf, backups, Settings, welcome page, StellarTimeLock banner)._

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

## Play Store

Listing text, privacy policy, and Console answers are in `docs/play-store/` and `docs/privacy-policy.md`.
