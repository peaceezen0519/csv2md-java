package io.github.peaceezen0519.csv2md;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Formats rows of cells as a Markdown table. */
final class MarkdownTable {
    /**
     * How to format the table.
     *
     * @param centered columns to center, counted from the end if negative
     * @param rightAligned columns to align right, counted from the end if negative
     * @param addHeader whether to add a header row of a, b, c, ...
     * @param newlineReplacement what to put in place of line breaks inside cells
     * @param compact whether to leave out the padding that lines the columns up
     */
    record Format(
            List<Integer> centered,
            List<Integer> rightAligned,
            boolean addHeader,
            String newlineReplacement,
            boolean compact) {}

    private MarkdownTable() {}

    static String format(List<List<String>> rows, Format format) throws ConversionException {
        if (rows.isEmpty()) {
            return "";
        }
        List<List<String>> cells =
                rows.stream()
                        .map(row -> row.stream().map(cell -> escape(cell, format)).toList())
                        .toList();

        int[] widths = widths(cells);
        for (int column : format.rightAligned()) {
            int i = resolve(column, widths.length);
            widths[i] = Math.max(widths[i], "-:".length());
        }
        for (int column : format.centered()) {
            int i = resolve(column, widths.length);
            widths[i] = Math.max(widths[i], ":-:".length());
        }

        List<String> lines = new ArrayList<>();
        if (format.addHeader()) {
            lines.add(line(defaultHeader(widths.length), widths, format));
        }
        for (List<String> row : cells) {
            lines.add(line(row, widths, format));
        }
        lines.add(1, join(separators(widths, format)));
        return String.join("\n", lines);
    }

    private static String escape(String cell, Format format) {
        // The order matters: a backslash in the newline replacement is kept, but a pipe is escaped
        return cell.replace("\\", "\\\\")
                .replace("\r\n", format.newlineReplacement())
                .replace("\n", format.newlineReplacement())
                .replace("|", "\\|");
    }

    private static int[] widths(List<List<String>> cells) {
        int[] widths = new int[cells.stream().mapToInt(List::size).max().orElse(0)];
        for (List<String> row : cells) {
            for (int i = 0; i < row.size(); i++) {
                widths[i] = Math.max(widths[i], length(row.get(i)));
            }
        }
        return widths;
    }

    /** Turns a column number into an array index, counting from the end if it is negative. */
    private static int resolve(int column, int count) throws ConversionException {
        int index = column < 0 ? column + count : column;
        if (index < 0 || index >= count) {
            throw new ConversionException("list index out of range");
        }
        return index;
    }

    private static List<String> separators(int[] widths, Format format)
            throws ConversionException {
        List<String> separators = new ArrayList<>();
        for (int width : widths) {
            separators.add(format.compact() ? "---" : "-".repeat(width));
        }
        for (int column : format.rightAligned()) {
            int i = resolve(column, widths.length);
            separators.set(i, format.compact() ? "-:" : "-".repeat(widths[i] - 1) + ":");
        }
        // Last, so that centering wins when a column is in both lists
        for (int column : format.centered()) {
            int i = resolve(column, widths.length);
            separators.set(i, format.compact() ? ":-:" : ":" + "-".repeat(widths[i] - 2) + ":");
        }
        return separators;
    }

    private static List<String> defaultHeader(int count) {
        List<String> header = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            // a to z, then aa, bb, cc, ...
            header.add(String.valueOf((char) ('a' + i % 26)).repeat(i / 26 + 1));
        }
        return header;
    }

    private static String line(List<String> row, int[] widths, Format format) {
        // An empty row stays empty, although a short one is filled up
        if (row.isEmpty()) {
            return join(row);
        }
        List<String> filled = new ArrayList<>(row);
        filled.addAll(Collections.nCopies(widths.length - row.size(), ""));
        return join(format.compact() ? filled : pad(filled, widths));
    }

    private static List<String> pad(List<String> row, int[] widths) {
        List<String> padded = new ArrayList<>();
        for (int i = 0; i < widths.length; i++) {
            String cell = row.get(i);
            // A default header is wider than its column if all the rows are empty
            padded.add(cell + " ".repeat(Math.max(0, widths[i] - length(cell))));
        }
        return padded;
    }

    private static String join(List<String> cells) {
        return "| " + String.join(" | ", cells) + " |";
    }

    /** Counts code points, as Python does, so that an emoji has length 1 and not 2. */
    private static int length(String text) {
        return text.codePointCount(0, text.length());
    }
}
