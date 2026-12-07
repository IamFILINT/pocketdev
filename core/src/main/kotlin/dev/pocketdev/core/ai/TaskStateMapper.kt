package dev.pocketdev.core.ai

import dev.pocketdev.core.agent.ServerSentEvent
import dev.pocketdev.core.agent.type
import dev.pocketdev.core.json.Json

/**
 * Maps an OpenCode SSE event to the next [TaskState], if the event implies a
 * state change and the transition is allowed by [TaskStateMachine].
 *
 * Returns null when the event does not imply a state change or when the implied
 * transition would be illegal (out-of-order events are ignored rather than
 * crashing the stream).
 */
object TaskStateMapper {

    fun fromEvent(event: ServerSentEvent, current: TaskState): TaskState? {
        val implied = impliedState(event) ?: return null
        return if (TaskStateMachine.canTransition(current, implied)) implied else null
    }

    private fun impliedState(event: ServerSentEvent): TaskState? {
        val name = event.type ?: "message"
        return when (name) {
            // --- Session lifecycle ---
            "session.created" -> TaskState.INITIALIZING
            "session.archived", "session.unarchived", "session.agent.selected" -> null
            "session.execution.started" -> TaskState.RUNNING
            "session.execution.succeeded" -> TaskState.COMPLETED
            "session.execution.failed" -> TaskState.FAILED
            "session.execution.interrupted" -> TaskState.COMPLETED
            "session.step.started" -> TaskState.RUNNING
            "session.step.failed" -> TaskState.FAILED
            "session.step.ended" -> TaskState.COMPLETED
            "session.text.started", "session.text.delta" -> TaskState.RUNNING
            "session.reasoning.started", "session.reasoning.delta" -> TaskState.THINKING
            "session.tool.input.started", "session.tool.input.delta" -> TaskState.TOOL_RUNNING
            "session.tool.called", "session.tool.progress" -> TaskState.TOOL_RUNNING
            "session.tool.success" -> TaskState.TOOL_RUNNING
            "session.tool.failed" -> TaskState.TOOL_RUNNING
            "session.retry.scheduled" -> TaskState.THINKING
            "permission.asked", "session.permissions" -> TaskState.WAITING_FOR_PERMISSION
            "permission.replied" -> TaskState.TOOL_RUNNING
            // Legacy V1 shapes, tolerated for compatibility.
            "session.idle" -> TaskState.COMPLETED
            "session.error" -> TaskState.FAILED
            "session.updated" -> sessionUpdatedState(event)
            "message.part.updated" -> messagePartState(event)
            else -> null
        }
    }

    private fun sessionUpdatedState(event: ServerSentEvent): TaskState? {
        val status = stringField(event.data, "status")
            ?: stringField(event.data, "state")
        return when (status?.lowercase()) {
            "busy", "running" -> TaskState.RUNNING
            "idle" -> TaskState.COMPLETED
            else -> null
        }
    }

    private fun messagePartState(event: ServerSentEvent): TaskState? {
        val type = stringField(event.data, "type")
            ?: stringField(event.data, "partType")
        return when (type?.lowercase()) {
            "reasoning" -> TaskState.THINKING
            "tool", "tool_use", "tool_result" -> TaskState.TOOL_RUNNING
            "text" -> TaskState.RUNNING
            else -> null
        }
    }

    private fun stringField(json: String, name: String): String? {
        if (json.isBlank()) return null
        return try {
            val root = Json.parse(json)
            when (root) {
                is Map<*, *> -> (root[name] as? String)
                    ?: (root["properties"] as? Map<*, *>)?.get(name) as? String
                    ?: (root["data"] as? Map<*, *>)?.get(name) as? String
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}