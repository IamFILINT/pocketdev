package dev.pocketdev.core.devserver

import java.net.URI

class DevServerOutputParser {

    var error: String? = null
        private set

    private val ports = LinkedHashSet<Int>()
    private val urlsByPort = HashMap<Int, String>()

    val detectedPort: DetectedPort?
        get() = if (error == null && ports.size == 1) {
            ports.first().let { DetectedPort(it, urlsByPort.getValue(it)) }
        } else {
            null
        }

    fun onLine(rawLine: String): DetectedPort? {
        if (error != null) return null
        val line = stripAnsi(rawLine).trim()
        if (!line.contains("Local:", ignoreCase = true) &&
            !line.contains("listening on", ignoreCase = true)
        ) {
            return null
        }

        val candidates = URL_PATTERN.findAll(line).mapNotNull { match ->
            val host = match.groupValues[1].ifEmpty { match.groupValues[2] }
            val port = match.groupValues[3].toIntOrNull() ?: return@mapNotNull null
            if (port !in 1..65535) return@mapNotNull null
            Candidate(host, port, match.value.trimEnd('/'))
        }.toList()
        if (candidates.isEmpty()) return null

        val loopback = candidates.filter { isLoopbackHost(it.host) }
        if (loopback.isEmpty()) {
            error = "refusing non-loopback server URL: ${candidates.first().url}"
            return null
        }

        loopback.forEach { candidate ->
            ports.add(candidate.port)
            urlsByPort.putIfAbsent(candidate.port, candidate.url)
        }
        if (ports.size > 1) {
            error = "ambiguous server ports: ${ports.joinToString(", ")}"
            return null
        }
        return detectedPort
    }

    private fun isLoopbackHost(host: String): Boolean {
        val normalized = host.removeSurrounding("[", "]").lowercase()
        return normalized == "127.0.0.1" || normalized == "localhost" || normalized == "::1"
    }

    private fun stripAnsi(line: String): String =
        if (line.contains('\u001B')) ANSI_PATTERN.replace(line, "") else line

    private data class Candidate(val host: String, val port: Int, val url: String)

    private companion object {
        val URL_PATTERN = Regex(
            """http://(?:\[([0-9a-fA-F:]+)\]|([^\s:/@]+)):(\d+)(?:/[^\s]*)?""",
            RegexOption.IGNORE_CASE,
        )
        val ANSI_PATTERN = Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]|\u001B[@-~]")
    }
}

object DevServerUrlValidator {

    private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost", "::1", "[::1]")

    fun isValid(url: String): Boolean {
        val parsed = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        if (!parsed.scheme.equals("http", ignoreCase = true)) return false
        if (parsed.userInfo != null) return false
        val host = parsed.host ?: return false
        if (host !in LOOPBACK_HOSTS) return false
        return parsed.port in 1..65535
    }

    fun loopbackUrl(port: Int): String = "http://127.0.0.1:$port"
}
