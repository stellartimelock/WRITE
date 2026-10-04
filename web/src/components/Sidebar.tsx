import { useState, useRef, useEffect } from 'react';
import { Document } from '../types';

interface SidebarProps {
  documents: Document[];
  activeDoc: Document | null;
  isDirty: boolean;
  loading: boolean;
  saveRoot: { path: string } | null;
  savedRootPath: string | null;
  hasFSA: boolean;
  onOpen: (doc: Document) => void;
  onNew: () => void;
  onDelete: (doc: Document) => void;
  onRename: (doc: Document, newName: string) => void;
  onChooseRoot: () => void;
}

export function Sidebar({
  documents,
  activeDoc,
  isDirty,
  loading,
  saveRoot,
  savedRootPath,
  hasFSA,
  onOpen,
  onNew,
  onDelete,
  onRename,
  onChooseRoot,
}: SidebarProps) {
  const [renamingId, setRenamingId] = useState<string | null>(null);
  const [renameValue, setRenameValue] = useState('');
  const renameRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (renamingId && renameRef.current) {
      renameRef.current.focus();
      renameRef.current.select();
    }
  }, [renamingId]);

  function startRename(doc: Document) {
    setRenamingId(doc.id);
    setRenameValue(doc.name);
  }

  function commitRename(doc: Document) {
    if (renameValue.trim() && renameValue !== doc.name) {
      onRename(doc, renameValue.trim());
    }
    setRenamingId(null);
  }

  const rootLabel = saveRoot
    ? `📁 ${saveRoot.path}`
    : savedRootPath
    ? `📁 ${savedRootPath} (reconnect needed)`
    : null;

  return (
    <aside className="sidebar">
      <div className="sidebar-header">
        <span className="sidebar-title">Write</span>
        <button className="btn-icon" onClick={onNew} title="New document">
          <PlusIcon />
        </button>
      </div>

      {hasFSA && (
        <button className="root-btn" onClick={onChooseRoot} title="Choose save location">
          {rootLabel ? (
            <span className="root-path">{rootLabel}</span>
          ) : (
            <span className="root-placeholder">Choose save location…</span>
          )}
        </button>
      )}

      {!hasFSA && (
        <div className="root-note">Saving locally in browser</div>
      )}

      <div className="doc-list">
        {loading && <div className="doc-list-msg">Loading…</div>}
        {!loading && documents.length === 0 && (
          <div className="doc-list-msg">No documents yet</div>
        )}
        {documents.map(doc => (
          <div
            key={doc.id}
            className={`doc-item${activeDoc?.id === doc.id ? ' active' : ''}`}
            onClick={() => onOpen(doc)}
          >
            {renamingId === doc.id ? (
              <input
                ref={renameRef}
                className="rename-input"
                value={renameValue}
                onChange={e => setRenameValue(e.target.value)}
                onBlur={() => commitRename(doc)}
                onKeyDown={e => {
                  if (e.key === 'Enter') commitRename(doc);
                  if (e.key === 'Escape') setRenamingId(null);
                }}
                onClick={e => e.stopPropagation()}
              />
            ) : (
              <span className="doc-name">
                {doc.name}
                {activeDoc?.id === doc.id && isDirty && (
                  <span className="dirty-dot" title="Unsaved changes" />
                )}
              </span>
            )}
            <div className="doc-actions" onClick={e => e.stopPropagation()}>
              <button
                className="btn-icon btn-icon-sm"
                onClick={() => startRename(doc)}
                title="Rename"
              >
                <PencilIcon />
              </button>
              <button
                className="btn-icon btn-icon-sm btn-danger"
                onClick={() => {
                  if (confirm(`Delete "${doc.name}"?`)) onDelete(doc);
                }}
                title="Delete"
              >
                <TrashIcon />
              </button>
            </div>
          </div>
        ))}
      </div>
    </aside>
  );
}

function PlusIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <line x1="12" y1="5" x2="12" y2="19" />
      <line x1="5" y1="12" x2="19" y2="12" />
    </svg>
  );
}

function PencilIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" />
      <path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" />
    </svg>
  );
}

function TrashIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <polyline points="3 6 5 6 21 6" />
      <path d="M19 6l-1 14H6L5 6" />
      <path d="M10 11v6M14 11v6" />
      <path d="M9 6V4h6v2" />
    </svg>
  );
}
