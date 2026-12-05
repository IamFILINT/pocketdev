package dev.pocketdev.ui.packages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pocketdev.PocketDevApplication
import dev.pocketdev.core.packages.ManagedPackage
import dev.pocketdev.core.packages.PackageActionResult
import dev.pocketdev.core.packages.PackageOperations
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PackageUiState(
    val query: String = "",
    val results: List<ManagedPackage> = emptyList(),
    val installed: List<ManagedPackage> = emptyList(),
    val busyLabel: String? = null,
    val message: String? = null,
    val error: String? = null,
)

class PackageViewModel @JvmOverloads constructor(
    application: Application,
    private val operations: PackageOperations = (application as PocketDevApplication).container.packageClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
) : AndroidViewModel(application) {

    private val diagnostics = (application as PocketDevApplication).container.diagnostics

    private val _uiState = MutableStateFlow(PackageUiState())
    val uiState: StateFlow<PackageUiState> = _uiState.asStateFlow()

    private var generation = 0

    fun setQuery(value: String) {
        _uiState.update { it.copy(query = value) }
    }

    fun search() = launch("Searching packages") {
        val query = _uiState.value.query.trim()
        require(query.isNotEmpty()) { "Enter a package name" }
        Outcome(results = operations.search(query))
    }

    fun refreshInstalled() = launch("Reading installed packages") {
        Outcome(installed = operations.installed())
    }

    fun refreshIndex() = launch("Updating package index") {
        operations.refreshIndex().requireSuccess()
        Outcome(message = "Package index updated")
    }

    fun install(name: String) = launch("Installing $name") {
        diagnostics.log("packages", "install_requested name=$name")
        operations.install(name).requireSuccess()
        diagnostics.log("packages", "install_success name=$name")
        Outcome(
            installed = operations.installed(),
            message = "Installed $name",
        )
    }

    fun remove(name: String) = launch("Removing $name") {
        diagnostics.log("packages", "remove_requested name=$name")
        operations.remove(name).requireSuccess()
        diagnostics.log("packages", "remove_success name=$name")
        Outcome(
            installed = operations.installed(),
            message = "Removed $name",
        )
    }

    fun clearFeedback() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    private fun launch(label: String, block: suspend () -> Outcome) {
        val token = ++generation
        viewModelScope.launch(mainDispatcher) {
            _uiState.update { it.copy(busyLabel = label, message = null, error = null) }
            try {
                val outcome = withContext(ioDispatcher) { block() }
                if (token == generation) {
                    _uiState.update { current ->
                        current.copy(
                            results = outcome.results ?: current.results,
                            installed = outcome.installed ?: current.installed,
                            message = outcome.message,
                            error = null,
                            busyLabel = null,
                        )
                    }
                }
            } catch (t: Exception) {
                if (token == generation) {
                    _uiState.update {
                        it.copy(busyLabel = null, message = null, error = t.message ?: "Operation failed")
                    }
                }
            }
        }
    }

    private data class Outcome(
        val results: List<ManagedPackage>? = null,
        val installed: List<ManagedPackage>? = null,
        val message: String? = null,
    )
}

private fun PackageActionResult.requireSuccess() {
    if (!success) throw IllegalStateException(message)
}
