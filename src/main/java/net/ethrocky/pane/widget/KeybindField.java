package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Focus;
import net.ethrocky.pane.core.PaneKeys;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

import java.util.function.IntFunction;

/** Keybind capture: click to arm, press a key to bind it. The bound value is a
 *  GLFW keycode in a {@code State<Integer>} (−1 = unbound). While armed, ESCAPE
 *  cancels (keeps the old bind) and BACKSPACE/DELETE unbinds. Given focus by TAB,
 *  Enter or Space arms it and ESCAPE lets go of the keyboard.
 *
 *  Key display names come from a swappable resolver so core stays headless:
 *  the runtime installs a localised one at client init; the built-in fallback
 *  covers letters, digits, F-keys and the navigation cluster. */
public class KeybindField extends Component {

    private static IntFunction<String> keyNames = KeybindField::defaultName;

    /** Runtime hook: replace the key-name resolver (e.g. with localised names). It applies to
     *  every KeybindField from the next frame.
     *  @param resolver maps a GLFW keycode, or -1 for unbound, to the text shown; null restores
     *                  the built-in English names */
    public static void setKeyNames(IntFunction<String> resolver) {
        keyNames = resolver != null ? resolver : KeybindField::defaultName;
    }

    private final State<Integer> key;
    private boolean arming;

    private KeybindField(State<Integer> key) {
        this.key = key;
    }

    /** A field showing the name of the key in {@code key}, at least 90 pixels wide.
     *  @param key the bound GLFW keycode; -1 or null means unbound
     *  @return a new keybind field */
    public static KeybindField of(State<Integer> key) {
        return new KeybindField(key);
    }

    /** Whether the field is waiting for a key press. Code with its own key handling can check
     *  it to stay out of the way while a bind is being captured.
     *  @return true from the click (or key) that arms it until a key is pressed or focus moves away */
    public boolean arming() {
        return arming;
    }

    /** True while the field and every container around it are enabled. */
    @Override
    public boolean focusable() {
        return isEffectivelyEnabled();   // a disabled field is skipped by TAB, like the text fields
    }

    /** The style's width, or the text now showing plus 16 pixels but at least 90, by one text line
     *  plus 8. The style's height is not used. */
    @Override
    public Size measure(TextMeasurer tm) {
        int w = style.width != null ? style.width : Math.max(90, tm.width(text()) + 16);
        return new Size(w, tm.height() + 8);
    }

    /** A press with any mouse button takes the keyboard and arms the field. Mouse buttons themselves
     *  cannot be bound. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        if (e.kind() == UiEvent.Kind.DOWN && e.inside(bounds)) {
            Focus.request(this);
            arming = true;
            return true;
        }
        return false;
    }

    /** A targeting label arms the field, as a click on it does. */
    @Override
    public boolean activate() {
        if (!focusable()) return false;
        Focus.request(this);
        arming = true;
        return true;
    }

    /** Disarms the field. The bound key stays as it was. */
    @Override
    protected void focusLost() {
        arming = false;
    }

    /** While armed every key is consumed, TAB included, and ends the capture; the field then lets go
     *  of the keyboard. While focused but not armed, only Enter, Space and Escape are consumed. */
    @Override
    public boolean onKey(UiEvent.Key e) {
        if (!arming) {
            // Focused by TAB but not armed: Enter or Space arms it, ESC lets go of the keyboard,
            // and anything else is left to the host, so TAB moves on.
            if (!focused()) return false;
            switch (e.key()) {
                case PaneKeys.ENTER, PaneKeys.KP_ENTER, PaneKeys.SPACE -> arming = true;
                case PaneKeys.ESCAPE -> Focus.clear();
                default -> {
                    return false;
                }
            }
            return true;
        }
        if (e.key() == PaneKeys.ESCAPE) {
            // cancel: keep the old bind
        } else if (e.key() == PaneKeys.BACKSPACE || e.key() == PaneKeys.DELETE) {
            key.set(-1);
        } else {
            key.set(e.key());
        }
        arming = false;
        Focus.clear();
        return true;
    }

    /** Draws the key's name centred in the box, or "Press a key" in the accent colour while armed.
     *  It looks the same while disabled, and the style's background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        // Never shows as armed without the keyboard (focusLost normally sees to that).
        if (arming && !focused()) arming = false;
        r.fill(bounds, theme.surfaceRaised());
        r.border(bounds, arming ? theme.accent() : hovered ? theme.text() : theme.border(), 1);
        String s = text();
        int ty = bounds.y() + (bounds.h() - r.height()) / 2;
        r.text(s, bounds.x() + (bounds.w() - r.width(s)) / 2, ty, arming ? theme.accent() : theme.text());
    }

    private String text() {
        return arming ? "Press a key..." : keyNames.apply(keyOrUnbound());
    }

    /** The bound code, with a blank (null) state reading as unbound. */
    private int keyOrUnbound() {
        Integer code = key.get();
        return code == null ? -1 : code;
    }

    /** Headless fallback names, GLFW codes. */
    static String defaultName(int code) {
        if (code < 0) return "None";
        if (code >= 'A' && code <= 'Z') return String.valueOf((char) code);
        if (code >= '0' && code <= '9') return String.valueOf((char) code);
        if (code >= 290 && code <= 314) return "F" + (code - 289);
        return switch (code) {
            case 32 -> "Space";
            case PaneKeys.ENTER -> "Enter";
            case PaneKeys.TAB -> "Tab";
            case PaneKeys.BACKSPACE -> "Backspace";
            case PaneKeys.DELETE -> "Delete";
            case PaneKeys.LEFT -> "Left";
            case PaneKeys.RIGHT -> "Right";
            case PaneKeys.UP -> "Up";
            case PaneKeys.DOWN -> "Down";
            case PaneKeys.HOME -> "Home";
            case PaneKeys.END -> "End";
            case 340 -> "Left Shift";
            case 341 -> "Left Ctrl";
            case 342 -> "Left Alt";
            case 344 -> "Right Shift";
            case 345 -> "Right Ctrl";
            case 346 -> "Right Alt";
            default -> "Key " + code;
        };
    }
}
