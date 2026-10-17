package com.stellartimelock.write.data

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
    val isDirty: Boolean = false,
    val loading: Boolean = false,
    val toast: String? = null,
    /** Show the one-time "can't find Write's folder" prompt. */
    val askRepoint: Boolean = false,
)

class WriteViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DocumentRepository(application)

    private val _state = MutableStateFlow(WriteUiState())
    val state: StateFlow<WriteUiState> = _state.asStateFlow()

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
        _state.value = _state.value.copy(rootUri = uri, askRepoint = false)
        prepareFolder(uri) {
            if (createAfter) createDocument(onCreated)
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
            val content = withContext(Dispatchers.IO) { repo.readDocument(doc.uri) }
            _state.value = _state.value.copy(
                activeDoc = doc,
                editorContent = content,
                isDirty = false,
            )
        }
    }

    // ── Edit ──────────────────────────────────────────────────────────────────

    fun onContentChange(text: String) {
        _state.value = _state.value.copy(editorContent = text, isDirty = true)
    }

    // ── Save ──────────────────────────────────────────────────────────────────

    fun saveActive() {
        val doc = _state.value.activeDoc ?: return
        val content = _state.value.editorContent
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.writeDocument(doc.uri, content) }
            _state.value = _state.value.copy(isDirty = false, toast = "Saved")
            refreshDocuments()
        }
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
            _state.value = _state.value.copy(
                activeDoc = doc,
                editorContent = "",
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
                _state.value = _state.value.copy(
                    activeDoc = null,
                    editorContent = "",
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

    // ── Toast ─────────────────────────────────────────────────────────────────

    fun clearToast() {
        _state.value = _state.value.copy(toast = null)
    }
}
