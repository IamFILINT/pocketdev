package dev.pocketdev.ui.agent

import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import dev.pocketdev.R
import dev.pocketdev.core.agent.AgentState
import dev.pocketdev.core.agent.OpenCodeSession
import dev.pocketdev.core.agent.PermissionDecision
import dev.pocketdev.core.agent.PermissionRequest
import dev.pocketdev.core.ai.TaskState
import dev.pocketdev.runtime.OpenCodeServerState

@Composable
fun AgentRoute(viewModel: AgentWorkspaceViewModel) {
    val agentState by viewModel.agentState.collectAsStateWithLifecycle()
    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val taskState by viewModel.taskState.collectAsStateWithLifecycle()
    val streaming by viewModel.streaming.collectAsStateWithLifecycle()
    val streamError by viewModel.streamError.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val sessionTitle by viewModel.sessionTitle.collectAsStateWithLifecycle()
    val permissionRequest by viewModel.permissionRequest.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val sending by viewModel.sending.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()

    AgentScreen(
        agentState = agentState,
        serverState = serverState,
        taskState = taskState,
        streaming = streaming,
        streamError = streamError,
        messages = messages,
        sessionTitle = sessionTitle,
        permissionRequest = permissionRequest,
        actionError = actionError,
        sending = sending,
        busy = busy,
        sessions = sessions,
        activeSessionId = activeSessionId,
        onInstall = viewModel::installAgent,
        onStartServer = viewModel::startServer,
        onStopServer = viewModel::stopServer,
        onNewSession = viewModel::createSession,
        onSelectSession = viewModel::selectSession,
        onSendPrompt = viewModel::sendPrompt,
        onPermissionDecision = viewModel::respondToPermission,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentScreen(
    agentState: AgentState,
    serverState: OpenCodeServerState,
    taskState: TaskState,
    streaming: Boolean,
    streamError: String?,
    messages: List<ChatMessage>,
    sessionTitle: String?,
    permissionRequest: PermissionRequest?,
    actionError: String?,
    sending: Boolean,
    busy: Boolean,
    sessions: List<OpenCodeSession>,
    activeSessionId: String?,
    onInstall: () -> Unit,
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onNewSession: () -> Unit,
    onSelectSession: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onPermissionDecision: (PermissionDecision) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val serverReady = serverState is OpenCodeServerState.Listening
    val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // Auto-scroll to bottom when new messages arrive
    LaunchedEffect(messages.size, streaming) {
        val lastIndex = messages.lastIndex
        if (lastIndex >= 0) listState.animateScrollToItem(lastIndex)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.agent_sessions_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Button(
                        onClick = {
                            onNewSession()
                            scope.launch { drawerState.close() }
                        },
                        enabled = serverReady && !sending,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.widthIn(min = 8.dp))
                        Text(stringResource(R.string.agent_chat_new_session))
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    items(sessions) { session ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    onSelectSession(session.id)
                                    scope.launch { drawerState.close() }
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = if (session.id == activeSessionId)
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = session.title ?: session.id,
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (session.id == activeSessionId)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else
                                    MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            // Top App Bar
            TopAppBar(
                modifier = Modifier.fillMaxWidth(),
                title = {
                    Text(
                        text = sessionTitle ?: stringResource(R.string.agent_chat_title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.agent_chat_drawer_open))
                    }
                },
                actions = {
                    when (agentState) {
                        is AgentState.NotInstalled -> {
                            IconButton(onClick = onInstall, enabled = !busy) {
                                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.dashboard_agent_install))
                            }
                        }
                        else -> {
                            IconButton(onClick = onStartServer, enabled = !busy && agentState is AgentState.Ready) {
                                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.agent_server_start))
                            }
                            IconButton(onClick = onStopServer, enabled = !busy) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.agent_server_stop))
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )

        // Server status banner when not listening
        if (serverState !is OpenCodeServerState.Listening) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = serverStatusText(serverState),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (serverState is OpenCodeServerState.Stopped ||
                        serverState is OpenCodeServerState.Failed ||
                        serverState is OpenCodeServerState.Exited
                    ) {
                        Button(
                            onClick = onStartServer,
                            enabled = !busy && agentState is AgentState.Ready,
                        ) {
                            Text(stringResource(R.string.agent_server_start))
                        }
                    }
                }
            }
        }

        // Message list
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .padding(bottom = 8.dp),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        ) {
            items(messages) { msg ->
                MessageBubble(
                    text = msg.text,
                    isUser = msg.isUser,
                    streaming = !msg.isUser && streaming && msg.id == messages.lastOrNull()?.id,
                )
            }
            if (messages.isEmpty() && serverReady && !busy) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Spacer(modifier = Modifier.height(48.dp))
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.agent_chat_empty),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.agent_chat_empty_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
            // Streaming indicator as a fake bubble
            if (streaming && messages.isEmpty()) {
                item {
                    MessageBubble(
                        text = stringResource(R.string.agent_chat_streaming),
                        isUser = false,
                        streaming = true,
                    )
                }
            }
        }

        // Permission request inline
        permissionRequest?.let { request ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.agent_permission_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = stringResource(R.string.agent_permission_action, request.action),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                        )
                    }
                    Text(
                        text = stringResource(R.string.agent_permission_resources, request.resources.joinToString(", ")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                    )
                    request.message?.let {
                        Text(
                            text = stringResource(R.string.agent_permission_message, it),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Button(
                            onClick = { onPermissionDecision(PermissionDecision.ONCE) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Text(stringResource(R.string.agent_permission_allow_once))
                        }
                        OutlinedButton(onClick = { onPermissionDecision(PermissionDecision.ALWAYS) }) {
                            Text(stringResource(R.string.agent_permission_allow_always))
                        }
                        OutlinedButton(onClick = { onPermissionDecision(PermissionDecision.REJECT) }) {
                            Text(stringResource(R.string.agent_permission_reject))
                        }
                    }
                }
            }
        }

        // Action error toast
        actionError?.let {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Text(
                    text = stringResource(R.string.agent_action_error, it),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        // Composer
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(stringResource(R.string.agent_chat_composer_hint)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 4.dp, bottom = 4.dp),
                    enabled = serverReady && !sending,
                    singleLine = false,
                    maxLines = 6,
                )
                IconButton(
                    onClick = {
                        if (serverReady && !sending && draft.isNotBlank()) {
                            onSendPrompt(draft)
                            draft = ""
                        }
                    },
                    enabled = serverReady && !sending && draft.isNotBlank(),
                ) {
                    Icon(
                        Icons.Default.Send,
                        contentDescription = stringResource(R.string.agent_chat_send),
                        tint = if (serverReady && !sending && draft.isNotBlank())
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    )
                }
            }
        }
    }
}
}

@Composable
fun MessageBubble(
    text: String,
    isUser: Boolean,
    streaming: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bubbleColor = if (isUser)
        MaterialTheme.colorScheme.primaryContainer
    else
        MaterialTheme.colorScheme.surfaceContainerHighest

    val textColor = if (isUser)
        MaterialTheme.colorScheme.onPrimaryContainer
    else
        MaterialTheme.colorScheme.onSurface

    Row(
        modifier = modifier,
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = bubbleColor,
            modifier = Modifier
                .padding(vertical = 4.dp)
                .widthIn(min = 0.dp, max = 280.dp)
                .wrapContentWidth(Alignment.End),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                modifier = Modifier.padding(16.dp, 12.dp),
                textAlign = TextAlign.Start,
            )
        }
        if (!isUser && streaming) {
            StreamingCursor(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .align(Alignment.CenterVertically),
            )
        }
    }
}

@Composable
fun StreamingCursor(modifier: Modifier = Modifier) {
    val animated = rememberInfiniteTransition(label = "cursor")
    val alpha by animated.animateFloat(0f, 1f, infiniteRepeatable(
        animation = tween(600, delayMillis = 0),
        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
    ))
    Text(
        text = "|",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary.copy(alpha = alpha),
        modifier = modifier,
    )
}

@Composable
private fun serverStatusText(state: OpenCodeServerState): String = when (state) {
    OpenCodeServerState.Stopped -> stringResource(R.string.agent_chat_server_stopped)
    OpenCodeServerState.Starting -> stringResource(R.string.agent_chat_server_starting)
    is OpenCodeServerState.Listening ->
        stringResource(R.string.agent_chat_server_listening, state.connection.baseUrl)
    is OpenCodeServerState.Failed -> stringResource(R.string.agent_chat_server_failed, state.message)
    is OpenCodeServerState.Exited -> stringResource(R.string.agent_chat_server_failed, "exited ${state.exitCode}")
}