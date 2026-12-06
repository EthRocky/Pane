package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** Clickable colour square for palettes, colour history or any "pick this colour" row. The
 *  border turns to the theme accent on hover. */
public class Swatch extends Component {
    private static final Runnable NOTHING = () -> {};

    private int rgb;
    private Runnable onClick = NOTHING;
    private int size = 12;

    private Swatch(int rgb) {
        this.rgb = rgb;
    }

    /** A 12 by 12 swatch of one colour.
     *  @param rgb the colour as 0xRRGGBB; any alpha bits are ignored and it is drawn opaque
     *  @return a new swatch */
    public static Swatch of(int rgb) {
        return new Swatch(rgb);
    }

    /** Sets what runs when the swatch is pressed with any mouse button. It fires on the press,
     *  not the release. Replaces the previous action; the default does nothing.
     *  @param action the action to run, or null for nothing
     *  @return this swatch, for chaining */
    public Swatch onClick(Runnable action) {
        this.onClick = action == null ? NOTHING : action;
        return this;
    }

    /** Sets the side length of the square.
     *  @param px the size in GUI pixels; anything under 4 becomes 4
     *  @return this swatch, for chaining */
    public Swatch size(int px) {
        this.size = Math.max(4, px);
        invalidate();
        return this;
    }

    /** Changes the colour shown, from the next frame.
     *  @param rgb the colour as 0xRRGGBB; any alpha bits are ignored
     *  @return this swatch, for chaining */
    public Swatch color(int rgb) {
        this.rgb = rgb;
        return this;
    }

    /** The colour this swatch shows.
     *  @return the colour exactly as it was last set, alpha bits included */
    public int color() {
        return rgb;
    }

    /** A square of the side set by {@link #size(int)}, 12 pixels by default. The style's size is
     *  not used. */
    @Override
    public Size measure(TextMeasurer tm) {
        return new Size(size, size);
    }

    /** A press with any mouse button on the swatch runs the click action at once and is consumed. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        if (e.kind() == UiEvent.Kind.DOWN && e.inside(bounds)) {
            onClick.run();
            return true;
        }
        return false;
    }

    /** Fills the square with the colour, drawn opaque, inside a border that turns to the accent
     *  colour on hover. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        r.fill(bounds, 0xFF000000 | rgb);
        r.border(bounds, hovered ? theme.accent() : theme.border(), 1);
    }
}
