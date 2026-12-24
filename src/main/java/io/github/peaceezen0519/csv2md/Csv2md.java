package io.github.peaceezen0519.csv2md;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;
import picocli.CommandLine.UnmatchedArgumentException;

/** The command line. Exit codes: 0 converted, 1 could not convert, 2 wrong usage. */
@Command(
        name = "csv2md",
        description = "Parse CSV files into Markdown tables.",
        sortOptions = false)
final class Csv2md implements Callable<Integer> {
    private static final int OK = 0;
    private static final int FAILED = 1;
    private static final int WRONG_USAGE = 2;

    @Parameters(
            paramLabel = "CSV_FILE",
            description = "CSV files to parse. Reads standard input if there are none")
    private List<String> files = List.of();

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "show this help message and exit")
    private boolean help;

    @Option(
            names = {"-d", "--delimiter"},
            paramLabel = "DELIMITER",
            parameterConsumer = ArgparseConsumer.OneString.class,
            description = "delimiter character. Default is ','")
    private String delimiter = ",";

    @Option(
            names = {"-q", "--quotechar"},
            paramLabel = "QUOTECHAR",
            parameterConsumer = ArgparseConsumer.OneString.class,
            description = "quotation character. Default is '\"'")
    private String quote = "\"";

    @Option(
            names = {"-C", "--columns"},
            paramLabel = "COLUMNS",
            parameterConsumer = ArgparseConsumer.OneString.class,
            description =
                    "comma-separated list of column indices or ranges (from zero) to be processed,"
                            + " e.g. \"0,3-5,7\". Indices out of range will be ignored")
    private String columns = "";

    @Option(
            names = {"-c", "--center-aligned-columns"},
            paramLabel = "COLUMN",
            arity = "0..*",
            parameterConsumer = ArgparseConsumer.Integers.class,
            description = "column numbers with center alignment (from zero)")
    private List<Integer> centered = List.of();

    @Option(
            names = {"-r", "--right-aligned-columns"},
            paramLabel = "COLUMN",
            arity = "0..*",
            parameterConsumer = ArgparseConsumer.Integers.class,
            description = "column numbers with right alignment (from zero)")
    private List<Integer> rightAligned = List.of();

    @Option(
            names = {"-H", "--no-header-row"},
            description =
                    "specify that the input CSV file has no header row. Will create default headers"
                            + " in Excel format (a,b,c,...)")
    private boolean noHeaderRow;

    @Option(
            names = "--newline-replacement",
            paramLabel = "TEXT",
            parameterConsumer = ArgparseConsumer.OneString.class,
            description =
                    "replace newlines in cells with this string. Default is '<br>'. Use '&#10;' for"
                            + " renderers that sanitize HTML")
    private String newlineReplacement = "<br>";

    @Option(
            names = "--compact",
            description =
                    "emit unpadded rows with minimal '---' separators for a leaner source file."
                            + " Alignment markers still apply")
    private boolean compact;

    @Option(
            names = "--auto-align",
            description =
                    "align columns of numbers right, unless they are center-aligned with -c")
    private boolean autoAlign;

    @Option(
            names = "--max-rows",
            paramLabel = "N",
            parameterConsumer = ArgparseConsumer.PositiveInteger.class,
            description = "convert only the first N rows of each file, not counting the header")
    private Integer maxRows;

    @Option(
            names = "--sort-by",
            paramLabel = "COLUMN[:desc]",
            parameterConsumer = ArgparseConsumer.OneString.class,
            description =
                    "sort the rows by this column of the input (from zero), e.g. \"2\" or"
                            + " \"2:desc\". Happens before --max-rows and --columns")
    private String sortBy;

    @Option(
            names = {"-o", "--output"},
            paramLabel = "FILE",
            parameterConsumer = ArgparseConsumer.OneString.class,
            description =
                    "write to this file instead of standard output. It is left as it was if any"
                            + " input cannot be converted")
    private String output;

    @Spec private CommandSpec spec;

    private final String[] arguments;
    private final InputStream in;
    private final PrintStream out;
    private final PrintStream err;

    private Csv2md(String[] arguments, InputStream in, PrintStream out, PrintStream err) {
        this.arguments = arguments;
        this.in = in;
        this.out = out;
        this.err = err;
    }

    public static void main(String[] args) {
        // System.out would use the encoding of the terminal
        PrintStream out = utf8(FileDescriptor.out);
        PrintStream err = utf8(FileDescriptor.err);
        int exitCode = run(args, System.in, out, err);
        out.flush();
        err.flush();
        System.exit(exitCode);
    }

    private static PrintStream utf8(FileDescriptor descriptor) {
        return new PrintStream(new FileOutputStream(descriptor), false, StandardCharsets.UTF_8);
    }

    static int run(String[] args, InputStream in, PrintStream out, PrintStream err) {
        int exitCode = execute(args, in, out, err);
        // PrintStream does not throw exceptions, it only remembers that there was an error
        if (exitCode == OK && out.checkError()) {
            err.print("Error: cannot write to standard output\n");
            return FAILED;
        }
        return exitCode;
    }

    private static int execute(
            String[] args, InputStream in, PrintStream out, PrintStream err) {
        return new CommandLine(new Csv2md(args, in, out, err))
                .setOut(new PrintWriter(out, true))
                .setErr(new PrintWriter(err, true))
                // picocli 4.7.7 crashes if it looks for abbreviations and an argument is empty
                .setAbbreviatedOptionsAllowed(!List.of(args).contains(""))
                .setOverwrittenOptionsAllowed(true)
                // Otherwise picocli would replace an argument like @x with the contents of file x
                .setExpandAtFiles(false)
                .setParameterExceptionHandler(Csv2md::reportWrongUsage)
                .execute(args);
    }

    private static int reportWrongUsage(ParameterException e, String[] args) {
        String message =
                e instanceof UnmatchedArgumentException unmatched
                        ? "unrecognized arguments: " + String.join(" ", unmatched.getUnmatched())
                        : e.getMessage();
        CommandLine command = e.getCommandLine();
        PrintWriter err = command.getErr();
        err.print("usage: " + command.getHelp().synopsis("usage: ".length()));
        err.print("csv2md: error: " + message + "\n");
        err.flush();
        return WRONG_USAGE;
    }

    String[] arguments() {
        return arguments;
    }

    @Override
    public Integer call() {
        ColumnSelection selection = null;
        if (!columns.isEmpty()) {
            try {
                selection = ColumnSelection.parse(columns);
            } catch (IllegalArgumentException e) {
                throw new ParameterException(spec.commandLine(), e.getMessage(), e);
            }
        }
        SortOrder order = null;
        if (sortBy != null) {
            try {
                order = SortOrder.parse(sortBy);
            } catch (IllegalArgumentException e) {
                throw new ParameterException(
                        spec.commandLine(), "argument --sort-by: " + e.getMessage(), e);
            }
        }
        try {
            StringBuilder tables = new StringBuilder();
            if (files.isEmpty()) {
                write(convert(readStandardInput(), selection, order), tables);
            }
            String separator = "";
            for (String file : files) {
                write(separator + convert(readFile(file), selection, order), tables);
                // Without a blank line, Markdown reads the next table as part of this one
                separator = "\n";
            }
            if (output != null) {
                writeFile(output, tables);
            }
            return OK;
        } catch (ConversionException e) {
            err.print(e.getMessage() + "\n");
            return FAILED;
        }
    }

    /** Prints a table at once, or collects it if there is an output file. */
    private void write(String table, StringBuilder tables) {
        if (output == null) {
            out.print(table);
        } else {
            tables.append(table);
        }
    }

    private String convert(String text, ColumnSelection selection, SortOrder order)
            throws ConversionException {
        // A blank line is read as a row without cells, which cannot be used as the header
        List<List<String>> rows =
                CsvParser.parse(text, delimiter, quote).stream().dropWhile(List::isEmpty).toList();
        int headerRows = noHeaderRow || rows.isEmpty() ? 0 : 1;
        List<List<String>> body = rows.subList(headerRows, rows.size());
        if (order != null && !rows.isEmpty()) {
            body = order.sort(body, rows.stream().mapToInt(List::size).max().orElse(0));
        }
        if (maxRows != null) {
            body = body.subList(0, Math.min(maxRows, body.size()));
        }
        rows = Stream.concat(rows.subList(0, headerRows).stream(), body.stream()).toList();
        if (selection != null) {
            rows = rows.stream().map(selection::select).toList();
        }
        List<Integer> right = new ArrayList<>(rightAligned);
        if (autoAlign) {
            right.addAll(NumericColumns.find(rows.subList(headerRows, rows.size())));
        }
        var format =
                new MarkdownTable.Format(
                        centered, right, noHeaderRow, newlineReplacement, compact);
        return MarkdownTable.format(rows, format) + "\n";
    }

    private String readStandardInput() throws ConversionException {
        try {
            return decode(in.readAllBytes());
        } catch (IOException e) {
            throw new ConversionException("cannot read standard input: " + e.getMessage());
        }
    }

    private static String readFile(String file) throws ConversionException {
        if (file.isEmpty()) {
            // Path.of("") would mean the current directory
            throw notFound(file);
        }
        Path path = Path.of(file);
        if (Files.isDirectory(path)) {
            throw new ConversionException("[Errno 21] Is a directory: '" + file + "'");
        }
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(path);
        } catch (NoSuchFileException e) {
            throw notFound(file);
        } catch (AccessDeniedException e) {
            throw new ConversionException("Error: open '" + file + "': permission denied");
        } catch (IOException e) {
            throw new ConversionException("Error: cannot read " + e.getMessage());
        }
        // Python converts line endings when it opens a file, but not on standard input
        return decode(bytes).replace("\r\n", "\n").replace('\r', '\n');
    }

    private static void writeFile(String file, CharSequence text) throws ConversionException {
        String problem;
        try {
            if (!file.isEmpty() && !Files.isDirectory(Path.of(file))) {
                Files.writeString(Path.of(file), text);
                return;
            }
            problem = file.isEmpty() ? "the name is empty" : "is a directory";
        } catch (NoSuchFileException e) {
            problem = "no such directory";
        } catch (AccessDeniedException e) {
            problem = "permission denied";
        } catch (IOException e) {
            problem = e.getMessage();
        }
        throw new ConversionException("Error: cannot write '" + file + "': " + problem);
    }

    private static ConversionException notFound(String file) {
        return new ConversionException("Error: file '" + file + "' not found");
    }

    private static String decode(byte[] bytes) throws ConversionException {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new ConversionException("Error: input is not valid UTF-8");
        }
    }
}
