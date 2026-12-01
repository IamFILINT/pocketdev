package dev.pocketdev

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.pocketdev.core.devserver.DevServerCommandSpec
import dev.pocketdev.core.devserver.DevServerProjectContext
import dev.pocketdev.core.devserver.DevServerSessionId
import dev.pocketdev.core.devserver.DevServerSessionSnapshot
import dev.pocketdev.core.devserver.DevServerStartResult
import dev.pocketdev.core.devserver.DevServerState
import dev.pocketdev.core.workspace.Project
import dev.pocketdev.runtime.devserver.DevServerSessionController
import dev.pocketdev.ui.devserver.DevServerViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DevServerViewModelTest {

    @Test
    fun startRejectsBlankProgramPath() {
        val app = ApplicationProvider.getApplicationContext<PocketDevApplication>()
        val viewModel = DevServerViewModel(app, FakeDevServerController())

        viewModel.start()

        assertEquals("Program path must not be blank", viewModel.uiState.value.error)
    }

    @Test
    fun openPreviewRejectsMissingLoopbackUrl() {
        val app = ApplicationProvider.getApplicationContext<PocketDevApplication>()
        val controller = FakeDevServerController()
        val viewModel = DevServerViewModel(app, controller)
        controller.emit(
            DevServerSessionSnapshot(
                id = DevServerSessionId("s1"),
                project = DevServerProjectContext("p1", "demo", "/tmp/demo"),
                programPath = "/bin/node",
                state = DevServerState.Failed("no port"),
                outputTail = "",
                detectedPort = null,
                previewUrl = null,
            ),
        )

        viewModel.selectSession(DevServerSessionId("s1"))
        viewModel.openPreview()

        assertEquals("No validated loopback preview URL", viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.previewUrl)
    }

    @Test
    fun startUsesControllerAndTracksSession() {
        val app = ApplicationProvider.getApplicationContext<PocketDevApplication>()
        val controller = FakeDevServerController()
        val viewModel = DevServerViewModel(app, controller)
        viewModel.setProgramPath("/data/usr/bin/node")
        viewModel.setArgs("--host 127.0.0.1")

        viewModel.start()

        assertTrue(controller.started.isNotEmpty())
        assertFalse(viewModel.uiState.value.busy)
    }

    private class FakeDevServerController : DevServerSessionController {
        private val _sessions = MutableStateFlow<List<DevServerSessionSnapshot>>(emptyList())
        override val sessions: StateFlow<List<DevServerSessionSnapshot>> = _sessions
        val started = mutableListOf<DevServerCommandSpec>()

        override fun start(spec: DevServerCommandSpec): DevServerStartResult {
            started += spec
            val id = DevServerSessionId("started-${started.size}")
            emit(
                DevServerSessionSnapshot(
                    id = id,
                    project = spec.project,
                    programPath = spec.programPath,
                    state = DevServerState.Starting,
                    outputTail = "",
                    detectedPort = null,
                    previewUrl = null,
                ),
            )
            return DevServerStartResult.Started(id)
        }

        override fun stop(id: DevServerSessionId) {}

        override fun stopAll() {}

        fun emit(snapshot: DevServerSessionSnapshot) {
            _sessions.value = listOf(snapshot)
        }
    }
}
