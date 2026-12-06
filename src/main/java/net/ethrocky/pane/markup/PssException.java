package net.ethrocky.pane.markup;

/** Thrown when a PSS stylesheet cannot be parsed: an empty selector, a block without its
 *  opening brace, a declaration without a colon, an unknown property, or a value that is not
 *  an integer or a #RRGGBB or #AARRGGBB colour. Unchecked. */
public class PssException extends RuntimeException {
    /** Creates the exception; {@code message} describes the fault and quotes the text at fault.
     *  @param message what went wrong */
    public PssException(String message) {
        super(message);
    }
}
