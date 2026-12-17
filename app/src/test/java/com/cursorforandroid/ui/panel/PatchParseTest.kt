package com.cursorforandroid.ui.panel

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The Changes card's reading of a unified diff: header lines skipped, every hunk line kept with its numbers. */
class PatchParseTest {

    @Test
    fun `file headers are skipped, and a removed line that began with two dashes is kept`() {
        val patch = """
            diff --git a/notes.md b/notes.md
            index 1111111..2222222 100644
            --- a/notes.md
            +++ b/notes.md
            @@ -1,3 +1,3 @@ intro
            ----
            +++++
             title: Notes
            --- a SQL comment
        """.trimIndent()

        val lines = parsePatch(patch)

        assertThat(lines.map { it.kind }).containsExactly(
            PatchLine.Kind.Hunk,
            PatchLine.Kind.Removed,
            PatchLine.Kind.Added,
            PatchLine.Kind.Context,
            PatchLine.Kind.Removed,
        ).inOrder()
        assertThat(lines[1]).isEqualTo(PatchLine(PatchLine.Kind.Removed, "---", 1, null))
        assertThat(lines[2]).isEqualTo(PatchLine(PatchLine.Kind.Added, "++++", null, 1))
        assertThat(lines[3]).isEqualTo(PatchLine(PatchLine.Kind.Context, "title: Notes", 2, 2))
        assertThat(lines[4]).isEqualTo(PatchLine(PatchLine.Kind.Removed, "-- a SQL comment", 3, null))
    }

    @Test
    fun `a second file's header is skipped too`() {
        val patch = """
            diff --git a/a.txt b/a.txt
            --- a/a.txt
            +++ b/a.txt
            @@ -1 +1 @@
            -a
            +b
            diff --git a/c.txt b/c.txt
            --- a/c.txt
            +++ b/c.txt
            @@ -4 +4 @@
            -c
            +d
        """.trimIndent()

        assertThat(parsePatch(patch).map { it.kind to it.text }).containsExactly(
            PatchLine.Kind.Hunk to "",
            PatchLine.Kind.Removed to "a",
            PatchLine.Kind.Added to "b",
            PatchLine.Kind.Hunk to "",
            PatchLine.Kind.Removed to "c",
            PatchLine.Kind.Added to "d",
        ).inOrder()
    }
}
