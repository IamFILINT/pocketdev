package dev.pocketdev.ui.devserver

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pocketdev.PocketDevApplication
import dev.pocketdev.core.devserver.DevServerCommandSpec
import dev.pocketdev.core.devserver.DevServerProjectContext
import dev.pocketdev.core.devserver.DevServerSessionId
import dev.pocketdev.core.devserver.DevServerSessionSnapshot
import dev.pocketdev.core.devserver.DevServerStartResult
import dev.pocketdev.core.devserver.DevServerUrlValidator
import dev.pocketdev.runtime.devserver.DevServerSessionController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DevServerUiState(
    val programPath: String = "",
    val args: String = "--host 127.0.0.1 --port 5173",
    val sessions: List<DevServerSessionSnapshot> = emptyList(),
    val selectedSessionId: DevServerSessionId? = null,
    val previewUrl: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

class DevServerViewModel @JvmOverloads constructor(
    application: Application,
    private val controller: DevServerSessionController = (application as PocketDevApplication).container.devServerController,
) : AndroidViewModel(application) {

    private val container = (application as PocketDevApplication).container

    private val _uiState = MutableStateFlow(DevServerUiState())
    val uiState: StateFlow<DevServerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            controller.sessions.collect { sessions ->
                val current = _uiState.value
                val selected = current.selectedSessionId?.takeIf { id -> sessions.any { it.id == id } }
                    ?: sessions.lastOrNull()?.id
                val preview = sessions.firstOrNull { it.id == selected }?.previewUrl
                _uiState.value = current.copy(
                    sessions = sessions,
                    selectedSessionId = selected,
                    previewUrl = if (DevServerUrlValidator.isValid(preview ?: "")) preview else null,
                )
            }
        }
    }

    fun setProgramPath(value: String) {
        _uiState.value = _uiState.value.copy(programPath = value)
    }

    fun setArgs(value: String) {
        _uiState.value = _uiState.value.copy(args = value)
    }

    fun selectSession(id: DevServerSessionId) {
        val session = _uiState.value.sessions.firstOrNull { it.id == id } ?: return
        val preview = session.previewUrl?.takeIf { DevServerUrlValidator.isValid(it) }
        _uiState.value = _uiState.value.copy(selectedSessionId = id, previewUrl = preview, error = null)
    }

    fun start() {
        if (_uiState.value.busy) return
        val project = runCatching { container.projectContext() }.getOrNull()
        if (project == null) {
            _uiState.value = _uiState.value.copy(error = "Selected project root is invalid")
            return
        }
        val programPath = _uiState.value.programPath.trim()
        if (programPath.isEmpty()) {
            _uiState.value = _uiState.value.copy(error = "Program path must not be blank")
            return
        }
        _uiState.value = _uiState.value.copy(busy = true, error = null, message = null)
        val spec = DevServerCommandSpec(
            project = DevServerProjectContext(project.projectId, project.projectName, project.rootPath),
            programPath = programPath,
            args = parseArgs(_uiState.value.args),
            environment = emptyMap(),
        )
        // Validate before handing to controller for clear UI error.
        when (val validation = dev.pocketdev.core.devserver.DevServerCommandSpecValidator.validate(spec)) {
            dev.pocketdev.core.devserver.DevServerValidationResult.Valid -> Unit
            is dev.pocketdev.core.devserver.DevServerValidationResult.Invalid -> {
                _uiState.value = _uiState.value.copy(busy = false, error = validation.reason.name)
                return
            }
        }
        when (val result = controller.start(spec)) {
            is DevServerStartResult.Started -> {
                _uiState.value = _uiState.value.copy(
                    busy = false,
                    selectedSessionId = result.id,
                    message = "Server starting",
                )
            }
            is DevServerStartResult.Rejected -> {
                _uiState.value = _uiState.value.copy(busy = false, error = result.message)
            }
        }
    }

    fun stopSelected() {
        val id = _uiState.value.selectedSessionId ?: return
        controller.stop(id)
        _uiState.value = _uiState.value.copy(message = "Stop requested")
    }

    fun openPreview() {
        val selected = selectedSession()
        val url = selected?.previewUrl
        if (url == null || !DevServerUrlValidator.isValid(url)) {
            _uiState.value = _uiState.value.copy(error = "No validated loopback preview URL")
            return
        }
        _uiState.value = _uiState.value.copy(previewUrl = url, error = null)
    }

    fun closePreview() {
        _uiState.value = _uiState.value.copy(previewUrl = null)
    }

    fun selectedSession(): DevServerSessionSnapshot? =
        _uiState.value.sessions.firstOrNull { it.id == _uiState.value.selectedSessionId }

    private fun parseArgs(raw: String): List<String> =
        raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
}
