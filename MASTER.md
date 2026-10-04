# MASTER

Canonical reference for this repository.

---

## Write

**Write** is the documents app for Stellar OS. It replaces the documents feature that previously lived inside Stellar OS.

### Summary

Write is a focused, distraction-free text editor that runs in the browser. It has a persistent dark theme and large, comfortable text so documents are easy to read and edit for long periods.

### Save location

Write stores every document under `OS/Write/` relative to a user-chosen root directory. On first launch the app prompts the user to pick a folder; it then creates the `OS/` parent and the `Write/` subdirectory automatically if either is missing. The chosen location is remembered across sessions (via the browser's Origin Private File System permission persistence).

**No wallet seed or private key is ever stored by Write.**

### Technology

| Layer | Choice |
|-------|--------|
| Framework | React 18 + TypeScript |
| Bundler | Vite 5 |
| Storage (primary) | [File System Access API](https://developer.chrome.com/docs/capabilities/web-apis/file-system-access) — real files in `OS/Write/` |
| Storage (fallback) | `localStorage` for browsers without FSA support |
| Styling | Plain CSS, custom dark-theme variables |

### Features

- **Sidebar** — lists all `.txt` and `.md` documents in the save root; shows an unsaved-changes indicator dot.
- **Editor** — monospace textarea, 18 px line height 1.75, centred column with max-width 760 px for comfortable reading.
- **New / Save / Delete / Rename** — full CRUD; save with the toolbar button or `Ctrl S` / `Cmd S`.
- **Word & character count** — shown in the status bar below the editor.
- **Welcome screen** — shown when no document is open; guides the user to choose a save location or create their first document.
- **Graceful FSA fallback** — on browsers that lack the File System Access API the app falls back to `localStorage` with a note in the sidebar.

### Project structure

```
/
├── index.html
├── package.json
├── vite.config.ts
├── tsconfig.json
├── public/
│   └── icon.svg
└── src/
    ├── main.tsx          — entry point
    ├── App.tsx           — root component, wires hooks to UI
    ├── styles.css        — global dark-theme CSS
    ├── types.ts          — shared TypeScript types
    ├── hooks/
    │   └── useDocuments.ts   — document state + FSA/localStorage CRUD
    └── components/
        ├── Sidebar.tsx   — file list, rename, delete, root picker
        ├── Editor.tsx    — textarea + topbar + statusbar
        └── Welcome.tsx   — empty-state landing screen
```

### Running locally

```bash
npm install
npm run dev      # http://localhost:5173
npm run build    # production build → dist/
```

### Relationship to Stellar OS

Write was extracted from Stellar OS to stand alone as a focused documents app. The `OS/Write/` save convention keeps documents co-located with other Stellar OS data so they remain accessible to the broader OS if it is pointed at the same root.

---

*Last updated: 2026-10-04*
