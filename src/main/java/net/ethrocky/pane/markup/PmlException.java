package net.ethrocky.pane.markup;

/** Thrown when PML cannot be turned into a widget tree: malformed XML, an unknown element, a
 *  missing bind attribute, a state or action the {@link PmlContext} does not have or holds the
 *  wrong type for, or a markup file that cannot be read. Unchecked. */
public class PmlException extends RuntimeException {
    /** Creates the exception; {@code message} names the element or name at fault.
     *  @param message what went wrong */
    public PmlException(String message) {
        super(message);
    }

    /** Creates the exception with the parser or I/O error that caused it as {@code cause}.
     *  @param message what went wrong
     *  @param cause the underlying error */
    public PmlException(String message, Throwable cause) {
        super(message, cause);
    }
}
