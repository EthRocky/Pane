package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** A line of text. With {@link #target} it also works like an HTML label: clicking it activates the
 *  control it names. */
public class Label extends Component {
    private String text;
    private boolean dim;
    private Component target;

    private Label(String text) {
        this.text = text;
    }

    /** A label with fixed text.
     *  @param text the text to show, not null
     *  @return a new label */
    public static Label of(String text) {
        return new Label(text);
    }

    /** Live label: re-renders (and re-lays out, since width changes) on state change. The
     *  listener stays registered on the State for as long as the State lives.
     *  @param state supplies the text; its value must not be null
     *  @return a new label showing the current value */
    public static Label of(State<String> state) {
        Label l = new Label(state.get());
        state.onChange(v -> {
            l.text = v;
            l.invalidate();
        });
        return l;
    }

    /** Draws the text in the theme's dim text colour, for secondary text. A {@code fg}
     *  colour in the style still wins over both.
     *  @param dim true for the dim colour, false for the normal text colour (the default)
     *  @return this label, for chaining */
    public Label dim(boolean dim) {
        this.dim = dim;
        return this;
    }

    /** Clicking the label activates {@code target} ({@link Component#activate}): a Dropdown opens its
     *  list and a text field takes the keyboard. Null, the default, makes the label plain text.
     *  Only a left press on the label is used.
     *  @param target the control to activate, or null
     *  @return this label, for chaining */
    public Label target(Component target) {
        this.target = target;
        return this;
    }

    /** A left press on a label with a {@link #target} activates that control, and is consumed only
     *  if the control did something. A plain label takes no input. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        if (target != null && e.kind() == UiEvent.Kind.DOWN && e.button() == 0 && e.inside(bounds)) {
            return target.activate();
        }
        return false;
    }

    /** Exactly the text's width by one line. The style's size and padding are not used. */
    @Override
    public Size measure(TextMeasurer tm) {
        return new Size(tm.width(text), tm.height());
    }

    /** Draws the style's background and border, then the text at the left edge, centred
     *  vertically, in the style's {@code fg} colour or else the theme's text or dim colour. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        super.paintSelf(r, theme);
        int color = style.fg != null ? style.fg : (dim ? theme.textDim() : theme.text());
        int y = bounds.y() + (bounds.h() - r.height()) / 2;
        r.text(text, bounds.x(), y, color);
    }
}
