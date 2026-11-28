package dev.pocketdev.ui.git

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pocketdev.PocketDevApplication
import dev.pocketdev.core.git.GitActionResult
import dev.pocketdev.core.git.GitBranch
import dev.pocketdev.core.git.GitDiff
import dev.pocketdev.core.git.GitOperations
import dev.pocketdev.core.git.GitRepositoryStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GitUiState(
    val status: GitRepositoryStatus = GitRepositoryStatus(false, null, emptyList(), null),
    val branches: List<GitBranch> = emptyList(),
    val diff: GitDiff = GitDiff("", false),
    val commitMessage: String = "",
    val branchName: String = "",
    val busyLabel: String? = null,
    val message: String? = null,
    val error: String? = null,
)

class GitViewModel @JvmOverloads constructor(
    application: Application,
    private val operationsFactory: () -> GitOperations = {
        (application as PocketDevApplication).container.gitClient()
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(GitUiState())
    val uiState: StateFlow<GitUiState> = _uiState.asStateFlow()

    private var generation = 0

    init {
        refresh()
    }

    fun setCommitMessage(value: String) {
        _uiState.update { it.copy(commitMessage = value) }
    }

    fun setBranchName(value: String) {
        _uiState.update { it.copy(branchName = value) }
    }

    fun refresh() = launch("Reading repository") {
        val status = operations().status()
        val branches = if (status.isRepository) operations().branches() else emptyList()
        Outcome(status = status, branches = branches)
    }

    fun showDiff(relativePath: String? = null) = launch("Reading diff") {
        Outcome(diff = operations().diff(relativePath))
    }

    fun init() = launch("Initializing repository") {
        operations().init().requireSuccess()
        val status = operations().status()
        Outcome(
            status = status,
            branches = if (status.isRepository) operations().branches() else emptyList(),
            message = "Repository initialized",
        )
    }

    fun commitAll() = launch("Committing changes") {
        val message = _uiState.value.commitMessage.trim()
        require(message.isNotEmpty()) { "Enter a commit message" }
        operations().commitAll(message).requireSuccess()
        val status = operations().status()
        Outcome(
            status = status,
            branches = if (status.isRepository) operations().branches() else emptyList(),
            diff = GitDiff("", false),
            commitMessage = "",
            message = "Changes committed",
        )
    }

    fun createBranch() = launch("Creating branch") {
        val name = _uiState.value.branchName.trim()
        require(name.isNotEmpty()) { "Enter a branch name" }
        operations().createBranch(name).requireSuccess()
        val branches = operations().branches()
        Outcome(branches = branches, branchName = "", message = "Created $name")
    }

    fun checkout(name: String) = launch("Switching branch") {
        operations().checkout(name).requireSuccess()
        val status = operations().status()
        Outcome(
            status = status,
            branches = operations().branches(),
            diff = GitDiff("", false),
            message = "Switched to $name",
        )
    }

    fun clearFeedback() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    private fun operations(): GitOperations = operationsFactory()

    private fun launch(label: String, block: suspend () -> Outcome) {
        val token = ++generation
        viewModelScope.launch(mainDispatcher) {
            _uiState.update { it.copy(busyLabel = label, message = null, error = null) }
            try {
                val outcome = withContext(ioDispatcher) { block() }
                if (token == generation) {
                    _uiState.update { current ->
                        current.copy(
                            status = outcome.status ?: current.status,
                            branches = outcome.branches ?: current.branches,
                            diff = outcome.diff ?: current.diff,
                            commitMessage = outcome.commitMessage ?: current.commitMessage,
                            branchName = outcome.branchName ?: current.branchName,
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
        val status: GitRepositoryStatus? = null,
        val branches: List<GitBranch>? = null,
        val diff: GitDiff? = null,
        val commitMessage: String? = null,
        val branchName: String? = null,
        val message: String? = null,
    )
}

private fun GitActionResult.requireSuccess() {
    if (!success) throw IllegalStateException(message)
}
