package dev.pocketdev.ui.git

import android.app.Application
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.pocketdev.core.git.GitActionResult
import dev.pocketdev.core.git.GitBranch
import dev.pocketdev.core.git.GitDiff
import dev.pocketdev.core.git.GitOperations
import dev.pocketdev.core.git.GitRepositoryStatus
import dev.pocketdev.core.git.GitStatusEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GitViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeGit : GitOperations {
        var repository = true
        var branch = "main"
        val commits = mutableListOf<String>()
        val branches = mutableListOf<String>()
        val checkouts = mutableListOf<String>()

        override fun status(): GitRepositoryStatus = GitRepositoryStatus(
            isRepository = repository,
            branch = branch,
            entries = if (repository) listOf(GitStatusEntry(" M", "README.md")) else emptyList(),
            error = null,
        )

        override fun branches(): List<GitBranch> =
            listOf(GitBranch(branch, true), GitBranch("feature/m8", false))

        override fun diff(relativePath: String?): GitDiff =
            GitDiff("diff --git a/README.md b/README.md", false)

        override fun init(): GitActionResult {
            repository = true
            return GitActionResult(true, "ok")
        }

        override fun createBranch(name: String): GitActionResult {
            branches += name
            return GitActionResult(true, "ok")
        }

        override fun checkout(name: String): GitActionResult {
            checkouts += name
            branch = name
            return GitActionResult(true, "ok")
        }

        override fun commitAll(message: String): GitActionResult {
            commits += message
            return GitActionResult(true, "ok")
        }
    }

    private fun viewModel(operations: FakeGit): GitViewModel {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        return GitViewModel(app, { operations }, Dispatchers.IO, Dispatchers.Main)
    }

    @Test
    fun initialRefreshLoadsRepositoryStatus() {
        val viewModel = viewModel(FakeGit())

        await(viewModel.uiState) { it.status.isRepository && it.busyLabel == null }
        assertEquals("main", viewModel.uiState.value.status.branch)
        assertEquals(2, viewModel.uiState.value.branches.size)
    }

    @Test
    fun showDiffLoadsDiffText() {
        val viewModel = viewModel(FakeGit())
        await(viewModel.uiState) { it.status.isRepository && it.busyLabel == null }

        viewModel.showDiff("README.md")

        await(viewModel.uiState) { it.diff.text.contains("README.md") && it.busyLabel == null }
    }

    @Test
    fun commitAllUsesEnteredMessageAndClearsIt() {
        val operations = FakeGit()
        val viewModel = viewModel(operations)
        await(viewModel.uiState) { it.status.isRepository && it.busyLabel == null }

        viewModel.setCommitMessage("  m8: add tools  ")
        viewModel.commitAll()

        await(viewModel.uiState) { it.message == "Changes committed" && it.busyLabel == null }
        assertEquals(listOf("m8: add tools"), operations.commits)
        assertEquals("", viewModel.uiState.value.commitMessage)
    }

    @Test
    fun commitConfirmationExplainsThatAllChangesAreStaged() {
        var commitRequested = false
        composeRule.setContent {
            GitScreen(
                state = GitUiState(
                    status = GitRepositoryStatus(true, "main", emptyList(), null),
                    commitMessage = "m8: add tools",
                ),
                onRefresh = {},
                onInit = {},
                onShowDiff = {},
                onCommitMessageChange = {},
                onCommitAll = { commitRequested = true },
                onBranchNameChange = {},
                onCreateBranch = {},
                onCheckout = {},
                onClearFeedback = {},
            )
        }

        composeRule.onNodeWithText("Commit all changes").performClick()
        composeRule
            .onNodeWithText("This stages every changed file with git add -A before committing.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Commit").performClick()
        assertTrue(commitRequested)
    }

    @Test
    fun checkoutUpdatesCurrentBranch() {
        val operations = FakeGit()
        val viewModel = viewModel(operations)
        await(viewModel.uiState) { it.status.isRepository && it.busyLabel == null }

        viewModel.checkout("feature/m8")

        await(viewModel.uiState) { it.status.branch == "feature/m8" && it.busyLabel == null }
        assertEquals(listOf("feature/m8"), operations.checkouts)
        assertTrue(viewModel.uiState.value.branches.first { it.name == "feature/m8" }.current)
    }

    private fun <T> await(flow: StateFlow<T>, predicate: (T) -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (predicate(flow.value)) return
            Thread.sleep(25)
        }
        fail("Timed out waiting for expected state")
    }
}
