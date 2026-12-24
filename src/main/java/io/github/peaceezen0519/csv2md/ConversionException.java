package io.github.peaceezen0519.csv2md;

/** The input could not be converted. The message is shown to the user as it is. */
final class ConversionException extends Exception {
    private static final long serialVersionUID = 1L;

    ConversionException(String message) {
        super(message);
    }
}
