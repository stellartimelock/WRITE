package com.stellartimelock.write.data

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stellartimelock.write.docs.DocEdit
import com.stellartimelock.write.docs.WordDoc
import com.stellartimelock.write.docs.WordFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WriteUiState(
    val rootUri: Uri? = null,
    val documents: List<Document> = emptyList(),
    val activeDoc: Document? = null,
    val editorContent: String = "",
    /** Editable docx, odt, or rtf. Null for text, code, and read-only files. */
    val word: WordDoc? = null,
    val readOnly: Boolean = false,
    val readOnlyNote: String? = null,
    /** Word files use a normal font. Text and code stay monospace. */
    val proportional: Boolean = false,
    val isDirty: Boolean = false,
    val loading: Boolean = false,
    val toast: String? = null,
    /** Show the one-time "can't find Write's folder" prompt. */
    val askRepoint: Boolean = false,
    /** Ask for the save folder before copying an opened file into Write. */
    val needsFolder: Boolean = false,
    /** Bumped when a file opened from the picker or another app is ready. */
    val editorNonce: Int = 0,
    /** A save is much smaller than the file. The bytes wait until the user says yes. */
    val confirmShrink: Boolean = false,
)

class WriteViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DocumentRepository(application)

    private val _state = MutableStateFlow(WriteUiState())
    val state: StateFlow<WriteUiState> = _state.asStateFlow()

    private var sessionCrlf = false
    private var sessionBom = false
    private var originalBytes = ByteArray(0)
    private var pendingBytes: ByteArray? = null
    private var pendingExternal: Uri? = null

    init {
        val savedUri = repo.getSavedRootUri()
        if (savedUri != null) {
            if (repo.hasWriteAccess(savedUri)) {
                _state.value = _state.value.copy(rootUri = savedUri)
                prepareFolder(savedUri)
            } else {
                // The saved folder lost its permission; ask for it again
                // instead of letting + fail silently.
                repo.clearRootUri()
                folderMissing()
            }
        }
    }

    // ── Root ──────────────────────────────────────────────────────────────────

    /**
     * Called with the folder the user picked. When [createAfter] is true (the
     * user tapped + before a folder was chosen) a new document is created
     * right away and [onCreated] opens it.
     */
    fun onRootPicked(
        uri: Uri,
        createAfter: Boolean = false,
        onCreated: (Document) -> Unit = {},
    ) {
        try {
            repo.saveRootUri(uri)
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                toast = "Write can't use that folder. Please choose another.",
            )
            return
        }
        _state.value = _state.value.copy(rootUri = uri, askRepoint = false, needsFolder = false)
        val pending = pendingExternal
        prepareFolder(uri) {
            if (pending != null) {
                pendingExternal = null
                openExternal(pending)
            } else if (createAfter) {
                createDocument(onCreated)
            }
        }
    }

    /**
     * Make sure StellarTimeLock backups/Write exists under [uri], copy any old
     * OS/Write documents into it once (originals untouched), then list.
     */
    private fun prepareFolder(uri: Uri, then: () -> Unit = {}) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            val (dirOk, copied) = withContext(Dispatchers.IO) {
                val ok = runCatching { repo.ensureWriteDir(uri) }.getOrNull() != null
                val n = if (ok && !repo.legacyCopyDone()) {
                    runCatching { repo.copyLegacyDocuments(uri) }.getOrNull()
                } else {
                    null
                }
                ok to n
            }
            _state.value = _state.value.copy(loading = false)
            if (!dirOk) {
                folderMissing()
                return@launch
            }
            if (copied != null && copied > 0) {
                _state.value = _state.value.copy(
                    toast = "Copied $copied document(s) from OS/Write. The originals are still there.",
                )
            }
            refreshDocuments(uri)
            then()
        }
    }

    /** Write can't find or open its folder: ask once, then fall back to a message. */
    private fun folderMissing() {
        if (!repo.repointPrompted()) {
            _state.value = _state.value.copy(askRepoint = true)
        } else {
            _state.value = _state.value.copy(
                toast = "Choose your save folder again to keep writing",
            )
        }
    }

    fun onRepointPromptDone() {
        repo.markRepointPrompted()
        _state.value = _state.value.copy(askRepoint = false)
    }

    // ── Document list ─────────────────────────────────────────────────────────

    fun refreshDocuments(uri: Uri? = _state.value.rootUri) {
        uri ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            val docs = withContext(Dispatchers.IO) {
                runCatching { repo.listDocuments(uri) }.getOrDefault(emptyList())
            }
            _state.value = _state.value.copy(documents = docs, loading = false)
        }
    }

    // ── Open ──────────────────────────────────────────────────────────────────

    fun openDocument(doc: Document) {
        viewModelScope.launch {
            val capped = withContext(Dispatchers.IO) { repo.readCapped(doc.uri, DocEdit.cap(doc.name)) }
            if (capped == null) {
                _state.value = _state.value.copy(toast = "Write can't open that file.")
                return@launch
            }
            val mime = withContext(Dispatchers.IO) { repo.mimeType(doc.uri) }
            val session = DocEdit.open(doc.name, capped.bytes, capped.truncated, mime)
            publish(doc, session, capped.bytes, bumpNonce = false)
        }
    }

    /** A file from the open picker or from VIEW / EDIT. Editable files are copied into Write's folder. */
    fun openExternal(uri: Uri) {
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) { repo.displayName(uri) }
            val capped = withContext(Dispatchers.IO) { repo.readCapped(uri, DocEdit.cap(name)) }
            if (capped == null) {
                _state.value = _state.value.copy(toast = "Write can't open that file.")
                return@launch
            }
            val mime = withContext(Dispatchers.IO) { repo.mimeType(uri) }
            val session = DocEdit.open(name, capped.bytes, capped.truncated, mime)
            val root = _state.value.rootUri
            val inFolder = if (root != null) {
                withContext(Dispatchers.IO) { repo.findInWriteDir(root, uri) }
            } else {
                null
            }
            if (inFolder != null) {
                publish(inFolder, session, capped.bytes, bumpNonce = true)
                return@launch
            }
            if (session.readOnly) {
                publish(Document(name, uri), session, capped.bytes, bumpNonce = true)
                return@launch
            }
            if (root == null) {
                pendingExternal = uri
                _state.value = _state.value.copy(needsFolder = true)
                return@launch
            }
            val copied = withContext(Dispatchers.IO) { repo.importIntoWrite(root, name, capped.bytes) }
            if (copied == null) {
                _state.value = _state.value.copy(
                    toast = "Couldn't save that file into StellarTimeLock backups/Write.",
                )
                return@launch
            }
            publish(copied, session, capped.bytes, bumpNonce = true)
            refreshDocuments(root)
        }
    }

    fun openIncoming(intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_VIEW && action != Intent.ACTION_EDIT) return
        val uri = intent.data ?: return
        openExternal(uri)
    }

    fun consumeNeedsFolder() {
        _state.value = _state.value.copy(needsFolder = false)
    }

    fun cancelPendingOpen() {
        pendingExternal = null
        _state.value = _state.value.copy(needsFolder = false)
    }

    // ── Edit ──────────────────────────────────────────────────────────────────

    fun onContentChange(text: String) {
        if (_state.value.readOnly) return
        _state.value = _state.value.copy(editorContent = text, isDirty = true)
    }

    fun onWordChange(doc: WordDoc) {
        if (_state.value.readOnly) return
        _state.value = _state.value.copy(word = doc, isDirty = true)
    }

    // ── Save ──────────────────────────────────────────────────────────────────

    fun saveActive() {
        val current = _state.value
        if (current.readOnly) return
        val doc = current.activeDoc ?: return
        val root = current.rootUri ?: return
        val bytes = try {
            val word = current.word
            if (word != null) {
                WordFiles.write(originalBytes, word)
            } else {
                DocEdit.plainBytes(
                    DocEdit.Session(readOnly = false, crlf = sessionCrlf, bom = sessionBom),
                    current.editorContent,
                )
            }
        } catch (_: Exception) {
            _state.value = current.copy(toast = "Couldn't prepare that save.")
            return
        }
        attemptSave(root, doc, bytes, confirmed = false)
    }

    fun confirmShrinkSave() {
        val bytes = pendingBytes ?: return
        val doc = _state.value.activeDoc ?: return
        val root = _state.value.rootUri ?: return
        attemptSave(root, doc, bytes, confirmed = true)
    }

    fun dismissShrink() {
        pendingBytes = null
        _state.value = _state.value.copy(confirmShrink = false)
    }

    // ── New ───────────────────────────────────────────────────────────────────

    /**
     * Create Untitled.txt in StellarTimeLock backups/Write/ (created if
     * missing) and open it. The UI launches the folder picker instead when no
     * folder is chosen yet; if creation fails the user gets a message rather
     * than a silent no-op.
     */
    fun createDocument(onCreated: (Document) -> Unit = {}) {
        val uri = _state.value.rootUri
        if (uri == null) {
            _state.value = _state.value.copy(
                toast = "Choose a save folder first, then tap + again",
            )
            return
        }
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                runCatching { repo.createDocument(uri) }.getOrNull()
            }
            if (doc == null) {
                _state.value = _state.value.copy(
                    toast = "Couldn't create a document there. Tap the folder bar to choose the save folder again.",
                )
                return@launch
            }
            refreshDocuments()
            originalBytes = ByteArray(0)
            sessionCrlf = false
            sessionBom = false
            _state.value = _state.value.copy(
                activeDoc = doc,
                editorContent = "",
                word = null,
                readOnly = false,
                readOnlyNote = null,
                proportional = false,
                isDirty = false,
            )
            onCreated(doc)
        }
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    fun deleteDocument(doc: Document) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.deleteDocument(doc.uri) }
            val wasActive = _state.value.activeDoc?.uri == doc.uri
            refreshDocuments()
            if (wasActive) {
                originalBytes = ByteArray(0)
                _state.value = _state.value.copy(
                    activeDoc = null,
                    editorContent = "",
                    word = null,
                    readOnly = false,
                    readOnlyNote = null,
                    proportional = false,
                    isDirty = false,
                    toast = "Deleted",
                )
            } else {
                _state.value = _state.value.copy(toast = "Deleted")
            }
        }
    }

    // ── Rename ────────────────────────────────────────────────────────────────

    fun renameDocument(doc: Document, newName: String) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) { repo.renameDocument(doc.uri, newName) }
                ?: return@launch
            val wasActive = _state.value.activeDoc?.uri == doc.uri
            refreshDocuments()
            if (wasActive) {
                _state.value = _state.value.copy(activeDoc = updated)
            }
            _state.value = _state.value.copy(toast = "Renamed")
        }
    }

    private fun attemptSave(root: Uri, doc: Document, bytes: ByteArray, confirmed: Boolean) {
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { repo.replaceContents(root, doc.uri, bytes, confirmed) }.getOrElse {
                    StoredSave.Failed(it.message ?: "Couldn't save “${doc.name}”.")
                }
            }
            when (outcome) {
                StoredSave.NeedsConfirm -> {
                    pendingBytes = bytes
                    _state.value = _state.value.copy(confirmShrink = true)
                }
                is StoredSave.Failed -> {
                    pendingBytes = null
                    _state.value = _state.value.copy(confirmShrink = false, toast = outcome.message)
                }
                is StoredSave.Saved -> {
                    pendingBytes = null
                    originalBytes = bytes
                    val updated = doc.copy(uri = outcome.uri, name = doc.name)
                    _state.value = _state.value.copy(
                        activeDoc = updated,
                        isDirty = false,
                        confirmShrink = false,
                        toast = "Saved",
                    )
                    refreshDocuments(root)
                }
            }
        }
    }

    private fun publish(doc: Document, session: DocEdit.Session, bytes: ByteArray, bumpNonce: Boolean) {
        originalBytes = bytes
        sessionCrlf = session.crlf
        sessionBom = session.bom
        val nonce = if (bumpNonce) _state.value.editorNonce + 1 else _state.value.editorNonce
        _state.value = _state.value.copy(
            activeDoc = doc,
            editorContent = session.text ?: session.word?.plain().orEmpty(),
            word = if (session.readOnly) null else session.word,
            readOnly = session.readOnly,
            readOnlyNote = session.note,
            proportional = session.proportional,
            isDirty = false,
            editorNonce = nonce,
        )
    }

    // ── Toast ─────────────────────────────────────────────────────────────────

    fun clearToast() {
        _state.value = _state.value.copy(toast = null)
    }
}
