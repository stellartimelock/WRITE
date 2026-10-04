'use strict';

const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('writeAPI', {
  // Window controls
  minimize: () => ipcRenderer.send('win:minimize'),
  maximize: () => ipcRenderer.send('win:maximize'),
  close:    () => ipcRenderer.send('win:close'),

  // Settings
  getSettings: ()       => ipcRenderer.invoke('settings:get'),
  setSettings: (patch)  => ipcRenderer.invoke('settings:set', patch),

  // Folder picker
  pickFolder: () => ipcRenderer.invoke('dialog:pickFolder'),

  // File system
  ensureWriteDir: (rootDir)                      => ipcRenderer.invoke('fs:ensureWriteDir', rootDir),
  listDocs:       (rootDir)                      => ipcRenderer.invoke('fs:listDocs', rootDir),
  readDoc:        (filePath)                     => ipcRenderer.invoke('fs:readDoc', filePath),
  writeDoc:       (rootDir, fileName, content)   => ipcRenderer.invoke('fs:writeDoc', rootDir, fileName, content),
  deleteDoc:      (filePath)                     => ipcRenderer.invoke('fs:deleteDoc', filePath),
  renameDoc:      (oldPath, rootDir, newName)    => ipcRenderer.invoke('fs:renameDoc', oldPath, rootDir, newName),

  // Shell
  openPath: (filePath) => ipcRenderer.invoke('shell:openPath', filePath),

  // Events from main → renderer
  onSettingsLoaded: (cb) => ipcRenderer.on('settings:loaded', (_e, s) => cb(s)),
});
