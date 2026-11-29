package dev.pocketdev.core.git

object GitStatusParser {
    fun parse(output: String): List<GitStatusEntry> {
        val records = output.split('\u0000')
        val entries = mutableListOf<GitStatusEntry>()
        var index = 0
        while (index < records.size) {
            val record = records[index++]
            if (record.length < 4) continue
            val code = record.substring(0, 2)
            val path = record.substring(3)
            if (path.isEmpty()) continue
            entries += GitStatusEntry(code = code, path = path)
            if (code.any { it == 'R' || it == 'C' } && index < records.size) {
                index++
            }
        }
        return entries
    }

    fun parseBranches(output: String, current: String?): List<GitBranch> =
        output.lineSequence()
            .map { it.trim().trim('*').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .map { GitBranch(name = it, current = it == current) }
            .toList()
}
