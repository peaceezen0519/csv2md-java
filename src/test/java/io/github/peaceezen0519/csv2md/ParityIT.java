package io.github.peaceezen0519.csv2md;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Runs the original Python program and the finished jar as separate processes, with the same
 * arguments and input, and compares standard output, standard error and the exit code.
 */
@Execution(ExecutionMode.CONCURRENT)
class ParityIT {
    private static final String CARS =
            "year,make,model,description,price\n"
                    + "1997,Ford,E350,\"ac, abs, moon\",3000.00\n"
                    + "1999,Chevy,\"Venture «Extended Edition»\",\"\",4900.00\n"
                    + "\n"
                    + "1996,Jeep,Grand Cherokee,\"MUST SELL! air | moon roof\",4799.00\n";
    private static final long SEED = 20261224;

    /** What a program did. */
    private record Result(int exitCode, String out, String err) {}

    /** The exit code is stated so that a case can't pass by both programs failing by accident. */
    private record Case(int exitCode, String input, String... args) {
        @Override
        public String toString() {
            return (String.join(" ", args) + " < " + abbreviate(input))
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\0", "\\0");
        }

        private static String abbreviate(String text) {
            return text.length() <= 40 ? text : text.substring(0, 40) + "...";
        }
    }

    @TempDir static Path dir;

    @BeforeAll
    static void createFiles() throws IOException {
        assertTrue(
                Files.isExecutable(Path.of(System.getProperty("csv2md.original"))),
                "The original csv2md is not installed. See \"Develop\" in README.md");
        Files.writeString(dir.resolve("cars.csv"), CARS);
        Files.writeString(dir.resolve("small.csv"), "a,b\n1,2\n");
        Files.writeString(dir.resolve("empty.csv"), "");
        Files.writeString(dir.resolve("windows.csv"), "a,b\r\n\"x\r\ny\",2\r\n");
        Files.writeString(dir.resolve("old-mac.csv"), "a,b\r1,2\r");
        Files.writeString(dir.resolve("@at.csv"), "at,sign\n");
        Files.writeString(dir.resolve("naïve 😀.csv"), "a,b\n");
        Files.writeString(dir.resolve("big-field.csv"), "x".repeat(131_073));
        Files.write(dir.resolve("latin1.csv"), new byte[] {'a', (byte) 0xff, '\n'});
        Files.createDirectory(dir.resolve("folder"));
        Files.createFile(
                dir.resolve("secret.csv"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("---------")));
    }

    static Stream<Case> cases() {
        return Stream.of(
                // Tables
                new Case(0, CARS),
                new Case(0, CARS, "--compact"),
                new Case(0, CARS, "-H"),
                new Case(0, CARS, "-H", "--compact"),
                new Case(0, CARS, "-c", "1", "2", "-r", "4"),
                new Case(0, CARS, "-c", "1", "2", "-r", "4", "--compact"),
                new Case(0, ""),
                new Case(0, "", "-H"),
                new Case(0, "", "-c", "0"),
                new Case(0, "\n"),
                new Case(0, "\n\n", "-H"),
                new Case(0, "\n\r\n" + CARS),
                new Case(0, "\n" + CARS, "-H"),
                new Case(0, "\n" + CARS, "-C", "0,2", "--compact"),
                new Case(0, " \na,b\n"),
                new Case(0, "a,b,c\n1,2\n3\n", "--compact"),
                new Case(0, "a\n1,2,3\n"),
                new Case(0, "a\n1,2,3\n\n4\n", "--compact"),
                new Case(0, "a,b,c\n1,2,3\n", "-r", "0", "-c", "2"),
                new Case(0, "a,b\n", "-c", "0", "-r", "0"),
                new Case(0, ",".repeat(60) + "\n", "-H"),
                // Quotes, escapes and line endings
                new Case(0, "a\"b,\"c\"d,\"e\"\"f\"\n"),
                new Case(0, "\"open\nx,y"),
                new Case(0, "\"\""),
                new Case(0, "\""),
                new Case(0, "a,"),
                new Case(0, "a\\|b,c:\\\n"),
                new Case(0, "a\r\nb\r\n"),
                new Case(0, "\"a\r\nb\",\"c\nd\",\"e\rf\"\n"),
                new Case(0, "a\r"),
                new Case(0, "\r\r\na\n"),
                new Case(1, "a\rb\n"),
                new Case(0, "a\0b\n"),
                // Characters outside ASCII
                new Case(0, "\ufeffa,b\n"),
                new Case(0, "😀,b\n1,éé\ne\u0301,x\n"),
                new Case(0, "a\u2028b,c\u0085d\n"),
                new Case(0, "a😀b\n", "-d", "😀"),
                // Delimiter and quote
                new Case(0, "a;'b;c'\n", "-d", ";", "-q", "'"),
                new Case(0, "a\tb\n", "-d", "\t"),
                new Case(0, "a b\n", "-d", " "),
                new Case(0, "a-b\n", "-d", "-"),
                new Case(0, "a;b\n", "-d;"),
                new Case(0, "a;b\n", "--delimiter=;"),
                new Case(0, "a=b\n", "--delimiter=="),
                new Case(1, "a\n", "-d", ";;"),
                new Case(1, "a\n", "-d", ""),
                new Case(1, "a\n", "-d", "\n"),
                new Case(1, "a\n", "-d", "\""),
                new Case(1, "a\n", "-q", "xx"),
                new Case(1, "a\n", "-q", ""),
                new Case(1, "a\n", "-q", "\r"),
                new Case(1, "a\n", "-d", "xx", "-q", "yy"),
                // Newline replacement
                new Case(0, "\"a\nb\"\n", "--newline-replacement", " "),
                new Case(0, "\"a\nb\"\n", "--newline-replacement", ""),
                new Case(0, "\"a\nb\"\n", "--newline-replacement", "|\\"),
                new Case(0, "\"a\nb\"\n", "--newline-replacement=$1"),
                // Column selection
                new Case(0, CARS, "-C", "0,2-3"),
                new Case(0, CARS, "-C", "3,0,0"),
                new Case(0, CARS, "-C", "3-100"),
                new Case(0, CARS, "-C", "3-99999999"),
                new Case(0, CARS, "-C", "100"),
                new Case(0, CARS, "-C", "2-1"),
                new Case(0, CARS, "-C", ""),
                new Case(0, CARS, "-C", " 0- 1 "),
                new Case(0, CARS, "-C", "٣"),
                new Case(0, CARS, "-C", "1", "-c", "0"),
                new Case(2, CARS, "-C", "x"),
                new Case(2, CARS, "-C", "1-"),
                new Case(2, CARS, "-C", "-1"),
                new Case(2, CARS, "-C=-1"),
                new Case(2, CARS, "-C", "1,,2"),
                new Case(2, CARS, "-C", " 1"),
                new Case(2, CARS, "-C", "0-1-2"),
                new Case(2, CARS, "-C", "1_0"),
                // Alignment arguments
                new Case(0, CARS, "-c", "-1", "-r", "-5"),
                new Case(0, CARS, "-c"),
                new Case(0, CARS, "-c", "0", "-c", "1"),
                new Case(0, CARS, "-c0"),
                new Case(0, CARS, "-c=1"),
                new Case(0, CARS, "-Hc", "1", "2"),
                new Case(0, CARS, "-c", " 0", "0_1", "+2"),
                new Case(0, CARS, "-c", "5", "1"),
                new Case(0, CARS, "-r", "-6", "--compact"),
                new Case(0, "\n", "-c", "0"),
                new Case(0, CARS, "-c", "99999999999", "-99999999999"),
                new Case(2, CARS, "-c", "x"),
                new Case(2, CARS, "-c", "1.5"),
                new Case(2, CARS, "-r", ""),
                // Files
                new Case(0, "", "cars.csv"),
                new Case(0, "", "small.csv", "empty.csv", "cars.csv"),
                new Case(0, "", "windows.csv"),
                new Case(0, "", "old-mac.csv"),
                new Case(0, "", "@at.csv"),
                new Case(0, "", "naïve 😀.csv"),
                new Case(0, "", "--center-aligned-columns=0", "small.csv"),
                new Case(0, "", "-c", "0", "--", "small.csv"),
                new Case(0, "", "small.csv", "-c", "0"),
                new Case(1, "", "missing.csv"),
                new Case(1, "", ""),
                new Case(1, "", "folder"),
                new Case(1, "", "secret.csv"),
                new Case(1, "", "big-field.csv"),
                new Case(1, "", "small.csv", "missing.csv", "cars.csv"),
                new Case(1, "", "small.csv", "-d", ";;"),
                new Case(1, "", "missing.csv", "-d", ";;"),
                new Case(0, "", "small.csv", "cars.csv", "-c", "2"),
                new Case(2, "", "-c", "0", "small.csv"),
                // Options
                new Case(0, CARS, "--comp"),
                new Case(0, CARS, "-H", "-H"),
                new Case(0, "a;b\n", "-d", ",", "-d", ";"),
                new Case(2, "", "--nope"),
                new Case(2, "", "--nope", "--nada"),
                new Case(2, "", "-x"),
                new Case(2, "", "-d"),
                new Case(2, "", "-d", "-H"),
                new Case(2, "", "--newline-replacement"));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void sameBehaviour(Case c) throws Exception {
        Result python = python(c.input(), c.args());
        assertEquals(c.exitCode(), python.exitCode(), () -> "Python: " + python);
        assertEquals(comparable(python), comparable(java(c.input(), c.args())));
    }

    /** One run converts hundreds of random files, which is much faster than a run for each. */
    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "--compact -H",
                "-d ; -q '",
                "-C 2,0-1",
                "-c 0 -r 1 --newline-replacement=/"
            })
    void sameOutputForRandomFiles(String options) throws Exception {
        Random random = new Random(SEED);
        Path folder = Files.createTempDirectory(dir, "random");
        List<String> args = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            Path file = folder.resolve(i + ".csv");
            // The first row makes sure that columns 0 and 1 exist
            Files.writeString(file, (options.contains(";") ? "x;y\n" : "x,y\n") + randomCsv(random));
            args.add(file.toString());
        }
        if (!options.isEmpty()) {
            args.addAll(List.of(options.split(" ")));
        }
        Result python = python("", args.toArray(String[]::new));
        assertEquals(0, python.exitCode(), python::err);
        assertFalse(python.out().isBlank());
        assertEquals(python, java("", args.toArray(String[]::new)));
    }

    static IntStream seeds() {
        return IntStream.range(0, 60);
    }

    /** Standard input keeps its line endings, unlike files, so it can fail in ways files can't. */
    @ParameterizedTest
    @MethodSource("seeds")
    void sameBehaviourForRandomInput(int seed) throws Exception {
        String input = randomCsv(new Random(SEED + seed));
        assertEquals(comparable(python(input)), comparable(java(input)));
    }

    private static String randomCsv(Random random) {
        String[] pieces = {
            "a", "bc", ",", ",", ";", "\"", "\"", "\"\"", "'", "\n", "\n", "\r\n", "\r", "|", "\\",
            " ", "é", "😀"
        };
        StringBuilder text = new StringBuilder();
        for (int i = random.nextInt(40); i >= 0; i--) {
            text.append(pieces[random.nextInt(pieces.length)]);
        }
        return text.toString();
    }

    // The differences listed in README.md. If one of these fails, the list is out of date.

    @Test
    void differentHelp() throws Exception {
        Result python = python("", "--help");
        Result java = java("", "--help");
        assertAll(
                () -> assertEquals(0, python.exitCode()),
                () -> assertEquals(0, java.exitCode()),
                () -> assertNotEquals(python.out(), java.out()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"latin1.csv", "small.csv/x", "--co"})
    void differentMessage(String arg) throws Exception {
        Result python = python("", arg);
        Result java = java("", arg);
        assertAll(
                () -> assertNotEquals(0, python.exitCode()),
                () -> assertEquals(python.exitCode(), java.exitCode()),
                () -> assertEquals(python.out(), java.out()),
                () -> assertNotEquals(comparable(python), comparable(java)));
    }

    @Test
    void noAbbreviationsTogetherWithAnEmptyArgument() throws Exception {
        String[] args = {"--newline-replacement", "", "--comp"};
        assertEquals(0, python("a\n", args).exitCode());
        assertEquals(2, java("a\n", args).exitCode());
    }

    @Test
    void acceptsFilesOnBothSidesOfAnOption() throws Exception {
        String[] args = {"small.csv", "-H", "cars.csv"};
        assertEquals(2, python("", args).exitCode());
        assertEquals(java("", "-H", "small.csv", "cars.csv"), java("", args));
    }

    @ParameterizedTest
    @ValueSource(strings = {"--auto-align", "--max-rows 1", "--sort-by 0", "-o added.md"})
    void addedOptions(String option) throws Exception {
        assertEquals(2, python(CARS, option.split(" ")).exitCode());
        assertEquals(0, java(CARS, option.split(" ")).exitCode());
    }

    /**
     * Leaves out the two parts of standard error that differ on purpose: the usage summary above
     * an error about the arguments, and Python's stack trace above an error it did not expect.
     */
    private static Result comparable(Result result) {
        String err = result.err();
        if (result.exitCode() == 2 && err.startsWith("usage: csv2md ")) {
            err = lastLine(err);
        } else if (err.startsWith("Traceback (most recent call last):\n")) {
            Matcher error = Pattern.compile("[\\w.]+: (.*\n)").matcher(lastLine(err));
            assertTrue(error.matches(), err);
            err = error.group(1);
        }
        return new Result(result.exitCode(), result.out(), err);
    }

    private static String lastLine(String text) {
        return text.substring(text.lastIndexOf('\n', text.length() - 2) + 1);
    }

    private static Result python(String input, String... args) throws Exception {
        return run(List.of(System.getProperty("csv2md.original")), input, args);
    }

    private static Result java(String input, String... args) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        return run(List.of(java, "-jar", System.getProperty("csv2md.jar")), input, args);
    }

    private static Result run(List<String> program, String input, String... args)
            throws IOException, InterruptedException {
        // Files instead of pipes, because a full pipe would block the program
        Path streams = Files.createTempDirectory("csv2md-parity");
        Path in = Files.writeString(streams.resolve("in"), input);
        Path out = streams.resolve("out");
        Path err = streams.resolve("err");
        try {
            List<String> command = new ArrayList<>(program);
            command.addAll(List.of(args));
            ProcessBuilder builder =
                    new ProcessBuilder(command)
                            .directory(dir.toFile())
                            .redirectInput(in.toFile())
                            .redirectOutput(out.toFile())
                            .redirectError(err.toFile());
            builder.environment()
                    .putAll(
                            Map.of(
                                    "LC_ALL", "C.UTF-8",
                                    "PYTHONUTF8", "1",
                                    "PYTHONIOENCODING", "utf-8:strict",
                                    "NO_COLOR", "1"));
            Process process = builder.start();
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new AssertionError("Timed out: " + command);
            }
            return new Result(
                    process.exitValue(),
                    Files.readString(out, StandardCharsets.UTF_8),
                    Files.readString(err, StandardCharsets.UTF_8));
        } finally {
            for (Path file : List.of(in, out, err, streams)) {
                Files.deleteIfExists(file);
            }
        }
    }
}
