package dev.pocketdev.ui.git

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.pocketdev.core.git.GitBranch
import dev.pocketdev.core.git.GitRepositoryStatus

@Composable
fun GitRoute(
    modifier: Modifier = Modifier,
    viewModel: GitViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    GitScreen(
        state = state,
        onRefresh = viewModel::refresh,
        onInit = viewModel::init,
        onShowDiff = viewModel::showDiff,
        onCommitMessageChange = viewModel::setCommitMessage,
        onCommitAll = viewModel::commitAll,
        onBranchNameChange = viewModel::setBranchName,
        onCreateBranch = viewModel::createBranch,
        onCheckout = viewModel::checkout,
        onClearFeedback = viewModel::clearFeedback,
        modifier = modifier,
    )
}

@Composable
fun GitScreen(
    state: GitUiState,
    onRefresh: () -> Unit,
    onInit: () -> Unit,
    onShowDiff: (String?) -> Unit,
    onCommitMessageChange: (String) -> Unit,
    onCommitAll: () -> Unit,
    onBranchNameChange: (String) -> Unit,
    onCreateBranch: () -> Unit,
    onCheckout: (String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmCommit by remember { mutableStateOf(false) }
    val busy = state.busyLabel != null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("git_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item {
            Text("Git", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Repository tools operate on the selected project directory.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRefresh, enabled = !busy) { Text("Refresh") }
                OutlinedButton(onClick = onInit, enabled = !busy) { Text("Init repository") }
                OutlinedButton(onClick = { onShowDiff(null) }, enabled = !busy) { Text("Full diff") }
            }
        }
        state.busyLabel?.let { label ->
            item {
                Column {
                    Text(label, style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        state.error?.let { error ->
            item {
                FeedbackText(error, MaterialTheme.colorScheme.error, onClearFeedback)
            }
        }
        state.message?.let { message ->
            item {
                FeedbackText(message, MaterialTheme.colorScheme.primary, onClearFeedback)
            }
        }
        item { RepositorySummary(state.status) }
        item {
            Text("Changed files (${state.status.entries.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.status.entries.isEmpty()) {
            item { Text("No changes reported.", style = MaterialTheme.typography.bodySmall) }
        }
        items(state.status.entries, key = { "${it.code}-${it.path}" }) { entry ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("${entry.code} ${entry.path}", modifier = Modifier.weight(1f))
                TextButton(onClick = { onShowDiff(entry.path) }, enabled = !busy) {
                    Text("Diff")
                }
            }
        }
        item {
            OutlinedTextField(
                value = state.commitMessage,
                onValueChange = onCommitMessageChange,
                label = { Text("Commit message") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && state.status.isRepository,
            )
        }
        item {
            Button(
                onClick = { confirmCommit = true },
                enabled = !busy && state.status.isRepository && state.commitMessage.isNotBlank(),
            ) {
                Text("Commit all changes")
            }
        }
        item {
            Text("Branches", style = MaterialTheme.typography.titleMedium)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.branchName,
                    onValueChange = onBranchNameChange,
                    label = { Text("New branch") },
                    singleLine = true,
                    enabled = !busy && state.status.isRepository,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onCreateBranch,
                    enabled = !busy && state.status.isRepository && state.branchName.isNotBlank(),
                ) {
                    Text("Create")
                }
            }
        }
        items(state.branches, key = { it.name }) { branch ->
            BranchRow(branch = branch, enabled = !busy, onCheckout = onCheckout)
        }
        item {
            Text("Diff", style = MaterialTheme.typography.titleMedium)
        }
        item {
            val diffText = when {
                state.diff.truncated -> "${state.diff.text}\n[diff truncated]"
                state.diff.text.isNotEmpty() -> state.diff.text
                else -> "No diff to display."
            }
            Text(diffText, fontFamily = FontFamily.Monospace)
        }
    }

    if (confirmCommit) {
        AlertDialog(
            onDismissRequest = { confirmCommit = false },
            title = { Text("Commit all changes?") },
            text = { Text("This stages every changed file with git add -A before committing.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmCommit = false
                    onCommitAll()
                }) { Text("Commit") }
            },
            dismissButton = {
                TextButton(onClick = { confirmCommit = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun RepositorySummary(status: GitRepositoryStatus) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Repository", style = MaterialTheme.typography.titleMedium)
            Text(
                if (status.isRepository) "Branch: ${status.branch ?: "detached HEAD"}" else "Not a Git repository",
                style = MaterialTheme.typography.bodyMedium,
            )
            val error = status.error
            if (!error.isNullOrBlank()) {
                Text(error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun BranchRow(
    branch: GitBranch,
    enabled: Boolean,
    onCheckout: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (branch.current) "${branch.name} (current)" else branch.name,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { onCheckout(branch.name) },
            enabled = enabled && !branch.current,
        ) { Text("Checkout") }
    }
}

@Composable
private fun FeedbackText(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    onDismiss: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(text, color = color, modifier = Modifier.weight(1f))
        TextButton(onClick = onDismiss) { Text("Dismiss") }
    }
}
