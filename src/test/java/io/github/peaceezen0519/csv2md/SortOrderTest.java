package io.github.peaceezen0519.csv2md;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SortOrderTest {
    /** Sorts rows of one cell each, written with spaces in between. "_" is a blank cell. */
    private static String sort(String order, String cells) throws ConversionException {
        List<List<String>> rows =
                Stream.of(cells.split(" ")).map(cell -> List.of(cell.replace("_", ""))).toList();
        return String.join(
                " ",
                SortOrder.parse(order).sort(rows, 1).stream()
                        .map(row -> row.get(0).isEmpty() ? "_" : row.get(0))
                        .toList());
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            textBlock =
                    """
                    0      | 10 9 -1 1,000 .5         | -1 .5 9 10 1,000
                    0:desc | 10 9 -1 1,000 .5         | 1,000 10 9 .5 -1
                    0      | 2e3 50% 1 1e-9999        | 1e-9999 50% 1 2e3
                    0      | 10 9 x                   | 10 9 x
                    0      | pear Fig apple           | apple Fig pear
                    0:desc | pear Fig apple           | pear Fig apple
                    0      | b _ a _                  | a b _ _
                    0:desc | 1 _ 2                    | 2 1 _
                    0      | b B a A                  | a A b B
                    0:desc | b B a A                  | b B a A
                    """)
    void sorts(String order, String cells, String expected) throws ConversionException {
        assertEquals(expected, sort(order, cells));
    }

    @Test
    void shortRowsCountAsBlankAndKeepTheirOrder() throws ConversionException {
        assertEquals(
                List.of(List.of("c", "1"), List.of("b", "2"), List.of("a"), List.of()),
                new SortOrder(-1, false)
                        .sort(
                                List.of(
                                        List.of("a"),
                                        List.of("b", "2"),
                                        List.of(),
                                        List.of("c", "1")),
                                2));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, -3, Integer.MAX_VALUE, Integer.MIN_VALUE})
    void rejectsAMissingColumn(int column) {
        assertThrows(
                ConversionException.class,
                () -> new SortOrder(column, false).sort(List.of(List.of("a", "b")), 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "x", "1.5", ":desc", "1:asc", "1:desc:desc", "1,2"})
    void rejectsWrongText(String text) {
        assertThrows(IllegalArgumentException.class, () -> SortOrder.parse(text));
    }
}
