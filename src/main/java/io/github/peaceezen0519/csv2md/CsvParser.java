package io.github.peaceezen0519.csv2md;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits CSV text into rows the way Python's {@code csv.reader} does with its default settings.
 *
 * <p>Python is lenient about malformed input: {@code "c"d} is read as {@code cd}, and a quote that
 * is never closed runs to the end of the input. CSV libraries for Java treat such input
 * differently, so this follows the state machine in CPython's {@code _csv.c} instead.
 *
 * <p>Characters are handled as code points, so that an emoji can be a delimiter.
 */
final class CsvParser {
    private static final int FIELD_LIMIT = 131_072;

    private enum State {
        START_ROW,
        START_FIELD,
        IN_FIELD,
        IN_QUOTED_FIELD,
        QUOTE_IN_QUOTED_FIELD,
        AFTER_ROW
    }

    private final int delimiter;
    private final int quote;

    private final List<List<String>> rows = new ArrayList<>();
    private List<String> row = new ArrayList<>();
    private final StringBuilder field = new StringBuilder();
    private int fieldLength;
    private State state = State.START_ROW;

    private CsvParser(int delimiter, int quote) {
        this.delimiter = delimiter;
        this.quote = quote;
    }

    static List<List<String>> parse(String text, String delimiter, String quote)
            throws ConversionException {
        int delimiterChar = singleCharacter(delimiter, "\"delimiter\" must be a unicode character");
        int quoteChar = singleCharacter(quote, "\"quotechar\" must be a unicode character or None");
        rejectLineBreak(delimiterChar, "delimiter");
        rejectLineBreak(quoteChar, "quotechar");
        if (delimiterChar == quoteChar) {
            throw new ConversionException("bad delimiter or quotechar value");
        }
        return new CsvParser(delimiterChar, quoteChar).parse(text);
    }

    private static int singleCharacter(String value, String requirement)
            throws ConversionException {
        int length = value.codePointCount(0, value.length());
        if (length != 1) {
            throw new ConversionException(requirement + ", not a string of length " + length);
        }
        return value.codePointAt(0);
    }

    private static void rejectLineBreak(int c, String name) throws ConversionException {
        if (isLineBreak(c)) {
            throw new ConversionException("bad " + name + " value");
        }
    }

    private List<List<String>> parse(String text) throws ConversionException {
        int position = 0;
        while (position < text.length()) {
            int c = text.codePointAt(position);
            position += Character.charCount(c);
            accept(c);
            // Python reads line by line, and only "\n" ends a line. A "\r" on its own does not,
            // which is why accept() can find more text after one.
            if (c == '\n' || position == text.length()) {
                endLine();
            }
        }
        if (fieldLength > 0 || state == State.IN_QUOTED_FIELD) {
            endField();
            endRow();
        }
        return rows;
    }

    private void accept(int c) throws ConversionException {
        switch (state) {
            case START_ROW -> {
                if (isLineBreak(c)) {
                    state = State.AFTER_ROW;
                } else {
                    startField(c);
                }
            }
            case START_FIELD -> startField(c);
            case IN_FIELD -> {
                if (!endsField(c)) {
                    append(c);
                }
            }
            case IN_QUOTED_FIELD -> {
                if (c == quote) {
                    state = State.QUOTE_IN_QUOTED_FIELD;
                } else {
                    append(c);
                }
            }
            case QUOTE_IN_QUOTED_FIELD -> {
                if (c == quote) {
                    append(c);
                    state = State.IN_QUOTED_FIELD;
                } else if (!endsField(c)) {
                    append(c);
                    state = State.IN_FIELD;
                }
            }
            case AFTER_ROW -> {
                if (!isLineBreak(c)) {
                    throw new ConversionException(
                            "new-line character seen in unquoted field - "
                                    + "do you need to open the file with newline=''?");
                }
            }
        }
    }

    private void startField(int c) throws ConversionException {
        if (c == quote) {
            state = State.IN_QUOTED_FIELD;
        } else if (!endsField(c)) {
            append(c);
            state = State.IN_FIELD;
        }
    }

    /** Ends the field if {@code c} is a delimiter or line break, and says whether it was. */
    private boolean endsField(int c) {
        if (isLineBreak(c)) {
            endField();
            state = State.AFTER_ROW;
            return true;
        }
        if (c == delimiter) {
            endField();
            state = State.START_FIELD;
            return true;
        }
        return false;
    }

    private void endLine() {
        switch (state) {
            case IN_QUOTED_FIELD -> {
                // The field carries on in the next line
            }
            case START_FIELD, IN_FIELD, QUOTE_IN_QUOTED_FIELD -> {
                endField();
                endRow();
            }
            case START_ROW, AFTER_ROW -> endRow();
        }
    }

    private void append(int c) throws ConversionException {
        if (fieldLength >= FIELD_LIMIT) {
            throw new ConversionException("field larger than field limit (" + FIELD_LIMIT + ")");
        }
        field.appendCodePoint(c);
        fieldLength++;
    }

    private void endField() {
        row.add(field.toString());
        field.setLength(0);
        fieldLength = 0;
    }

    private void endRow() {
        rows.add(row);
        row = new ArrayList<>();
        state = State.START_ROW;
    }

    private static boolean isLineBreak(int c) {
        return c == '\n' || c == '\r';
    }
}
