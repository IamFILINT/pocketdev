package dev.pocketdev.core.git

import dev.pocketdev.core.command.CommandExecutor
import dev.pocketdev.core.workspace.PathSafety
import java.io.File

class GitClient(
    private val gitProgram: File,
    private val executor: CommandExecutor,
    val workingDir: File,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
) : GitOperations {
    override fun status(): GitRepositoryStatus {
        val probe = run("rev-parse", "--is-inside-work-tree")
        if (!probe.succeeded) {
            return GitRepositoryStatus(false, null, emptyList(), probe.tail())
        }
        val current = run("rev-parse", "--abbrev-ref", "HEAD")
        val branch = current.stdout.trim().takeIf { it.isNotEmpty() && it != "HEAD" }
        val status = run("status", "--porcelain=v1", "-z", "--untracked-files=all")
        if (!status.succeeded) {
            return GitRepositoryStatus(true, branch, emptyList(), status.tail())
        }
        return GitRepositoryStatus(true, branch, GitStatusParser.parse(status.stdout), null)
    }

    override fun branches(): List<GitBranch> {
        val current = run("rev-parse", "--abbrev-ref", "HEAD")
            .stdout.trim()
            .takeIf { it.isNotEmpty() && it != "HEAD" }
        val result = run("branch", "--format=%(refname:short)")
        require(result.succeeded) { "Git branch listing failed: ${result.tail()}" }
        return GitStatusParser.parseBranches(result.stdout, current)
    }

    override fun diff(relativePath: String?): GitDiff {
        val args = mutableListOf("diff", "--no-ext-diff", "--unified=3")
        val safePath = relativePath?.trim()?.takeIf { it.isNotEmpty() }
        if (safePath != null) {
            require(PathSafety.isSafeRelativePath(safePath)) { "Invalid path: $safePath" }
            args += listOf("--", safePath)
        }
        val result = run(*args.toTypedArray())
        require(result.succeeded) { "Git diff failed: ${result.tail()}" }
        val text = result.stdout
        return GitDiff(
            text = text.take(MAX_DIFF_CHARS),
            truncated = text.length > MAX_DIFF_CHARS,
        )
    }

    fun diff(): GitDiff = diff(null)

    override fun init(): GitActionResult = action("init")

    override fun createBranch(name: String): GitActionResult = action("branch", GitRefs.validate(name))

    override fun checkout(name: String): GitActionResult = action("checkout", GitRefs.validate(name))

    override fun commitAll(message: String): GitActionResult {
        val validated = GitCommitMessages.validate(message)
        val add = run("add", "-A")
        if (!add.succeeded) {
            return GitActionResult(false, add.tail())
        }
        return action("commit", "-m", validated)
    }

    private fun action(vararg args: String): GitActionResult {
        val result = run(*args)
        return GitActionResult(
            success = result.succeeded,
            message = if (result.succeeded) {
                result.output.ifEmpty { "Command completed" }
            } else {
                result.tail()
            },
        )
    }

    private fun run(vararg args: String) =
        executor.execute(workingDir, gitProgram, args.toList(), timeoutMs)

    companion object {
        const val DEFAULT_TIMEOUT_MS = 300_000L
        const val MAX_DIFF_CHARS = 20_000
    }
}
