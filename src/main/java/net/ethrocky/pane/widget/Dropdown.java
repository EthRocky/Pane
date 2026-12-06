package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Focus;
import net.ethrocky.pane.core.PaneKeys;
import net.ethrocky.pane.core.Popups;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.layout.Flex;
import net.ethrocky.pane.core.style.Style;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

import java.util.List;

/** Selection box whose option list opens on the shared popup layer, so it floats
 *  above every window. The host closes it on click-away; clicking the box while
 *  open therefore closes it (the click-away fires first), and the next click
 *  reopens, a standard toggle feel without extra state.
 *  <p>
 *  It also works from the keyboard: Up and Down pick the previous or next option, Enter, Space or
 *  Alt+Down open the list, and with the list open Up and Down move through it, Home and End jump,
 *  Enter or Space choose and Escape closes it. TAB gives it the keyboard, and so does a click on
 *  the box or on a {@link Label#target Label that targets it}, which opens the list as well, so
 *  the keys work at once. The keyboard a click lent goes back when the list closes, unless a key
 *  was used in the meantime: then the dropdown keeps it, as after TAB, until ESC or a click
 *  elsewhere. Turn that off with {@link #keyboardOnClick(boolean)}. A list too tall for the
 *  screen scrolls. */
public class Dropdown extends Component {
    private final State<String> selected;
    private final List<String> options;
    private boolean keyboard = true;
    private boolean keyboardOnClick = true;
    /** True while a click or targeting label lent this dropdown the keyboard and no key has been
     *  used since: closing the list then gives the keyboard back. */
    private boolean lentByClick;
    /** The option the keyboard has reached in the open list. */
    private int keyIndex;

    private Dropdown(State<String> selected, List<String> options) {
        this.selected = selected;
        this.options = options;
    }

    /** A dropdown as wide as its longest option plus room for the arrow, unless the style
     *  sets a width. Picking an option writes its text to {@code selected}.
     *  @param selected the chosen option's text; the box shows whatever it holds, so it must
     *                  not hold null
     *  @param options the choices in order; the list is kept, not copied, and is read again
     *                 each time the list opens
     *  @return a new dropdown */
    public static Dropdown of(State<String> selected, List<String> options) {
        return new Dropdown(selected, options);
    }

    /** Whether TAB can give the dropdown the keyboard. On by default.
     *  @param on false to leave the dropdown out of TAB order, mouse only
     *  @return this dropdown, for chaining */
    public Dropdown keyboard(boolean on) {
        this.keyboard = on;
        return this;
    }

    /** Whether a click on the box, or on a {@link Label#target Label that targets it}, also lends
     *  the dropdown the keyboard, so Up, Down and Enter work on the list it opens. On by default.
     *  Off, only TAB gives it the keyboard. Nothing changes while {@link #keyboard(boolean)} is off.
     *  @param on false to keep clicks from taking the keyboard
     *  @return this dropdown, for chaining */
    public Dropdown keyboardOnClick(boolean on) {
        this.keyboardOnClick = on;
        return this;
    }

    /** Opens the option list under the box, as clicking it does; does nothing while disabled or
     *  with no options, since an empty list would show only a sliver of frame.
     *  It replaces any other open popup and uses the bounds from the last layout. Unlike a click
     *  it does not move the keyboard. */
    public void open() {
        if (!isEffectivelyEnabled() || options.isEmpty()) return;
        keyIndex = Math.max(0, options.indexOf(selected.get()));
        Popups.open(new OptionList(this, bounds.w()), bounds.x(), bounds.bottom() + 1, this::listClosed);
    }

    /** Opens the list for a click on the box or a targeting label and, while some other widget or
     *  none has the keyboard, lends it to this dropdown. */
    private void openFromPointer() {
        open();   // first: replacing a list runs its close action, which may give a lent keyboard back
        if (isOpen() && keyboardOnClick && focusable() && !focused()) {
            Focus.request(this);
            lentByClick = true;
        }
    }

    /** The list has gone, however it went. A keyboard a click lent and no key has used goes back,
     *  so the keys reach the game or the host again. */
    private void listClosed() {
        if (lentByClick && focused()) Focus.clear();
        lentByClick = false;
    }

    /** Forgets that a click lent the keyboard, so closing the list has nothing to give back. */
    @Override
    protected void focusLost() {
        lentByClick = false;
    }

    /** True while this dropdown's list is the open popup.
     *  @return whether the option list is showing */
    public boolean isOpen() {
        return Popups.current() instanceof OptionList list && list.owner == this;
    }

    /** True while {@link #keyboard(boolean)} is on, as it is by default, the dropdown is enabled and
     *  it has at least one option. */
    @Override
    public boolean focusable() {
        return keyboard && isEffectivelyEnabled() && !options.isEmpty();
    }

    /** A targeting label opens the list and lends it the keyboard, as a click on the box does. */
    @Override
    public boolean activate() {
        if (!isEffectivelyEnabled()) return false;
        openFromPointer();
        return true;
    }

    /** With the list closed, Up, Down, Home and End write the value at once, except that Alt+Down
     *  opens the list; with it open they only
     *  move the mark until Enter or Space picks it. Escape with the list closed lets go of the
     *  keyboard. Any other key, TAB included, is left to the host. */
    @Override
    public boolean onKey(UiEvent.Key e) {
        if (!focused() || !isEffectivelyEnabled() || options.isEmpty()) return false;
        switch (e.key()) {
            case PaneKeys.ENTER, PaneKeys.KP_ENTER, PaneKeys.SPACE, PaneKeys.DOWN, PaneKeys.UP,
                 PaneKeys.HOME, PaneKeys.END, PaneKeys.ESCAPE -> {
                // A key used here keeps the keyboard when the list closes, as TAB focus does.
                lentByClick = false;
            }
            default -> {
                return false;
            }
        }
        boolean open = isOpen();
        int last = options.size() - 1;
        int current = options.indexOf(selected.get());   // -1 when the value is not in the list
        switch (e.key()) {
            case PaneKeys.ENTER, PaneKeys.KP_ENTER, PaneKeys.SPACE -> {
                if (e.repeat()) return true;   // one open or pick per press, however long it is held
                if (open) {
                    selected.set(options.get(Math.max(0, Math.min(last, keyIndex))));
                    Popups.close();
                } else {
                    open();
                }
                return true;
            }
            case PaneKeys.DOWN -> {
                if (open) showKeyIndex(Math.min(last, keyIndex + 1));
                else if ((e.modifiers() & UiEvent.ALT) != 0) open();
                else selected.set(options.get(current < 0 ? 0 : Math.min(last, current + 1)));
                return true;
            }
            case PaneKeys.UP -> {
                if (open) showKeyIndex(Math.max(0, keyIndex - 1));
                else selected.set(options.get(current < 0 ? 0 : Math.max(0, current - 1)));
                return true;
            }
            case PaneKeys.HOME, PaneKeys.END -> {
                int to = e.key() == PaneKeys.HOME ? 0 : last;
                if (open) showKeyIndex(to);
                else selected.set(options.get(to));
                return true;
            }
            case PaneKeys.ESCAPE -> {
                if (open) Popups.close();
                else Focus.clear();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Moves the keyboard mark in the open list and scrolls the list to keep it in view. */
    private void showKeyIndex(int index) {
        keyIndex = index;
        if (Popups.current() instanceof OptionList list && list.owner == this) list.reveal();
    }

    /** The style's width, or the longest option plus 24 pixels, by one text line plus 8. The style's
     *  height is not used. */
    @Override
    public Size measure(TextMeasurer tm) {
        int w;
        if (style.width != null) {
            w = style.width;
        } else {
            int max = 0;
            for (String o : options) max = Math.max(max, tm.width(o));
            w = max + 24;
        }
        return new Size(w, tm.height() + 8);
    }

    /** A press on the box with any mouse button opens the list. The wheel is not used. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        if (e.kind() == UiEvent.Kind.DOWN && e.inside(bounds) && isEffectivelyEnabled()) {
            openFromPointer();
            return true;
        }
        return false;
    }

    /** Draws the box, the chosen text and the arrow in theme colours, with an accent border while
     *  hovered or focused. The style's background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        boolean enabled = isEffectivelyEnabled();
        r.fill(bounds, theme.surfaceRaised());
        r.border(bounds, !enabled ? theme.borderDisabled()
                : hovered || focused() ? theme.accent()
                : theme.border(), 1);
        int ty = bounds.y() + (bounds.h() - r.height()) / 2;
        r.text(selected.get(), bounds.x() + 6, ty, enabled ? theme.text() : theme.textDisabled());
        r.text("v", bounds.right() - 6 - r.width("v"), ty, enabled ? theme.textDim() : theme.textDisabled());
    }

    /** The open list. A host gives it no more than the screen's height; when that is less than
     *  it measured, the rows scroll inside it by wheel or keyboard. */
    private static final class OptionList extends Component {
        private static final int WHEEL_STEP = 14;
        private final Dropdown owner;
        private int naturalH;
        private int scrollY;
        private boolean revealKey = true;   // opens with the current option in view

        OptionList(Dropdown owner, int width) {
            this.owner = owner;
            style(Style.empty().width(width).padding(2).gap(1));
            align(Flex.Align.STRETCH);
            for (int i = 0; i < owner.options.size(); i++) add(new OptionRow(owner, owner.options.get(i), i));
        }

        /** Scrolls the keyboard's option into view at the next layout. */
        void reveal() {
            revealKey = true;
            invalidate();
        }

        @Override
        public Size measure(TextMeasurer tm) {
            Size s = super.measure(tm);
            naturalH = s.h();
            return s;
        }

        @Override
        public void layout(Rect b, TextMeasurer tm) {
            int limit = Math.max(0, naturalH - b.h());
            scrollY = Math.max(0, Math.min(scrollY, limit));
            placeRows(b, tm);
            if (!revealKey) return;
            revealKey = false;
            int i = owner.keyIndex;
            if (limit == 0 || i < 0 || i >= children.size()) return;
            Rect row = children.get(i).bounds();
            int top = b.y() + pad();
            int bottom = b.bottom() - pad();
            int shift = 0;
            if (row.bottom() > bottom) shift = row.bottom() - bottom;
            if (row.y() - shift < top) shift = row.y() - top;
            if (shift != 0) {
                scrollY = Math.max(0, Math.min(scrollY + shift, limit));
                placeRows(b, tm);
            }
        }

        /** Lays the rows out at full height, moved up by the scroll, while the list keeps {@code b}. */
        private void placeRows(Rect b, TextMeasurer tm) {
            super.layout(new Rect(b.x(), b.y() - scrollY, b.w(), Math.max(b.h(), naturalH)), tm);
            bounds = b;
        }

        @Override
        protected boolean handleMouse(UiEvent.Mouse e) {
            if (e.kind() != UiEvent.Kind.SCROLL || !e.inside(bounds) || naturalH <= bounds.h()) return false;
            scrollY -= (int) Math.round(e.scrollY() * WHEEL_STEP);   // clamped at the next layout
            invalidate();
            return true;
        }

        @Override
        public void paint(PaneRenderer r, Theme theme) {
            if (naturalH <= bounds.h()) {
                super.paint(r, theme);
                return;
            }
            paintSelf(r, theme);
            r.pushClip(bounds.inset(1));
            for (Component c : children) c.paint(r, theme);
            r.popClip();
            // A thin bar on the right shows where the visible rows sit in the list.
            int track = bounds.h() - 2;
            int thumb = Math.min(track, Math.max(8, track * bounds.h() / naturalH));
            int y = bounds.y() + 1 + (int) ((track - thumb) * (scrollY / (double) (naturalH - bounds.h())));
            r.fill(new Rect(bounds.right() - 3, y, 2, thumb), theme.textDim());
        }

        @Override
        protected void paintSelf(PaneRenderer r, Theme theme) {
            r.fill(bounds, theme.surfaceRaised());
            r.border(bounds, theme.border(), 1);
        }
    }

    private static final class OptionRow extends Component {
        private final Dropdown owner;
        private final String option;
        private final int index;

        OptionRow(Dropdown owner, String option, int index) {
            this.owner = owner;
            this.option = option;
            this.index = index;
        }

        @Override
        public Size measure(TextMeasurer tm) {
            return new Size(tm.width(option) + 8, tm.height() + 4);
        }

        @Override
        protected boolean handleMouse(UiEvent.Mouse e) {
            if (e.kind() == UiEvent.Kind.DOWN && e.inside(bounds)) {
                // The list lives on the popup layer, outside the owner's subtree, so an
                // owner disabled while it was open closes it rather than selecting.
                if (owner.isEffectivelyEnabled()) owner.selected.set(option);
                Popups.close();
                return true;
            }
            return false;
        }

        @Override
        protected void paintSelf(PaneRenderer r, Theme theme) {
            boolean lit = hovered || (owner.focused() && owner.keyIndex == index);
            if (lit) r.fill(bounds, theme.accent());
            int ty = bounds.y() + (bounds.h() - r.height()) / 2;
            r.text(option, bounds.x() + 4, ty, lit ? theme.surface() : theme.text());
        }
    }
}
