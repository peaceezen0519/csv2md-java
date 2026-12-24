package io.github.peaceezen0519.csv2md;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/** Finds the columns that hold numbers, for {@code --auto-align}. */
final class NumericColumns {
    /** Such as 12, -0.5, .5, 1,234.50, 7% and 6.02e23. */
    private static final Pattern NUMBER =
            Pattern.compile(
                    "[+-]?(?:(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d*)?|\\.\\d+)"
                            + "(?:[eE][+-]?\\d+)?%?");

    private NumericColumns() {}

    /**
     * Finds the columns with at least one number and nothing else but blank cells.
     *
     * @param rows the rows without the header, which may differ in length
     */
    static List<Integer> find(List<List<String>> rows) {
        int count = rows.stream().mapToInt(List::size).max().orElse(0);
        return IntStream.range(0, count).filter(i -> isNumeric(rows, i)).boxed().toList();
    }

    private static boolean isNumeric(List<List<String>> rows, int column) {
        boolean found = false;
        for (List<String> row : rows) {
            String cell = column < row.size() ? row.get(column).strip() : "";
            if (cell.isEmpty()) {
                continue;
            }
            if (!NUMBER.matcher(cell).matches()) {
                return false;
            }
            found = true;
        }
        return found;
    }
}
