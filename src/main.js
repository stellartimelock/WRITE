'use strict';

const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');

// ── Settings (stored in userData as settings.json) ────────────────────────────

const SETTINGS_FILE = path.join(app.getPath('userData'), 'settings.json');

function readSettings() {
  try {
    return JSON.parse(fs.readFileSync(SETTINGS_FILE, 'utf8'));
  } catch {
    return {};
  }
}

function writeSettings(settings) {
  fs.mkdirSync(path.dirname(SETTINGS_FILE), { recursive: true });
  fs.writeFileSync(SETTINGS_FILE, JSON.stringify(settings, null, 2), 'utf8');
}

// ── Window ────────────────────────────────────────────────────────────────────

let mainWindow = null;

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1100,
    height: 780,
    minWidth: 600,
    minHeight: 400,
    backgroundColor: '#0d1117',
    titleBarStyle: 'hiddenInset',
    frame: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false,
    },
    icon: path.join(__dirname, '..', 'assets', 'icon.png'),
    show: false,
  });

  mainWindow.loadFile(path.join(__dirname, 'renderer', 'index.html'));

  mainWindow.once('ready-to-show', () => mainWindow.show());

  mainWindow.webContents.on('did-finish-load', () => {
    const settings = readSettings();
    mainWindow.webContents.send('settings:loaded', settings);
  });
}

app.whenReady().then(createWindow);

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});

app.on('activate', () => {
  if (BrowserWindow.getAllWindows().length === 0) createWindow();
});

// ── IPC: window controls ──────────────────────────────────────────────────────

ipcMain.on('win:minimize', () => mainWindow?.minimize());
ipcMain.on('win:maximize', () => {
  if (mainWindow?.isMaximized()) mainWindow.unmaximize();
  else mainWindow?.maximize();
});
ipcMain.on('win:close', () => mainWindow?.close());

// ── IPC: settings ─────────────────────────────────────────────────────────────

ipcMain.handle('settings:get', () => readSettings());

ipcMain.handle('settings:set', (_e, patch) => {
  const current = readSettings();
  writeSettings({ ...current, ...patch });
  return true;
});

// ── IPC: pick save root ───────────────────────────────────────────────────────

ipcMain.handle('dialog:pickFolder', async () => {
  const result = await dialog.showOpenDialog(mainWindow, {
    title: 'Choose save location',
    properties: ['openDirectory', 'createDirectory'],
  });
  if (result.canceled || !result.filePaths.length) return null;
  return result.filePaths[0];
});

// ── IPC: file system ──────────────────────────────────────────────────────────

/**
 * Resolve and guarantee the OS/Write/ directory inside a chosen root.
 * Creates OS/ and OS/Write/ if missing.
 */
function ensureWriteDir(rootDir) {
  const osDir = path.join(rootDir, 'OS');
  const writeDir = path.join(osDir, 'Write');
  fs.mkdirSync(writeDir, { recursive: true });
  return writeDir;
}

ipcMain.handle('fs:ensureWriteDir', (_e, rootDir) => {
  if (!rootDir) throw new Error('No save root configured');
  return ensureWriteDir(rootDir);
});

ipcMain.handle('fs:listDocs', (_e, rootDir) => {
  if (!rootDir) return [];
  let writeDir;
  try {
    writeDir = ensureWriteDir(rootDir);
  } catch {
    return [];
  }

  const entries = fs.readdirSync(writeDir, { withFileTypes: true });
  return entries
    .filter(e => e.isFile() && (e.name.endsWith('.txt') || e.name.endsWith('.md')))
    .map(e => {
      const filePath = path.join(writeDir, e.name);
      const stat = fs.statSync(filePath);
      return {
        name: e.name.replace(/\.(txt|md)$/, ''),
        fileName: e.name,
        filePath,
        modifiedAt: stat.mtimeMs,
        size: stat.size,
      };
    })
    .sort((a, b) => b.modifiedAt - a.modifiedAt);
});

ipcMain.handle('fs:readDoc', (_e, filePath) => {
  return fs.readFileSync(filePath, 'utf8');
});

ipcMain.handle('fs:writeDoc', (_e, rootDir, fileName, content) => {
  const writeDir = ensureWriteDir(rootDir);
  const filePath = path.join(writeDir, sanitizeFileName(fileName));
  fs.writeFileSync(filePath, content, 'utf8');
  return filePath;
});

ipcMain.handle('fs:deleteDoc', (_e, filePath) => {
  fs.unlinkSync(filePath);
  return true;
});

ipcMain.handle('fs:renameDoc', (_e, oldPath, rootDir, newName) => {
  const writeDir = ensureWriteDir(rootDir);
  const ext = path.extname(oldPath) || '.txt';
  const newFileName = sanitizeFileName(newName) + (newName.endsWith('.txt') || newName.endsWith('.md') ? '' : ext);
  const newPath = path.join(writeDir, newFileName);
  fs.renameSync(oldPath, newPath);
  return newPath;
});

// ── IPC: open document externally ────────────────────────────────────────────

ipcMain.handle('shell:openPath', (_e, filePath) => {
  shell.openPath(filePath);
});

// ── Helpers ───────────────────────────────────────────────────────────────────

function sanitizeFileName(name) {
  const clean = name.trim().replace(/[/\\?%*:|"<>]/g, '-');
  return clean.endsWith('.txt') || clean.endsWith('.md') ? clean : `${clean}.txt`;
}
