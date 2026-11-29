package dev.pocketdev.core.git

import dev.pocketdev.core.command.CommandExecutor
import dev.pocketdev.core.command.CommandResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GitClientTest {

    private class RecordingExecutor(
        private vararg val results: CommandResult,
    ) : CommandExecutor {
        val calls = mutableListOf<Pair<File?, List<String>>>()
        private var index = 0

        override fun execute(
            workingDir: File?,
            program: File,
            args: List<String>,
            timeoutMs: Long,
        ): CommandResult {
            calls += workingDir to args
            val result = results[index.coerceAtMost(results.lastIndex)]
            index++
            return result
        }
    }

    private val program = File("/prefix/bin/git")
    private val root = File("/projects/app")

    @Test
    fun statusReportsRepositoryBranchAndEntries() {
        val executor = RecordingExecutor(
            CommandResult(0, "true\n"),
            CommandResult(0, "main\n"),
            CommandResult(0, " M README.md\u0000?? notes.txt\u0000R  new.txt\u0000old.txt\u0000"),
        )

        val result = GitClient(program, executor, root).status()

        assertTrue(result.isRepository)
        assertEquals("main", result.branch)
        assertEquals(listOf("README.md", "notes.txt", "new.txt"), result.entries.map { it.path })
        assertEquals(
            listOf(
                listOf("rev-parse", "--is-inside-work-tree"),
                listOf("rev-parse", "--abbrev-ref", "HEAD"),
                listOf("status", "--porcelain=v1", "-z", "--untracked-files=all"),
            ),
            executor.calls.map { it.second },
        )
        assertTrue(executor.calls.all { it.first == root })
    }

    @Test
    fun statusReportsNonRepositoryWithoutThrowing() {
        val executor = RecordingExecutor(CommandResult(128, "not a git repository"))

        val result = GitClient(program, executor, root).status()

        assertFalse(result.isRepository)
        assertTrue(result.error!!.contains("not a git repository"))
    }

    @Test
    fun commitAllStagesThenCommits() {
        val executor = RecordingExecutor(CommandResult(0, "staged"), CommandResult(0, "committed"))

        val result = GitClient(program, executor, root).commitAll("  m8: add tools  ")

        assertTrue(result.success)
        assertEquals(
            listOf(
                listOf("add", "-A"),
                listOf("commit", "-m", "m8: add tools"),
            ),
            executor.calls.map { it.second },
        )
    }

    @Test
    fun diffTruncatesLargeOutput() {
        val huge = "x".repeat(GitClient.MAX_DIFF_CHARS + 100)
        val executor = RecordingExecutor(CommandResult(0, huge))

        val result = GitClient(program, executor, root).diff()

        assertTrue(result.truncated)
        assertEquals(GitClient.MAX_DIFF_CHARS, result.text.length)
    }

    @Test(expected = IllegalArgumentException::class)
    fun diffRejectsPathTraversal() {
        GitClient(program, RecordingExecutor(CommandResult(0, "")), root).diff("../secret")
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidBranchNameIsRejected() {
        GitClient(program, RecordingExecutor(CommandResult(0, "")), root).createBranch("--upload-pack=x")
    }
}
