import { Branding } from '../../src/branding';
import { useDocuments } from './hooks/useDocuments';
import { Sidebar } from './components/Sidebar';
import { Editor } from './components/Editor';
import { Welcome } from './components/Welcome';

export default function App() {
  const {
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
  } = useDocuments();

  return (
    <div className="app">
      <Sidebar
        documents={documents}
        activeDoc={activeDoc}
        isDirty={isDirty}
        loading={loading}
        saveRoot={saveRoot}
        savedRootPath={savedRootPath}
        hasFSA={hasFSA}
        onOpen={openDocument}
        onNew={createDocument}
        onDelete={deleteDoc}
        onRename={renameDoc}
        onChooseRoot={chooseSaveRoot}
      />
      <main className="main">
        {error && (
          <div className="error-banner" role="alert">
            {error}
            <button onClick={() => {}} aria-label="Dismiss" className="btn-icon btn-icon-sm">✕</button>
          </div>
        )}
        {activeDoc ? (
          <Editor
            doc={activeDoc}
            isDirty={isDirty}
            onContentChange={updateContent}
            onSave={saveActive}
          />
        ) : (
          <Welcome
            hasFSA={hasFSA}
            saveRoot={saveRoot}
            onNew={createDocument}
            onChooseRoot={chooseSaveRoot}
          />
        )}
      </main>
    </div>
  );
}
