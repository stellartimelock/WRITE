# Write

The documents app.

This repository contains three versions:

- **Desktop app** (root) — real Electron app for Windows; files stored directly on disk under `OS/Write/`
- **Web app** (`web/`) — browser version using React + Vite + File System Access API
- **Android app** (`android/`) — Kotlin + Jetpack Compose; package `com.stellartimelock.write`

## Desktop quick start

```bash
npm install
npm start
```

## Web quick start

```bash
cd web
npm install
npm run dev   # http://localhost:5173
```

See [MASTER.md](MASTER.md) for full documentation.
