package dev.pocketdev.ui.agent

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.pocketdev.core.agent.AgentState
import dev.pocketdev.core.agent.OpenCodeServerConnection
import dev.pocketdev.core.agent.OpenCodeSession
import dev.pocketdev.core.agent.PermissionDecision
import dev.pocketdev.core.agent.PermissionRequest
import dev.pocketdev.core.ai.TaskState
import dev.pocketdev.runtime.OpenCodeServerState
import org.junit.Rule
import org.junit.Test

class AgentScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyStateRenders() {
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithText("Start a conversation").assertIsDisplayed()
        composeRule.onNodeWithText("Send a prompt to begin").assertIsDisplayed()
        composeRule.onNodeWithText("Message OpenCode…").assertIsDisplayed()
    }

    @Test
    fun drawerMenuOpensSessionDrawer() {
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = listOf(
                    OpenCodeSession("s1", "Session One", null),
                    OpenCodeSession("s2", "Session Two", null),
                ),
                activeSessionId = "s1",
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithContentDescription("Open sessions").performClick()
        composeRule.onNodeWithText("Sessions").assertIsDisplayed()
        composeRule.onNodeWithText("New session").assertIsDisplayed()
        composeRule.onNodeWithText("Session One").assertIsDisplayed()
        composeRule.onNodeWithText("Session Two").assertIsDisplayed()
    }

    @Test
    fun drawerNewSessionButtonInvokesCallback() {
        var invoked = false
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = { invoked = true },
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithContentDescription("Open sessions").performClick()
        composeRule.onNodeWithText("New session").performClick()
        composeRule.waitForIdle()
        assert(invoked)
    }

    @Test
    fun drawerSelectSessionInvokesCallback() {
        var selectedId: String? = null
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = listOf(
                    OpenCodeSession("s1", "Session One", null),
                    OpenCodeSession("s2", "Session Two", null),
                ),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = { selectedId = it },
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithContentDescription("Open sessions").performClick()
        composeRule.onNodeWithText("Session Two").performClick()
        composeRule.waitForIdle()
        assert(selectedId == "s2")
    }

    @Test
    fun messageBubblesRenderText() {
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = listOf(
                    ChatMessage("u1", "Hello", isUser = true),
                    ChatMessage("a1", "Hi there!", isUser = false),
                ),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithText("Hello").assertIsDisplayed()
        composeRule.onNodeWithText("Hi there!").assertIsDisplayed()
    }

    @Test
    fun streamingBubbleShowsTypingIndicator() {
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.RUNNING,
                streaming = true,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithText("typing…").assertIsDisplayed()
    }

    @Test
    fun composerSendsPrompt() {
        var sentPrompt: String? = null
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = { sentPrompt = it },
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithText("Message OpenCode…").performTextInput("Fix the bug")
        composeRule.onNodeWithContentDescription("Send").performClick()
        composeRule.waitForIdle()
        assert(sentPrompt == "Fix the bug")
    }

    @Test
    fun serverStoppedBannerShowsStartButton() {
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Stopped,
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithText("Server stopped").assertIsDisplayed()
        composeRule.onNodeWithText("Start server").assertIsDisplayed()
    }

    @Test
    fun serverFailedBannerShowsError() {
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Failed("Connection refused"),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithText("Server failed: Connection refused").assertIsDisplayed()
        composeRule.onNodeWithText("Start server").assertIsDisplayed()
    }

    @Test
    fun permissionCardRendersAndForwardsDecision() {
        var decision: PermissionDecision? = null
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.WAITING_FOR_PERMISSION,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = PermissionRequest(
                    id = "perm1",
                    sessionId = "s1",
                    action = "write",
                    resources = listOf("src/main.kt"),
                    message = "Write to file?",
                ),
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = { decision = it },
            )
        }

        composeRule.onNodeWithText("Permission request").assertIsDisplayed()
        composeRule.onNodeWithText("Action: write").assertIsDisplayed()
        composeRule.onNodeWithText("Resources: src/main.kt").assertIsDisplayed()
        composeRule.onNodeWithText("Message: Write to file?").assertIsDisplayed()
        composeRule.onNodeWithText("Allow once").performClick()
        composeRule.waitForIdle()
        assert(decision == PermissionDecision.ONCE)
    }

    @Test
    fun actionErrorToastRenders() {
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = "Network timeout",
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithText("Error: Network timeout").assertIsDisplayed()
    }

    @Test
    fun agentNotInstalledShowsInstallAction() {
        var installInvoked = false
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.NotInstalled,
                serverState = OpenCodeServerState.Stopped,
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = null,
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = { installInvoked = true },
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithContentDescription("Install agent").performClick()
        composeRule.waitForIdle()
        assert(installInvoked)
    }

    @Test
    fun sessionTitleInTopBar() {
        composeRule.setContent {
            AgentScreen(
                agentState = AgentState.Ready("v2.3.2"),
                serverState = OpenCodeServerState.Listening(
                    OpenCodeServerConnection("http://127.0.0.1:4096", 4096, "opencode", "secret"),
                ),
                taskState = TaskState.IDLE,
                streaming = false,
                streamError = null,
                messages = emptyList(),
                sessionTitle = "My Custom Session",
                permissionRequest = null,
                actionError = null,
                sending = false,
                busy = false,
                sessions = emptyList(),
                activeSessionId = null,
                onInstall = {},
                onStartServer = {},
                onStopServer = {},
                onNewSession = {},
                onSelectSession = {},
                onSendPrompt = {},
                onPermissionDecision = {},
            )
        }

        composeRule.onNodeWithText("My Custom Session").assertIsDisplayed()
    }
}
