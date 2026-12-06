package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Focus;
import net.ethrocky.pane.core.PaneKeys;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** Multi-line text field bound to a State. Enter inserts a newline (there is no submit:
 *  the bound State updates as you type); up/down move between lines; escape releases focus
 *  and TAB moves it on. Click positions the caret at the nearest character. */
public class TextArea extends Component {
    private final State<String> text;
    private int caret;
    private int visibleRows = 4;
    private int scrollRow;

    private TextArea(State<String> text) {
        this.text = text;
        this.caret = text.get().length();
        text.onChange(v -> caret = Math.min(caret, v.length()));
    }

    /** A text area 160 pixels wide by default (a style width replaces it) that edits
     *  {@code text}. Lines do not wrap; text wider than the field is clipped.
     *  @param text the bound value; it must not hold null. Changes made elsewhere show at once
     *  @return a new text area */
    public static TextArea of(State<String> text) {
        return new TextArea(text);
    }

    /** Height in text rows. Default 4. The area scrolls to keep the caret's line in view.
     *  @param rows the number of visible lines; anything under 1 becomes 1
     *  @return this text area, for chaining */
    public TextArea rows(int rows) {
        this.visibleRows = Math.max(1, rows);
        invalidate();
        return this;
    }

    /** A disabled area can neither be clicked nor tabbed into. */
    @Override
    public boolean focusable() {
        return isEffectivelyEnabled();
    }

    /** The style's width, or 160 pixels, by the height of the visible rows. The style's height is
     *  not used; set {@link #rows(int)} instead. */
    @Override
    public Size measure(TextMeasurer tm) {
        return new Size(style.width != null ? style.width : 160,
                visibleRows * (tm.height() + 1) + 6);
    }

    private String[] lines() {
        return text.get().split("\n", -1);
    }

    /** Caret as {row, column}. */
    private int[] caretRowCol() {
        String s = text.get();
        int row = 0, lineStart = 0;
        for (int i = 0; i < caret && i < s.length(); i++) {
            if (s.charAt(i) == '\n') {
                row++;
                lineStart = i + 1;
            }
        }
        return new int[]{row, caret - lineStart};
    }

    private int indexOf(int row, int col) {
        String[] lines = lines();
        row = Math.max(0, Math.min(lines.length - 1, row));
        col = Math.max(0, Math.min(lines[row].length(), col));
        int index = 0;
        for (int i = 0; i < row; i++) index += lines[i].length() + 1;
        return index + col;
    }

    /** A press with any mouse button takes the keyboard at once; the caret moves at the next paint,
     *  when text can be measured. The wheel is not used. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        if (e.kind() != UiEvent.Kind.DOWN || !e.inside(bounds) || !isEffectivelyEnabled()) return false;
        Focus.request(this);
        pendingClick = new double[]{e.x(), e.y()};
        return true;
    }

    /** Click position, resolved at paint time when a text measurer is available. */
    private double[] pendingClick;

    /** Moves an index that falls between the two halves of a surrogate pair back to the start of
     *  the pair, so the caret never splits an emoji. */
    private static int snap(String s, int i) {
        if (i > 0 && i < s.length() && Character.isLowSurrogate(s.charAt(i))
                && Character.isHighSurrogate(s.charAt(i - 1))) {
            return i - 1;
        }
        return i;
    }

    /** Consumes every key but TAB while the area has the keyboard and is enabled, so game binds
     *  cannot fire while typing. The caret, Backspace and Delete move by whole characters, so an
     *  emoji is never split. Copy, cut and paste are not handled. */
    @Override
    public boolean onKey(UiEvent.Key e) {
        if (!focused() || !isEffectivelyEnabled()) return false;
        String s = text.get();
        caret = Math.max(0, Math.min(caret, s.length()));
        int[] rc = caretRowCol();
        switch (e.key()) {
            case PaneKeys.BACKSPACE -> {
                if (caret > 0) {
                    int end = caret;
                    caret = s.offsetByCodePoints(end, -1);
                    text.set(s.substring(0, caret) + s.substring(end));
                }
            }
            case PaneKeys.DELETE -> {
                if (caret < s.length()) text.set(s.substring(0, caret) + s.substring(s.offsetByCodePoints(caret, 1)));
            }
            case PaneKeys.LEFT -> caret = caret > 0 ? s.offsetByCodePoints(caret, -1) : 0;
            case PaneKeys.RIGHT -> caret = caret < s.length() ? s.offsetByCodePoints(caret, 1) : s.length();
            case PaneKeys.UP -> caret = snap(s, indexOf(rc[0] - 1, rc[1]));
            case PaneKeys.DOWN -> caret = snap(s, indexOf(rc[0] + 1, rc[1]));
            case PaneKeys.HOME -> caret = indexOf(rc[0], 0);
            case PaneKeys.END -> caret = indexOf(rc[0], Integer.MAX_VALUE);
            case PaneKeys.ENTER, PaneKeys.KP_ENTER -> {
                text.set(s.substring(0, caret) + "\n" + s.substring(caret));
                caret++;
            }
            case PaneKeys.ESCAPE -> Focus.clear();
            case PaneKeys.TAB -> {
                return false;   // the host moves focus to the next field
            }
            default -> { }
        }
        return true;
    }

    /** Inserts the character at the caret and writes the State. Control characters (code points
     *  under 32) are not consumed. There is no length limit. */
    @Override
    public boolean onChar(UiEvent.Char e) {
        if (!focused() || !isEffectivelyEnabled() || e.codepoint() < 32) return false;
        String s = text.get();
        String inserted = new String(Character.toChars(e.codepoint()));
        text.set(s.substring(0, caret) + inserted + s.substring(caret));
        caret += inserted.length();
        return true;
    }

    /** Draws the visible lines and a blinking caret while focused. It also moves the caret for a
     *  waiting click and scrolls to the caret's line. Colours come from the theme; the style's
     *  background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        boolean enabled = isEffectivelyEnabled();
        r.fill(bounds, theme.surface());
        r.border(bounds, !enabled ? theme.borderDisabled()
                : focused() ? theme.accent()
                : hovered ? theme.textDim()
                : theme.border(), 1);

        int lineH = r.height() + 1;
        String[] lines = lines();
        int[] rc = caretRowCol();

        if (!enabled) pendingClick = null;   // a click that lost the race to enabled(false)
        if (pendingClick != null) {
            int row = Math.max(0, Math.min(lines.length - 1,
                    scrollRow + (int) ((pendingClick[1] - bounds.y() - 3) / lineH)));
            String line = lines[row];
            int col = line.length();
            for (int i = 0; i <= line.length(); i++) {
                if (bounds.x() + 4 + r.width(line.substring(0, i)) >= pendingClick[0]) {
                    col = i;
                    break;
                }
            }
            caret = snap(text.get(), indexOf(row, col));
            rc = caretRowCol();
            pendingClick = null;
        }

        // Follow the caret vertically.
        if (rc[0] < scrollRow) scrollRow = rc[0];
        if (rc[0] >= scrollRow + visibleRows) scrollRow = rc[0] - visibleRows + 1;
        scrollRow = Math.max(0, Math.min(scrollRow, Math.max(0, lines.length - visibleRows)));

        r.pushClip(bounds.inset(1));
        for (int i = 0; i < visibleRows; i++) {
            int row = scrollRow + i;
            if (row >= lines.length) break;
            int ty = bounds.y() + 3 + i * lineH;
            r.text(lines[row], bounds.x() + 4, ty, enabled ? theme.text() : theme.textDisabled());
            if (enabled && focused() && row == rc[0] && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cx = bounds.x() + 4 + r.width(lines[row].substring(0, Math.min(rc[1], lines[row].length())));
                r.fill(new Rect(cx, ty - 1, 1, r.height() + 1), theme.accent());
            }
        }
        r.popClip();
    }
}
