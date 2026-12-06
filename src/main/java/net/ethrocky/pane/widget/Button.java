package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Focus;
import net.ethrocky.pane.core.Modals;
import net.ethrocky.pane.core.PaneKeys;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** Push button with a centred text label. The action runs on release, and only when the press
 *  started on the button and the release lands on it too, so dragging off cancels a click.
 *  Any mouse button clicks it. Inside the open modal, such as a Dialog, TAB can also give it the
 *  keyboard, and then Enter or Space clicks it once per press, never again while the key is
 *  held, so a dialog can be answered without the mouse; {@link #keyboard(boolean)} turns that
 *  off. Everywhere else a button is mouse only: TAB passes it by, and Enter and Space are left
 *  to the host and the game. */
public class Button extends Component {
    private static final Runnable NOTHING = () -> {};

    private final String label;
    private Runnable onClick = NOTHING;
    private boolean pressed;
    private boolean keyboard = true;

    private Button(String label) {
        this.label = label;
    }

    /** A button sized to its label plus 6 pixels each side.
     *  @param label the text on the button, not null
     *  @return a new button that does nothing until {@link #onClick} is set */
    public static Button of(String label) {
        return new Button(label);
    }

    /** Sets what runs when the button is clicked, replacing the previous action. It runs on
     *  the client thread while the mouse or key event is handled.
     *  @param action the action to run, or null for nothing
     *  @return this button, for chaining */
    public Button onClick(Runnable action) {
        this.onClick = action == null ? NOTHING : action;
        return this;
    }

    /** Whether TAB can give the button the keyboard while it sits inside the open modal, so Enter
     *  or Space clicks it. On by default. Outside a modal the button is mouse only either way.
     *  @param on false to leave the button out of TAB order in a dialog too, mouse only
     *  @return this button, for chaining */
    public Button keyboard(boolean on) {
        this.keyboard = on;
        if (!on && focused()) Focus.clear();
        return this;
    }

    /** True while {@link #keyboard(boolean)} is on, as it is by default, the button sits inside the
     *  open modal ({@link Modals#current()}), and the button and every container around it are
     *  enabled. So TAB reaches a button in a dialog and passes over one in a window or screen. */
    @Override
    public boolean focusable() {
        return keyboard && inOpenModal() && isEffectivelyEnabled();
    }

    private boolean inOpenModal() {
        Component modal = Modals.current();
        return modal != null && isDescendantOf(modal);
    }

    /** The label's width plus 12 pixels by one text line plus 8. The style's width and height are
     *  not used. */
    @Override
    public Size measure(TextMeasurer tm) {
        return new Size(tm.width(label) + 12, tm.height() + 8);
    }

    /** A press with any mouse button arms the button and the release over it clicks; a release
     *  anywhere else only disarms it. Both are consumed while the button is armed. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        // The base routing already withholds events from a disabled subtree; the checks
        // here keep a press that straddles an enabled(false) call from ever clicking.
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
                    if (e.inside(bounds) && isEffectivelyEnabled()) onClick.run();
                    return true;
                }
            }
            default -> { }
        }
        return false;
    }

    /** With the keyboard inside the open modal, a press of Enter (main or keypad) or Space clicks
     *  the button once; the key's repeats while it is held are taken without clicking again.
     *  Escape there is left to the host, so it closes a dismissable dialog at once. A button
     *  that holds the keyboard anywhere else, which only code can arrange, leaves Enter and Space
     *  to the host and lets go of the keyboard on Escape. Any other key, TAB included, is left
     *  to the host. */
    @Override
    public boolean onKey(UiEvent.Key e) {
        if (!focused() || !isEffectivelyEnabled()) return false;
        switch (e.key()) {
            case PaneKeys.ENTER, PaneKeys.KP_ENTER, PaneKeys.SPACE -> {
                if (!keyboard || !inOpenModal()) return false;   // mouse only outside a dialog
                if (!e.repeat()) onClick.run();
                return true;
            }
            case PaneKeys.ESCAPE -> {
                if (inOpenModal()) return false;
                Focus.clear();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Disarms a press, so a release that arrives later cannot click. */
    @Override
    protected void interrupt() {
        pressed = false;
    }

    /** Draws the button in theme colours: darker while pressed, with an accent border while hovered
     *  or focused, and greyed while disabled. The style's background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        if (!isEffectivelyEnabled()) {
            pressed = false;    // a press interrupted by enabled(false) must not stick
            r.fill(bounds, theme.surfaceRaised());
            r.border(bounds, theme.borderDisabled(), 1);
            paintLabel(r, theme.textDisabled());
            return;
        }
        r.fill(bounds, pressed ? theme.surface() : theme.surfaceRaised());
        r.border(bounds, hovered || focused() ? theme.accent() : theme.border(), 1);
        paintLabel(r, theme.text());
    }

    private void paintLabel(PaneRenderer r, int color) {
        int x = bounds.x() + (bounds.w() - r.width(label)) / 2;
        int y = bounds.y() + (bounds.h() - r.height()) / 2;
        r.text(label, x, y, color);
    }
}
