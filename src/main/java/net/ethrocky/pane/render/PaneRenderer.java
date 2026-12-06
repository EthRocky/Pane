package net.ethrocky.pane.render;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.style.TextureRegion;

/** Everything a widget may draw with. The only implementation that touches
 *  Minecraft is McRenderer; keeping this interface pure keeps core headless. All
 *  coordinates are GUI-scaled pixels, and calls are only valid on the render thread while
 *  a host is painting. */
public interface PaneRenderer extends Component.TextMeasurer {
    /** Fills {@code r} with one colour, given as 0xAARRGGBB; alpha blends over what is already drawn.
     *  @param r the area to fill
     *  @param argb the colour as 0xAARRGGBB */
    void fill(Rect r, int argb);

    /** Draws an outline {@code width} pixels thick along the inside of {@code r}'s edges, in one
     *  0xAARRGGBB colour. The middle is left as it was.
     *  @param r the outer edge of the outline
     *  @param argb the colour as 0xAARRGGBB
     *  @param width the line thickness in GUI pixels */
    void border(Rect r, int argb, int width);

    /** Draws {@code s} as one line with its top-left corner at (x, y), in a 0xAARRGGBB colour.
     *  Use {@link #width(String)} and {@link #height()} to measure it first.
     *  @param s the text, not null; it is not wrapped or clipped
     *  @param x left edge in GUI pixels
     *  @param y top edge in GUI pixels
     *  @param argb the colour as 0xAARRGGBB */
    void text(String s, int x, int y, int argb);

    /** Vertical gradient from topArgb at the rect's top edge to bottomArgb at its bottom.
     *  @param r the area to fill
     *  @param topArgb the colour along the top edge, as 0xAARRGGBB
     *  @param bottomArgb the colour along the bottom edge, as 0xAARRGGBB */
    void gradientV(Rect r, int topArgb, int bottomArgb);

    /** Limits drawing to {@code r}, inside any clip already set, until the matching
     *  {@link #popClip()}. Every push needs exactly one pop.
     *  @param r the area drawing stays inside */
    void pushClip(Rect r);

    /** Removes the clip set by the most recent {@link #pushClip(Rect)}, restoring the one before it. */
    void popClip();

    // ---- sprites + items ----
    // Default bodies throw rather than no-op: a renderer that cannot draw these must
    // fail loudly instead of silently producing blank chrome.

    /** Draws {@code region} of its sheet at (x, y), scaled to w×h (pass the region's own
     *  size for a 1:1 blit). The sheet id is "namespace:path", which McRenderer resolves.
     *  The default throws {@link UnsupportedOperationException}.
     *  @param region the part of a texture sheet to draw
     *  @param x left edge in GUI pixels
     *  @param y top edge in GUI pixels
     *  @param w drawn width in GUI pixels
     *  @param h drawn height in GUI pixels */
    default void blit(TextureRegion region, int x, int y, int w, int h) {
        throw new UnsupportedOperationException("this renderer cannot draw textures");
    }

    /** Draws an item stack (an {@code ItemStack}, typed as Object so core stays headless)
     *  at (x, y) in the standard 16×16 slot size. The default throws
     *  {@link UnsupportedOperationException}.
     *  @param itemStack the stack to draw; McRenderer draws nothing for null or an empty stack
     *  @param x left edge in GUI pixels
     *  @param y top edge in GUI pixels */
    default void item(Object itemStack, int x, int y) {
        throw new UnsupportedOperationException("this renderer cannot draw items");
    }

    /** The count / durability overlay for an item drawn at (x, y). {@code countText} null
     *  draws the stack's own count. The default throws {@link UnsupportedOperationException}.
     *  @param itemStack the stack the overlay belongs to; McRenderer draws nothing for null or
     *                   an empty stack
     *  @param x left edge of the item in GUI pixels
     *  @param y top edge of the item in GUI pixels
     *  @param countText text to draw instead of the count, or null */
    default void itemDecorations(Object itemStack, int x, int y, String countText) {
        throw new UnsupportedOperationException("this renderer cannot draw items");
    }
}
