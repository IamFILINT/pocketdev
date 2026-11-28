package dev.pocketdev.core.git

object GitStatusParser {
    fun parse(output: String): List<GitStatusEntry> =
        output.lineSequence()
            .map { it.trimEnd() }
            .filter { it.length >= 4 }
            .mapNotNull { line ->
                val code = line.substring(0, 2)
                val path = line.substring(3)
                    .trim()
                    .trim('"')
                    .substringAfterLast(" -> ")
                if (path.isEmpty()) null else GitStatusEntry(code = code, path = path)
            }
            .toList()

    fun parseBranches(output: String, current: String?): List<GitBranch> =
        output.lineSequence()
            .map { it.trim().trim('*').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .map { GitBranch(name = it, current = it == current) }
            .toList()
}
