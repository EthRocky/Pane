package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Focus;
import net.ethrocky.pane.core.PaneClipboard;
import net.ethrocky.pane.core.PaneKeys;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

import java.util.function.IntPredicate;

/** Single-line text field bound to a State. Click to focus; while focused it
 *  consumes every key but TAB (which the host uses to move focus on) so gameplay binds
 *  can't fire mid-typing. Copy, cut and paste take Ctrl, or Command on macOS, with Alt and Shift
 *  up, so AltGr characters type as characters. The caret, Backspace and Delete move by whole
 *  characters, so an emoji is never split. Typing and pasting
 *  both pass through the same gate: {@link #filter} decides which characters get in
 *  and {@link #maxLength} how many; {@link #placeholder} fills the box while empty. */
public class TextInput extends Component {
    private static final Runnable NOTHING = () -> {};

    private final State<String> text;
    private int caret;
    private Runnable onSubmit = NOTHING;
    private int scrollX;
    private IntPredicate filter = cp -> true;
    private int maxLength;              // <= 0: unlimited
    private String placeholder;
    private boolean clipboard = true;
    private boolean flattenPaste = true;
    private boolean releaseOnSubmit = true;

    /** For subclasses such as NumberField. The caret starts at the end of the current text,
     *  and a listener on {@code text} keeps it inside the value when it shrinks.
     *  @param text the bound value; it must not hold null */
    protected TextInput(State<String> text) {
        this.text = text;
        this.caret = text.get().length();
        // External writers may shrink the value under us.
        text.onChange(v -> caret = Math.min(caret, v.length()));
    }

    /** Grab keyboard focus with the caret at the end (subclasses decide when). */
    protected void takeFocus() {
        Focus.request(this);
        caret = text.get().length();
    }

    /** A field 140 pixels wide by default (a style width replaces it) that edits {@code text}.
     *  The State is written on every keystroke.
     *  @param text the bound value; it must not hold null. Changes made elsewhere show at once
     *  @return a new text field */
    public static TextInput of(State<String> text) {
        return new TextInput(text);
    }

    /** Sets what runs when Enter (main or keypad) is pressed in the field, replacing the previous action. The
     *  field then lets go of the keyboard, unless {@link #releaseOnSubmit(boolean)} is off. The
     *  default does nothing.
     *  @param action the action to run, or null for nothing
     *  @return this field, for chaining */
    public TextInput onSubmit(Runnable action) {
        this.onSubmit = action == null ? NOTHING : action;
        return this;
    }

    /** Whether Enter lets go of the keyboard after the submit action has run. Default true. Off,
     *  the field keeps the keyboard, so values can be entered one after another.
     *  @param on false to keep the keyboard after Enter
     *  @return this field, for chaining */
    public TextInput releaseOnSubmit(boolean on) {
        this.releaseOnSubmit = on;
        return this;
    }

    /** Whether Ctrl+C, Ctrl+X and Ctrl+V (Command on macOS) copy, cut and paste. There is no
     *  selection, so copy and cut take the whole text. Default true.
     *  @param on false to make those shortcuts do nothing
     *  @return this field, for chaining */
    public TextInput clipboard(boolean on) {
        this.clipboard = on;
        return this;
    }

    /** Whether a paste is trimmed and has each run of whitespace inside it turned into one space,
     *  as a single line wants. Default true. Off, a paste only loses its control characters, line
     *  breaks and tabs among them, which the field never takes.
     *  @param on false to paste the text as it is, less control characters
     *  @return this field, for chaining */
    public TextInput flattenPaste(boolean on) {
        this.flattenPaste = on;
        return this;
    }

    /** Which characters typing and pasting may insert; anything else is dropped without
     *  fuss. Control characters never get in regardless, so a filter only ever narrows.
     *  Default: everything printable. Null restores the default.
     *  @param codepointAllowed tests each Unicode code point; true lets it in
     *  @return this field, for chaining */
    public TextInput filter(IntPredicate codepointAllowed) {
        this.filter = codepointAllowed == null ? cp -> true : codepointAllowed;
        return this;
    }

    /** Most characters (code points) the field will take by typing or pasting; input past
     *  the limit is dropped. Zero or negative lifts the limit. Default unlimited. Values
     *  written to the State directly are not truncated: the limit is on the keyboard.
     *  @param max the limit in code points, or 0 or less for none
     *  @return this field, for chaining */
    public TextInput maxLength(int max) {
        this.maxLength = max;
        return this;
    }

    /** Dim hint painted while the text is empty, whether or not the field is focused.
     *  Null clears it.
     *  @param hint the hint text, or null
     *  @return this field, for chaining */
    public TextInput placeholder(String hint) {
        this.placeholder = hint;
        return this;
    }

    /** A disabled field can neither be clicked nor tabbed into. */
    @Override
    public boolean focusable() {
        return isEffectivelyEnabled();
    }

    /** The style's width, or 140 pixels, by one text line plus 8. The style's height is not used. */
    @Override
    public Size measure(TextMeasurer tm) {
        return new Size(style.width != null ? style.width : 140, tm.height() + 8);
    }

    /** A press with any mouse button takes the keyboard and puts the caret at the end of the text,
     *  wherever the press lands. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        if (e.kind() == UiEvent.Kind.DOWN && e.inside(bounds) && isEffectivelyEnabled()) {
            takeFocus();
            return true;
        }
        return false;
    }

    /** Consumes every key but TAB while the field has the keyboard and is enabled. Enter runs the
     *  submit action and then lets go of the keyboard; Escape lets go without it. Copy and cut take
     *  the whole text. A paste is trimmed and has each run of whitespace inside it turned into one
     *  space. {@link #releaseOnSubmit}, {@link #clipboard} and {@link #flattenPaste} turn those off. */
    @Override
    public boolean onKey(UiEvent.Key e) {
        if (!focused() || !isEffectivelyEnabled()) return false;
        String s = text.get();
        caret = Math.max(0, Math.min(caret, s.length()));
        switch (e.key()) {
            case PaneKeys.BACKSPACE -> {
                if (caret > 0) {
                    // By code point, so both halves of a surrogate pair (an emoji) go together.
                    int end = caret;
                    caret = s.offsetByCodePoints(end, -1);
                    text.set(s.substring(0, caret) + s.substring(end));
                }
            }
            case PaneKeys.DELETE -> {
                if (caret < s.length()) {
                    text.set(s.substring(0, caret) + s.substring(s.offsetByCodePoints(caret, 1)));
                }
            }
            case PaneKeys.LEFT -> caret = caret > 0 ? s.offsetByCodePoints(caret, -1) : 0;
            case PaneKeys.RIGHT -> caret = caret < s.length() ? s.offsetByCodePoints(caret, 1) : s.length();
            case PaneKeys.HOME -> caret = 0;
            case PaneKeys.END -> caret = s.length();
            case PaneKeys.ENTER, PaneKeys.KP_ENTER -> {
                onSubmit.run();
                // Only while the field still has it: the action may have moved the keyboard on.
                if (releaseOnSubmit && focused()) Focus.clear();
            }
            case PaneKeys.ESCAPE -> Focus.clear();
            case PaneKeys.TAB -> {
                return false;   // the host moves focus to the next field
            }
            // No selection model, so copy/cut act on the whole field, which is what a
            // name or number field wants anyway. Without the shortcut these fall through as before.
            case PaneKeys.C -> {
                if (clipboard && shortcut(e) && !s.isEmpty()) PaneClipboard.set(s);
            }
            case PaneKeys.X -> {
                if (clipboard && shortcut(e) && !s.isEmpty()) {
                    PaneClipboard.set(s);
                    text.set("");
                    caret = 0;
                }
            }
            case PaneKeys.V -> {
                if (clipboard && shortcut(e)) {
                    String pasted = PaneClipboard.get();
                    // Single-line field: flatten whatever whitespace rode in with the paste.
                    insert(flattenPaste ? pasted.replaceAll("\\s+", " ").trim() : pasted);
                }
            }
            default -> { }
        }
        return true;
    }

    /** GLFW's modifier bit for the Command key on macOS. */
    private static final int SUPER = 8;
    private static final boolean MAC = System.getProperty("os.name", "")
            .toLowerCase(java.util.Locale.ROOT).contains("mac");

    /** The shortcut modifier held on its own: Ctrl, and on macOS Command as well, as the game's own
     *  fields take it. Alt and Shift must be up, as the game's own shortcuts need: on Windows AltGr
     *  arrives as Ctrl and Alt together, and AltGr+X or AltGr+V types a character on many layouts. */
    private static boolean shortcut(UiEvent.Key e) {
        int m = e.modifiers();
        boolean ctrl = (m & UiEvent.CTRL) != 0 || (MAC && (m & SUPER) != 0);
        return ctrl && (m & (UiEvent.ALT | UiEvent.SHIFT)) == 0;
    }

    /** Inserts the character at the caret if the filter and the length limit let it in. Control
     *  characters (code points under 32) are not consumed. */
    @Override
    public boolean onChar(UiEvent.Char e) {
        if (!focused() || !isEffectivelyEnabled() || e.codepoint() < 32) return false;
        insert(new String(Character.toChars(e.codepoint())));
        return true;    // consumed even when filtered out: a focused field never leaks keys
    }

    /** Inserts at the caret whatever of {@code raw} passes the filter and fits under the
     *  length limit. This is the one path both typing and pasting take. */
    private void insert(String raw) {
        String s = text.get();
        int room = maxLength > 0 ? maxLength - s.codePointCount(0, s.length()) : Integer.MAX_VALUE;
        if (room <= 0) return;
        StringBuilder kept = new StringBuilder();
        for (int i = 0; i < raw.length() && room > 0; ) {
            int cp = raw.codePointAt(i);
            i += Character.charCount(cp);
            if (cp < 32 || !filter.test(cp)) continue;
            kept.appendCodePoint(cp);
            room--;
        }
        if (kept.isEmpty()) return;
        String inserted = kept.toString();
        text.set(s.substring(0, caret) + inserted + s.substring(caret));
        caret += inserted.length();
    }

    /** Draws the text scrolled sideways to keep the caret in view, or the hint while it is empty.
     *  While focused the caret blinks, half a second on and half a second off. Colours come from the
     *  theme; the style's background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        boolean enabled = isEffectivelyEnabled();
        r.fill(bounds, theme.surface());
        int borderColor = !enabled ? theme.borderDisabled()
                : focused() ? theme.accent()
                : hovered ? theme.textDim()
                : theme.border();
        r.border(bounds, borderColor, 1);

        String s = text.get();
        int caretX = r.width(s.substring(0, Math.min(caret, s.length())));
        int innerW = bounds.w() - 8;
        // Keep the caret inside the box: follow it when it runs off either edge.
        if (caretX - scrollX > innerW) scrollX = caretX - innerW;
        if (caretX - scrollX < 0) scrollX = caretX;

        int tx = bounds.x() + 4 - scrollX;
        int ty = bounds.y() + (bounds.h() - r.height()) / 2;
        r.pushClip(bounds.inset(1));
        if (s.isEmpty() && placeholder != null) {
            r.text(placeholder, bounds.x() + 4, ty, enabled ? theme.textDim() : theme.textDisabled());
        }
        r.text(s, tx, ty, enabled ? theme.text() : theme.textDisabled());
        if (enabled && focused() && (System.currentTimeMillis() / 500) % 2 == 0) {
            r.fill(new Rect(tx + caretX, ty - 1, 1, r.height() + 2), theme.accent());
        }
        r.popClip();
    }
}
