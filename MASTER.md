# MASTER

Canonical reference for this repository.

---

## Write

**Write** is the documents app for Stellar OS. It replaces the documents feature that previously lived inside Stellar OS.

This repository contains **three versions** of Write that Isaac wants kept together:

| App | Directory | Description |
|-----|-----------|-------------|
| **Desktop** (primary) | `/` (root) | Real Electron desktop app for Windows/Linux — files on disk, no browser APIs |
| **Web** (browser) | `web/` | Vite + React browser app (merged in PR #1) |
| **Android** (phone) | `android/` | Installable APK — Kotlin + Jetpack Compose, dark theme, large text |

> **Source note:** `stellartimelock/STELLAR_OS` and `stellartimelock/STELLAR_BROWSE` are both private and were not accessible during development. Write was built to match the Stellar OS documents behaviour from the task spec. The save-root convention (`OS/Write/`) is derived from the Stellar OS filesystem layout described in the task brief.

---

## Desktop app (Electron)

A real desktop application built with **Electron** for Windows (and Linux). All file I/O happens in the Node.js main process via `fs` — no browser storage, no File System Access API, no localStorage.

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

### Save-root convention

When the user picks a root folder (e.g. `C:\Users\Alice\Documents`), Write creates:

```
Documents/
  OS/              ← created if absent
    Write/         ← created if absent
      Untitled.txt
      My Novel.txt
      …
```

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
│   └── icon.svg          — app icon source (convert to .ico for Windows)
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

An installable Android documents app built with **Kotlin + Jetpack Compose + Material 3**. Matches the desktop Write feature set.  Source lives in `android/`.

### Stack

| Layer | Choice |
|-------|--------|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Storage | Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`) — real files via `DocumentFile` |
| Navigation | Jetpack Navigation Compose |
| Architecture | `AndroidViewModel` + Kotlin `StateFlow` |
| Build | Gradle 8 + AGP 8.5 |

### Features

- **Dark theme** — matches desktop/web palette (`#0d1117` background, `#58a6ff` accent)
- **Large text** — 18 sp monospace in editor, 17 sp in document list
- **Document list screen** — lists every `.txt`/`.md` file in `OS/Write/`; rename and delete inline
- **Editor screen** — full-screen `BasicTextField`, word count + character count in status bar
- **New** — creates `Untitled.txt` (auto-numbered to avoid collisions)
- **Save** — writes via SAF content resolver; save-indicator dot turns green when dirty
- **Rename** — dialog, extension preserved
- **Delete** — confirmation dialog before removal
- **Save-root picker** — `ACTION_OPEN_DOCUMENT_TREE`; chosen tree URI persisted with takeable permissions
- **No seed stored** — Write never stores a wallet seed or private key

### Save-root convention

When the user picks a root tree (e.g. `Documents/`), Write creates:

```
Documents/
  OS/
    Write/
      Untitled.txt
      My Journal.md
      …
```

### Building

```bash
cd android
./gradlew assembleDebug          # debug APK → app/build/outputs/apk/debug/
./gradlew assembleRelease        # release APK (configure keystore first)
./gradlew bundleRelease          # AAB for Play Store
```

Or open `android/` in Android Studio.

### Android project structure

```
android/
├── settings.gradle.kts
├── build.gradle.kts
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
        │       ├── screens/
        │       │   ├── DocumentListScreen.kt
        │       │   └── DocumentEditorScreen.kt
        │       └── theme/
        │           ├── Color.kt
        │           ├── Type.kt
        │           └── Theme.kt
        └── res/
            ├── drawable/          — adaptive icon layers
            ├── mipmap-*/          — launcher icons (all densities)
            ├── values/strings.xml
            ├── values/themes.xml
            └── xml/file_paths.xml
```

---

## Branches

| Branch | PR | Description |
|--------|----|-------------|
| `cursor/write-app-ae2e` | #1 (merged) | Browser Vite app — now lives at `web/` |
| `cursor/write-desktop-ae2e` | #2 (draft) | Electron desktop app + both apps coexisting |
| `cursor/write-android-bc4f` | #3 (draft) | **Current** — Android installable app |

---

*Last updated: 2026-10-04*
