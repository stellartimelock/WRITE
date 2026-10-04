'use strict';

// ── State ─────────────────────────────────────────────────────────────────────

const state = {
  saveRoot: null,       // chosen root directory (string path)
  docs: [],             // array of doc metadata from fs:listDocs
  activeDoc: null,      // currently open doc metadata object
  activeContent: '',    // content currently in textarea
  savedContent: '',     // last saved content (for dirty detection)
  pendingRenameDoc: null,
  pendingDeleteDoc: null,
};

// ── DOM refs ──────────────────────────────────────────────────────────────────

const $ = id => document.getElementById(id);

const DOM = {
  btnNew:          $('btn-new'),
  btnPickRoot:     $('btn-pick-root'),
  rootLabel:       $('root-label'),
  docList:         $('doc-list'),
  docEmpty:        $('doc-empty'),
  welcome:         $('welcome'),
  editorPanel:     $('editor-panel'),
  docName:         $('editor-docname'),
  dirtyIndicator:  $('dirty-indicator'),
  btnSave:         $('btn-save'),
  textarea:        $('editor-textarea'),
  sbWords:         $('sb-words'),
  sbChars:         $('sb-chars'),
  sbPath:          $('sb-path'),
  renameOverlay:   $('rename-overlay'),
  renameInput:     $('rename-input'),
  renameConfirm:   $('rename-confirm'),
  renameCancel:    $('rename-cancel'),
  deleteOverlay:   $('delete-overlay'),
  deleteBody:      $('delete-body'),
  deleteConfirm:   $('delete-confirm'),
  deleteCancel:    $('delete-cancel'),
  btnWelcomeRoot:  $('btn-welcome-root'),
  btnWelcomeNew:   $('btn-welcome-new'),
  btnMinimize:     $('btn-minimize'),
  btnMaximize:     $('btn-maximize'),
  btnClose:        $('btn-close'),
  toastHost:       $('toast-host'),
};

// ── Helpers ───────────────────────────────────────────────────────────────────

function isDirty() {
  return state.activeContent !== state.savedContent;
}

function sanitizeName(raw) {
  return raw.trim().replace(/[/\\?%*:|"<>]/g, '-').replace(/^\.+/, '') || 'Untitled';
}

function wordCount(text) {
  return text.trim() === '' ? 0 : text.trim().split(/\s+/).length;
}

function showToast(msg, type = '') {
  const el = document.createElement('div');
  el.className = `toast${type ? ` ${type}` : ''}`;
  el.textContent = msg;
  DOM.toastHost.appendChild(el);
  setTimeout(() => el.remove(), 2800);
}

// ── Render ────────────────────────────────────────────────────────────────────

function renderDocList() {
  // Clear existing items (keep the empty-state placeholder)
  [...DOM.docList.querySelectorAll('.doc-item')].forEach(el => el.remove());

  if (state.docs.length === 0) {
    DOM.docEmpty.hidden = false;
    return;
  }
  DOM.docEmpty.hidden = true;

  state.docs.forEach(doc => {
    const isActive = state.activeDoc?.filePath === doc.filePath;
    const isCurrentDirty = isActive && isDirty();

    const item = document.createElement('div');
    item.className = `doc-item${isActive ? ' active' : ''}${isCurrentDirty ? ' dirty' : ''}`;
    item.dataset.filePath = doc.filePath;

    // Unsaved dot
    const dot = document.createElement('span');
    dot.className = 'doc-item-dirty';

    // Name
    const nameEl = document.createElement('span');
    nameEl.className = 'doc-item-name';
    nameEl.textContent = doc.name;

    // Actions
    const actions = document.createElement('div');
    actions.className = 'doc-item-actions';

    const renameBtn = document.createElement('button');
    renameBtn.className = 'action-btn';
    renameBtn.title = 'Rename';
    renameBtn.innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>`;
    renameBtn.addEventListener('click', e => { e.stopPropagation(); startRename(doc); });

    const deleteBtn = document.createElement('button');
    deleteBtn.className = 'action-btn danger';
    deleteBtn.title = 'Delete';
    deleteBtn.innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14H6L5 6"/><path d="M10 11v6M14 11v6"/><path d="M9 6V4h6v2"/></svg>`;
    deleteBtn.addEventListener('click', e => { e.stopPropagation(); startDelete(doc); });

    actions.appendChild(renameBtn);
    actions.appendChild(deleteBtn);
    item.appendChild(dot);
    item.appendChild(nameEl);
    item.appendChild(actions);

    item.addEventListener('click', () => openDoc(doc));
    DOM.docList.appendChild(item);
  });
}

function renderEditor() {
  const open = state.activeDoc !== null;
  DOM.welcome.hidden = open;
  DOM.editorPanel.hidden = !open;

  if (!open) return;

  const dirty = isDirty();
  DOM.docName.textContent = state.activeDoc.name;
  DOM.dirtyIndicator.hidden = !dirty;
  DOM.btnSave.disabled = !dirty;
  DOM.btnSave.classList.toggle('ready', dirty);
  DOM.sbWords.textContent = `${wordCount(state.activeContent)} words`;
  DOM.sbChars.textContent = `${state.activeContent.length} chars`;
  DOM.sbPath.textContent = state.activeDoc.filePath || '';
}

function setRootLabel(rootPath) {
  if (!rootPath) {
    DOM.rootLabel.textContent = 'Choose save location…';
    return;
  }
  // Show truncated path: just the last two segments
  const parts = rootPath.replace(/\\/g, '/').split('/');
  DOM.rootLabel.textContent = parts.slice(-2).join('/') || rootPath;
  DOM.rootLabel.title = rootPath;
}

// ── File operations ───────────────────────────────────────────────────────────

async function refreshDocs() {
  if (!state.saveRoot) return;
  try {
    state.docs = await window.writeAPI.listDocs(state.saveRoot);
    renderDocList();
  } catch (err) {
    showToast(`Could not read documents: ${err.message}`, 'error');
  }
}

async function openDoc(doc) {
  if (state.activeDoc?.filePath === doc.filePath) return;

  // Warn about unsaved changes
  if (isDirty()) {
    const proceed = confirm(`"${state.activeDoc.name}" has unsaved changes. Discard them?`);
    if (!proceed) return;
  }

  try {
    const content = await window.writeAPI.readDoc(doc.filePath);
    state.activeDoc = doc;
    state.activeContent = content;
    state.savedContent = content;
    DOM.textarea.value = content;
    renderEditor();
    renderDocList();
    DOM.textarea.focus();
  } catch (err) {
    showToast(`Could not open document: ${err.message}`, 'error');
  }
}

async function newDoc() {
  if (!state.saveRoot) {
    const picked = await pickRoot();
    if (!picked) return;
  }

  if (isDirty()) {
    const proceed = confirm(`"${state.activeDoc?.name}" has unsaved changes. Discard them?`);
    if (!proceed) return;
  }

  const baseName = 'Untitled';
  // Find a unique name
  let name = baseName;
  let idx = 1;
  const existing = new Set(state.docs.map(d => d.name.toLowerCase()));
  while (existing.has(name.toLowerCase())) {
    name = `${baseName} ${idx++}`;
  }

  try {
    const filePath = await window.writeAPI.writeDoc(state.saveRoot, name, '');
    await refreshDocs();
    const doc = state.docs.find(d => d.filePath === filePath) || {
      name,
      fileName: `${name}.txt`,
      filePath,
      modifiedAt: Date.now(),
      size: 0,
    };
    state.activeDoc = doc;
    state.activeContent = '';
    state.savedContent = '';
    DOM.textarea.value = '';
    renderEditor();
    renderDocList();
    DOM.textarea.focus();
  } catch (err) {
    showToast(`Could not create document: ${err.message}`, 'error');
  }
}

async function saveActive() {
  if (!state.activeDoc || !state.saveRoot) return;
  if (!isDirty()) return;

  try {
    const filePath = await window.writeAPI.writeDoc(
      state.saveRoot,
      state.activeDoc.fileName || `${state.activeDoc.name}.txt`,
      state.activeContent,
    );
    state.savedContent = state.activeContent;
    // Update filePath in case it changed
    state.activeDoc = { ...state.activeDoc, filePath };
    await refreshDocs();
    // Re-sync activeDoc from refreshed list
    const refreshed = state.docs.find(d => d.filePath === filePath);
    if (refreshed) state.activeDoc = refreshed;
    renderEditor();
    renderDocList();
    showToast('Saved');
  } catch (err) {
    showToast(`Save failed: ${err.message}`, 'error');
  }
}

async function pickRoot() {
  try {
    const folder = await window.writeAPI.pickFolder();
    if (!folder) return null;
    state.saveRoot = folder;
    await window.writeAPI.setSettings({ saveRoot: folder });
    await window.writeAPI.ensureWriteDir(folder);
    setRootLabel(folder);
    await refreshDocs();
    return folder;
  } catch (err) {
    showToast(`Could not set save location: ${err.message}`, 'error');
    return null;
  }
}

// ── Rename ────────────────────────────────────────────────────────────────────

function startRename(doc) {
  state.pendingRenameDoc = doc;
  DOM.renameInput.value = doc.name;
  DOM.renameOverlay.hidden = false;
  requestAnimationFrame(() => {
    DOM.renameInput.focus();
    DOM.renameInput.select();
  });
}

async function commitRename() {
  const doc = state.pendingRenameDoc;
  const newName = sanitizeName(DOM.renameInput.value);
  DOM.renameOverlay.hidden = true;
  state.pendingRenameDoc = null;

  if (!doc || !newName || newName === doc.name) return;

  try {
    const newPath = await window.writeAPI.renameDoc(doc.filePath, state.saveRoot, newName);
    if (state.activeDoc?.filePath === doc.filePath) {
      state.activeDoc = { ...doc, name: newName, filePath: newPath, fileName: `${newName}.txt` };
      // Keep content intact — nothing on disk changed except the name
    }
    await refreshDocs();
    renderEditor();
    renderDocList();
    showToast('Renamed');
  } catch (err) {
    showToast(`Rename failed: ${err.message}`, 'error');
  }
}

// ── Delete ────────────────────────────────────────────────────────────────────

function startDelete(doc) {
  state.pendingDeleteDoc = doc;
  DOM.deleteBody.textContent = `"${doc.name}" will be permanently deleted. This cannot be undone.`;
  DOM.deleteOverlay.hidden = false;
}

async function commitDelete() {
  const doc = state.pendingDeleteDoc;
  DOM.deleteOverlay.hidden = true;
  state.pendingDeleteDoc = null;
  if (!doc) return;

  try {
    await window.writeAPI.deleteDoc(doc.filePath);
    if (state.activeDoc?.filePath === doc.filePath) {
      state.activeDoc = null;
      state.activeContent = '';
      state.savedContent = '';
      DOM.textarea.value = '';
    }
    await refreshDocs();
    renderEditor();
    renderDocList();
    showToast('Deleted');
  } catch (err) {
    showToast(`Delete failed: ${err.message}`, 'error');
  }
}

// ── Event wiring ──────────────────────────────────────────────────────────────

// Window controls
DOM.btnMinimize.addEventListener('click', () => window.writeAPI.minimize());
DOM.btnMaximize.addEventListener('click', () => window.writeAPI.maximize());
DOM.btnClose.addEventListener('click', () => {
  if (isDirty()) {
    if (!confirm(`"${state.activeDoc?.name}" has unsaved changes. Quit anyway?`)) return;
  }
  window.writeAPI.close();
});

// Sidebar
DOM.btnNew.addEventListener('click', newDoc);
DOM.btnPickRoot.addEventListener('click', pickRoot);
DOM.btnWelcomeRoot.addEventListener('click', pickRoot);
DOM.btnWelcomeNew.addEventListener('click', newDoc);

// Editor textarea
DOM.textarea.addEventListener('input', () => {
  state.activeContent = DOM.textarea.value;
  renderEditor();
  // Update dirty dot on active doc-item without full re-render
  const activeItem = DOM.docList.querySelector('.doc-item.active');
  if (activeItem) activeItem.classList.toggle('dirty', isDirty());
});

// Save button
DOM.btnSave.addEventListener('click', saveActive);

// Rename modal
DOM.renameConfirm.addEventListener('click', commitRename);
DOM.renameCancel.addEventListener('click', () => { DOM.renameOverlay.hidden = true; state.pendingRenameDoc = null; });
DOM.renameInput.addEventListener('keydown', e => {
  if (e.key === 'Enter') commitRename();
  if (e.key === 'Escape') { DOM.renameOverlay.hidden = true; state.pendingRenameDoc = null; }
});

// Delete modal
DOM.deleteConfirm.addEventListener('click', commitDelete);
DOM.deleteCancel.addEventListener('click', () => { DOM.deleteOverlay.hidden = true; state.pendingDeleteDoc = null; });

// Keyboard shortcuts
document.addEventListener('keydown', e => {
  if ((e.ctrlKey || e.metaKey) && e.key === 's') { e.preventDefault(); saveActive(); }
  if ((e.ctrlKey || e.metaKey) && e.key === 'n') { e.preventDefault(); newDoc(); }
  if ((e.ctrlKey || e.metaKey) && e.key === 'w') {
    e.preventDefault();
    if (isDirty()) {
      if (!confirm(`"${state.activeDoc?.name}" has unsaved changes. Close anyway?`)) return;
    }
    state.activeDoc = null;
    state.activeContent = '';
    state.savedContent = '';
    DOM.textarea.value = '';
    renderEditor();
    renderDocList();
  }
  if (e.key === 'Escape') {
    if (!DOM.renameOverlay.hidden) { DOM.renameOverlay.hidden = true; state.pendingRenameDoc = null; }
    if (!DOM.deleteOverlay.hidden) { DOM.deleteOverlay.hidden = true; state.pendingDeleteDoc = null; }
  }
});

// ── Boot ──────────────────────────────────────────────────────────────────────

window.writeAPI.onSettingsLoaded(async (settings) => {
  if (settings.saveRoot) {
    state.saveRoot = settings.saveRoot;
    setRootLabel(settings.saveRoot);
    try {
      await window.writeAPI.ensureWriteDir(settings.saveRoot);
      await refreshDocs();
    } catch {
      // Root may have moved — prompt user on first action
      setRootLabel(null);
      state.saveRoot = null;
    }
  }
  renderEditor();
  renderDocList();
});
