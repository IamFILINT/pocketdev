package dev.pocketdev.core.devserver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DevServerCoreTest {

    private val project = DevServerProjectContext(
        projectId = "p1",
        projectName = "demo",
        rootPath = "/data/projects/demo",
    )

    @Test
    fun outputParserAcceptsViteLoopbackLine() {
        val parser = DevServerOutputParser()
        assertNull(parser.onLine("> demo@0.0.0 dev"))

        val detected = parser.onLine("\u001B[32m  Local:   http://localhost:5173/\u001B[0m")

        assertNotNull(detected)
        assertEquals(5173, detected!!.port)
        assertEquals("http://localhost:5173", detected.url)
        assertNull(parser.error)
    }

    @Test
    fun outputParserAcceptsGenericListeningLine() {
        val parser = DevServerOutputParser()

        val detected = parser.onLine("server listening on http://127.0.0.1:8080")

        assertNotNull(detected)
        assertEquals(8080, detected!!.port)
    }

    @Test
    fun outputParserRejectsNonLoopbackReadinessLine() {
        val parser = DevServerOutputParser()

        val detected = parser.onLine("  Local:   http://192.168.1.2:5173/")

        assertNull(detected)
        assertNotNull(parser.error)
        assertTrue(parser.error!!.contains("non-loopback"))
    }

    @Test
    fun outputParserRejectsAmbiguousPorts() {
        val parser = DevServerOutputParser()
        parser.onLine("  Local:   http://127.0.0.1:5173/")

        val second = parser.onLine("  Local:   http://127.0.0.1:5174/")

        assertNull(second)
        assertNotNull(parser.error)
        assertTrue(parser.error!!.contains("ambiguous"))
    }

    @Test
    fun commandValidatorAcceptsDirectArgvCommand() {
        val spec = DevServerCommandSpec(
            project = project,
            programPath = "/data/usr/bin/node",
            args = listOf("node_modules/vite/bin/vite.js", "--host", "127.0.0.1"),
            environment = mapOf("NODE_ENV" to "development"),
        )

        assertEquals(DevServerValidationResult.Valid, DevServerCommandSpecValidator.validate(spec))
    }

    @Test
    fun commandValidatorRejectsShellProgramAndControlCharacters() {
        val shell = DevServerCommandSpec(project, "/system/bin/sh", listOf("-c", "vite"))
        val hidden = DevServerCommandSpec(project, "/data/usr/bin/node", listOf("dev\u0000ice"))

        assertEquals(
            DevServerValidationResult.Reason.FORBIDDEN_PROGRAM,
            (DevServerCommandSpecValidator.validate(shell) as DevServerValidationResult.Invalid).reason,
        )
        assertEquals(
            DevServerValidationResult.Reason.CONTROL_CHARACTER,
            (DevServerCommandSpecValidator.validate(hidden) as DevServerValidationResult.Invalid).reason,
        )
    }

    @Test
    fun commandValidatorRejectsUnsupportedEnvironment() {
        val spec = DevServerCommandSpec(project, "/data/usr/bin/node", environment = mapOf("TOKEN" to "x"))

        assertEquals(
            DevServerValidationResult.Reason.UNSUPPORTED_ENVIRONMENT,
            (DevServerCommandSpecValidator.validate(spec) as DevServerValidationResult.Invalid).reason,
        )
    }

    @Test
    fun urlValidatorAllowsOnlyHttpLoopback() {
        assertTrue(DevServerUrlValidator.isValid("http://127.0.0.1:5173"))
        assertTrue(DevServerUrlValidator.isValid("http://[::1]:5173"))
        assertFalse(DevServerUrlValidator.isValid("https://127.0.0.1:5173"))
        assertFalse(DevServerUrlValidator.isValid("http://192.168.1.2:5173"))
        assertFalse(DevServerUrlValidator.isValid("http://user@127.0.0.1:5173"))
        assertFalse(DevServerUrlValidator.isValid("http://127.0.0.1:0"))
    }

    @Test
    fun stateMachineRejectsIllegalTransitions() {
        assertTrue(
            DevServerStateMachine.canTransition(
                DevServerState.Stopped,
                DevServerState.Starting,
            ),
        )
        assertFalse(
            DevServerStateMachine.canTransition(
                DevServerState.Stopped,
                DevServerState.Listening(5173, "http://127.0.0.1:5173"),
            ),
        )
        assertThrows(IllegalArgumentException::class.java) {
            DevServerStateMachine.requireTransition(
                DevServerState.Exited(0),
                DevServerState.Listening(5173, "http://127.0.0.1:5173"),
            )
        }
    }

    @Test
    fun boundedLogTailDropsOldLinesAndRedactsQuerySecrets() {
        val tail = BoundedLogTail(maxChars = 64)
        tail.append("GET /?token=abcdefghijklmnop")
        tail.append("second line")

        val text = tail.text()

        assertFalse(text.contains("abcdefghijklmnop"))
        assertTrue(text.contains("token=****"))

        val small = BoundedLogTail(maxChars = 12)
        small.append("first line")
        small.append("second line")
        assertEquals(listOf("second line"), small.recentLines(1))
    }

    @Test
    fun sessionIdRejectsBlankValue() {
        assertThrows(IllegalArgumentException::class.java) { DevServerSessionId(" ") }
        assertEquals("srv-1", DevServerSessionId("srv-1").value)
    }
}
