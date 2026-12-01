package dev.pocketdev.core.devserver

import dev.pocketdev.core.security.SecretRedaction

class BoundedLogTail(private val maxChars: Int = DEFAULT_MAX_CHARS) {

    private val lines = ArrayDeque<String>()
    private var usedChars = 0

    init {
        require(maxChars > 0) { "maxChars must be positive" }
    }

    fun append(rawLine: String) {
        val line = SecretRedaction.redactUrl(rawLine)
        if (line.isEmpty()) return
        lines.addLast(line)
        usedChars += line.length + 1
        while (usedChars > maxChars && lines.isNotEmpty()) {
            usedChars -= lines.removeFirst().length + 1
        }
    }

    fun text(): String = lines.joinToString("\n")

    fun recentLines(maxLines: Int): List<String> {
        if (maxLines <= 0) return emptyList()
        return lines.takeLast(maxLines)
    }

    fun clear() {
        lines.clear()
        usedChars = 0
    }

    private companion object {
        const val DEFAULT_MAX_CHARS = 16_384
    }
}
