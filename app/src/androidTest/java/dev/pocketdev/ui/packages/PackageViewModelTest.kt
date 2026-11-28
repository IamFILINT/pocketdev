package dev.pocketdev.ui.packages

import android.app.Application
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.pocketdev.core.packages.ManagedPackage
import dev.pocketdev.core.packages.PackageActionResult
import dev.pocketdev.core.packages.PackageOperations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PackageViewModelTest {

    private class FakePackages : PackageOperations {
        val searches = mutableListOf<String>()
        val installedNames = mutableListOf("bash")
        val installs = mutableListOf<String>()
        val removes = mutableListOf<String>()
        var updates = 0

        override fun search(query: String): List<ManagedPackage> {
            searches += query
            return listOf(
                ManagedPackage(query, "1.0", "test package", installed = false),
            )
        }

        override fun installed(): List<ManagedPackage> =
            installedNames.map { ManagedPackage(it, "1.0", "", installed = true) }

        override fun refreshIndex(): PackageActionResult {
            updates++
            return PackageActionResult(true, "ok")
        }

        override fun install(name: String): PackageActionResult {
            installs += name
            installedNames += name
            return PackageActionResult(true, "ok")
        }

        override fun remove(name: String): PackageActionResult {
            removes += name
            installedNames -= name
            return PackageActionResult(true, "ok")
        }
    }

    private fun viewModel(operations: FakePackages): PackageViewModel {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        return PackageViewModel(app, operations, Dispatchers.IO, Dispatchers.Main)
    }

    @Test
    fun searchUpdatesResults() {
        val operations = FakePackages()
        val viewModel = viewModel(operations)

        viewModel.setQuery("  git  ")
        viewModel.search()

        await(viewModel.uiState) { it.results.isNotEmpty() && it.busyLabel == null }
        assertEquals(listOf("git"), operations.searches)
        assertEquals("git", viewModel.uiState.value.results.single().name)
    }

    @Test
    fun installRefreshesInventoryAndReportsSuccess() {
        val operations = FakePackages()
        val viewModel = viewModel(operations)

        viewModel.install("git")

        await(viewModel.uiState) { it.message == "Installed git" && it.busyLabel == null }
        assertEquals(listOf("git"), operations.installs)
        assertTrue(viewModel.uiState.value.installed.any { it.name == "git" })
    }

    @Test
    fun blankSearchSetsValidationError() {
        val viewModel = viewModel(FakePackages())

        viewModel.search()

        await(viewModel.uiState) { it.error != null }
        assertNotNull(viewModel.uiState.value.error)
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
