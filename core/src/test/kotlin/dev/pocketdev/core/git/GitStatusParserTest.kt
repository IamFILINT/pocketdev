package dev.pocketdev.core.git

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitStatusParserTest {

    @Test
    fun parseStatusReadsCodesAndPaths() {
        val result = GitStatusParser.parse(" M README.md\n?? notes.txt\nR  old.txt -> new.txt\n")

        assertEquals(3, result.size)
        assertEquals(" M", result[0].code)
        assertEquals("README.md", result[0].path)
        assertEquals("??", result[1].code)
        assertTrue(result[1].untracked)
        assertEquals("new.txt", result[2].path)
    }

    @Test
    fun parseBranchesMarksCurrentBranch() {
        val result = GitStatusParser.parseBranches("* main\n  feature/m8\n", "main")

        assertEquals(2, result.size)
        assertTrue(result.first { it.name == "main" }.current)
        assertFalse(result.first { it.name == "feature/m8" }.current)
    }
}
