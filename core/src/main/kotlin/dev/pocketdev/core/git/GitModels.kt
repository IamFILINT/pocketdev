package dev.pocketdev.core.git

data class GitStatusEntry(
    val code: String,
    val path: String,
) {
    val untracked: Boolean get() = code == "??"
}

data class GitBranch(
    val name: String,
    val current: Boolean,
)

data class GitDiff(
    val text: String,
    val truncated: Boolean,
)

data class GitRepositoryStatus(
    val isRepository: Boolean,
    val branch: String?,
    val entries: List<GitStatusEntry>,
    val error: String?,
)

data class GitActionResult(
    val success: Boolean,
    val message: String,
)

interface GitOperations {
    fun status(): GitRepositoryStatus

    fun branches(): List<GitBranch>

    fun diff(relativePath: String? = null): GitDiff

    fun init(): GitActionResult

    fun createBranch(name: String): GitActionResult

    fun checkout(name: String): GitActionResult

    fun commitAll(message: String): GitActionResult
}
