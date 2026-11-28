package dev.pocketdev.ui.packages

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.pocketdev.core.packages.ManagedPackage

@Composable
fun PackageRoute(
    modifier: Modifier = Modifier,
    viewModel: PackageViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PackageScreen(
        state = state,
        onQueryChange = viewModel::setQuery,
        onSearch = viewModel::search,
        onRefreshInstalled = viewModel::refreshInstalled,
        onRefreshIndex = viewModel::refreshIndex,
        onInstall = viewModel::install,
        onRemove = viewModel::remove,
        onClearFeedback = viewModel::clearFeedback,
        modifier = modifier,
    )
}

@Composable
fun PackageScreen(
    state: PackageUiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onRefreshInstalled: () -> Unit,
    onRefreshIndex: () -> Unit,
    onInstall: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingRemove by remember { mutableStateOf<String?>(null) }
    val busy = state.busyLabel != null
    val installedNames = state.installed.map { it.name }.toSet()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("packages_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
    ) {
        item {
            Text("Package manager", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Search, install, and remove Termux packages inside the app runtime.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                label = { Text("Search packages") },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSearch, enabled = !busy) { Text("Search") }
                OutlinedButton(onClick = onRefreshInstalled, enabled = !busy) { Text("Installed") }
                OutlinedButton(onClick = onRefreshIndex, enabled = !busy) { Text("Update index") }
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
                FeedbackText(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    onDismiss = onClearFeedback,
                )
            }
        }
        state.message?.let { message ->
            item {
                FeedbackText(
                    text = message,
                    color = MaterialTheme.colorScheme.primary,
                    onDismiss = onClearFeedback,
                )
            }
        }
        item {
            Text("Installed (${state.installed.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.installed.isEmpty()) {
            item { Text("No installed packages reported.", style = MaterialTheme.typography.bodySmall) }
        }
        items(state.installed, key = { it.name }) { pkg ->
            PackageRow(
                pkg = pkg,
                actionLabel = "Remove",
                enabled = !busy,
                onAction = { pendingRemove = pkg.name },
            )
        }
        item {
            Text("Search results (${state.results.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.results.isEmpty()) {
            item { Text("Run a search to see available packages.", style = MaterialTheme.typography.bodySmall) }
        }
        items(state.results, key = { it.name }) { pkg ->
            val isInstalled = pkg.name in installedNames
            PackageRow(
                pkg = pkg,
                actionLabel = if (isInstalled) "Remove" else "Install",
                enabled = !busy,
                onAction = {
                    if (isInstalled) pendingRemove = pkg.name else onInstall(pkg.name)
                },
            )
        }
    }

    pendingRemove?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text("Remove $name?") },
            text = { Text("This runs a non-interactive pkg remove in the app runtime.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemove = null
                    onRemove(name)
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PackageRow(
    pkg: ManagedPackage,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(pkg.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOf(pkg.version, pkg.description).filter { it.isNotEmpty() }.joinToString(" — "),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        OutlinedButton(onClick = onAction, enabled = enabled) { Text(actionLabel) }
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
