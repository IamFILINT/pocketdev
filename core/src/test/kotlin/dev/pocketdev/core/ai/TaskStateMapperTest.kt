package dev.pocketdev.core.ai

import dev.pocketdev.core.agent.ServerSentEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskStateMapperTest {

    @Test
    fun sessionCreatedMovesIdleToInitializing() {
        val ev = ServerSentEvent("session.created", "{}", null)
        assertEquals(TaskState.INITIALIZING, TaskStateMapper.fromEvent(ev, TaskState.IDLE))
    }

    @Test
    fun sessionIdleMovesRunningToCompleted() {
        val ev = ServerSentEvent("session.idle", "{}", null)
        assertEquals(TaskState.COMPLETED, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun sessionErrorMovesToFailed() {
        val ev = ServerSentEvent("session.error", "{}", null)
        assertEquals(TaskState.FAILED, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun permissionAskedMovesToWaiting() {
        val ev = ServerSentEvent("permission.asked", "{}", null)
        assertEquals(TaskState.WAITING_FOR_PERMISSION, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun eventTypeFromJsonPayloadIsRecognized() {
        val ev = ServerSentEvent(null, """{"type":"permission.asked","data":{}}""", null)
        assertEquals(TaskState.WAITING_FOR_PERMISSION, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun messagePartReasoningMovesToThinking() {
        val ev = ServerSentEvent("message.part.updated", """{"type":"reasoning"}""", null)
        assertEquals(TaskState.THINKING, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun messagePartToolMovesToToolRunning() {
        val ev = ServerSentEvent("message.part.updated", """{"type":"tool"}""", null)
        assertEquals(TaskState.TOOL_RUNNING, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun sessionUpdatedBusyMovesToRunning() {
        val ev = ServerSentEvent("session.updated", """{"status":"busy"}""", null)
        assertEquals(TaskState.RUNNING, TaskStateMapper.fromEvent(ev, TaskState.THINKING))
    }

    @Test
    fun outOfOrderTransitionIsIgnored() {
        // COMPLETED -> THINKING is not allowed.
        val ev = ServerSentEvent("message.part.updated", """{"type":"reasoning"}""", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.COMPLETED))
    }

    @Test
    fun unknownEventReturnsNull() {
        val ev = ServerSentEvent("totally.unknown", "{}", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun nestedPropertiesAreRead() {
        val ev = ServerSentEvent("session.updated", """{"properties":{"status":"busy"}}""", null)
        assertEquals(TaskState.RUNNING, TaskStateMapper.fromEvent(ev, TaskState.THINKING))
    }

    @Test
    fun executionStartedMovesInitializingToRunning() {
        val ev = ServerSentEvent("session.execution.started", """{"sessionID":"ses_1"}""", null)
        assertEquals(TaskState.RUNNING, TaskStateMapper.fromEvent(ev, TaskState.INITIALIZING))
    }

    @Test
    fun executionSucceededMovesRunningToCompleted() {
        val ev = ServerSentEvent("session.execution.succeeded", """{"sessionID":"ses_1"}""", null)
        assertEquals(TaskState.COMPLETED, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun executionFailedMovesRunningToFailed() {
        val ev = ServerSentEvent("session.execution.failed", """{"sessionID":"ses_1","error":{"message":"boom"}}""", null)
        assertEquals(TaskState.FAILED, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun textStartedFromJsonEnvelopeMovesToRunning() {
        val ev = ServerSentEvent(
            null,
            """{"id":"evt_1","created":1,"type":"session.text.started","data":{"sessionID":"ses_1","assistantMessageID":"msg_1","ordinal":0}}""",
            null,
        )
        assertEquals(TaskState.RUNNING, TaskStateMapper.fromEvent(ev, TaskState.INITIALIZING))
    }

    @Test
    fun toolCalledMovesRunningToToolRunning() {
        val ev = ServerSentEvent("session.tool.called", """{"sessionID":"ses_1","id":"tool_1","executed":true}""", null)
        assertEquals(TaskState.TOOL_RUNNING, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun reasoningStartedMovesRunningToThinking() {
        val ev = ServerSentEvent("session.reasoning.started", """{"sessionID":"ses_1"}""", null)
        assertEquals(TaskState.THINKING, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun outOfOrderExecutionFailIsIgnored() {
        val ev = ServerSentEvent("session.execution.failed", """{"sessionID":"ses_1"}""", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.COMPLETED))
    }

    @Test
    fun executionInterruptedMovesRunningToCompleted() {
        val ev = ServerSentEvent("session.execution.interrupted", """{"sessionID":"ses_1"}""", null)
        assertEquals(TaskState.COMPLETED, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun stepEndedMovesRunningToCompleted() {
        val ev = ServerSentEvent("session.step.ended", """{"sessionID":"ses_1"}""", null)
        assertEquals(TaskState.COMPLETED, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun stepFailedMovesRunningToFailed() {
        val ev = ServerSentEvent("session.step.failed", """{"sessionID":"ses_1"}""", null)
        assertEquals(TaskState.FAILED, TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun textDeltaKeepsRunning() {
        val ev = ServerSentEvent("session.text.delta", """{"data":{"delta":"x"}}""", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.RUNNING))
    }

    @Test
    fun reasoningDeltaKeepsThinking() {
        val ev = ServerSentEvent("session.reasoning.delta", """{"data":{"delta":"x"}}""", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.THINKING))
    }

    @Test
    fun toolInputDeltaKeepsToolRunning() {
        val ev = ServerSentEvent("session.tool.input.delta", """{"data":{"delta":"x"}}""", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.TOOL_RUNNING))
    }

    @Test
    fun toolProgressKeepsToolRunning() {
        val ev = ServerSentEvent("session.tool.progress", """{}""", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.TOOL_RUNNING))
    }

    @Test
    fun toolSuccessKeepsToolRunning() {
        val ev = ServerSentEvent("session.tool.success", """{}""", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.TOOL_RUNNING))
    }

    @Test
    fun toolFailedKeepsToolRunning() {
        val ev = ServerSentEvent("session.tool.failed", """{}""", null)
        assertNull(TaskStateMapper.fromEvent(ev, TaskState.TOOL_RUNNING))
    }

    @Test
    fun retryScheduledMovesToThinking() {
        val ev = ServerSentEvent("session.retry.scheduled", """{}""", null)
        assertEquals(TaskState.THINKING, TaskStateMapper.fromEvent(ev, TaskState.TOOL_RUNNING))
    }

    @Test
    fun permissionRepliedMovesToToolRunning() {
        val ev = ServerSentEvent("permission.replied", """{}""", null)
        assertEquals(TaskState.TOOL_RUNNING, TaskStateMapper.fromEvent(ev, TaskState.WAITING_FOR_PERMISSION))
    }
}
