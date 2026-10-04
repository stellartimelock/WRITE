/**
 * Manages documents in the OS/Write/ directory via the File System Access API.
 * Falls back to localStorage when the API is unavailable.
 */

import { Document, SaveRoot } from '../types';

const LS_DOCS_KEY = 'write:documents';
const LS_ROOT_KEY = 'write:saveRoot';

// ── File System Access API helpers ────────────────────────────────────────────

export function isFileSystemAccessSupported(): boolean {
  return typeof window !== 'undefined' && 'showDirectoryPicker' in window;
}

/**
 * Ask the user to choose a root directory, then create/open OS/Write/ inside it.
 * Returns the OS/Write/ directory handle.
 */
export async function pickSaveRoot(): Promise<SaveRoot | null> {
  if (!isFileSystemAccessSupported()) return null;
  try {
    const rootHandle = await (window as Window & typeof globalThis & {
      showDirectoryPicker: (opts?: object) => Promise<FileSystemDirectoryHandle>;
    }).showDirectoryPicker({
      mode: 'readwrite',
      id: 'stellar-os-root',
      startIn: 'documents',
    });

    // Create OS/ parent directory if absent
    const osHandle = await rootHandle.getDirectoryHandle('OS', { create: true });
    // Create Write/ subdirectory if absent
    const writeHandle = await osHandle.getDirectoryHandle('Write', { create: true });

    return {
      directoryHandle: writeHandle,
      path: `${rootHandle.name}/OS/Write`,
    };
  } catch (err) {
    if ((err as Error).name === 'AbortError') return null;
    throw err;
  }
}

// ── CRUD via File System Access ───────────────────────────────────────────────

export async function listDocuments(root: FileSystemDirectoryHandle): Promise<Document[]> {
  const docs: Document[] = [];
  for await (const entry of (root as FileSystemDirectoryHandle & AsyncIterable<FileSystemHandle>)) {
    if (entry.kind !== 'file') continue;
    const name = entry.name;
    if (!name.endsWith('.txt') && !name.endsWith('.md')) continue;
    const fileHandle = entry as FileSystemFileHandle;
    const file = await fileHandle.getFile();
    const content = await file.text();
    docs.push({
      id: name,
      name: stripExtension(name),
      content,
      createdAt: file.lastModified,
      updatedAt: file.lastModified,
      fileHandle,
    });
  }
  return docs.sort((a, b) => b.updatedAt - a.updatedAt);
}

export async function saveDocument(
  root: FileSystemDirectoryHandle,
  name: string,
  content: string,
  existingHandle?: FileSystemFileHandle,
): Promise<FileSystemFileHandle> {
  const fileName = toFileName(name);
  const handle = existingHandle ?? await root.getFileHandle(fileName, { create: true });
  const writable = await handle.createWritable();
  await writable.write(content);
  await writable.close();
  return handle;
}

export async function deleteDocument(
  root: FileSystemDirectoryHandle,
  fileName: string,
): Promise<void> {
  await root.removeEntry(fileName);
}

export async function renameDocument(
  root: FileSystemDirectoryHandle,
  oldFileName: string,
  newName: string,
  content: string,
): Promise<FileSystemFileHandle> {
  await root.removeEntry(oldFileName);
  return saveDocument(root, newName, content);
}

// ── localStorage fallback ─────────────────────────────────────────────────────

export function lsLoadDocuments(): Document[] {
  try {
    const raw = localStorage.getItem(LS_DOCS_KEY);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

export function lsSaveDocument(doc: Document): void {
  const docs = lsLoadDocuments();
  const idx = docs.findIndex(d => d.id === doc.id);
  if (idx >= 0) docs[idx] = doc;
  else docs.unshift(doc);
  localStorage.setItem(LS_DOCS_KEY, JSON.stringify(docs));
}

export function lsDeleteDocument(id: string): void {
  const docs = lsLoadDocuments().filter(d => d.id !== id);
  localStorage.setItem(LS_DOCS_KEY, JSON.stringify(docs));
}

export function lsSaveRootPath(path: string): void {
  localStorage.setItem(LS_ROOT_KEY, path);
}

export function lsLoadRootPath(): string | null {
  return localStorage.getItem(LS_ROOT_KEY);
}

// ── Utility ───────────────────────────────────────────────────────────────────

function stripExtension(name: string): string {
  return name.replace(/\.(txt|md)$/, '');
}

function toFileName(name: string): string {
  const clean = name.trim().replace(/[/\\?%*:|"<>]/g, '-');
  return clean.endsWith('.txt') || clean.endsWith('.md') ? clean : `${clean}.txt`;
}
