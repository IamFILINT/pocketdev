package dev.pocketdev.core.git

object GitRefs {
    private const val MAX_LENGTH = 128
    private val FORBIDDEN_CHARS = Regex("[\\s~^:?*\\[\\\\]")

    fun validate(raw: String): String {
        val value = raw.trim()
        require(value.isNotEmpty()) { "Branch name must not be blank" }
        require(value.length <= MAX_LENGTH) { "Branch name is too long" }
        require(!value.startsWith("-")) { "Branch name must not start with '-'" }
        require(value != "." && value != ".." && value != "HEAD") { "Reserved branch name: $value" }
        require(!value.contains("..")) { "Branch name must not contain '..'" }
        require(!value.contains("@{")) { "Branch name must not contain '@{'" }
        require(!value.endsWith("/") && !value.endsWith(".")) { "Invalid branch name ending: $value" }
        require(!value.endsWith(".lock")) { "Branch name must not end with '.lock'" }
        require(!FORBIDDEN_CHARS.containsMatchIn(value)) { "Invalid branch name: $value" }
        return value
    }
}

object GitCommitMessages {
    private const val MAX_LENGTH = 4096

    fun validate(raw: String): String {
        val value = raw.trim()
        require(value.isNotEmpty()) { "Commit message must not be blank" }
        require(value.length <= MAX_LENGTH) { "Commit message is too long" }
        require(!value.contains('\u0000')) { "Commit message must not contain NUL" }
        return value
    }
}
