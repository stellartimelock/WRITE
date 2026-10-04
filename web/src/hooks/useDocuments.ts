import { useState, useCallback, useEffect } from 'react';
import { Document, SaveRoot } from '../types';
import {
  isFileSystemAccessSupported,
  pickSaveRoot,
  listDocuments,
  saveDocument,
  deleteDocument,
  renameDocument,
  lsLoadDocuments,
  lsSaveDocument,
  lsDeleteDocument,
  lsLoadRootPath,
  lsSaveRootPath,
} from '../lib/fileSystem';

function generateId(): string {
  return `doc-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
}

export function useDocuments() {
  const [documents, setDocuments] = useState<Document[]>([]);
  const [saveRoot, setSaveRoot] = useState<SaveRoot | null>(null);
  const [activeDoc, setActiveDoc] = useState<Document | null>(null);
  const [isDirty, setIsDirty] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const hasFSA = isFileSystemAccessSupported();

  // Reload documents from the chosen root
  const refreshDocuments = useCallback(async (root: FileSystemDirectoryHandle) => {
    setLoading(true);
    setError(null);
    try {
      const docs = await listDocuments(root);
      setDocuments(docs);
    } catch (err) {
      setError(`Could not read documents: ${(err as Error).message}`);
    } finally {
      setLoading(false);
    }
  }, []);

  // On mount, load from localStorage when FSA is unavailable
  useEffect(() => {
    if (!hasFSA) {
      setDocuments(lsLoadDocuments());
    }
  }, [hasFSA]);

  const chooseSaveRoot = useCallback(async () => {
    setError(null);
    try {
      const root = await pickSaveRoot();
      if (!root) return;
      setSaveRoot(root);
      lsSaveRootPath(root.path);
      await refreshDocuments(root.directoryHandle);
    } catch (err) {
      setError(`Failed to open directory: ${(err as Error).message}`);
    }
  }, [refreshDocuments]);

  const createDocument = useCallback(async (name = 'Untitled') => {
    const now = Date.now();
    const doc: Document = {
      id: generateId(),
      name,
      content: '',
      createdAt: now,
      updatedAt: now,
    };
    if (hasFSA && saveRoot) {
      try {
        const handle = await saveDocument(saveRoot.directoryHandle, name, '');
        doc.fileHandle = handle;
        doc.id = `${name}.txt`;
        await refreshDocuments(saveRoot.directoryHandle);
      } catch (err) {
        setError(`Failed to create document: ${(err as Error).message}`);
        return;
      }
    } else {
      lsSaveDocument(doc);
      setDocuments(prev => [doc, ...prev]);
    }
    setActiveDoc(doc);
    setIsDirty(false);
  }, [hasFSA, saveRoot, refreshDocuments]);

  const updateContent = useCallback((content: string) => {
    setActiveDoc(prev => prev ? { ...prev, content } : null);
    setIsDirty(true);
  }, []);

  const saveActive = useCallback(async () => {
    if (!activeDoc) return;
    const now = Date.now();
    const updated = { ...activeDoc, updatedAt: now };

    if (hasFSA && saveRoot) {
      try {
        const handle = await saveDocument(
          saveRoot.directoryHandle,
          activeDoc.name,
          activeDoc.content,
          activeDoc.fileHandle,
        );
        updated.fileHandle = handle;
        await refreshDocuments(saveRoot.directoryHandle);
        // Re-find updated doc in refreshed list to keep fileHandle in sync
        setActiveDoc(updated);
      } catch (err) {
        setError(`Failed to save: ${(err as Error).message}`);
        return;
      }
    } else {
      lsSaveDocument(updated);
      setDocuments(prev => prev.map(d => d.id === updated.id ? updated : d));
      setActiveDoc(updated);
    }
    setIsDirty(false);
  }, [activeDoc, hasFSA, saveRoot, refreshDocuments]);

  const deleteDoc = useCallback(async (doc: Document) => {
    if (hasFSA && saveRoot) {
      try {
        const fileName = doc.fileHandle ? doc.id : `${doc.name}.txt`;
        await deleteDocument(saveRoot.directoryHandle, fileName);
        await refreshDocuments(saveRoot.directoryHandle);
      } catch (err) {
        setError(`Failed to delete: ${(err as Error).message}`);
        return;
      }
    } else {
      lsDeleteDocument(doc.id);
      setDocuments(prev => prev.filter(d => d.id !== doc.id));
    }
    if (activeDoc?.id === doc.id) {
      setActiveDoc(null);
      setIsDirty(false);
    }
  }, [hasFSA, saveRoot, refreshDocuments, activeDoc]);

  const renameDoc = useCallback(async (doc: Document, newName: string) => {
    if (!newName.trim() || newName === doc.name) return;
    if (hasFSA && saveRoot) {
      try {
        const oldFileName = doc.id;
        const handle = await renameDocument(
          saveRoot.directoryHandle,
          oldFileName,
          newName,
          doc.content,
        );
        const renamed = { ...doc, name: newName, id: `${newName}.txt`, fileHandle: handle };
        if (activeDoc?.id === doc.id) setActiveDoc(renamed);
        await refreshDocuments(saveRoot.directoryHandle);
      } catch (err) {
        setError(`Failed to rename: ${(err as Error).message}`);
      }
    } else {
      const renamed = { ...doc, name: newName };
      lsDeleteDocument(doc.id);
      lsSaveDocument(renamed);
      setDocuments(prev => prev.map(d => d.id === doc.id ? renamed : d));
      if (activeDoc?.id === doc.id) setActiveDoc(renamed);
    }
  }, [hasFSA, saveRoot, refreshDocuments, activeDoc]);

  const openDocument = useCallback((doc: Document) => {
    setActiveDoc(doc);
    setIsDirty(false);
  }, []);

  const savedRootPath = hasFSA ? lsLoadRootPath() : null;

  return {
    documents,
    saveRoot,
    activeDoc,
    isDirty,
    loading,
    error,
    hasFSA,
    savedRootPath,
    chooseSaveRoot,
    createDocument,
    updateContent,
    saveActive,
    deleteDoc,
    renameDoc,
    openDocument,
  };
}
