package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** Horizontal slider bound to a float State. A press on the track jumps the handle there and
 *  a drag keeps following the cursor, even outside the track, until the button is released.
 *  The State is written on every move, so listeners see each step of a drag. */
public class Slider extends Component {
    private final State<Float> value;
    private final float min, max;
    private boolean dragging;

    private Slider(State<Float> value, float min, float max) {
        this.value = value;
        this.min = min;
        this.max = max;
    }

    /** A slider 120 pixels wide by default (a style width replaces it). The left end is
     *  {@code min} and the right end {@code max}; the value is not rounded to any step.
     *  @param value the bound value; a value outside the range draws clamped, and null draws
     *               at the left end
     *  @param min the value at the left end
     *  @param max the value at the right end
     *  @return a new slider */
    public static Slider of(State<Float> value, float min, float max) {
        return new Slider(value, min, max);
    }

    /** The style's width, or 120 pixels, by one text line plus 6. The style's height is not used. */
    @Override
    public Size measure(TextMeasurer tm) {
        return new Size(style.width != null ? style.width : 120, tm.height() + 6);
    }

    /** Ends a drag. The State keeps the last value the drag wrote. */
    @Override
    protected void interrupt() {
        dragging = false;
    }

    /** Any mouse button presses and drags. The wheel is not used, so it stays free for an enclosing
     *  scroller. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        switch (e.kind()) {
            case DOWN -> {
                if (e.inside(bounds) && isEffectivelyEnabled()) {
                    dragging = true;
                    setFromX(e.x());
                    return true;
                }
            }
            case MOVE -> {
                // A live drag follows the cursor even once it leaves the track.
                if (dragging) {
                    if (isEffectivelyEnabled()) setFromX(e.x());
                    return true;
                }
            }
            case UP -> {
                if (dragging) {
                    dragging = false;
                    return true;
                }
            }
            default -> { }
        }
        return false;
    }

    private void setFromX(double x) {
        double t = bounds.w() <= 0 ? 0 : (x - bounds.x()) / bounds.w();
        t = Math.max(0, Math.min(1, t));
        value.set(min + (float) t * (max - min));
    }

    private float fraction() {
        float range = max - min;
        Float v = value.get();   // null when a paired NumberField committed a blank
        float t = range == 0 || v == null ? 0 : (v - min) / range;
        return Math.max(0, Math.min(1, t));
    }

    /** Draws the track, its filled part and the handle in theme colours, greyed while disabled. The
     *  style's background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        boolean enabled = isEffectivelyEnabled();
        if (!enabled) dragging = false;     // a drag cut short by enabled(false) lets go
        int trackY = bounds.y() + bounds.h() / 2 - 1;
        r.fill(new Rect(bounds.x(), trackY, bounds.w(), 2), enabled ? theme.border() : theme.borderDisabled());
        int fillW = Math.round(bounds.w() * fraction());
        if (fillW > 0) r.fill(new Rect(bounds.x(), trackY, fillW, 2), enabled ? theme.accent() : theme.textDisabled());
        int handleX = bounds.x() + Math.max(0, Math.min(bounds.w() - 4, fillW - 2));
        r.fill(new Rect(handleX, bounds.y(), 4, bounds.h()),
                !enabled ? theme.textDisabled()
                        : hovered || dragging ? theme.accent()
                        : theme.text());
    }
}
