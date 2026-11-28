package dev.pocketdev.core.packages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageOutputParserTest {

    @Test
    fun parseSearchIgnoresNoiseAndDeduplicates() {
        val output = "Searching in cache...\n" +
            "git/2.49.0  distributed version control\n" +
            "git/2.49.0  duplicate\n" +
            "python/3.12.0 interpreted language\n"

        val result = PackageOutputParser.parseSearch(output)

        assertEquals(listOf("git", "python"), result.map { it.name })
        assertEquals("distributed version control", result.first().description)
    }

    @Test
    fun parseInstalledAcceptsVersionOnlyLines() {
        val result = PackageOutputParser.parseInstalled("bash/5.2.15\ncoreutils/9.5\n")

        assertEquals(2, result.size)
        assertTrue(result.all { it.installed && it.description.isEmpty() })
    }
}
