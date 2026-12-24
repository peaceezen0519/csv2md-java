package io.github.peaceezen0519.csv2md;

import java.math.BigInteger;
import java.util.regex.Pattern;

/** Parses whole numbers as Python's {@code int()} does. */
final class PythonInt {
    private static final Pattern FORMAT = Pattern.compile("[+-]?\\p{Nd}+(_\\p{Nd}+)*");
    private static final BigInteger MIN = BigInteger.valueOf(Integer.MIN_VALUE);
    private static final BigInteger MAX = BigInteger.valueOf(Integer.MAX_VALUE);

    private PythonInt() {}

    /**
     * Allows surrounding spaces, underscores between digits, and digits from any script. Numbers
     * too big for an {@code int} become the nearest one, since no table has that many columns.
     *
     * @throws NumberFormatException if the text is not a whole number
     */
    static int parse(String text) {
        String number = text.strip();
        if (!FORMAT.matcher(number).matches()) {
            throw new NumberFormatException(text);
        }
        return new BigInteger(number.replace("_", "")).max(MIN).min(MAX).intValue();
    }
}
