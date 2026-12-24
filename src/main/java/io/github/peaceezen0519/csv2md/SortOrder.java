package io.github.peaceezen0519.csv2md;

import java.util.Comparator;
import java.util.List;

/**
 * The order asked for with {@code --sort-by}, such as {@code 2} or {@code 2:desc}.
 *
 * @param column the column to sort by, counted from the end if negative
 */
record SortOrder(int column, boolean descending) {
    private static final String DESCENDING = ":desc";

    /** @throws IllegalArgumentException if the text is not a column number */
    static SortOrder parse(String text) {
        boolean descending = text.endsWith(DESCENDING);
        String column =
                descending ? text.substring(0, text.length() - DESCENDING.length()) : text;
        try {
            return new SortOrder(PythonInt.parse(column), descending);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "expected a column number such as 2 or 2:desc but was '" + text + "'", e);
        }
    }

    /**
     * Sorts by value if the column holds only numbers, and otherwise by text, ignoring case. Rows
     * with equal cells keep their order. Blank cells come last in either direction.
     *
     * @param rows the rows without the header, which may differ in length
     * @param columnCount the number of columns, including any that only the header has
     */
    List<List<String>> sort(List<List<String>> rows, int columnCount) throws ConversionException {
        int index = column < 0 ? column + columnCount : column;
        if (index < 0 || index >= columnCount) {
            throw new ConversionException(
                    "Error: cannot sort by column " + column + ", as there are " + columnCount);
        }
        Comparator<String> byValue =
                NumericColumns.find(rows).contains(index)
                        ? Comparator.comparing(NumericColumns::value)
                        : String.CASE_INSENSITIVE_ORDER;
        Comparator<String> blankLast =
                Comparator.comparing(String::isEmpty)
                        .thenComparing(
                                (a, b) ->
                                        a.isEmpty()
                                                ? 0
                                                : descending
                                                        ? byValue.compare(b, a)
                                                        : byValue.compare(a, b));
        return rows.stream()
                .sorted(Comparator.comparing(row -> cell(row, index), blankLast))
                .toList();
    }

    private static String cell(List<String> row, int index) {
        return index < row.size() ? row.get(index).strip() : "";
    }
}
