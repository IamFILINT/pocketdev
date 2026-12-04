package dev.pocketdev.ui.devserver

import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pocketdev.R
import dev.pocketdev.core.devserver.DevServerSessionSnapshot
import dev.pocketdev.core.devserver.DevServerState
import dev.pocketdev.core.devserver.DevServerUrlValidator

@Composable
fun DevServerRoute(viewModel: DevServerViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DevServerScreen(
        state = state,
        onProgramPathChange = viewModel::setProgramPath,
        onArgsChange = viewModel::setArgs,
        onStart = viewModel::start,
        onStop = viewModel::stopSelected,
        onOpenPreview = viewModel::openPreview,
        onClosePreview = viewModel::closePreview,
        onSelectSession = viewModel::selectSession,
    )
}

@Composable
fun DevServerScreen(
    state: DevServerUiState,
    onProgramPathChange: (String) -> Unit,
    onArgsChange: (String) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenPreview: () -> Unit,
    onClosePreview: () -> Unit,
    onSelectSession: (dev.pocketdev.core.devserver.DevServerSessionId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.devserver_title), style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = state.programPath,
            onValueChange = onProgramPathChange,
            label = { Text(stringResource(R.string.devserver_program_label)) },
            modifier = Modifier.fillMaxWidth().testTag("devserver_program"),
            singleLine = true,
        )
        OutlinedTextField(
            value = state.args,
            onValueChange = onArgsChange,
            label = { Text(stringResource(R.string.devserver_args_label)) },
            modifier = Modifier.fillMaxWidth().testTag("devserver_args"),
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onStart, enabled = !state.busy, modifier = Modifier.testTag("devserver_start")) {
                Text(stringResource(R.string.devserver_start))
            }
            OutlinedButton(onClick = onStop, enabled = state.selectedSessionId != null, modifier = Modifier.testTag("devserver_stop")) {
                Text(stringResource(R.string.devserver_stop))
            }
            OutlinedButton(onClick = onOpenPreview, enabled = state.sessions.any { it.previewUrl != null }, modifier = Modifier.testTag("devserver_preview")) {
                Text(stringResource(R.string.devserver_preview))
            }
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("devserver_error")) }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.sessions, key = { it.id.value }) { session ->
                SessionCard(session = session, selected = session.id == state.selectedSessionId, onSelect = { onSelectSession(session.id) })
            }
        }

        state.previewUrl?.takeIf { DevServerUrlValidator.isValid(it) }?.let { url ->
            Card(modifier = Modifier.fillMaxWidth().testTag("devserver_preview_card")) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(url, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onClosePreview) { Text(stringResource(R.string.devserver_close_preview)) }
                    }
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                        !DevServerUrlValidator.isValid(request.url.toString())
                                }
                                settings.javaScriptEnabled = false
                                settings.domStorageEnabled = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                loadUrl(url)
                            }
                        },
                        update = { webView ->
                            if (webView.url != url) webView.loadUrl(url)
                        },
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionCard(session: DevServerSessionSnapshot, selected: Boolean, onSelect: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().testTag("devserver_session_${session.id.value}").clickable(onClick = onSelect)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(session.programPath, style = MaterialTheme.typography.titleSmall)
            Text(statusText(session.state), color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            session.detectedPort?.let { Text("Port ${it.port}") }
            if (session.outputTail.isNotBlank()) {
                Text(session.outputTail, style = MaterialTheme.typography.bodySmall, maxLines = 4)
            }
        }
    }
}

private fun statusText(state: DevServerState): String = when (state) {
    DevServerState.Stopped -> "Stopped"
    DevServerState.Starting -> "Starting"
    is DevServerState.Listening -> "Listening on ${state.url}"
    is DevServerState.Failed -> "Failed: ${state.message}"
    is DevServerState.Exited -> "Exited: ${state.exitCode}"
}
