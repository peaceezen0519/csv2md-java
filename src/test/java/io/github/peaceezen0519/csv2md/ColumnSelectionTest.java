package io.github.peaceezen0519.csv2md;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ColumnSelectionTest {
    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            textBlock =
                    """
                    1               | b
                    2,0,0           | caa
                    0-1             | ab
                    1-100           | bc
                    1-9999999999999 | bc
                    2-1             | ''
                    7               | ''
                    """)
    void select(String columns, String expected) {
        var selected = ColumnSelection.parse(columns).select(List.of("a", "b", "c"));
        assertEquals(expected, String.join("", selected));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "x", "-1", "1-", "1,,2", " 1", "0-1-2", "1.5"})
    void rejects(String columns) {
        assertThrows(IllegalArgumentException.class, () -> ColumnSelection.parse(columns));
    }
}
