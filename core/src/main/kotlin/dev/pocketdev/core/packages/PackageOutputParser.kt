package dev.pocketdev.core.packages

object PackageOutputParser {
    private val PACKAGE_LINE = Regex("^([a-z0-9][a-z0-9.+_-]*)/(\\S+)(?:\\s+(.*))?$")

    fun parseSearch(output: String): List<ManagedPackage> = parse(output, installed = false)

    fun parseInstalled(output: String): List<ManagedPackage> = parse(output, installed = true)

    private fun parse(output: String, installed: Boolean): List<ManagedPackage> =
        output.lineSequence()
            .map { it.trim() }
            .mapNotNull { line ->
                val match = PACKAGE_LINE.matchEntire(line) ?: return@mapNotNull null
                ManagedPackage(
                    name = match.groupValues[1],
                    version = match.groupValues[2],
                    description = match.groupValues.getOrNull(3).orEmpty(),
                    installed = installed,
                )
            }
            .distinctBy { it.name }
            .sortedBy { it.name }
            .toList()
}
