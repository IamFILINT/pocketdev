package dev.pocketdev.ui.editor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pocketdev.PocketDevApplication
import dev.pocketdev.core.editor.EditorBuffer
import dev.pocketdev.core.editor.EditorDocumentId
import dev.pocketdev.core.editor.EditorDraft
import dev.pocketdev.core.editor.EditorDraftRead
import dev.pocketdev.core.editor.EditorDraftStore
import dev.pocketdev.core.editor.EditorFormatter
import dev.pocketdev.core.editor.EditorLanguage
import dev.pocketdev.core.editor.EditorSaveSnapshot
import dev.pocketdev.core.editor.FileSignature
import dev.pocketdev.core.editor.NewlineStyle
import dev.pocketdev.core.editor.TextEncoding
import dev.pocketdev.core.editor.TextFileSnapshot
import dev.pocketdev.core.editor.TextMatch
import dev.pocketdev.core.editor.TextSearch
import dev.pocketdev.core.workspace.WorkspaceResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class EditorTabState(
    val documentId: EditorDocumentId,
    val path: String,
    val name: String,
    val language: EditorLanguage,
    val readOnly: Boolean,
)

data class ExternalChangeState(
    val documentId: EditorDocumentId,
    val path: String,
    val diskSignature: FileSignature,
    val dirty: Boolean,
)

data class DraftRecoveryState(
    val path: String,
    val documentId: EditorDocumentId,
    val updatedAtEpochMs: Long,
    val conflict: Boolean,
)

data class EditorUiState(
    val tabs: List<EditorTabState> = emptyList(),
    val activeDocumentId: EditorDocumentId? = null,
    val text: String = "",
    val selection: IntRange = 0..0,
    val dirty: Boolean = false,
    val readOnly: Boolean = false,
    val truncated: Boolean = false,
    val encoding: TextEncoding = TextEncoding.UTF_8,
    val newlineStyle: NewlineStyle = NewlineStyle.LF,
    val lineCount: Int = 1,
    val cursorLine: Int = 1,
    val cursorColumn: Int = 1,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val searchVisible: Boolean = false,
    val searchQuery: String = "",
    val replaceText: String = "",
    val ignoreCase: Boolean = false,
    val wholeWord: Boolean = false,
    val matches: List<TextMatch> = emptyList(),
    val activeMatch: Int = -1,
    val message: String? = null,
    val error: String? = null,
    val externalChange: ExternalChangeState? = null,
    val draftRecovery: DraftRecoveryState? = null,
    val busyLabel: String? = null,
) {
    val activePath: String?
        get() = activeDocumentId?.relativePath
}

private sealed interface EditorResult {
    data class Loaded(
        val documentId: EditorDocumentId,
        val snapshot: TextFileSnapshot,
        val draft: EditorDraftRead,
    ) : EditorResult

    data class DraftRestored(
        val documentId: EditorDocumentId,
        val draft: EditorDraft,
    ) : EditorResult

    data class Saved(
        val documentId: EditorDocumentId,
        val revision: Long,
        val savedText: String,
        val signature: FileSignature,
    ) : EditorResult

    data class Reloaded(
        val documentId: EditorDocumentId,
        val snapshot: TextFileSnapshot,
    ) : EditorResult

    data class Checked(
        val documentId: EditorDocumentId,
        val snapshot: TextFileSnapshot,
    ) : EditorResult

    data class Error(val message: String) : EditorResult
}

class EditorViewModel @JvmOverloads constructor(
    application: Application,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
    private val workspaceGateway: EditorWorkspaceGateway =
        DefaultEditorWorkspaceGateway((application as PocketDevApplication).container),
    private val draftRepository: EditorDraftRepository =
        DefaultEditorDraftRepository((application as PocketDevApplication).container),
) : AndroidViewModel(application) {

    private val container = (application as PocketDevApplication).container
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val buffers = mutableMapOf<EditorDocumentId, EditorBuffer>()
    private val snapshots = mutableMapOf<EditorDocumentId, TextFileSnapshot>()
    private val selections = mutableMapOf<EditorDocumentId, IntRange>()
    private val draftRecoveries = mutableMapOf<EditorDocumentId, DraftRecoveryState?>()
    private val saveMutexes = mutableMapOf<EditorDocumentId, Mutex>()
    private val openDocuments = mutableSetOf<EditorDocumentId>()
    private var operationJob: Job? = null
    private var operationGeneration = 0
    private var activeSaveCount = 0
    private var draftJob: Job? = null

    fun open(relativePath: String) {
        if (relativePath.isBlank()) return
        val documentId = currentDocumentId(relativePath)
        if (buffers.containsKey(documentId)) {
            activateTab(documentId)
            checkExternalChanges()
            return
        }
        if (!openDocuments.add(documentId)) return
        runTask("Open $relativePath") { readSnapshot(documentId) }
    }

    fun activateTab(documentId: EditorDocumentId) {
        if (!buffers.containsKey(documentId)) return
        val selection = selections[documentId] ?: 0..0
        _uiState.update {
            it.copy(
                activeDocumentId = documentId,
                selection = selection,
                externalChange = null,
                draftRecovery = draftRecoveries[documentId],
                message = null,
                error = null,
            )
        }
        publishActive()
    }

    fun closeTab(documentId: EditorDocumentId) {
        val buffer = buffers[documentId]
        if (buffer?.dirty == true) {
            _uiState.update {
                it.copy(error = "Save or discard changes before closing ${documentId.relativePath}.")
            }
            return
        }
        openDocuments.remove(documentId)
        buffers.remove(documentId)
        snapshots.remove(documentId)
        selections.remove(documentId)
        draftRecoveries.remove(documentId)
        val tabs = _uiState.value.tabs.filterNot { it.documentId == documentId }
        val nextDocumentId = tabs.lastOrNull()?.documentId
        _uiState.update {
            it.copy(
                tabs = tabs,
                activeDocumentId = nextDocumentId,
                selection = nextDocumentId?.let { id -> selections[id] } ?: 0..0,
                externalChange = null,
                draftRecovery = nextDocumentId?.let { id -> draftRecoveries[id] },
                message = null,
                error = null,
            )
        }
        publishActive()
    }

    fun onTextChanged(newText: String, selection: IntRange) {
        val documentId = _uiState.value.activeDocumentId ?: return
        val buffer = buffers[documentId] ?: return
        if (_uiState.value.readOnly) return
        val oldText = buffer.text
        var start = 0
        val commonLength = minOf(oldText.length, newText.length)
        while (start < commonLength && oldText[start] == newText[start]) start++
        var oldEnd = oldText.length
        var newEnd = newText.length
        while (oldEnd > start && newEnd > start && oldText[oldEnd - 1] == newText[newEnd - 1]) {
            oldEnd--
            newEnd--
        }
        if (oldEnd != start || newEnd != start) {
            buffer.replace(start, oldEnd, newText.substring(start, newEnd))
        }
        val safeSelection = selection.first.coerceIn(0, newText.length)..
            selection.last.coerceIn(0, newText.length)
        publishActive(safeSelection)
    }

    fun setSelection(selection: IntRange) {
        publishActive(selection)
    }

    fun save() {
        val state = _uiState.value
        val documentId = state.activeDocumentId ?: return
        val buffer = buffers[documentId] ?: return
        if (state.readOnly) {
            _uiState.update { it.copy(error = "Read-only files cannot be saved.") }
            return
        }
        if (state.externalChange != null) {
            _uiState.update { it.copy(error = "Resolve external changes before saving.") }
            return
        }
        if (state.draftRecovery?.conflict == true) {
            _uiState.update { it.copy(error = "Resolve the recovered draft conflict before saving.") }
            return
        }
        val snapshot = snapshots[documentId]
        val request = EditorSaveSnapshot(
            documentId = documentId,
            text = buffer.text,
            revision = buffer.revision,
            encoding = state.encoding,
            newlineStyle = state.newlineStyle,
            newlineStyles = snapshot?.newlineStyles ?: emptyList(),
            expectedSignature = snapshot?.signature,
        )
        enqueueSave(documentId, request)
    }

    private fun enqueueSave(
        documentId: EditorDocumentId,
        request: EditorSaveSnapshot,
    ) {
        val mutex = saveMutexes.getOrPut(documentId) { Mutex() }
        val label = "Save ${documentId.relativePath}"
        activeSaveCount += 1
        _uiState.update { it.copy(busyLabel = label, message = null, error = null) }
        viewModelScope.launch(mainDispatcher) {
            try {
                val result = mutex.withLock {
                    withContext(ioDispatcher) {
                        when (val result = workspaceGateway.writeTextFile(request)) {
                            is WorkspaceResult.Success -> EditorResult.Saved(
                                documentId = documentId,
                                revision = request.revision,
                                savedText = request.text,
                                signature = result.value,
                            )
                            is WorkspaceResult.Failure -> EditorResult.Error(result.message)
                            is WorkspaceResult.PartialFailure -> EditorResult.Error(result.message)
                        }
                    }
                }
                if (documentId in openDocuments && buffers.containsKey(documentId)) {
                    applyResult(result, label)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (documentId in openDocuments) {
                    _uiState.update {
                        it.copy(
                            error = error.message ?: "Editor operation failed",
                            busyLabel = null,
                        )
                    }
                }
            } finally {
                activeSaveCount -= 1
                if (activeSaveCount == 0) {
                    _uiState.update {
                        if (it.busyLabel == label) it.copy(busyLabel = null) else it
                    }
                }
            }
        }
    }

    fun checkExternalChanges() {
        val documentId = _uiState.value.activeDocumentId ?: return
        runTask("Check changes") { readSnapshot(documentId, forCheck = true) }
    }

    fun discardChanges() {
        val documentId = _uiState.value.activeDocumentId
        if (documentId != null) deleteDraft(documentId)
        reloadFromDisk()
    }

    fun restoreDraft() {
        val recovery = _uiState.value.draftRecovery ?: return
        runTask("Restore draft") {
            when (val result = draftRepository.load(recovery.documentId)) {
                is EditorDraftRead.Usable -> EditorResult.DraftRestored(
                    documentId = recovery.documentId,
                    draft = result.draft,
                )
                is EditorDraftRead.Unreadable -> EditorResult.Error(
                    "Draft is unreadable: ${result.reason}",
                )
                EditorDraftRead.Missing -> EditorResult.Error("Draft is no longer available")
            }
        }
    }

    fun keepDiskDraft() {
        val recovery = _uiState.value.draftRecovery ?: return
        deleteDraft(recovery.documentId)
        reloadFromDisk()
    }

    fun reloadFromDisk() {
        val documentId = _uiState.value.activeDocumentId ?: return
        runTask("Reload ${documentId.relativePath}") { readSnapshot(documentId) }
    }

    fun keepLocalChanges() {
        val conflict = _uiState.value.externalChange ?: return
        val snapshot = snapshots[conflict.documentId] ?: return
        snapshots[conflict.documentId] = snapshot.copy(signature = conflict.diskSignature)
        _uiState.update { it.copy(externalChange = null) }
        save()
    }

    fun undo() {
        val documentId = _uiState.value.activeDocumentId ?: return
        val buffer = buffers[documentId] ?: return
        if (buffer.undo()) publishActive(0..0)
    }

    fun redo() {
        val documentId = _uiState.value.activeDocumentId ?: return
        val buffer = buffers[documentId] ?: return
        if (buffer.redo()) publishActive(0..0)
    }

    fun formatActive() {
        val state = _uiState.value
        val documentId = state.activeDocumentId ?: return
        val buffer = buffers[documentId] ?: return
        if (state.readOnly) return
        val language = state.tabs.firstOrNull { it.documentId == documentId }?.language
            ?: EditorLanguage.PLAIN_TEXT
        if (!EditorFormatter.supportsFormatting(language)) {
            _uiState.update { it.copy(error = "No safe formatter for ${language.label}.") }
            return
        }
        val formatted = EditorFormatter.format(buffer.text, language)
        if (formatted != buffer.text) {
            buffer.replace(0, buffer.text.length, formatted)
            publishActive(0..0)
            _uiState.update { it.copy(message = "Formatted ${documentId.relativePath}") }
        }
    }

    fun setSearchVisible(visible: Boolean) {
        _uiState.update { it.copy(searchVisible = visible) }
        publishActive()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        publishActive()
    }

    fun setReplaceText(text: String) {
        _uiState.update { it.copy(replaceText = text) }
    }

    fun setIgnoreCase(value: Boolean) {
        _uiState.update { it.copy(ignoreCase = value) }
        publishActive()
    }

    fun setWholeWord(value: Boolean) {
        _uiState.update { it.copy(wholeWord = value) }
        publishActive()
    }

    fun nextMatch() {
        val state = _uiState.value
        val buffer = buffers[state.activeDocumentId ?: return] ?: return
        val match = TextSearch.findNext(
            text = buffer.text,
            query = state.searchQuery,
            fromOffset = state.selection.first + 1,
            ignoreCase = state.ignoreCase,
            wholeWord = state.wholeWord,
        ) ?: return
        publishActive(match.start..match.end)
    }

    fun replaceNext() {
        val state = _uiState.value
        val buffer = buffers[state.activeDocumentId ?: return] ?: return
        val match = state.matches.getOrNull(state.activeMatch) ?: state.matches.firstOrNull() ?: return
        if (buffer.replaceRange(match.start..<match.end, state.replaceText)) {
            publishActive(match.start..match.start + state.replaceText.length)
        }
    }

    fun replaceAll() {
        val state = _uiState.value
        val buffer = buffers[state.activeDocumentId ?: return] ?: return
        val (text, count) = TextSearch.replaceAll(
            text = buffer.text,
            query = state.searchQuery,
            replacement = state.replaceText,
            ignoreCase = state.ignoreCase,
            wholeWord = state.wholeWord,
        )
        if (count == 0) return
        buffer.replace(0, buffer.text.length, text)
        publishActive(0..0)
        _uiState.update { it.copy(message = "Replaced $count matches") }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    private fun runTask(label: String, block: suspend () -> EditorResult) {
        operationJob?.cancel()
        val token = ++operationGeneration
        _uiState.update { it.copy(busyLabel = label, message = null, error = null) }
        val job = viewModelScope.launch(mainDispatcher) {
            try {
                val result = withContext(ioDispatcher) { block() }
                if (token == operationGeneration) applyResult(result, label)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (token == operationGeneration) {
                    _uiState.update {
                        it.copy(
                            error = error.message ?: "Editor operation failed",
                            busyLabel = null,
                        )
                    }
                }
            } finally {
                if (token == operationGeneration) _uiState.update { it.copy(busyLabel = null) }
            }
        }
        operationJob = job
    }

    private suspend fun readSnapshot(
        documentId: EditorDocumentId,
        forCheck: Boolean = false,
    ): EditorResult =
        when (val result = workspaceGateway.readTextFile(documentId)) {
            is WorkspaceResult.Success -> if (forCheck) {
                EditorResult.Checked(documentId, result.value)
            } else {
                EditorResult.Loaded(
                    documentId = documentId,
                    snapshot = result.value,
                    draft = draftRepository.load(documentId),
                )
            }
            is WorkspaceResult.Failure -> EditorResult.Error(result.message)
            is WorkspaceResult.PartialFailure -> EditorResult.Error(result.message)
        }

    private fun currentDocumentId(path: String): EditorDocumentId {
        val selected = container.selectedProject.value
        val context = runCatching { container.projectContext(selected) }.getOrNull()
        return EditorDocumentId(
            workspaceId = context?.projectId ?: EditorDocumentId.SHARED_WORKSPACE_ID,
            rootPath = context?.rootPath ?: container.projectsRoot.absolutePath,
            relativePath = path,
        )
    }

    private fun applyResult(result: EditorResult, label: String) {
        when (result) {
            is EditorResult.Error -> _uiState.update { it.copy(error = result.message) }
            is EditorResult.Loaded -> applyLoaded(
                documentId = result.documentId,
                snapshot = result.snapshot,
                draft = result.draft,
            )
            is EditorResult.DraftRestored -> applyRestoredDraft(
                documentId = result.documentId,
                draft = result.draft,
            )
            is EditorResult.Saved -> applySaved(
                documentId = result.documentId,
                revision = result.revision,
                savedText = result.savedText,
                signature = result.signature,
            )
            is EditorResult.Reloaded -> applyReloaded(result.documentId, result.snapshot)
            is EditorResult.Checked -> applyChecked(result.documentId, result.snapshot)
        }
        if (result !is EditorResult.Error) {
            _uiState.update { it.copy(message = "$label complete") }
        }
    }

    private fun applyLoaded(
        documentId: EditorDocumentId,
        snapshot: TextFileSnapshot,
        draft: EditorDraftRead,
    ) {
        if (documentId !in openDocuments) return
        val path = documentId.relativePath
        val tab = EditorTabState(
            documentId = documentId,
            path = path,
            name = path.substringAfterLast('/').ifBlank { path },
            language = EditorLanguage.fromPath(path),
            readOnly = snapshot.truncated,
        )
        buffers[documentId] = EditorBuffer(snapshot.text)
        snapshots[documentId] = snapshot
        selections[documentId] = 0..0
        draftRecoveries.remove(documentId)
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.filterNot { it.documentId == documentId } + tab,
                activeDocumentId = documentId,
                selection = 0..0,
                externalChange = null,
                draftRecovery = null,
            )
        }
        when (draft) {
            EditorDraftRead.Missing -> publishActive()
            is EditorDraftRead.Unreadable -> {
                _uiState.update {
                    it.copy(error = "Unsaved draft is unreadable: ${draft.reason}. Raw bytes were retained.")
                }
                publishActive()
            }
            is EditorDraftRead.Usable -> applyDraftOnLoad(documentId, snapshot, draft.draft)
        }
    }

    private fun applyDraftOnLoad(
        documentId: EditorDocumentId,
        snapshot: TextFileSnapshot,
        draft: EditorDraft,
    ) {
        if (!sameBaseline(draft.baselineSignature, snapshot.signature)) {
            val recovery = DraftRecoveryState(
                path = documentId.relativePath,
                documentId = documentId,
                updatedAtEpochMs = draft.updatedAtEpochMs,
                conflict = true,
            )
            draftRecoveries[documentId] = recovery
            _uiState.update {
                it.copy(
                    draftRecovery = recovery,
                    message = "Unsaved draft conflicts with the file on disk. Choose an action.",
                )
            }
            publishActive()
            _uiState.update { it.copy(draftRecovery = recovery) }
            return
        }
        if (draft.text == snapshot.text) {
            deleteDraft(documentId)
            publishActive()
            return
        }
        val buffer = buffers[documentId] ?: return
        buffer.restoreDraft(
            draftText = draft.text,
            baselineText = snapshot.text,
            revision = draft.bufferRevision,
            persistedRevision = draft.persistedRevision,
        )
        val recovery = DraftRecoveryState(
            path = documentId.relativePath,
            documentId = documentId,
            updatedAtEpochMs = draft.updatedAtEpochMs,
            conflict = false,
        )
        draftRecoveries[documentId] = recovery
        _uiState.update {
            it.copy(draftRecovery = recovery, message = "Recovered unsaved changes from ${draft.updatedAtEpochMs}.")
        }
        publishActive()
        _uiState.update { it.copy(draftRecovery = recovery) }
    }

    private fun sameBaseline(left: FileSignature, right: FileSignature): Boolean =
        left.contentSha256 == right.contentSha256 && left.sizeBytes == right.sizeBytes

    private fun applyRestoredDraft(
        documentId: EditorDocumentId,
        draft: EditorDraft,
    ) {
        if (documentId !in openDocuments) return
        val buffer = buffers[documentId] ?: return
        val snapshot = snapshots[documentId] ?: return
        buffer.restoreDraft(
            draftText = draft.text,
            baselineText = snapshot.text,
            revision = draft.bufferRevision,
            persistedRevision = draft.persistedRevision,
        )
        val recovery = draftRecoveries[documentId]?.copy(conflict = false)
        draftRecoveries[documentId] = recovery
        _uiState.update {
            it.copy(
                draftRecovery = recovery,
                message = "Draft restored. Save to write it to disk.",
            )
        }
        publishActive()
        _uiState.update { it.copy(draftRecovery = recovery) }
    }

    private fun applySaved(
        documentId: EditorDocumentId,
        revision: Long,
        savedText: String,
        signature: FileSignature,
    ) {
        if (documentId !in openDocuments) return
        val buffer = buffers[documentId] ?: return
        buffer.markSaved(revision, savedText)
        val snapshot = snapshots[documentId] ?: return
        snapshots[documentId] = snapshot.copy(
            signature = signature,
            sizeBytes = signature.sizeBytes,
            text = savedText,
        )
        deleteDraft(documentId)
        draftRecoveries.remove(documentId)
        _uiState.update { it.copy(draftRecovery = null) }
        publishActive()
    }

    private fun applyReloaded(
        documentId: EditorDocumentId,
        snapshot: TextFileSnapshot,
    ) {
        if (documentId !in openDocuments) return
        buffers[documentId] = EditorBuffer(snapshot.text)
        snapshots[documentId] = snapshot
        selections[documentId] = 0..0
        draftRecoveries.remove(documentId)
        _uiState.update {
            it.copy(activeDocumentId = documentId, selection = 0..0, externalChange = null, draftRecovery = null)
        }
        deleteDraft(documentId)
        publishActive()
    }

    private fun applyChecked(
        documentId: EditorDocumentId,
        snapshot: TextFileSnapshot,
    ) {
        if (documentId !in openDocuments) return
        val current = snapshots[documentId]
        if (current?.signature == snapshot.signature) return
        val buffer = buffers[documentId]
        if (buffer?.dirty == true) {
            _uiState.update {
                it.copy(
                    externalChange = ExternalChangeState(
                        documentId = documentId,
                        path = documentId.relativePath,
                        diskSignature = snapshot.signature,
                        dirty = true,
                    ),
                )
            }
            return
        }
        buffers[documentId] = EditorBuffer(snapshot.text)
        snapshots[documentId] = snapshot
        selections[documentId] = 0..0
        draftRecoveries.remove(documentId)
        _uiState.update {
            it.copy(activeDocumentId = documentId, selection = 0..0, externalChange = null, draftRecovery = null)
        }
        deleteDraft(documentId)
        publishActive()
    }

    private fun publishActive(selection: IntRange? = null) {
        val state = _uiState.value
        val documentId = state.activeDocumentId ?: return
        val buffer = buffers[documentId] ?: return
        val range = selection ?: state.selection
        val safeRange = range.first.coerceIn(0, buffer.text.length)..
            range.last.coerceIn(0, buffer.text.length)
        selections[documentId] = safeRange
        val matches = if (state.searchQuery.isEmpty()) {
            emptyList()
        } else {
            TextSearch.findAll(
                text = buffer.text,
                query = state.searchQuery,
                ignoreCase = state.ignoreCase,
                wholeWord = state.wholeWord,
            )
        }
        val activeMatch = if (matches.isEmpty()) {
            -1
        } else {
            val containing = matches.indexOfFirst { safeRange.first in it.start..it.end }
            val following = matches.indexOfFirst { it.start >= safeRange.first }
            if (containing >= 0) containing else following
        }
        val (cursorLine, cursorColumn) = buffer.lineAndColumn(safeRange.first)
        _uiState.update {
            it.copy(
                text = buffer.text,
                selection = safeRange,
                dirty = buffer.dirty,
                readOnly = it.tabs.firstOrNull { tab -> tab.documentId == documentId }?.readOnly ?: false,
                truncated = snapshots[documentId]?.truncated ?: false,
                encoding = snapshots[documentId]?.encoding ?: TextEncoding.UTF_8,
                newlineStyle = snapshots[documentId]?.newlineStyle ?: NewlineStyle.LF,
                lineCount = buffer.lineStarts.size,
                cursorLine = cursorLine,
                cursorColumn = cursorColumn,
                canUndo = buffer.canUndo,
                canRedo = buffer.canRedo,
                matches = matches,
                activeMatch = activeMatch,
            )
        }
        if (buffer.dirty && !_uiState.value.readOnly) scheduleDraftSave(documentId)
    }

    private fun scheduleDraftSave(documentId: EditorDocumentId) {
        val snapshot = snapshots[documentId] ?: return
        val buffer = buffers[documentId] ?: return
        val draft = EditorDraft(
            schemaVersion = EditorDraftStore.SCHEMA_VERSION,
            documentId = documentId,
            text = buffer.text,
            bufferRevision = buffer.revision,
            persistedRevision = buffer.persistedRevision,
            baselineSignature = snapshot.signature,
            encoding = snapshot.encoding,
            newlineStyle = snapshot.newlineStyle,
            newlineStyles = snapshot.newlineStyles,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        draftJob?.cancel()
        draftJob = viewModelScope.launch(mainDispatcher) {
            delay(DRAFT_DEBOUNCE_MS)
            if (documentId !in openDocuments || buffers[documentId] !== buffer || !buffer.dirty) {
                return@launch
            }
            try {
                withContext(ioDispatcher) { draftRepository.save(draft) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(error = error.message ?: "Could not save unsaved draft")
                }
            }
        }
    }

    private fun deleteDraft(documentId: EditorDocumentId) {
        val pending = draftJob
        pending?.cancel()
        viewModelScope.launch(ioDispatcher) {
            pending?.join()
            runCatching { draftRepository.delete(documentId) }
        }
    }

    override fun onCleared() {
        operationJob?.cancel()
        draftJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val DRAFT_DEBOUNCE_MS = 200L
    }
}
