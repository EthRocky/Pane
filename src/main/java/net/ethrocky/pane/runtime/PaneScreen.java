package net.ethrocky.pane.runtime;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Focus;
import net.ethrocky.pane.core.Modals;
import net.ethrocky.pane.core.PaneKeys;
import net.ethrocky.pane.core.Popups;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.Toasts;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.McRenderer;
import net.ethrocky.pane.render.PaneRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.9 {
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?}

/** Modal host: a vanilla Screen whose content is a Pane component tree. Input arrives
 *  through the normal Screen path, so no mixins are involved here. The screen paints the
 *  same chrome as the HUD overlay (modal scrim, popup layer, toasts and tooltips), so a
 *  dialog or dropdown behaves the same in either host.
 *
 *  <p>Subclass hooks: {@link #root()}, {@link #relayout()}, {@link #paintBefore} and
 *  {@link #paintAfter} for extra drawing around the tree, and
 *  {@link #clearsUiStateOnClose()} to keep focus/modal/popup state across a close. */
public class PaneScreen extends Screen {
    private final Component root;

    /** Creates a screen hosting {@code root}, centred at its measured size. {@code title} is
     *  plain text used as the vanilla screen title. Open it with the game's usual setScreen call.
     *  @param title the screen title, which narration reads out; not drawn by Pane
     *  @param root the tree to show; it is laid out at its measured size, not stretched */
    public PaneScreen(String title, Component root) {
        super(net.minecraft.network.chat.Component.literal(title));
        this.root = root;
    }

    /** The component tree this screen hosts.
     *  @return the root passed to the constructor */
    protected Component root() {
        return root;
    }

    private net.ethrocky.pane.core.Component.TextMeasurer measurer() {
        return new net.ethrocky.pane.core.Component.TextMeasurer() {
            @Override public int width(String s) { return font.width(s); }
            @Override public int height()        { return font.lineHeight; }
        };
    }

    /** Re-measures the tree and centres it, keeping its top-left corner on screen when it is
     *  larger than the screen. Runs from init() (open and resize) and whenever the tree is dirty;
     *  subclasses may call it after reshaping the tree themselves. */
    protected void relayout() {
        var tm = measurer();
        Size s = root.measure(tm);
        root.layout(HostChrome.centred(s, width, height), tm);
    }

    /** Lays the tree out for the current screen size and has any open popup fitted again. A
     *  widget outside this screen, such as a HUD field, loses the keyboard, so keys and TAB
     *  cannot go to a widget the screen hides. The game calls it when the screen opens and
     *  after a resize; overrides should call super. */
    @Override
    protected void init() {
        relayout();
        // Runs again on a resize: an open popup is fitted to the new screen as well.
        Component popup = Popups.current();
        if (popup != null) popup.invalidate();
        Component focus = Focus.current();
        Component modal = Modals.current();
        if (focus != null && !focus.isDescendantOf(root)
                && (modal == null || !focus.isDescendantOf(modal))
                && (popup == null || !focus.isDescendantOf(popup))) {
            Focus.clear();
        }
    }

    /** Drawn after the vanilla background (blur + dim) and before the tree. The default
     *  draws nothing.
     *  @param r the renderer for this frame; screen size is the {@code width} and
     *           {@code height} fields */
    protected void paintBefore(PaneRenderer r) {
    }

    /** Drawn after the tree and any modal, before the popup layer, toasts and the tooltip.
     *  The default draws nothing.
     *  @param r the renderer for this frame */
    protected void paintAfter(PaneRenderer r) {
    }

    /** Closing the screen drops keyboard focus and closes any modal or popup, so the next
     *  Pane host (this screen reopened, the overlay, another screen) starts clean instead
     *  of inheriting a dialog nobody can see. Return false to keep that state, e.g. for a
     *  screen that hands off to another Pane screen mid-dialog. Default true.
     *  @return true to clear focus, the modal and the popup in {@link #removed()} */
    protected boolean clearsUiStateOnClose() {
        return true;
    }

    /** Subclasses that override this must call super. */
    @Override
    public void removed() {
        super.removed();
        if (clearsUiStateOnClose()) {
            Focus.clear();
            Modals.close();
            Popups.close();
        }
    }

    /** Draws one frame: the vanilla background, {@link #paintBefore}, the tree (laid out again
     *  first if dirty), any modal over a dimmed scrim, {@link #paintAfter}, the popup layer,
     *  toasts, and last the tooltip of the topmost layer under the cursor. The method is
     *  extractRenderState from 26.1 and render before that. */
    //? if >=26.1 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        super.extractRenderState(ctx, mouseX, mouseY, delta);
    //?} else {
    /*@Override
    public void render(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
    *///?}
        if (root.consumeDirty()) relayout();
        McRenderer r = new McRenderer(ctx, font);
        Theme theme = PaneOverlay.theme();
        paintBefore(r);
        root.paint(r, theme);
        Component modal = Modals.current();
        if (modal != null) {
            r.fill(new Rect(0, 0, width, height), PaneOverlay.scrimColor());
            modal.consumeDirty();
            Size s = modal.measure(r);
            modal.layout(HostChrome.centred(s, width, height), r);
            modal.paint(r, theme);
        }
        paintAfter(r);
        Component popup = Popups.current();
        HostChrome.paintPopup(r, theme, popup, width, height);
        long now = System.currentTimeMillis();
        HostChrome.paintToasts(r, theme, Toasts.active(now), now, width);
        // The topmost layer owns the tooltip: popup, else modal, else the tree.
        Component layer = popup != null ? popup : modal != null ? modal : root;
        Component owner = layer.findTooltip(mouseX, mouseY);
        if (owner != null) HostChrome.paintTooltip(r, theme, owner.tooltipLines(), mouseX, mouseY, width, height);
    }

    /** A move reaches the popup, the modal and the tree alike, so each keeps its own hover state. */
    @Override
    public void mouseMoved(double x, double y) {
        UiEvent.Mouse move = UiEvent.Mouse.move(x, y);
        Component popup = Popups.current();
        if (popup != null) popup.onMouse(move);
        Component modal = Modals.current();
        if (modal != null) modal.onMouse(move);
        root.onMouse(move);
    }

    //? if <1.21.9 {
    /*// The Ctrl bit is read from the Ctrl keys themselves: hasControlDown() means Command on macOS,
    // while the game's own modifier bits, used from 1.21.9 and by the HUD overlay, mean Ctrl.
    private static int modifiers() {
        long window = net.ethrocky.pane.PaneBootstrap.windowHandle();
        int m = 0;
        if (hasShiftDown()) m |= UiEvent.SHIFT;
        if (com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, com.mojang.blaze3d.platform.InputConstants.KEY_LCONTROL)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, com.mojang.blaze3d.platform.InputConstants.KEY_RCONTROL)) {
            m |= UiEvent.CTRL;
        }
        if (hasAltDown()) m |= UiEvent.ALT;
        return m;
    }
    *///?}

    /** A press first drops keyboard focus if it lands outside the focused widget. An open popup
     *  then takes it (a press outside closes the popup), else an open modal (a press outside it
     *  is swallowed), else the tree. Vanilla handling runs only when none of those used it. */
    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
        Component focus = Focus.current();
        if (focus != null && !focus.bounds().contains(e.x(), e.y())) Focus.clear();
        UiEvent.Mouse down = UiEvent.Mouse.down(e.x(), e.y(), e.button(), e.modifiers());
        Component popup = Popups.current();
        if (popup != null) {
            HostChrome.pressPopup(popup, down);   // inside: the popup takes it; outside: click-away closes
            return true;                          // never reaches what sits underneath
        }
        Component modal = Modals.current();
        if (modal != null) {
            if (modal.bounds().contains(e.x(), e.y())) modal.onMouse(down);
            return true;   // outside clicks are swallowed while a modal is up
        }
        if (root.onMouse(down)) return true;
        return super.mouseClicked(e, doubled);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double x, double y, int button) {
        Component focus = Focus.current();
        if (focus != null && !focus.bounds().contains(x, y)) Focus.clear();
        UiEvent.Mouse down = UiEvent.Mouse.down(x, y, button, modifiers());
        Component popup = Popups.current();
        if (popup != null) {
            HostChrome.pressPopup(popup, down);   // inside: the popup takes it; outside: click-away closes
            return true;                          // never reaches what sits underneath
        }
        Component modal = Modals.current();
        if (modal != null) {
            if (modal.bounds().contains(x, y)) modal.onMouse(down);
            return true;   // outside clicks are swallowed while a modal is up
        }
        if (root.onMouse(down)) return true;
        return super.mouseClicked(x, y, button);
    }
    *///?}

    /** ESC closes an open popup first. Otherwise a focused widget gets the key and vanilla never
     *  sees it: TAB it does not use moves focus, and ESC it does not use closes a dismissable
     *  modal. With a modal open
     *  and nothing focused the modal gets the keys, and ESC never falls through to close the
     *  screen. Otherwise vanilla handles the key, so ESC closes the screen as usual. The game
     *  calls this for a press and for its repeats alike; a repeat reaches the widget marked as one
     *  ({@link UiEvent.Key#repeat()}), so a Button clicks once however long the key is held. */
    //? if >=1.21.9 {
    @Override
    public boolean keyPressed(KeyEvent e) {
        if (Popups.current() != null && e.key() == PaneKeys.ESCAPE) {
            Popups.close();   // key-away for the popup layer, not the whole screen
            return true;
        }
        Component modal = Modals.current();
        Component focus = Focus.current();
        UiEvent.Key event = new UiEvent.Key(e.key(), e.modifiers(), PaneOverlay.isKeyRepeat(e.key()));
        if (focus != null) {
            boolean consumed = focus.onKey(event);
            if (!consumed && e.key() == PaneKeys.TAB) {
                Focus.traverse(focus.root(), (e.modifiers() & UiEvent.SHIFT) != 0);
            } else if (!consumed && e.key() == PaneKeys.ESCAPE && modal != null && PaneOverlay.dismissable(modal)) {
                Modals.close();
            }
            return true;
        }
        if (modal != null) {
            if (e.key() == PaneKeys.ESCAPE) { if (PaneOverlay.dismissable(modal)) Modals.close(); }
            else if (e.key() == PaneKeys.TAB) Focus.traverse(modal, (e.modifiers() & UiEvent.SHIFT) != 0);
            else modal.onKey(event);
            return true;   // a modal never lets ESC fall through and close the screen
        }
        return super.keyPressed(e);
    }

    /** Typed characters go to the focused widget, if any; otherwise vanilla handles them. */
    @Override
    public boolean charTyped(CharacterEvent e) {
        Component focus = Focus.current();
        if (focus != null) {
            focus.onChar(new UiEvent.Char(e.codepoint()));
            return true;
        }
        return super.charTyped(e);
    }

    /** A release goes to the popup, then an open modal (which always keeps it), then the tree,
     *  then vanilla. While a modal keeps it, a press still held in the tree from before the
     *  modal opened ends without a click. */
    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        UiEvent.Mouse up = UiEvent.Mouse.up(e.x(), e.y(), e.button(), e.modifiers());
        Component popup = Popups.current();
        if (popup != null && popup.onMouse(up)) return true;
        Component modal = Modals.current();
        if (modal != null) {
            modal.onMouse(up);
            root.interruptAll();   // the tree under the dim never sees this release
            return true;
        }
        if (root.onMouse(up)) return true;
        return super.mouseReleased(e);
    }

    /** A drag reaches the tree as a plain move, so sliders, scrubbing and window drags follow it. */
    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (root.onMouse(UiEvent.Mouse.move(e.x(), e.y()))) return true;
        return super.mouseDragged(e, dx, dy);
    }
    //?} else {
    /*@Override
    public boolean keyPressed(int keyCode, int scancode, int mods) {
        if (Popups.current() != null && keyCode == PaneKeys.ESCAPE) {
            Popups.close();   // key-away for the popup layer, not the whole screen
            return true;
        }
        Component modal = Modals.current();
        Component focus = Focus.current();
        UiEvent.Key event = new UiEvent.Key(keyCode, mods, PaneOverlay.isKeyRepeat(keyCode));
        if (focus != null) {
            boolean consumed = focus.onKey(event);
            if (!consumed && keyCode == PaneKeys.TAB) {
                Focus.traverse(focus.root(), (mods & UiEvent.SHIFT) != 0);
            } else if (!consumed && keyCode == PaneKeys.ESCAPE && modal != null && PaneOverlay.dismissable(modal)) {
                Modals.close();
            }
            return true;
        }
        if (modal != null) {
            if (keyCode == PaneKeys.ESCAPE) { if (PaneOverlay.dismissable(modal)) Modals.close(); }
            else if (keyCode == PaneKeys.TAB) Focus.traverse(modal, (mods & UiEvent.SHIFT) != 0);
            else modal.onKey(event);
            return true;   // a modal never lets ESC fall through and close the screen
        }
        return super.keyPressed(keyCode, scancode, mods);
    }

    // The game sends a character outside the Basic Multilingual Plane, such as an emoji, to a
    // screen as two calls, one per surrogate half; the high half waits here for the low one.
    private char pendingHighSurrogate;

    /^* Typed characters go to the focused widget, if any; otherwise vanilla handles them. The two
     *  halves of a surrogate pair reach the widget as one code point. ^/
    @Override
    public boolean charTyped(char chr, int mods) {
        Component focus = Focus.current();
        if (focus != null) {
            if (Character.isHighSurrogate(chr)) {
                pendingHighSurrogate = chr;
                return true;
            }
            int codepoint = chr;
            if (Character.isLowSurrogate(chr) && pendingHighSurrogate != 0) {
                codepoint = Character.toCodePoint(pendingHighSurrogate, chr);
            }
            pendingHighSurrogate = 0;
            focus.onChar(new UiEvent.Char(codepoint));
            return true;
        }
        pendingHighSurrogate = 0;
        return super.charTyped(chr, mods);
    }

    /^* A release goes to the popup, then an open modal (which always keeps it), then the tree,
     *  then vanilla. While a modal keeps it, a press still held in the tree from before the
     *  modal opened ends without a click. ^/
    @Override
    public boolean mouseReleased(double x, double y, int button) {
        UiEvent.Mouse up = UiEvent.Mouse.up(x, y, button, modifiers());
        Component popup = Popups.current();
        if (popup != null && popup.onMouse(up)) return true;
        Component modal = Modals.current();
        if (modal != null) {
            modal.onMouse(up);
            root.interruptAll();   // the tree under the dim never sees this release
            return true;
        }
        if (root.onMouse(up)) return true;
        return super.mouseReleased(x, y, button);
    }

    /^* A drag reaches the tree as a plain move, so sliders, scrubbing and window drags follow it. ^/
    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (root.onMouse(UiEvent.Mouse.move(x, y))) return true;
        return super.mouseDragged(x, y, button, dx, dy);
    }
    *///?}

    /** The wheel goes to the popup, then an open modal (which always keeps it), then the tree, then
     *  vanilla. Pane only sees the vertical amount. */
    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        UiEvent.Mouse scroll = UiEvent.Mouse.scroll(x, y, vertical);
        Component popup = Popups.current();
        if (popup != null && popup.onMouse(scroll)) return true;
        Component modal = Modals.current();
        if (modal != null) {
            modal.onMouse(scroll);   // exclusive: never scrolls what's behind the scrim
            return true;
        }
        if (root.onMouse(scroll)) return true;
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    /** Pane screens never pause a single-player game, so the world keeps running behind them. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
