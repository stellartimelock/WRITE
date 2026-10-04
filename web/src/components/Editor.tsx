import { useEffect, useRef } from 'react';
import { Document } from '../types';

interface EditorProps {
  doc: Document;
  isDirty: boolean;
  onContentChange: (content: string) => void;
  onSave: () => void;
}

export function Editor({ doc, isDirty, onContentChange, onSave }: EditorProps) {
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  // Focus editor when document changes
  useEffect(() => {
    textareaRef.current?.focus();
  }, [doc.id]);

  // Ctrl/Cmd+S to save
  useEffect(() => {
    function handleKeyDown(e: KeyboardEvent) {
      if ((e.ctrlKey || e.metaKey) && e.key === 's') {
        e.preventDefault();
        onSave();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onSave]);

  return (
    <div className="editor-container">
      <div className="editor-topbar">
        <span className="editor-docname">
          {doc.name}
          {isDirty && <span className="dirty-label"> ●</span>}
        </span>
        <button
          className={`btn-save${isDirty ? ' btn-save-active' : ''}`}
          onClick={onSave}
          disabled={!isDirty}
        >
          Save
        </button>
      </div>
      <textarea
        ref={textareaRef}
        className="editor-textarea"
        value={doc.content}
        onChange={e => onContentChange(e.target.value)}
        placeholder="Start writing…"
        spellCheck
        autoComplete="off"
        autoCorrect="on"
      />
      <div className="editor-statusbar">
        <span>{wordCount(doc.content)} words</span>
        <span>{doc.content.length} chars</span>
        <span className="statusbar-hint">Ctrl+S to save</span>
      </div>
    </div>
  );
}

function wordCount(text: string): number {
  return text.trim() === '' ? 0 : text.trim().split(/\s+/).length;
}
