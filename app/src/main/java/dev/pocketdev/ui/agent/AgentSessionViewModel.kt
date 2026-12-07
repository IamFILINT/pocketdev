package dev.pocketdev.ui.agent

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pocketdev.core.agent.OpenCodeSessionApi
import dev.pocketdev.core.agent.PermissionDecision
import dev.pocketdev.core.agent.PermissionRequest
import dev.pocketdev.core.agent.ServerSentEvent
import dev.pocketdev.core.agent.type
import dev.pocketdev.core.ai.TaskState
import dev.pocketdev.core.ai.TaskStateMapper
import dev.pocketdev.core.json.Json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
)

class AgentSessionViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as dev.pocketdev.PocketDevApplication).container
    private val diagnostics = container.diagnostics

    private val _taskState = MutableStateFlow(TaskState.IDLE)
    val taskState: StateFlow<TaskState> = _taskState.asStateFlow()

    private val _streaming = MutableStateFlow(false)
    val streaming: StateFlow<Boolean> = _streaming.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _permissionRequest = MutableStateFlow<PermissionRequest?>(null)
    val permissionRequest: StateFlow<PermissionRequest?> = _permissionRequest.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _sessionTitle = MutableStateFlow<String?>(null)
    val sessionTitle: StateFlow<String?> = _sessionTitle.asStateFlow()

    private var sessionApi: OpenCodeSessionApi? = null
    private var currentSessionId: String? = null
    private var streamJob: Job? = null
    private var historyJob: Job? = null
    private var generation = 0
    private var streamingMessageId: String? = null

    /** Opens the event stream and loads history; returns immediately. */
    fun start(api: OpenCodeSessionApi, sessionId: String? = null) {
        stop()
        val current = ++generation
        _error.value = null
        _permissionRequest.value = null
        sessionApi = api
        currentSessionId = sessionId
        _streaming.value = true
        _messages.value = emptyList()
        streamingMessageId = null
        diagnostics.logEvent("agent", "stream_start", mapOf("sessionId" to sessionId))

        if (sessionId != null) {
            loadHistory(api, sessionId)
        }

        streamJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                runInterruptible {
                    api.streamEvents(sessionId) { event ->
                        applyEvent(event)
                        true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (current == generation) {
                    diagnostics.logError("agent", "stream_error", e)
                    _error.value = e.message ?: e::class.simpleName
                }
            } finally {
                if (current == generation) {
                    _streaming.value = false
                    streamJob = null
                }
            }
        }
    }

    fun stop() {
        generation++
        streamJob?.cancel()
        streamJob = null
        historyJob?.cancel()
        historyJob = null
        sessionApi = null
        currentSessionId = null
        _permissionRequest.value = null
        _streaming.value = false
        streamingMessageId = null
    }

    private fun loadHistory(api: OpenCodeSessionApi, sessionId: String) {
        historyJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val page = api.listMessages(sessionId)
                page.messages.map { msg ->
                    ChatMessage(
                        id = msg.id,
                        text = msg.text ?: "",
                        isUser = msg.isUser,
                    )
                }
            }.onSuccess { history ->
                if (currentSessionId == sessionId) {
                    val current = _messages.value.toMutableList()
                    val optimistic = current.filter { local -> history.none { it.id == local.id } }
                    _messages.value = history + optimistic
                }
            }.onFailure { e ->
                diagnostics.logError("agent", "history_error", e)
            }
        }
    }

    fun applyEvent(event: ServerSentEvent) {
        PermissionRequest.fromEvent(event)?.let { _permissionRequest.value = it }
        if (event.type == "permission.replied") _permissionRequest.value = null

        val next = TaskStateMapper.fromEvent(event, _taskState.value)
        if (next != null) _taskState.value = next

        // Handle streaming text deltas.
        val data = runCatching { Json.parseObject(event.data) }.getOrNull() ?: return
        val dataObj = (data as? Map<*, *>) ?: return

        when (event.type) {
            "session.text.delta" -> {
                // V2 nests delta under data.data.delta
                val nested = (dataObj["data"] as? Map<*, *>) ?: return
                val delta = nested["delta"] as? String ?: return
                appendStreamingText(delta)
            }
            "session.text.started" -> {
                val nested = (dataObj["data"] as? Map<*, *>) ?: return
                val assistantId = nested["assistantMessageID"] as? String ?: return
                streamingMessageId = assistantId
            }
            "session.text.ended" -> {
                streamingMessageId = null
            }
        }
    }

    private fun appendStreamingText(delta: String) {
        val id = streamingMessageId ?: "assistant_streaming".also { streamingMessageId = it }
        val current = _messages.value.toMutableList()
        val idx = current.indexOfLast { !it.isUser && it.id == id }
        if (idx >= 0) {
            current[idx] = current[idx].copy(text = current[idx].text + delta)
        } else {
            current.add(ChatMessage(id = id, text = delta, isUser = false))
        }
        _messages.value = current
    }

    fun respondToPermission(decision: PermissionDecision) {
        val request = _permissionRequest.value ?: return
        val client = sessionApi ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { client.replyPermission(request.sessionId, request.id, decision) }
                .onFailure { _error.value = it.message ?: it::class.simpleName }
        }
    }

    fun addUserMessage(text: String) {
        val current = _messages.value.toMutableList()
        current.add(ChatMessage(
            id = "user_${System.currentTimeMillis()}",
            text = text,
            isUser = true,
        ))
        _messages.value = current
        streamingMessageId = null
    }

    fun setSessionTitle(title: String?) {
        _sessionTitle.value = title
    }

    fun reset() {
        _taskState.value = TaskState.IDLE
        _permissionRequest.value = null
        _messages.value = emptyList()
        _sessionTitle.value = null
    }
}