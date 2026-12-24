package io.github.peaceezen0519.csv2md;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** The columns named by {@code --columns}, such as {@code 0,3-5,7}. */
final class ColumnSelection {
    private static final Pattern DIGITS = Pattern.compile("\\p{Nd}+");

    /** Both ends are included. The range is empty if {@code last} is before {@code first}. */
    private record Range(int first, int last) {}

    private final List<Range> ranges;

    private ColumnSelection(List<Range> ranges) {
        this.ranges = ranges;
    }

    /** @throws IllegalArgumentException if any part is not a number or a range */
    static ColumnSelection parse(String text) {
        List<Range> ranges = new ArrayList<>();
        for (String part : text.split(",", -1)) {
            ranges.add(parseRange(part));
        }
        return new ColumnSelection(ranges);
    }

    private static Range parseRange(String part) {
        try {
            int dash = part.indexOf('-');
            if (dash >= 0) {
                return new Range(
                        PythonInt.parse(part.substring(0, dash)),
                        PythonInt.parse(part.substring(dash + 1)));
            }
            if (DIGITS.matcher(part).matches()) {
                int column = PythonInt.parse(part);
                return new Range(column, column);
            }
        } catch (NumberFormatException e) {
            // Reported below
        }
        throw new IllegalArgumentException(
                "Invalid column identifier \"" + part + "\". Must be non-negative integer or range"
                        + " of non-negative integers separated by \"-\".");
    }

    /** Picks the selected cells in the order they were asked for, skipping any that don't exist. */
    List<String> select(List<String> row) {
        List<String> selected = new ArrayList<>();
        for (Range range : ranges) {
            int last = Math.min(range.last(), row.size() - 1);
            for (int i = Math.max(range.first(), 0); i <= last; i++) {
                selected.add(row.get(i));
            }
        }
        return selected;
    }
}
