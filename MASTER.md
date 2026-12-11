# MASTER

Canonical reference for this repository.

---

## Write

**Write** is a documents app. It is not a module of Stellar OS and does not depend on rebuilding Stellar OS or copying `STELLAR_OS`.

This repository keeps **three surfaces** together. There is one Android app.

| App | Directory | Description |
|-----|-----------|-------------|
| **Desktop** (primary) | `/` (root) | Electron desktop app for Windows/Linux — files on disk, no browser APIs |
| **Web** (browser) | `web/` | Vite + React browser app (merged in PR #1) |
| **Android** (phone) | `android/` | One installable APK — Kotlin + Jetpack Compose, package `com.stellartimelock.write` |

> **Source note:** `stellartimelock/STELLAR_OS` and `stellartimelock/STELLAR_BROWSE` are private and were not used as source. As of 2026-10-04 Stellar OS is obsolete; Write stands on its own. Browse is a live app.

**No wallet seed or private key is stored by Write at any time.**

---

## Save-root

**Android (1.8+, StellarTimeLock suite rule):** the user picks a folder with the system picker (no storage permission). Write saves inside it at `StellarTimeLock backups/Write/`, creating both folders if missing. Documents are `.txt`, `.md`, code and other plain-text files, plus `.docx`, `.odt`, and `.rtf` (1.9). A copy taken before a save replaces a file goes in `StellarTimeLock backups/Write/Backups/`. A recycler/trash, if ever added, goes in `StellarTimeLock backups/Write/recycler/` (Write has no trash today; delete asks first and is permanent). Write never asks where to save.

```
<chosen folder>/
  StellarTimeLock backups/   ← created if absent
    Write/                   ← created if absent
      Untitled.txt
      My Novel.md
      Notes.docx
      Backups/             ← previous bytes, before a save replaces a file
  OS/Write/                  ← old (≤1.7) location; left untouched
```

- Picking the `StellarTimeLock backups` folder itself uses its `Write/` child. Picking a folder named `Write` uses it as is.
- **Old files, copy only:** on first launch of 1.8 (and whenever a folder is picked until it succeeds once), Write copies every `.txt`/`.md` from `<chosen folder>/OS/Write/` into `StellarTimeLock backups/Write/`. Originals are never moved or deleted. Same name + same bytes is skipped; same name + different bytes is copied as `<name> (from OS).<ext>`.
- **Can't find the folder:** if the saved folder lost its permission or can't be opened, Write shows a "Find Write's folder" prompt once (Choose folder / Not now). After that it shows a short message instead.
- STL_CORE `SaveFolder`/`SafeSave` was not used: its library manifest adds Fortress signature permissions and a large package-visibility list, it writes to main storage by direct path, and its `migrate` moves (deletes) the source. Write must stay permission-free for Play and copy-only, so the equivalent logic lives in `DocumentRepository`.

**Desktop and web** still use `<chosen folder>/OS/Write/` (unchanged).

---

## Desktop app (Electron)

A desktop application built with **Electron** for Windows (and Linux). All file I/O happens in the Node.js main process via `fs` — no browser storage, no File System Access API, no localStorage.

**No wallet seed or private key is stored by Write at any time.**

### Stack

| Layer | Choice |
|-------|--------|
| Desktop shell | [Electron](https://www.electronjs.org/) 31 |
| Main process | Node.js — direct `fs` module, no browser APIs |
| Renderer | Vanilla HTML + CSS + JavaScript (no framework, no bundler) |
| Packaging | [electron-builder](https://www.electron.build/) — NSIS installer for Windows, AppImage for Linux |
| Settings | JSON file in Electron `userData` directory |

### Features

- **Custom frameless window** with minimize / maximize / close controls
- **Sidebar** — lists every `.txt` and `.md` file in `OS/Write/`; shows unsaved-changes dot
- **Editor** — monospace textarea, 18 px, line-height 1.8, centred column capped at 740 px
- **New document** — creates `Untitled.txt` (auto-numbered to avoid collisions); `Ctrl N`
- **Save** — writes directly to disk; `Ctrl S` or toolbar button
- **Rename** — inline modal dialog; updates the file on disk via `fs.renameSync`
- **Delete** — confirmation modal before `fs.unlinkSync`
- **Close / switch** — prompts about unsaved changes before discarding
- **Word count + character count + file path** in status bar
- **Welcome screen** — guides the user to pick a save location or start writing
- **Persistent settings** — save-root is stored in the app's userData JSON

### Running the desktop app

```bash
npm install
npm start           # launch the Electron window
npm run dev         # same, with --dev flag
npm run build:win   # → dist/ NSIS installer for Windows x64
npm run build:linux # → dist/ AppImage for Linux
```

### Desktop project structure

```
/
├── package.json          — Electron app scripts + electron-builder config
├── .gitignore
├── MASTER.md
├── README.md
├── assets/
│   └── icon.svg          — app icon source
└── src/
    ├── main.js           — Electron main process; IPC handlers; file CRUD
    ├── preload.js        — contextBridge surface exposed to renderer
    └── renderer/
        ├── index.html    — window HTML
        ├── styles.css    — dark-theme CSS
        └── app.js        — renderer JS; all UI logic
```

### IPC surface (main ↔ renderer)

| Channel | Direction | Purpose |
|---------|-----------|---------|
| `win:minimize` / `win:maximize` / `win:close` | renderer → main | Window controls |
| `settings:get` / `settings:set` | renderer → main | Read / write userData settings.json |
| `dialog:pickFolder` | renderer → main | Native folder-picker dialog |
| `fs:ensureWriteDir` | renderer → main | Create `OS/Write/` inside chosen root |
| `fs:listDocs` | renderer → main | Enumerate `.txt`/`.md` files |
| `fs:readDoc` | renderer → main | Read file contents |
| `fs:writeDoc` | renderer → main | Write (create or overwrite) a file |
| `fs:deleteDoc` | renderer → main | Delete a file (`fs.unlinkSync`) |
| `fs:renameDoc` | renderer → main | Rename a file (`fs.renameSync`) |
| `shell:openPath` | renderer → main | Open file in system default app |
| `settings:loaded` | main → renderer | Push settings on `did-finish-load` |

---

## Web app (browser)

A browser-based version of Write, built with **React 18 + TypeScript + Vite**. Uses the [File System Access API](https://developer.chrome.com/docs/capabilities/web-apis/file-system-access) to read and write real files under `OS/Write/`, with a `localStorage` fallback for browsers that lack FSA support.

Merged in PR #1. Source lives in `web/`.

### Stack

| Layer | Choice |
|-------|--------|
| Framework | React 18 + TypeScript |
| Bundler | Vite 5 |
| Storage (primary) | File System Access API — real files in `OS/Write/` |
| Storage (fallback) | `localStorage` |
| Styling | Plain CSS, custom dark-theme variables |

### Features

- Sidebar listing all `.txt`/`.md` documents; unsaved-changes dot
- Monospace textarea, 18 px, line-height 1.75, max-width 760 px
- New, save (`Ctrl S`), rename inline, delete with confirmation
- Word count + character count in status bar
- Welcome screen guiding user to choose save location
- Graceful FSA fallback with browser note

### Running the web app

```bash
cd web
npm install
npm run dev      # http://localhost:5173
npm run build    # production build → web/dist/
```

### Web project structure

```
web/
├── package.json
├── vite.config.ts
├── tsconfig.json
├── index.html
├── public/
│   └── icon.svg
└── src/
    ├── main.tsx
    ├── App.tsx
    ├── styles.css
    ├── types.ts
    ├── vite-env.d.ts
    ├── components/
    │   ├── Editor.tsx
    │   ├── Sidebar.tsx
    │   └── Welcome.tsx
    ├── hooks/
    │   └── useDocuments.ts
    └── lib/
        └── fileSystem.ts
```

---

## Android app

One installable Android documents app, built with **Kotlin + Jetpack Compose + Material 3**. Package id is locked: `com.stellartimelock.write`. Version is **1.9.2** (`versionCode` 12). Source lives in `android/` only — there is no second Android app.

**No wallet seed or private key is stored by Write at any time.**

### Stack

| Layer | Choice |
|-------|--------|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Storage | Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`) — real files via `DocumentFile` |
| Navigation | Jetpack Navigation Compose |
| Architecture | `AndroidViewModel` + Kotlin `StateFlow` |
| Build | Gradle 8.7 + AGP 8.5.2 |
| SDK | `minSdk` 26, `compileSdk` / `targetSdk` 36 (Play requires 36 for new apps as of 31 Aug 2026; 35 is no longer enough to upload) |

### Identity and signing

- **applicationId / namespace:** `com.stellartimelock.write` (same for sideload and Play — no suffix)
- **versionName:** `1.9.2`
- **versionCode:** `12`
- **Launcher activity (fully qualified):** `com.stellartimelock.write.MainActivity`
- **Launch intent for another app (FILES+):** `packageManager.getLaunchIntentForPackage("com.stellartimelock.write")` — that is `ACTION_MAIN` / `CATEGORY_LAUNCHER`. 1.9 also accepts `ACTION_VIEW` and `ACTION_EDIT` for text, code, docx, odt, and rtf.
- **Launcher icon:** Theme’s official mark — a black line drawing of a sheet of paper (dog-eared corner and three lines) with a pencil. The adaptive foreground is that artwork on a transparent background, in density buckets under `res/drawable-mdpi` through `res/drawable-xxxhdpi`. The adaptive background is white, so the drawing stays clear on light and dark home screens. The Play Store 512×512 icon is the same artwork on white (`docs/play-store/icon-512.png`).
- Debug APKs are signed with the existing shared vault debug keystore. Play release AABs must use the same house key. Cert SHA-256: `fac61745dc0903786fb9ede62a962b399f7348f0bb6f899b8332667591033b9c`. Do not create a new keystore. Never commit a keystore, path, or password.

### Theme and type

Always dark. Values in `android/app/src/main/res/values/themes.xml` and `MainActivity.enableEdgeToEdge`:

| Surface | Color |
|---------|-------|
| Window background | `#0D1117` |
| Status bar | `#161B22` |
| Navigation bar | `#0D1117` |

`windowLightStatusBar` is false. Compose palette in `ui/theme/Color.kt` matches (`Background` `#0D1117`, `BackgroundSide` `#161B22`, accent `#58A6FF`).

- Document list names: **17.sp**
- Editor body: **18.sp** monospace
- Credit line (`by StellarTimeLock`): **12.sp** muted, at the bottom of the list and editor content — not in the top bar
- Font scale is not capped. Chrome (`WriteTopBar`) grows with system font scale instead of clipping at Material3's fixed 64.dp `TopAppBar` height.

### Phone layout (PR #7, `e8c4e358`)

Squash-merged as PR #7, commit `e8c4e358`. On a punch-hole phone (OnePlus 13R / CPH2647, Android 15, `targetSdk` 35) the window draws behind the status bar, navigation bar, and display cutout.

What that commit did (already on `main`; do not re-implement):

- Screens consume `WindowInsets.safeDrawing` (status bar, nav bar, cutout, IME) via `WriteWindowInsets` on the list, editor, dialogs, and snackbar.
- `WriteTopBar` paints `#161B22` behind the status bar / cutout and wraps height with font scale.
- The editor status strip stays above the nav bar so `#0D1117` remains visible in the nav-bar region.
- Welcome, empty state, dialogs, and long editor documents scroll.
- List / editor type sizes stay 17.sp / 18.sp; font scale is not capped.
- The `by StellarTimeLock` credit sits in that same content area (above the nav bar). On the list it stays left of the + button. It is not in the title bar. Same on sideload and Play (shared `src/main`).

- **Promo banner (1.9.1):** `WritePromoBanner` is the Scaffold bottom bar on the document list only: "Free and open source · more from StellarTimeLock ›" in the same brand style as the credit (12.sp, #0D1117 background, 1.dp divider, painted under the nav bar). Tap opens `Branding.SITE_URL` in the browser. Not in the editor, so it never crowds typing.

Helpers live only in this app (`android/.../ui/layout/`). They are not a shared Stellar layout.

### Features

- **Document list screen** — lists text, code, `.docx`, `.odt`, and `.rtf` in `StellarTimeLock backups/Write/`; rename and delete inline. Open (file picker) accepts those types.
- **Editor screen** — text and code keep the monospace `BasicTextField`. docx, odt, and rtf add a slim B / I / U / H1 / H2 / bullet / numbered strip and a normal font. Files that can't be saved safely open read-only with a muted note. Word count + character count stay in the status bar.
- **Credit** — small brand-styled `by StellarTimeLock` centered at the top of the list, editor, Settings and welcome screens (not in the top bar). Sideload and Play both show it.
- **Settings** (gear on the list) — Privacy policy (opens https://stellartimelock.com/write/privacy/), Terms of use (1.9.2, opens https://stellartimelock.com/write/terms/, WALLET #82), Send feedback (mailto stellartimelock@gmail.com with version/device/Android), About Write (reopens the welcome page), version line.
- **Welcome page** on open — what Write does, StellarTimeLock promo (stellartimelock.com and Play listing buttons), Got it / Don't show again.
- **New (+)** — the top-bar + and the floating + both create `Untitled.txt` (auto-numbered) under `StellarTimeLock backups/Write/` (created if missing) and open it in the editor. With no folder chosen yet, + opens the folder picker and creates the document once a folder is picked. If a saved folder has lost its permission, Write forgets it and asks for the folder again; a failed create shows a message instead of doing nothing (fixed in 1.1)
- **Save** — writes into `StellarTimeLock backups/Write/` via a temp file, after copying the previous bytes to `StellarTimeLock backups/Write/Backups/`. A much smaller save asks first. Dirty dot is accent blue, save icon turns green when unsaved. Format code is copied from FILES commit `d3ac731` (PR #48); Write does not depend on FILES.
- **Rename** — dialog, extension preserved
- **Delete** — confirmation dialog before removal
- **Save-root picker** — `ACTION_OPEN_DOCUMENT_TREE`; chosen tree URI persisted with takeable permissions

### Permissions

Write declares **no user-facing Android permissions**. There is no `INTERNET`, no storage, no camera, no location.

The merged manifest also has one AndroidX signature permission that users never see or grant: `com.stellartimelock.write.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. That is an internal library guard, not a Play “storage” or “internet” permission.

Removed for Play (not needed — the app uses the Storage Access Framework folder picker):

- `READ_EXTERNAL_STORAGE`
- `WRITE_EXTERNAL_STORAGE`

Never present, and must stay absent:

- `MANAGE_EXTERNAL_STORAGE`
- `INTERNET`
- `requestLegacyExternalStorage`

The user grants access to one folder with the system picker. That is not a manifest permission.

### Opening Write from another app (FILES+)

Package: `com.stellartimelock.write`  
Launcher activity: `com.stellartimelock.write.MainActivity`

```kotlin
val intent = packageManager.getLaunchIntentForPackage("com.stellartimelock.write")
// ACTION_MAIN + CATEGORY_LAUNCHER, component MainActivity
```

`ACTION_VIEW` and `ACTION_EDIT` accept text, code, docx, odt, and rtf (1.9). Launching the app with no file is still `ACTION_MAIN` / `CATEGORY_LAUNCHER`.

### Building and phone install

Two product flavors: **sideload** (default, same as before) and **play**.

```bash
cd android
./gradlew assembleDebug          # sideload debug APK → app/build/outputs/apk/debug/app-debug.apk
                                 # (same path the PC script build-apk.sh already uses)
./gradlew bundlePlayRelease      # Play Store AAB → app/build/outputs/bundle/playRelease/app-play-release.aab
```

`assembleDebug` is unchanged for the phone: same package id, same debug APK path.

#### Play AAB signing (PC)

`bundlePlayRelease` reads the house key from environment variables or Gradle properties. It will **not** fall back to a debug key.

```bash
export WRITE_KEYSTORE=/path/to/house.keystore
export WRITE_KEY_ALIAS=your-alias
export WRITE_STORE_PASSWORD=...
export WRITE_KEY_PASSWORD=...
cd android
./gradlew bundlePlayRelease
```

The same four names can go in `~/.gradle/gradle.properties` on the PC. If any are missing, the build stops with a clear error.

Or open `android/` in Android Studio.

Install the sideload APK on the phone with **FlipSend from the PC**. That is the install path; USB `adb` is not how this app is installed.

### Play Store readiness

Listing copy, Data safety answers, content rating, and artwork live in `docs/play-store/`. Privacy policy: `docs/privacy-policy.md` and `docs/privacy-policy.html`.

Checklist:

- [x] `play` flavor, `bundlePlayRelease`, package id unchanged
- [x] House-key signing from `WRITE_*` env / Gradle properties (no key in git)
- [x] Version **1.9.2** / `versionCode` **12**
- [x] No storage / internet permissions; scoped storage only (SAF)
- [x] `targetSdk` 36 (current Play requirement for new uploads)
- [x] Privacy policy (no account, no ads, no analytics, no network)
- [x] Store listing, Data safety, content rating, 18+ audience, declarations
- [x] 512×512 store icon and a simple 1024×500 feature graphic
- [x] Quiet `by StellarTimeLock` credit on the document list and editor (not in the top bar; both flavors)
- [x] Privacy page live at https://stellartimelock.com/write/privacy/ (package, no-permission text and contact fixed in WALLET #56; links/feedback/opened-file notes added in WALLET #76, 2026-12-08)
- [x] Open source prep (2026-12-08): MIT `LICENSE` (Copyright 2026 Stellar TimeLock LLC), public `README.md`, secret scan of full history and tree (clean), `.gitignore` covers keystores, `local.properties`, `.env`, APK/AAB and build output
- [x] Slim StellarTimeLock promo banner at the bottom of the document list (`WritePromoBanner`, opens https://stellartimelock.com; not in the editor)
- [x] Play upload key chosen (2026-12-08): the Stellar Timelock upload key (cert SHA-256 `68:23:54:03…2C:74`), not the house key (Play rejects the Android debug cert). The PC passes it to `bundlePlayRelease` through the four `WRITE_*` env vars, taking the passwords from `STL_UPLOAD_*` in the PC's `~/.gradle/gradle.properties`. Nothing is stored in the repo. Phone/sideload builds stay on the house key.
- [x] `WRITE-1.9.1-play.aab` built from main `68b65f8` with that key; signer verified `68:23:54:03…2C:74`. Not uploaded.
- [ ] Owner: Play developer account, two or more phone screenshots, upload the AAB
- [x] Isaac OK'd (2026-12-08 9:50 AM AZ): scrub the old personal contact email from history, then make the repo public
- [x] History scrub (2026-12-08): `git filter-repo --replace-text` replaced the old personal Gmail with stellartimelock@gmail.com in all 19 branches (file contents only; commit messages and author emails never had it). Pre-scrub backup: box `/workspace/backups/WRITE-prescrub-20261208/` (mirror + bundle)
- [x] Rewritten main: `20411e9` (was `0da5055`). Fresh clone of all branches: no match for the old email; gitleaks finds only the public cert-fingerprint false positive in MASTER.md
- [x] Repo made public 2026-12-11 11:57 AM AZ on Isaac's "Go public now" (accepting the leftovers): GitHub keeps old PR refs (`refs/pull/12`–`20`) that hold the old commits with the email, and old commit SHAs are still fetchable by SHA. Those can only be purged by GitHub Support
- [x] `stellartimelock/WRITE` is **public** (MIT). Leftover old PR refs still hold pre-scrub commits with the old personal email, as Isaac accepted

### Android project structure

```
android/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/
│   ├── libs.versions.toml        — version catalog
│   └── wrapper/
│       └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/stellartimelock/write/
        │   ├── MainActivity.kt   — Compose entry-point, navigation host
        │   ├── data/
        │   │   ├── Document.kt
        │   │   ├── DocumentRepository.kt  — all SAF file I/O
        │   │   └── WriteViewModel.kt      — UI state + business logic
        │   └── ui/
        │       ├── layout/
        │       │   ├── WriteChrome.kt         — top/bottom bars, credit line, dialogs (PR #7)
        │       │   └── WriteWindowInsets.kt   — safeDrawing insets (PR #7)
        │       ├── screens/
        │       │   ├── DocumentListScreen.kt
        │       │   └── DocumentEditorScreen.kt
        │       └── theme/
        │           ├── Color.kt
        │           ├── Type.kt
        │           └── Theme.kt
        └── res/
            ├── drawable/          — adaptive icon background (white)
            ├── drawable-*/        — adaptive icon foreground (Theme’s paper-and-pencil art)
            ├── mipmap-*/          — launcher adaptive icons (all densities)
            ├── values/strings.xml
            ├── values/themes.xml
            └── xml/file_paths.xml
```

---

## What merged

On `main` as of 2026-12-08.

| PR | Merge commit | What landed |
|----|--------------|-------------|
| [#1](https://github.com/stellartimelock/WRITE/pull/1) | `82443b36` | Browser Vite + React app, now in `web/` |
| [#2](https://github.com/stellartimelock/WRITE/pull/2) | `219b415b` | Electron desktop app at the repo root |
| [#3](https://github.com/stellartimelock/WRITE/pull/3) | `9e46e17c` | Android Kotlin/Compose app in `android/` |
| [#4](https://github.com/stellartimelock/WRITE/pull/4) | `d7dd7109` | Debug build theme so the app links |
| [#5](https://github.com/stellartimelock/WRITE/pull/5) | `f2ea7123` | `Theme.Write` parented on `Theme.DeviceDefault.NoActionBar` |
| [#6](https://github.com/stellartimelock/WRITE/pull/6) | `5af49fc8` | Escape quotes in the delete confirmation title |
| [#7](https://github.com/stellartimelock/WRITE/pull/7) | `e8c4e358` | Safe-drawing insets so text and controls fit a punch-hole phone |
| [#9](https://github.com/stellartimelock/WRITE/pull/9) | `a7b4a8e` | + creates a document; ask for a folder first |
| [#10](https://github.com/stellartimelock/WRITE/pull/10) | `7781bbe` | Branding byline + version 1.3 (`versionCode` 4) |
| [#11](https://github.com/stellartimelock/WRITE/pull/11) | `9a61d69` | Paper-and-pencil launcher icon |
| [#12](https://github.com/stellartimelock/WRITE/pull/12) | `a58b91a` | Play flavor, privacy policy, store docs, credit; 1.4 (5) |
| [#13](https://github.com/stellartimelock/WRITE/pull/13) | `fb88fc7` | Credit moved to top, brand-styled; 1.5 (6) |
| [#14](https://github.com/stellartimelock/WRITE/pull/14) | `44d9817` | Settings, feedback, welcome page; 1.6 (7) |
| [#15](https://github.com/stellartimelock/WRITE/pull/15) | `5a8b073` | Privacy URL stellartimelock.com/write/privacy/; 1.7 (8) |
| #16 | — | Save path `StellarTimeLock backups/Write/`, copy-only OS/Write import, one-time repoint prompt; 1.8 (9) |
| [#17](https://github.com/stellartimelock/WRITE/pull/17) | `d718884` | Open and edit text, code, docx, odt, and rtf; backups in `Write/Backups`; 1.9 (10) |
| [#18](https://github.com/stellartimelock/WRITE/pull/18) | `0557c45` | R8 `dontwarn javax.xml.stream` so the release build works |
| [#19](https://github.com/stellartimelock/WRITE/pull/19) | `d68734c` | MIT license, public README, privacy/Play docs for free and open source, bottom StellarTimeLock promo banner; 1.9.1 (11) |
| #20–#22 | — | MASTER notes, history email scrub, `.gitleaksignore` refresh; repo public 2026-12-11 |
| #23 | — | Terms of use row in Settings (opens stellartimelock.com/write/terms/); 1.9.2 (12) |

---

*Last updated: 2026-12-11*
