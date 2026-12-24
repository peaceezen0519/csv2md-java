package io.github.peaceezen0519.csv2md;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests the options that the original csv2md doesn't have. ParityIT covers the others. */
class Csv2mdTest {
    private static final String STOCK = "item,count,price\nNut,12,0.50\nBolt,,\"1,200\"\n";

    private record Result(int exitCode, String out, String err) {}

    private static Result run(String input, String... args) {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        int exitCode =
                Csv2md.run(
                        args,
                        new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                        new PrintStream(out, true, StandardCharsets.UTF_8),
                        new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Result(
                exitCode,
                out.toString(StandardCharsets.UTF_8),
                err.toString(StandardCharsets.UTF_8));
    }

    private static void assertConverts(String expected, String input, String... args) {
        assertEquals(new Result(0, expected, ""), run(input, args));
    }

    @Test
    void autoAlignAlignsNumbersRight() {
        assertConverts(
                """
                | item | count | price |
                | ---- | ----: | ----: |
                | Nut  | 12    | 0.50  |
                | Bolt |       | 1,200 |
                """,
                STOCK,
                "--auto-align");
    }

    @Test
    void autoAlignLeavesCenteredColumnsAlone() {
        assertConverts(
                """
                | item | count | price |
                | --- | :-: | -: |
                | Nut | 12 | 0.50 |
                | Bolt |  | 1,200 |
                """,
                STOCK,
                "--auto-align",
                "--compact",
                "-c",
                "1");
    }

    @Test
    void autoAlignAddsToTheRightAlignedColumns() {
        assertConverts(
                "| a | b |\n| -: | -: |\n| x | 1 |\n",
                "a,b\nx,1\n",
                "--auto-align",
                "--compact",
                "-r",
                "0");
    }

    @Test
    void autoAlignLooksAtTheFirstRowOnlyIfItIsNotAHeader() {
        assertConverts("| 1 |\n| --- |\n| x |\n", "1\nx\n", "--auto-align", "--compact");
        assertConverts("| x |\n| -: |\n| 1 |\n", "x\n1\n", "--auto-align", "--compact");
        assertConverts(
                "| a |\n| --- |\n| x |\n| 1 |\n", "x\n1\n", "--auto-align", "--compact", "-H");
    }

    @Test
    void autoAlignCountsColumnsAfterTheSelection() {
        assertConverts(
                "| price | item |\n| -: | --- |\n| 0.50 | Nut |\n| 1,200 | Bolt |\n",
                STOCK,
                "--auto-align",
                "--compact",
                "-C",
                "2,0");
    }

    @Test
    void maxRowsDoesNotCountTheHeader() {
        assertConverts("| n |\n| - |\n| 1 |\n| 2 |\n", "n\n1\n2\n3\n", "--max-rows", "2");
        assertConverts("| a |\n| - |\n| 1 |\n| 2 |\n", "1\n2\n3\n", "--max-rows", "2", "-H");
    }

    @Test
    void maxRowsLeavesNoTraceOfTheOtherRows() {
        assertConverts(
                "| n  |\n| -: |\n| 1  |\n", "n\n1\nlong text,x\n", "--max-rows=1", "--auto-align");
    }

    @ParameterizedTest
    @ValueSource(strings = {"3", "4", "2147483647", "99999999999"})
    void maxRowsMayBeMoreThanThereAre(String limit) {
        assertEquals(run("n\n1\n2\n3\n"), run("n\n1\n2\n3\n", "--max-rows", limit));
        assertEquals(run("", "-H"), run("", "-H", "--max-rows", limit));
    }

    @Test
    void maxRowsAppliesToEachFile(@TempDir Path dir) throws IOException {
        String file = Files.writeString(dir.resolve("n.csv"), "n\n1\n2\n").toString();
        String table = "| n |\n| - |\n| 1 |\n";
        assertConverts(table + "\n" + table, "", "--max-rows", "1", file, file);
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            textBlock =
                    """
                    --max-rows 0  | must be at least 1
                    --max-rows -1 | must be at least 1
                    --max-rows x  | invalid int value: 'x'
                    --max-rows    | expected one argument
                    --max-rows -H | expected one argument
                    """)
    void maxRowsRejectsWrongValues(String args, String message) {
        Result result = run(STOCK, args.split(" "));
        assertEquals(2, result.exitCode());
        assertEquals("", result.out());
        assertTrue(
                result.err().endsWith("csv2md: error: argument --max-rows: " + message + "\n"),
                result.err());
    }

    @Test
    void sortByKeepsTheHeaderOnTop() {
        String input = "n\n10\n9\n";
        assertConverts("| n |\n| --- |\n| 9 |\n| 10 |\n", input, "--compact", "--sort-by", "0");
        assertConverts(
                "| a |\n| --- |\n| 10 |\n| 9 |\n| n |\n",
                "n\n10\n9\n",
                "--compact",
                "-H",
                "--sort-by=-1");
    }

    @Test
    void sortByComesBeforeMaxRowsAndTheSelection() {
        assertConverts(
                "| item |\n| --- |\n| Bolt |\n",
                STOCK,
                "--compact",
                "--sort-by",
                "2:desc",
                "--max-rows",
                "1",
                "-C",
                "0");
    }

    @Test
    void sortByAcceptsTablesWithoutRows() {
        assertConverts("\n", "", "--sort-by", "0");
        assertConverts("| n |\n| - |\n", "n\n", "--sort-by", "0");
    }

    @Test
    void sortByAndMaxRowsSkipBlankLinesBeforeTheHeader() {
        assertConverts(
                "| n |\n| - |\n| 1 |\n", "\n\nn\n2\n1\n", "--sort-by", "0", "--max-rows", "1");
        assertConverts("\n", "\n\n", "--sort-by", "0");
    }

    @Test
    void sortByRejectsWrongColumns() {
        assertEquals(
                new Result(1, "", "Error: cannot sort by column 3, as there are 3\n"),
                run(STOCK, "--sort-by", "3"));
        Result result = run(STOCK, "--sort-by", "price");
        assertEquals(2, result.exitCode());
        assertTrue(
                result.err()
                        .endsWith(
                                "error: argument --sort-by: expected a column number such as 2 or"
                                        + " 2:desc but was 'price'\n"),
                result.err());
    }

    @Test
    void outputWritesAllTablesToTheFile(@TempDir Path dir) throws IOException {
        String input = Files.writeString(dir.resolve("n.csv"), "n\né😀\n").toString();
        Path output = Files.writeString(dir.resolve("out.md"), "old content, which is longer");
        assertConverts("", "", input, input, "-o", output.toString());
        String table = "| n  |\n| -- |\n| é😀 |\n";
        assertEquals(table + "\n" + table, Files.readString(output));
    }

    @Test
    void outputReadsStandardInputToo(@TempDir Path dir) throws IOException {
        Path output = dir.resolve("new.md");
        assertConverts("", "n\n", "--output=" + output);
        assertEquals("| n |\n| - |\n", Files.readString(output));
    }

    @Test
    void outputMayBeTheInput(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("n"), "n\n");
        assertConverts("", "", file.toString(), "-o", file.toString());
        assertEquals("| n |\n| - |\n", Files.readString(file));
    }

    @Test
    void outputIsLeftAloneIfAnyInputFails(@TempDir Path dir) throws IOException {
        String input = Files.writeString(dir.resolve("n.csv"), "n\n").toString();
        String missing = dir.resolve("missing.csv").toString();
        Path output = Files.writeString(dir.resolve("out.md"), "old");
        assertEquals(
                new Result(1, "", "Error: file '" + missing + "' not found\n"),
                run("", input, missing, "-o", output.toString()));
        assertEquals("old", Files.readString(output));
    }

    @Test
    void outputReportsWhatItCannotWrite(@TempDir Path dir) {
        String nowhere = dir.resolve("missing").resolve("out.md").toString();
        assertEquals(
                new Result(1, "", "Error: cannot write '" + nowhere + "': no such directory\n"),
                run("n\n", "-o", nowhere));
        assertEquals(
                new Result(1, "", "Error: cannot write '" + dir + "': is a directory\n"),
                run("n\n", "-o", dir.toString()));
        assertEquals(
                new Result(1, "", "Error: cannot write '': the name is empty\n"),
                run("n\n", "-o", ""));
        assertEquals(2, run("n\n", "-o").exitCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"--compact", "--help"})
    void reportsAFailureToWriteStandardOutput(String option) {
        var full =
                new OutputStream() {
                    @Override
                    public void write(int b) throws IOException {
                        throw new IOException("No space left on device");
                    }
                };
        var err = new ByteArrayOutputStream();
        int exitCode =
                Csv2md.run(
                        new String[] {option},
                        new ByteArrayInputStream(STOCK.getBytes(StandardCharsets.UTF_8)),
                        new PrintStream(full, false, StandardCharsets.UTF_8),
                        new PrintStream(err, true, StandardCharsets.UTF_8));
        assertEquals(1, exitCode);
        assertEquals(
                "Error: cannot write to standard output\n", err.toString(StandardCharsets.UTF_8));
    }

    @Test
    void autoAlignAcceptsEmptyInput() {
        assertConverts("\n", "", "--auto-align");
    }
}
