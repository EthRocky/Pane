package net.ethrocky.pane.core;

/** A width and height in GUI pixels, as returned by {@link Component#measure}.
 *
 *  @param w width in GUI pixels
 *  @param h height in GUI pixels */
public record Size(int w, int h) {
    /** A size of 0 by 0, for components that take no space. */
    public static final Size ZERO = new Size(0, 0);
}
