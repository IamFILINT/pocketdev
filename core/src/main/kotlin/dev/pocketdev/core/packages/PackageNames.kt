package dev.pocketdev.core.packages

object PackageNames {
    private const val MAX_LENGTH = 128
    private val VALID = Regex("^[a-z0-9][a-z0-9.+_-]*$")

    fun validateName(raw: String): String {
        val value = raw.trim()
        require(value.isNotEmpty()) { "Package name must not be blank" }
        require(value.length <= MAX_LENGTH) { "Package name is too long" }
        require(VALID.matches(value)) { "Invalid package name: $value" }
        return value
    }

    fun validateQuery(raw: String): String {
        val value = raw.trim()
        require(value.isNotEmpty()) { "Search query must not be blank" }
        require(value.length <= MAX_LENGTH) { "Search query is too long" }
        require(VALID.matches(value)) { "Invalid search query: $value" }
        return value
    }
}
