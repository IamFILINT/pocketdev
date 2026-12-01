package dev.pocketdev.core.devserver

@JvmInline
value class DevServerSessionId(val value: String) {
    init {
        require(value.isNotBlank()) { "session id must not be blank" }
    }

    override fun toString(): String = value
}

data class DevServerProjectContext(
    val projectId: String?,
    val projectName: String,
    val rootPath: String,
)

data class DevServerCommandSpec(
    val project: DevServerProjectContext,
    val programPath: String,
    val args: List<String> = emptyList(),
    val environment: Map<String, String> = emptyMap(),
)

sealed interface DevServerValidationResult {
    data object Valid : DevServerValidationResult
    data class Invalid(val reason: Reason, val detail: String = "") : DevServerValidationResult

    enum class Reason {
        BLANK_PROGRAM,
        FORBIDDEN_PROGRAM,
        CONTROL_CHARACTER,
        TOO_MANY_ARGUMENTS,
        ARGUMENT_TOO_LONG,
        UNSUPPORTED_ENVIRONMENT,
        ENVIRONMENT_TOO_LONG,
    }
}

sealed interface DevServerStartResult {
    data class Started(val id: DevServerSessionId) : DevServerStartResult
    data class Rejected(val message: String) : DevServerStartResult
}

data class DetectedPort(val port: Int, val url: String) {
    init {
        require(port in 1..65535) { "port out of range: $port" }
        require(url.isNotBlank()) { "url must not be blank" }
    }
}

sealed interface DevServerState {
    data object Stopped : DevServerState
    data object Starting : DevServerState
    data class Listening(val port: Int, val url: String) : DevServerState
    data class Failed(val message: String) : DevServerState
    data class Exited(val exitCode: Int) : DevServerState
}

data class DevServerSessionSnapshot(
    val id: DevServerSessionId,
    val project: DevServerProjectContext,
    val programPath: String,
    val state: DevServerState,
    val outputTail: String,
    val detectedPort: DetectedPort?,
    val previewUrl: String?,
)

object DevServerStateMachine {
    fun canTransition(from: DevServerState, to: DevServerState): Boolean = when (from) {
        DevServerState.Stopped -> to is DevServerState.Starting || to is DevServerState.Stopped
        DevServerState.Starting -> to is DevServerState.Listening ||
            to is DevServerState.Failed || to is DevServerState.Exited || to is DevServerState.Stopped
        is DevServerState.Listening -> to is DevServerState.Exited ||
            to is DevServerState.Failed || to is DevServerState.Stopped
        is DevServerState.Failed -> to is DevServerState.Stopped || to is DevServerState.Starting
        is DevServerState.Exited -> to is DevServerState.Stopped || to is DevServerState.Starting
    }

    fun requireTransition(from: DevServerState, to: DevServerState): DevServerState {
        require(canTransition(from, to)) { "illegal dev-server transition: $from -> $to" }
        return to
    }
}
