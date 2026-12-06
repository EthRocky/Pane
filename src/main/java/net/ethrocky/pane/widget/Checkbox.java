package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** Square tick box with a label to its right, bound to a boolean State. A press with any
 *  mouse button followed by a release over it flips the State; the box and its label both
 *  count as the hit area. */
public class Checkbox extends Component {
    private final String label;
    private final State<Boolean> checked;
    private boolean pressed;

    private Checkbox(String label, State<Boolean> checked) {
        this.label = label;
        this.checked = checked;
    }

    /** A checkbox that reads and writes {@code checked}. It shows the State's value on every
     *  paint, so changes made elsewhere appear straight away.
     *  @param label the text beside the box
     *  @param checked the bound value; it must not hold null
     *  @return a new checkbox */
    public static Checkbox of(String label, State<Boolean> checked) {
        return new Checkbox(label, checked);
    }

    /** A square box one text line high, a 4 pixel gap and the label. The style's size is not used. */
    @Override
    public Size measure(TextMeasurer tm) {
        int box = tm.height();
        return new Size(box + 4 + tm.width(label), box);
    }

    /** A press with any mouse button arms the checkbox and a release over it flips the State; the
     *  release is consumed wherever it lands while the checkbox is armed. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        switch (e.kind()) {
            case DOWN -> {
                if (e.inside(bounds) && isEffectivelyEnabled()) {
                    pressed = true;
                    return true;
                }
            }
            case UP -> {
                if (pressed) {
                    pressed = false;
                    if (e.inside(bounds) && isEffectivelyEnabled()) checked.set(!checked.get());
                    return true;
                }
            }
            default -> { }
        }
        return false;
    }

    /** Disarms a press, so a release that arrives later cannot flip the State. */
    @Override
    protected void interrupt() {
        pressed = false;
    }

    /** Draws the box, filled with the accent colour while checked, and the label beside it, greyed
     *  while disabled. The style's background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        boolean enabled = isEffectivelyEnabled();
        if (!enabled) pressed = false;
        int box = bounds.h();
        Rect boxRect = new Rect(bounds.x(), bounds.y(), box, box);
        r.fill(boxRect, theme.surfaceRaised());
        r.border(boxRect, !enabled ? theme.borderDisabled()
                : hovered ? theme.accent()
                : theme.border(), 1);
        if (checked.get()) r.fill(boxRect.inset(2), enabled ? theme.accent() : theme.textDisabled());
        int y = bounds.y() + (bounds.h() - r.height()) / 2;
        r.text(label, bounds.x() + box + 4, y, enabled ? theme.text() : theme.textDisabled());
    }
}
