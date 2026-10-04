interface WelcomeProps {
  hasFSA: boolean;
  saveRoot: { path: string } | null;
  onNew: () => void;
  onChooseRoot: () => void;
}

export function Welcome({ hasFSA, saveRoot, onNew, onChooseRoot }: WelcomeProps) {
  return (
    <div className="welcome">
      <div className="welcome-inner">
        <div className="welcome-logo">
          <svg width="48" height="48" viewBox="0 0 32 32" fill="none">
            <rect width="32" height="32" rx="6" fill="#1a1a2e" />
            <rect x="7" y="8" width="18" height="2" rx="1" fill="#c9d1d9" />
            <rect x="7" y="13" width="14" height="2" rx="1" fill="#c9d1d9" />
            <rect x="7" y="18" width="16" height="2" rx="1" fill="#c9d1d9" />
            <rect x="7" y="23" width="10" height="2" rx="1" fill="#58a6ff" />
          </svg>
        </div>
        <h1 className="welcome-title">Write</h1>
        <p className="welcome-subtitle">Your documents, plainly kept.</p>

        <div className="welcome-actions">
          {hasFSA && !saveRoot && (
            <button className="btn-primary" onClick={onChooseRoot}>
              Choose save location
            </button>
          )}
          <button className="btn-secondary" onClick={onNew}>
            New document
          </button>
        </div>

        <div className="welcome-shortcuts">
          <div className="shortcut-row">
            <kbd>Ctrl S</kbd><span>Save document</span>
          </div>
          <div className="shortcut-row">
            <kbd>Click</kbd><span>Open document</span>
          </div>
        </div>

        {hasFSA && (
          <p className="welcome-fs-note">
            Documents are saved under <code>OS/Write/</code> in your chosen location.
          </p>
        )}
        {!hasFSA && (
          <p className="welcome-fs-note">
            Your browser doesn't support the File System Access API — documents are
            stored in local browser storage.
          </p>
        )}
      </div>
    </div>
  );
}
