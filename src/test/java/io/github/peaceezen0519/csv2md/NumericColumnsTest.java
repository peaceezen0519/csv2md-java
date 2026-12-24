package io.github.peaceezen0519.csv2md;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NumericColumnsTest {
    @ParameterizedTest
    @ValueSource(
            strings = {
                "0", "12", "-3", "+4", "0.5", ".5", "5.", "1,234", "1,234,567.89", "7%", "6.02e23",
                "1E-9", " 8 "
            })
    void numbers(String cell) {
        assertEquals(List.of(0), NumericColumns.find(List.of(List.of(cell))));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "", " ", "x", "1x", "-", ".", "%", "e5", "1,23", "1,2345", "1.2.3", "2026-12-24",
                "10:30", "1 2", "1e99999"
            })
    void notNumbers(String cell) {
        assertEquals(List.of(), NumericColumns.find(List.of(List.of(cell))));
    }

    @Test
    void oneOtherCellIsEnoughToRuleAColumnOut() {
        assertEquals(
                List.of(1),
                NumericColumns.find(List.of(List.of("1", "2"), List.of("n/a", "3"))));
    }

    @Test
    void ignoresBlankAndMissingCells() {
        assertEquals(
                List.of(0, 2),
                NumericColumns.find(
                        List.of(List.of("1"), List.of(), List.of("", "", "5"), List.of("2", " "))));
    }

    @Test
    void noRows() {
        assertEquals(List.of(), NumericColumns.find(List.of()));
    }
}
