# MASTER

Canonical reference for this repository.

---

## Write

**Write** is the documents app for Stellar OS. It replaces the documents feature that previously lived inside Stellar OS.

> **Source note:** `stellartimelock/STELLAR_OS` and `stellartimelock/STELLAR_BROWSE` are both private and were not accessible during development. Write was built to match the Stellar OS documents behaviour from the spec and to follow the same desktop-app pattern as Stellar Browse. The save-root convention (`OS/Write/`) is derived from the Stellar OS filesystem layout described in the task brief.

---

### What Write is

A real desktop application built with **Electron** for Windows (and Linux). It is not a web page, browser extension, or localStorage demo. Every document is a plain file (`*.txt` or `*.md`) stored on disk under `OS/Write/` in a location the user chooses at first launch.

**No wallet seed or private key is stored by Write at any time.**

---

### Stack

| Layer | Choice |
|-------|--------|
| Desktop shell | [Electron](https://www.electronjs.org/) 31 |
| Main process | Node.js — direct `fs` module, no browser APIs |
| Renderer | Vanilla HTML + CSS + JavaScript (no framework, no bundler) |
| Packaging | [electron-builder](https://www.electron.build/) — NSIS installer for Windows, AppImage for Linux |
| Settings persistence | JSON file in Electron `userData` directory |

---

### Features

- **Custom frameless window** with minimize / maximize / close controls
- **Sidebar** — lists every `.txt` and `.md` file in `OS/Write/`; shows unsaved-changes dot
- **Editor** — monospace textarea, 18 px, line-height 1.8, centred column capped at 740 px
- **New document** — creates `Untitled.txt` (auto-numbered to avoid collisions); `Ctrl N`
- **Save** — writes directly to disk; `Ctrl S` or toolbar button
- **Rename** — inline modal dialog; updates the file on disk
- **Delete** — confirmation modal before `fs.unlinkSync`
- **Close / switch** — prompts about unsaved changes before discarding
- **Word count + character count + file path** in status bar
- **Welcome screen** — guides the user to pick a save location or start writing
- **Persistent settings** — save-root is stored in the app's userData JSON so it survives restarts

---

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

This keeps Write documents co-located with other Stellar OS data and allows the broader OS to find them at `OS/Write/` relative to whatever root it is configured with.

---

### Project structure

```
/
├── package.json          — scripts, Electron + electron-builder config
├── .gitignore            — excludes node_modules/, dist/, out/
├── MASTER.md             — this file
├── README.md
├── assets/
│   └── icon.svg          — app icon source (convert to .ico for Windows builds)
└── src/
    ├── main.js           — Electron main process; IPC handlers; file CRUD
    ├── preload.js        — contextBridge surface exposed to renderer
    └── renderer/
        ├── index.html    — window HTML
        ├── styles.css    — dark-theme CSS (custom properties, no framework)
        └── app.js        — renderer JS; all UI logic; calls writeAPI via preload
```

---

### Running locally

```bash
npm install
npm start           # launch the Electron window
npm run dev         # same, with --dev flag
```

### Building installers

```bash
npm run build:win   # → dist/ NSIS installer for Windows x64
npm run build:linux # → dist/ AppImage for Linux
```

> A `.ico` file at `assets/icon.ico` is required for the Windows installer. Convert `assets/icon.svg` with any SVG→ICO tool (e.g. ImageMagick: `convert icon.svg -resize 256x256 icon.ico`).

---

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
| `settings:loaded` | main → renderer | Push settings on window `did-finish-load` |

---

### Branches

| Branch | PR | Description |
|--------|----|-------------|
| `cursor/write-app-ae2e` | #1 (merged) | Initial browser-based version (superseded) |
| `cursor/write-desktop-ae2e` | #2 (draft) | **Current** — real Electron desktop app |

---

*Last updated: 2026-10-04*
