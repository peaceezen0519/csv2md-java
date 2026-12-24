package io.github.peaceezen0519.csv2md;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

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
    void autoAlignAcceptsEmptyInput() {
        assertConverts("\n", "", "--auto-align");
    }
}
