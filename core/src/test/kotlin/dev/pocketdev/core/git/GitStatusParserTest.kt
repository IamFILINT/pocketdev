package dev.pocketdev.core.git

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitStatusParserTest {

    @Test
    fun parseStatusReadsModifiedAddedDeletedAndUntrackedPaths() {
        val result = GitStatusParser.parse(
            " M README.md\u0000" +
                "A  added.txt\u0000" +
                " D deleted.txt\u0000" +
                "?? notes.txt\u0000",
        )

        assertEquals(4, result.size)
        assertEquals(" M", result[0].code)
        assertEquals("README.md", result[0].path)
        assertEquals("A ", result[1].code)
        assertEquals("added.txt", result[1].path)
        assertEquals(" D", result[2].code)
        assertEquals("deleted.txt", result[2].path)
        assertEquals("??", result[3].code)
        assertTrue(result[3].untracked)
        assertEquals("notes.txt", result[3].path)
    }

    @Test
    fun parseStatusConsumesOriginalPathsOfRenamesAndCopies() {
        val result = GitStatusParser.parse(
            "R  new name.txt\u0000old name.txt\u0000" +
                "C  copy.txt\u0000source.txt\u0000" +
                " M keep.txt\u0000",
        )

        assertEquals(3, result.size)
        assertEquals("R ", result[0].code)
        assertEquals("new name.txt", result[0].path)
        assertEquals("C ", result[1].code)
        assertEquals("copy.txt", result[1].path)
        assertEquals(" M", result[2].code)
        assertEquals("keep.txt", result[2].path)
    }

    @Test
    fun parseStatusPreservesSpacesTabsNewlinesQuotesAndNonAsciiPaths() {
        val result = GitStatusParser.parse(
            "?? a path with spaces.txt\u0000" +
                "?? tab\there.txt\u0000" +
                "?? line\nbreak.txt\u0000" +
                "?? \"quoted\".txt\u0000" +
                "?? naïve/文件.txt\u0000",
        )

        assertEquals(5, result.size)
        assertEquals(
            listOf(
                "a path with spaces.txt",
                "tab\there.txt",
                "line\nbreak.txt",
                "\"quoted\".txt",
                "naïve/文件.txt",
            ),
            result.map { it.path },
        )
    }

    @Test
    fun parseStatusHandlesMixedStagedAndUnstagedChanges() {
        val result = GitStatusParser.parse("MM both.txt\u0000AM added-modified.txt\u0000")

        assertEquals(2, result.size)
        assertEquals(listOf("MM", "AM"), result.map { it.code })
        assertEquals(listOf("both.txt", "added-modified.txt"), result.map { it.path })
    }

    @Test
    fun parseStatusIgnoresMalformedAndEmptyRecords() {
        assertTrue(GitStatusParser.parse("").isEmpty())
        val result = GitStatusParser.parse("\u0000bad\u0000 M ok.txt\u0000")

        assertEquals(1, result.size)
        assertEquals("ok.txt", result.first().path)
    }

    @Test
    fun parseBranchesMarksCurrentBranch() {
        val result = GitStatusParser.parseBranches("* main\n  feature/m8\n", "main")

        assertEquals(2, result.size)
        assertTrue(result.first { it.name == "main" }.current)
        assertFalse(result.first { it.name == "feature/m8" }.current)
    }
}
