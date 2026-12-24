package io.github.peaceezen0519.csv2md;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Several of these cases come from the tests of the original csv2md. */
class MarkdownTableTest {
    private static final List<List<String>> RAGGED =
            List.of(List.of("a", "b", "c"), List.of("1", "2"));

    private static String format(
            List<List<String>> rows, List<Integer> centered, List<Integer> rightAligned) {
        return MarkdownTable.format(
                rows, new MarkdownTable.Format(centered, rightAligned, false, "<br>", false));
    }

    private static String format(List<List<String>> rows) {
        return format(rows, List.of(), List.of());
    }

    @Test
    void noRows() {
        assertEquals("", format(List.of()));
    }

    @Test
    void padsColumnsAndFillsShortRows() {
        assertEquals(
                """
                | one |      |
                | --- | ---- |
                | a   | bb   |
                | ccc | dddd |""",
                format(List.of(List.of("one"), List.of("a", "bb"), List.of("ccc", "dddd"))));
    }

    @Test
    void alignment() {
        assertEquals(
                """
                | a | b  | c   |
                | - | -: | :-: |
                | 1 | 2  |     |""",
                format(RAGGED, List.of(2), List.of(1)));
    }

    @Test
    void negativeColumnsCountFromTheEnd() {
        assertEquals(
                format(RAGGED, List.of(2), List.of(0)), format(RAGGED, List.of(-1), List.of(-3)));
    }

    @Test
    void ignoresAlignmentOfMissingColumns() {
        assertEquals(
                format(RAGGED, List.of(2), List.of(1)),
                format(RAGGED, List.of(3, 2, Integer.MIN_VALUE), List.of(-4, 1, Integer.MAX_VALUE)));
        assertEquals("|  |\n|  |", format(List.of(List.of()), List.of(0), List.of(-1)));
    }

    @Test
    void compactRowsAreFilledButNotPadded() {
        var format = new MarkdownTable.Format(List.of(0), List.of(1), false, "<br>", true);
        assertEquals(
                """
                | a | b | c |
                | :-: | -: | --- |
                | 1 | 2 |  |""",
                MarkdownTable.format(RAGGED, format));
    }

    @Test
    void compactFillsAShortHeader() {
        var format = new MarkdownTable.Format(List.of(), List.of(), false, "<br>", true);
        assertEquals(
                """
                | one |  |
                | --- | --- |
                | a | bb |""",
                MarkdownTable.format(List.of(List.of("one"), List.of("a", "bb")), format));
    }

    @Test
    void addsHeader() {
        var format = new MarkdownTable.Format(List.of(), List.of(), true, "<br>", false);
        assertEquals(
                """
                | a   | b |
                | --- | - |
                | 1.5 | x |""",
                MarkdownTable.format(List.of(List.of("1.5", "x")), format));
    }

    @Test
    void headerContinuesWithDoubleLettersAfterZ() {
        var format = new MarkdownTable.Format(List.of(), List.of(), true, "<br>", true);
        String table = MarkdownTable.format(List.of(Collections.nCopies(28, "")), format);
        assertTrue(table.lines().findFirst().orElseThrow().endsWith("| y | z | aa | bb |"), table);
    }

    @Test
    void addsHeaderWhenAllRowsAreEmpty() {
        var format = new MarkdownTable.Format(List.of(), List.of(), true, "<br>", false);
        assertEquals("|  |\n|  |\n|  |", MarkdownTable.format(List.of(List.of()), format));
        assertEquals(
                "| a | b |\n|  |  |\n|  |  |", MarkdownTable.format(List.of(List.of("", "")), format));
    }

    @Test
    void escapesSpecialCharacters() {
        assertEquals(
                "| a\\\\\\|b<br>c<br>d |\n| " + "-".repeat(16) + " |",
                format(List.of(List.of("a\\|b\nc\r\nd"))));
    }

    @Test
    void countsAnEmojiAsOneCharacter() {
        assertEquals("| 😀 |\n| - |", format(List.of(List.of("😀"))));
    }
}
