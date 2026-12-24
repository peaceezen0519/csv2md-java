package io.github.peaceezen0519.csv2md;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CsvParserTest {
    private static List<List<String>> parse(String text) throws ConversionException {
        return CsvParser.parse(text, ",", "\"");
    }

    @Test
    void splitsRowsAndFields() throws ConversionException {
        assertEquals(List.of(List.of("a", "b"), List.of("1", "")), parse("a,b\n1,\n"));
    }

    @Test
    void lastLineBreakIsOptional() throws ConversionException {
        assertEquals(parse("a,b\n"), parse("a,b"));
    }

    @Test
    void emptyLinesAreEmptyRows() throws ConversionException {
        assertEquals(List.of(List.of("a"), List.of(), List.of("b")), parse("a\n\nb\n"));
        assertEquals(List.of(), parse(""));
    }

    @Test
    void quotedFieldsMayHoldDelimitersQuotesAndLineBreaks() throws ConversionException {
        assertEquals(List.of(List.of("a,b", "c\"d", "e\nf")), parse("\"a,b\",\"c\"\"d\",\"e\nf\"\n"));
    }

    @Test
    void toleratesMisplacedQuotes() throws ConversionException {
        assertEquals(List.of(List.of("a\"b", "cd")), parse("a\"b,\"c\"d\n"));
        assertEquals(List.of(List.of("a\nb,c")), parse("\"a\nb,c"));
    }

    @Test
    void customDelimiterAndQuote() throws ConversionException {
        assertEquals(
                List.of(List.of("a", "b😀c")), CsvParser.parse("a😀'b😀c'\n", "😀", "'"));
    }

    @Test
    void rejectsTextAfterACarriageReturn() {
        assertThrows(ConversionException.class, () -> parse("a\rb\n"));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '~',
            quoteCharacter = '`',
            textBlock =
                    """
                    ;; ~ '  ~ "delimiter" must be a unicode character, not a string of length 2
                    ;  ~ `` ~ "quotechar" must be a unicode character or None, not a string of length 0
                    ;  ~ ;  ~ bad delimiter or quotechar value
                    """)
    void rejectsBadDelimiterOrQuote(String delimiter, String quote, String message) {
        var e =
                assertThrows(
                        ConversionException.class, () -> CsvParser.parse("a", delimiter, quote));
        assertEquals(message, e.getMessage());
    }
}
