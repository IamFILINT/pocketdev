package dev.pocketdev

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.pocketdev.core.devserver.DevServerCommandSpec
import dev.pocketdev.core.devserver.DevServerProjectContext
import dev.pocketdev.core.devserver.DevServerSessionSnapshot
import dev.pocketdev.core.devserver.DevServerStartResult
import dev.pocketdev.core.devserver.DevServerState
import dev.pocketdev.core.devserver.DevServerUrlValidator
import dev.pocketdev.runtime.devserver.DevServerSessionController
import dev.pocketdev.ui.devserver.DevServerRoute
import dev.pocketdev.ui.devserver.DevServerViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class DevServerLoopbackIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loopbackServerIsDetectedPreviewedAndStopped() {
        val fixture = LoopbackFixture().start()
        try {
            val controller = FixtureController(fixture)
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<PocketDevApplication>()
            val viewModel = DevServerViewModel(app, controller)

            composeRule.setContent { DevServerRoute(viewModel = viewModel) }
            composeRule.onNodeWithTag("devserver_program").performTextInput("/data/usr/bin/node")
            composeRule.onNodeWithTag("devserver_start").performClick()

            composeRule.waitUntil(timeoutMillis = 10_000) {
                viewModel.uiState.value.sessions.any { it.state is DevServerState.Listening }
            }

            val session = viewModel.uiState.value.sessions.first()
            val listening = session.state as DevServerState.Listening
            assertEquals(fixture.port, listening.port)
            assertTrue(DevServerUrlValidator.isValid(listening.url))
            assertEquals("http://127.0.0.1:${fixture.port}", listening.url)

            val body = URI(listening.url).toURL().readText()
            assertTrue(body.contains("pocketdev-devserver-ok"))
            assertEquals(1, fixture.requests.get())

            composeRule.onNodeWithTag("devserver_preview").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                viewModel.uiState.value.previewUrl == listening.url
            }
            composeRule.onNodeWithTag("devserver_preview_card").assertIsDisplayed()

            composeRule.onNodeWithTag("devserver_stop").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                viewModel.uiState.value.sessions.first().state is DevServerState.Stopped
            }
        } finally {
            fixture.close()
        }
    }

    @Test
    fun nonLoopbackPreviewUrlIsRejected() {
        val controller = StaticController()
        controller.emit(
            DevServerSessionSnapshot(
                id = dev.pocketdev.core.devserver.DevServerSessionId("s1"),
                project = DevServerProjectContext("p1", "demo", "/tmp/demo"),
                programPath = "/bin/node",
                state = DevServerState.Listening(5173, "http://127.0.0.1:5173"),
                outputTail = "",
                detectedPort = dev.pocketdev.core.devserver.DetectedPort(5173, "http://127.0.0.1:5173"),
                previewUrl = "http://192.168.1.9:5173",
            ),
        )
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<PocketDevApplication>()
        val viewModel = DevServerViewModel(app, controller)
        viewModel.selectSession(dev.pocketdev.core.devserver.DevServerSessionId("s1"))

        viewModel.openPreview()

        assertEquals("No validated loopback preview URL", viewModel.uiState.value.error)
        assertEquals(null, viewModel.uiState.value.previewUrl)
    }

    private class FixtureController(private val fixture: LoopbackFixture) : DevServerSessionController {
        private val _sessions = MutableStateFlow<List<DevServerSessionSnapshot>>(emptyList())
        override val sessions: StateFlow<List<DevServerSessionSnapshot>> = _sessions

        override fun start(spec: DevServerCommandSpec): DevServerStartResult {
            val id = dev.pocketdev.core.devserver.DevServerSessionId("fixture")
            val url = "http://127.0.0.1:${fixture.port}"
            _sessions.value = listOf(
                DevServerSessionSnapshot(
                    id = id,
                    project = spec.project,
                    programPath = spec.programPath,
                    state = DevServerState.Listening(fixture.port, url),
                    outputTail = "  Local:   $url/",
                    detectedPort = dev.pocketdev.core.devserver.DetectedPort(fixture.port, url),
                    previewUrl = url,
                ),
            )
            return DevServerStartResult.Started(id)
        }

        override fun stop(id: dev.pocketdev.core.devserver.DevServerSessionId) {
            _sessions.value = _sessions.value.map {
                if (it.id == id) it.copy(state = DevServerState.Stopped) else it
            }
        }

        override fun stopAll() {
            _sessions.value = _sessions.value.map { it.copy(state = DevServerState.Stopped) }
        }
    }

    private class StaticController : DevServerSessionController {
        private val _sessions = MutableStateFlow<List<DevServerSessionSnapshot>>(emptyList())
        override val sessions: StateFlow<List<DevServerSessionSnapshot>> = _sessions
        override fun start(spec: DevServerCommandSpec): DevServerStartResult = DevServerStartResult.Rejected("unused")
        override fun stop(id: dev.pocketdev.core.devserver.DevServerSessionId) {}
        override fun stopAll() {}
        fun emit(snapshot: DevServerSessionSnapshot) { _sessions.value = listOf(snapshot) }
    }

    private class LoopbackFixture {
        val requests = AtomicInteger(0)
        val port: Int get() = server.localPort
        private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        private val failure = AtomicReference<Throwable>()
        private val served = CountDownLatch(1)
        private lateinit var thread: Thread

        fun start(): LoopbackFixture {
            thread = Thread {
                try {
                    server.accept().use { socket ->
                        socket.soTimeout = 10_000
                        val reader = socket.getInputStream().bufferedReader(StandardCharsets.UTF_8)
                        reader.readLine()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        requests.incrementAndGet()
                        val body = "pocketdev-devserver-ok"
                        val bytes = body.toByteArray(StandardCharsets.UTF_8)
                        socket.getOutputStream().bufferedWriter(StandardCharsets.UTF_8).apply {
                            write("HTTP/1.1 200 OK\r\n")
                            write("Content-Type: text/plain\r\n")
                            write("Content-Length: ${bytes.size}\r\n")
                            write("Connection: close\r\n\r\n")
                            write(body)
                            flush()
                        }
                    }
                } catch (t: Throwable) {
                    failure.set(t)
                } finally {
                    served.countDown()
                }
            }
            thread.start()
            return this
        }

        fun close() {
            runCatching { server.close() }
            served.await(5, TimeUnit.SECONDS)
            thread.join(5_000)
            failure.get()?.let { throw AssertionError("loopback fixture failed", it) }
        }
    }
}
