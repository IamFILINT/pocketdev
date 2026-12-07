package dev.pocketdev

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.pocketdev.core.agent.MessagePage
import dev.pocketdev.core.agent.OpenCodeSession
import dev.pocketdev.core.agent.OpenCodeSessionApi
import dev.pocketdev.core.agent.PermissionDecision
import dev.pocketdev.core.agent.PromptAgent
import dev.pocketdev.core.agent.PromptFile
import dev.pocketdev.core.agent.PromptSkill
import dev.pocketdev.core.agent.ServerSentEvent
import dev.pocketdev.core.agent.SessionMessage
import dev.pocketdev.core.ai.TaskState
import dev.pocketdev.ui.agent.AgentSessionViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class AgentSessionViewModelTest {

    private lateinit var viewModel: AgentSessionViewModel

    @Before
    fun setUp() {
        viewModel = AgentSessionViewModel(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        viewModel.reset()
    }

    @Test
    fun startsIdle() {
        assertEquals(TaskState.IDLE, viewModel.taskState.value)
    }

    @Test
    fun appliesAllowedTransition() {
        viewModel.applyEvent(ServerSentEvent("session.created", "{}", null))
        assertEquals(TaskState.INITIALIZING, viewModel.taskState.value)
    }

    @Test
    fun ignoresOutOfOrderEvent() {
        viewModel.applyEvent(ServerSentEvent("session.created", "{}", null))
        viewModel.applyEvent(ServerSentEvent("message.part.updated", """{"type":"reasoning"}""", null))
        assertEquals(TaskState.THINKING, viewModel.taskState.value)

        // COMPLETED -> THINKING is illegal; event should be ignored.
        viewModel.applyEvent(ServerSentEvent("session.idle", "{}", null))
        assertEquals(TaskState.COMPLETED, viewModel.taskState.value)
        viewModel.applyEvent(ServerSentEvent("message.part.updated", """{"type":"reasoning"}""", null))
        assertEquals(TaskState.COMPLETED, viewModel.taskState.value)
    }

    @Test
    fun resetReturnsToIdle() {
        viewModel.applyEvent(ServerSentEvent("session.created", "{}", null))
        viewModel.reset()
        assertEquals(TaskState.IDLE, viewModel.taskState.value)
    }

    @Test
    fun unknownEventDoesNotChangeState() {
        viewModel.applyEvent(ServerSentEvent("totally.unknown", "{}", null))
        assertEquals(TaskState.IDLE, viewModel.taskState.value)
    }

    private class FakeApi(
        private val events: List<ServerSentEvent> = emptyList(),
        private val failure: Exception? = null,
        private val history: List<SessionMessage> = emptyList(),
        private val historyGate: CountDownLatch? = null,
    ) : OpenCodeSessionApi {
        val replies = mutableListOf<Triple<String, String, PermissionDecision>>()
        override fun listSessions(limit: Int): List<OpenCodeSession> = emptyList()
        override fun createSession(
            title: String?,
            model: dev.pocketdev.core.settings.AgentModelSelection?,
        ): OpenCodeSession = OpenCodeSession("ses_test", title, null)
        override fun switchModel(
            sessionId: String,
            model: dev.pocketdev.core.settings.AgentModelSelection,
        ) = Unit
        override fun prompt(sessionId: String, text: String): String = "{}"
        override fun prompt(
            sessionId: String,
            text: String,
            id: String?,
            files: List<PromptFile>?,
            agents: List<PromptAgent>?,
            skills: List<PromptSkill>?,
            metadata: Map<String, Any>?,
            delivery: String?,
            resume: Boolean?,
        ): String = "{}"
        override fun listMessages(
            sessionId: String,
            cursor: String?,
            types: List<String>?,
        ): MessagePage {
            historyGate?.await(5, TimeUnit.SECONDS)
            return MessagePage(history)
        }
        override fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision) {
            replies.add(Triple(sessionId, requestId, decision))
        }
        override fun streamEvents(sessionId: String?, onEvent: (ServerSentEvent) -> Boolean): Int {
            failure?.let { throw it }
            var delivered = 0
            for (event in events) {
                delivered++
                if (!onEvent(event)) break
            }
            return delivered
        }
    }

    private class BlockingApi : OpenCodeSessionApi {
        val started = CountDownLatch(1)
        override fun listSessions(limit: Int): List<OpenCodeSession> = emptyList()
        override fun createSession(
            title: String?,
            model: dev.pocketdev.core.settings.AgentModelSelection?,
        ): OpenCodeSession = OpenCodeSession("ses_test", title, null)
        override fun switchModel(
            sessionId: String,
            model: dev.pocketdev.core.settings.AgentModelSelection,
        ) = Unit
        override fun prompt(sessionId: String, text: String): String = "{}"
        override fun prompt(
            sessionId: String,
            text: String,
            id: String?,
            files: List<PromptFile>?,
            agents: List<PromptAgent>?,
            skills: List<PromptSkill>?,
            metadata: Map<String, Any>?,
            delivery: String?,
            resume: Boolean?,
        ): String = "{}"
        override fun listMessages(
            sessionId: String,
            cursor: String?,
            types: List<String>?,
        ): MessagePage = MessagePage(emptyList())
        override fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision) = Unit
        override fun streamEvents(sessionId: String?, onEvent: (ServerSentEvent) -> Boolean): Int {
            started.countDown()
            Thread.sleep(60_000)
            return 0
        }
    }

    private fun await(timeoutMs: Long = 2_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(10)
        }
        assertTrue("condition was not met within ${timeoutMs}ms", condition())
    }

    @Test
    fun streamAppliesEventsUntilTerminal() {
        val api = FakeApi(
            listOf(
                ServerSentEvent("session.created", "{}", null),
                ServerSentEvent("message.part.updated", """{"type":"reasoning"}""", null),
                ServerSentEvent("session.idle", "{}", null),
            ),
        )

        viewModel.start(api)

        await { viewModel.taskState.value == TaskState.COMPLETED && !viewModel.streaming.value }
        assertNull(viewModel.error.value)
    }

    @Test
    fun streamFailureSurfacesErrorWithoutInventingState() {
        viewModel.start(FakeApi(failure = IOException("stream broke")))

        await { !viewModel.streaming.value }
        assertEquals("stream broke", viewModel.error.value)
        assertEquals(TaskState.IDLE, viewModel.taskState.value)
    }

    @Test
    fun permissionAskedIsExposedAndReplyIsSent() {
        val api = FakeApi()
        viewModel.start(api)
        viewModel.applyEvent(ServerSentEvent("session.created", "{}", null))
        viewModel.applyEvent(ServerSentEvent("message.part.updated", """{"type":"text"}""", null))
        viewModel.applyEvent(
            ServerSentEvent(
                event = "permission.asked",
                data = """{"type":"permission.asked","data":{"id":"per_1","sessionID":"ses_1","action":"bash","resources":["ls -la"],"message":"Allow?"}}""",
                id = null,
            ),
        )

        assertEquals(TaskState.WAITING_FOR_PERMISSION, viewModel.taskState.value)
        assertEquals("per_1", viewModel.permissionRequest.value?.id)
        assertEquals("bash", viewModel.permissionRequest.value?.action)

        viewModel.respondToPermission(PermissionDecision.ONCE)

        await { api.replies.size == 1 }
        assertEquals(Triple("ses_1", "per_1", PermissionDecision.ONCE), api.replies.single())
    }

    @Test
    fun permissionRepliedClearsPendingRequest() {
        viewModel.applyEvent(ServerSentEvent("session.created", "{}", null))
        viewModel.applyEvent(ServerSentEvent("message.part.updated", """{"type":"text"}""", null))
        viewModel.applyEvent(
            ServerSentEvent(
                event = "permission.asked",
                data = """{"data":{"id":"per_1","sessionID":"ses_1","action":"bash","resources":[]}}""",
                id = null,
            ),
        )
        assertEquals("per_1", viewModel.permissionRequest.value?.id)

        viewModel.applyEvent(ServerSentEvent("permission.replied", """{"data":{"requestID":"per_1"}}""", null))

        assertNull(viewModel.permissionRequest.value)
        assertEquals(TaskState.TOOL_RUNNING, viewModel.taskState.value)
    }

    @Test
    fun stopEndsStreamingWithoutError() {
        val api = BlockingApi()
        viewModel.start(api)
        assertTrue(api.started.await(2, TimeUnit.SECONDS))
        assertTrue(viewModel.streaming.value)

        viewModel.stop()

        assertFalse(viewModel.streaming.value)
        Thread.sleep(100)
        assertNull(viewModel.error.value)
    }

    @Test
    fun textDeltaAppendsToMatchingAssistantMessage() {
        viewModel.applyEvent(ServerSentEvent("session.text.started", """{"data":{"assistantMessageID":"a1"}}""", null))
        viewModel.applyEvent(ServerSentEvent("session.text.delta", """{"data":{"delta":"Hello "}}""", null))
        viewModel.applyEvent(ServerSentEvent("session.text.started", """{"data":{"assistantMessageID":"a2"}}""", null))
        viewModel.applyEvent(ServerSentEvent("session.text.delta", """{"data":{"delta":"World"}}""", null))

        val msgs = viewModel.messages.value
        assertEquals(2, msgs.size)
        assertFalse(msgs[0].isUser)
        assertEquals("a1", msgs[0].id)
        assertEquals("Hello ", msgs[0].text)
        assertFalse(msgs[1].isUser)
        assertEquals("a2", msgs[1].id)
        assertEquals("World", msgs[1].text)
    }

    @Test
    fun historyLoadPreservesOptimisticUserMessage() {
        val gate = CountDownLatch(1)
        val api = FakeApi(
            history = listOf(
                SessionMessage(id = "msg_1", type = "assistant", text = "past answer"),
            ),
            historyGate = gate,
        )

        viewModel.start(api, "ses_1")
        viewModel.addUserMessage("hi")
        gate.countDown()

        await { viewModel.messages.value.any { it.id == "msg_1" } }
        val msgs = viewModel.messages.value
        assertEquals(2, msgs.size)
        assertEquals("hi", msgs[0].text)
        assertTrue(msgs[0].isUser)
        assertEquals("msg_1", msgs[1].id)
        assertEquals("past answer", msgs[1].text)
    }
}
