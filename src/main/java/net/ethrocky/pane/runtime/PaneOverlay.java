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
import net.ethrocky.pane.widget.TextArea;
import net.ethrocky.pane.widget.TextInput;
import net.ethrocky.pane.widget.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Non-modal host: windows render as a HUD layer while the game keeps running.
 *  The input mixins ask this class who owns the mouse; everything here is
 *  client-thread only. */
public final class PaneOverlay {
    private static final List<Window> windows = new CopyOnWriteArrayList<>();
    private static Theme theme = Theme.STUDIO;
    private static boolean cursorActive;
    private static boolean interactThroughScreens = true;
    private static boolean clampToScreen = true;
    private static boolean cursorShapes = true;
    private static boolean raiseOnPress = true;
    private static int scrimColor = 0x88000000;
    /** One bit per mouse button whose press the overlay took and whose release has not come yet,
     *  so letting go of one button cannot end a drag another button holds. */
    private static int pressedButtons;
    /** The overlay freed the cursor itself so the open modal could be answered. */
    private static boolean cursorForModal;
    /** The game had the mouse grabbed when the overlay freed the cursor for the modal, so closing
     *  the modal locks it again. False when another mod had already freed it. */
    private static boolean modalTookGrab;
    /** The last key event KeyboardMixin saw, so a {@link PaneScreen} can tell a repeat from a press. */
    private static int lastKey = -1, lastKeyAction;
    /** How much of a window, at least, stays on screen while windows are clamped to it. */
    private static final int KEEP_VISIBLE = 40;
    private static double mouseX, mouseY;
    /** The GUI-scaled screen size at the last frame, so a resize or GUI scale change re-lays out. */
    private static int lastScreenW = -1, lastScreenH = -1;
    /** The last ESC press closed a popup, so its repeats are taken as well. */
    private static boolean escapeTaken;

    private PaneOverlay() {
    }

    /** Shows {@code w} as a HUD window above the ones already shown, laid out afresh for the
     *  current screen size. Adding a window that is already shown does nothing. This does not
     *  free the cursor; see {@link #toggleCursor()}. If the overlay freed the cursor for a modal,
     *  the cursor then stays free when that modal closes, for the window to use.
     *  @param w the window to show */
    public static void addWindow(Window w) {
        cursorForModal = false;
        if (windows.contains(w)) return;
        windows.add(w);
        w.invalidate();   // the screen may have changed size while it was hidden
    }

    /** Hides {@code w}. Keyboard focus inside it is cleared, any press or drag held in it ends
     *  without a click, and any open popup closes, even one that belongs to another window. The
     *  cursor is left as it is.
     *  @param w the window to hide */
    public static void removeWindow(Window w) {
        windows.remove(w);
        if (Focus.current() != null && Focus.current().isDescendantOf(w)) Focus.clear();
        w.interruptAll();   // the release of a press held in it can no longer arrive
        Popups.close();
    }

    /** Whether {@code w} is currently shown by the overlay.
     *  @param w the window to look for
     *  @return true if it was added and not removed since */
    public static boolean hasWindow(Window w) {
        return windows.contains(w);
    }

    /** True while at least one window is registered, i.e. there is something to click.
     *  @return whether the overlay shows any window */
    public static boolean hasWindows() {
        return !windows.isEmpty();
    }

    /** The theme overlay windows and every {@link PaneScreen} paint with. Default {@link Theme#STUDIO}.
     *  @return the active theme */
    public static Theme theme() {
        return theme;
    }

    /** Switches the theme for overlay windows and Pane screens from the next frame. Must not be null.
     *  @param t the new theme */
    public static void setTheme(Theme t) {
        theme = t;
    }

    /** Unlocks the game cursor for overlay interaction, or relocks it. The flag flips
     *  before grabMouse so our own mixin doesn't cancel the relock. Relocking ends every press
     *  or drag held in a window, the popup or the modal, since their releases go to the game
     *  from then on, and takes the keyboard from a focused widget that is not a text field, such
     *  as a Button or a Dropdown, so it cannot keep Space, Enter or Escape from the game in play.
     *  A focused text field keeps it. Does nothing while a screen is open or no world is loaded. */
    public static void toggleCursor() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() != null || mc.level == null) return;
        cursorForModal = false;   // the caller decides from here
        if (cursorActive) {
            cursorActive = false;
            dropHeldPresses();
            dropNonTextFocus();
            mc.mouseHandler.grabMouse();
        } else {
            cursorActive = true;
            mc.mouseHandler.releaseMouse();
        }
    }

    /** Ends every press held in the overlay's windows, popup and modal, without a click: their
     *  releases can no longer reach Pane. */
    private static void dropHeldPresses() {
        pressedButtons = 0;
        for (Window w : windows) w.interruptAll();
        Component popup = Popups.current();
        if (popup != null) popup.interruptAll();
        Component modal = Modals.current();
        if (modal != null) modal.interruptAll();
    }

    /** Takes the keyboard from a focused widget that is not a text field once the cursor is
     *  locked. A Button or a Dropdown left with it would take Space, Enter or the arrows in play,
     *  and Escape would only clear the focus instead of opening the pause menu. A TextInput (and
     *  so a NumberField) or a TextArea keeps it, as before. */
    private static void dropNonTextFocus() {
        Component focus = Focus.current();
        if (focus != null && !(focus instanceof TextInput) && !(focus instanceof TextArea)) Focus.clear();
    }

    /** A modal that opens while the game has the mouse could not be clicked, and it takes every
     *  key, so the overlay frees the cursor for it. When the modal closes the cursor is locked
     *  again, unless a window was shown or the cursor was toggled in the meantime. If the mouse
     *  was already free when the modal opened, because another mod freed it and
     *  {@link #setInteractWithExternalCursor(boolean)} is off, only Pane's own cursor is set out
     *  for the modal, and closing it leaves the mouse free for that mod instead of locking it.
     *  Runs once per HUD frame. */
    private static void freeCursorForModal(Minecraft mc, Component modal) {
        if (modal != null) {
            if (!cursorForModal && mc.gui.screen() == null && mc.level != null && !pointerActive()) {
                boolean grabbed = mc.mouseHandler != null && mc.mouseHandler.isMouseGrabbed();
                toggleCursor();
                cursorForModal = cursorActive;
                modalTookGrab = grabbed;
            }
        } else if (cursorForModal) {
            cursorForModal = false;
            if (cursorActive && mc.gui.screen() == null) {
                if (modalTookGrab) {
                    toggleCursor();
                } else {
                    // Another mod had the mouse free before the modal: it stays free for that mod,
                    // and only Pane's own cursor goes. Releases go to the game from now on.
                    cursorActive = false;
                    dropHeldPresses();
                }
            }
        }
    }

    /** True while Pane itself has freed the game cursor with {@link #toggleCursor()}. A cursor
     *  freed by another mod does not count here; see {@link #pointerActive()}.
     *  @return whether Pane's own overlay cursor is out */
    public static boolean cursorActive() {
        return cursorActive;
    }

    /** Whether a cursor freed by another mod counts for {@link #pointerActive()}. Default true. */
    private static boolean interactWithExternalCursor = true;

    /** True while the pointer can interact with in-world windows: our own unlocked
     *  cursor, OR a cursor some other mod freed (Flashback's replay editor, Axiom).
     *  Pane windows must stay clickable there too; clicks off-window still fall
     *  through to whoever freed the cursor. A cursor freed by an open vanilla screen does
     *  not count; see {@link #wantsMouseOnScreen()} for that case.
     *  @return whether the cursor is free in-world for Pane windows to use */
    public static boolean pointerActive() {
        if (cursorActive) return true;
        if (!interactWithExternalCursor) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.gui.screen() == null && mc.mouseHandler != null && !mc.mouseHandler.isMouseGrabbed();
    }

    /** Windows stay interactive when another mod frees the cursor. Consumers whose
     *  windows should stay inert during external cursor sessions can turn this off.
     *  @param enabled false to ignore a cursor another mod freed; default true */
    public static void setInteractWithExternalCursor(boolean enabled) {
        interactWithExternalCursor = enabled;
    }

    /** Whether a cursor freed by another mod counts; see {@link #setInteractWithExternalCursor(boolean)}.
     *  Default true.
     *  @return the current setting */
    public static boolean interactsWithExternalCursor() {
        return interactWithExternalCursor;
    }

    /** Windows stay clickable while a vanilla Screen (chat, etc.) is open; that
     *  screen's cursor doubles as the overlay cursor. Consuming mods can turn this
     *  off if their windows should yield to screens entirely.
     *  @param enabled false to make windows ignore the pointer while a screen is open;
     *                 default true */
    public static void setInteractThroughScreens(boolean enabled) {
        interactThroughScreens = enabled;
    }

    /** Whether windows stay clickable while a vanilla screen is open; see
     *  {@link #setInteractThroughScreens(boolean)}. Default true.
     *  @return the current setting */
    public static boolean interactsThroughScreens() {
        return interactThroughScreens;
    }

    /** Windows stay on the screen: no taller than the GUI-scaled screen height minus 8 pixels,
     *  nor than the room below their top edge (their body scrolls instead), and moved back
     *  inside the screen when a drag, a resize of the game window or a new GUI scale leaves them
     *  partly outside. The corrected position is written back to the window. Turn off for
     *  windows that intentionally overflow. Default true. Applied at the next layout and again
     *  whenever the screen size or GUI scale changes.
     *  @param enabled false to let windows sit anywhere and grow past the bottom of the screen */
    public static void setClampToScreen(boolean enabled) {
        clampToScreen = enabled;
    }

    /** Whether windows are kept on the screen; see {@link #setClampToScreen(boolean)}. Default true.
     *  @return the current setting */
    public static boolean clampsToScreen() {
        return clampToScreen;
    }

    /** Hardware resize cursors when hovering a window edge. Default true.
     *  @param enabled false to leave the cursor shape to the game */
    public static void setCursorShapes(boolean enabled) {
        cursorShapes = enabled;
    }

    /** Whether resize cursors are shown over window edges; see {@link #setCursorShapes(boolean)}.
     *  Default true.
     *  @return the current setting */
    public static boolean changesCursorShapes() {
        return cursorShapes;
    }

    /** A window that takes a press comes to the front, above the other windows. Default true.
     *  @param enabled false to keep windows in the order they were added */
    public static void setRaiseOnPress(boolean enabled) {
        raiseOnPress = enabled;
    }

    /** Whether a pressed window comes to the front; see {@link #setRaiseOnPress(boolean)}. Default true.
     *  @return the current setting */
    public static boolean raisesOnPress() {
        return raiseOnPress;
    }

    /** The colour both hosts dim the screen with behind an open modal, from the next frame.
     *  Default 0x88000000, a half-dark black.
     *  @param argb the colour with alpha; 0 draws no dim at all */
    public static void setScrimColor(int argb) {
        scrimColor = argb;
    }

    /** The colour behind an open modal; see {@link #setScrimColor(int)}.
     *  @return the colour with alpha */
    public static int scrimColor() {
        return scrimColor;
    }

    /** Claims clicks that land on the world rather than on a window, while the overlay cursor
     *  is active, for in-world handles like a gizmo. Returning true swallows the click, so it
     *  neither reaches gameplay nor lets the game relock the cursor; returning false leaves
     *  vanilla behaviour intact (a click on empty space still relocks and returns to play). */
    public interface WorldClickHandler {
        /** Called for each press and release that lands on the world while the overlay cursor
         *  is active. {@code button} uses GLFW numbering on every version (0 left, 1 right,
         *  2 middle). Return true to swallow the event. Runs on the client thread.
         *  @param button the mouse button, GLFW numbering
         *  @param action 1 = press, 0 = release.
         *  @return true to swallow the event, false to let the game have it */
        boolean onWorldClick(int button, int action);
    }

    private static WorldClickHandler worldClickHandler;

    /** Installs the one world click handler, replacing any earlier one; null removes it. It is
     *  asked only while Pane's own cursor is active, never for a cursor another mod freed.
     *  @param handler the handler, or null */
    public static void setWorldClickHandler(WorldClickHandler handler) {
        worldClickHandler = handler;
    }

    /** Called by the mouse mixin for clicks the overlay itself doesn't want. Passes the click
     *  to the installed handler while Pane's own cursor is active.
     *  @param button the mouse button, GLFW numbering
     *  @param action 1 = press, 0 = release
     *  @return true if the handler swallowed the click, so the game must not see it */
    public static boolean handleWorldClick(int button, int action) {
        return worldClickHandler != null && cursorActive && worldClickHandler.onWorldClick(button, action);
    }

    /** The game grabbed the cursor back (clicked the world, closed a screen). Called
     *  by the grab mixin so this state can never desync from the real cursor. Every press or
     *  drag still held in a window, the popup or the modal ends without a click, and a focused
     *  widget that is not a text field, such as a Button or a Dropdown, loses the keyboard so it
     *  does not follow the player into play. A focused text field keeps it. */
    public static void onCursorLocked() {
        cursorActive = false;
        cursorForModal = false;
        // The releases of presses still held go to the game from now on.
        dropHeldPresses();
        dropNonTextFocus();
    }

    /** Reads the live cursor into GUI-scaled coordinates, scaled the same way on every path.
     *  The draw pass calls it each frame, and so do the input entry points: presses, releases
     *  and wheel steps arrive between frames, and a click that follows a quick move must be
     *  hit-tested where the cursor is now rather than where it was at the last draw.
     *  A zero-size (minimised) window keeps the last position. */
    private static void syncPointer() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.mouseHandler == null) return;
        var mcWin = mc.getWindow();
        if (mcWin.getScreenWidth() <= 0 || mcWin.getScreenHeight() <= 0) return;
        //? if >=26.1 {
        mouseX = mc.mouseHandler.getScaledXPos(mcWin);
        mouseY = mc.mouseHandler.getScaledYPos(mcWin);
        //?} else {
        /*mouseX = mc.mouseHandler.xpos() * mcWin.getGuiScaledWidth() / (double) mcWin.getScreenWidth();
        mouseY = mc.mouseHandler.ypos() * mcWin.getGuiScaledHeight() / (double) mcWin.getScreenHeight();
        *///?}
    }

    private static boolean pointerOverWindow() {
        syncPointer();
        if (Modals.current() != null) return true;   // a modal owns the whole screen
        Component popup = Popups.current();
        if (popup != null && popup.bounds().contains(mouseX, mouseY)) return true;
        for (Window w : windows) {
            if (w.bounds().contains(mouseX, mouseY)) return true;
        }
        return false;
    }

    /** True while the overlay owns the mouse in-world: cursor unlocked AND (pointer
     *  over a window OR a press/drag that started on one is still live, since capture must
     *  not drop mid-drag just because the cursor left the window). An open modal counts as
     *  covering the whole screen.
     *  @return whether mouse input should go to Pane instead of the game */
    public static boolean wantsMouse() {
        return pointerActive() && (pressedButtons != 0 || pointerOverWindow());
    }

    /** Same ownership test while a vanilla Screen is open. It is false while a
     *  {@link PaneScreen} is open, and while a modal is open, except to finish a press that
     *  began before. A HUD modal sits under the open screen there, so it takes no input from
     *  it, and neither do the windows beneath its dim.
     *  @return whether mouse input should go to the overlay instead of the open screen */
    public static boolean wantsMouseOnScreen() {
        // A PaneScreen routes every event itself; the HUD windows beneath it are painted
        // under its dim and must not catch presses meant for the screen's own tree. A press
        // that was already live when the screen opened still gets its release, so the
        // press counter and cursor grab cannot be left dangling.
        if (pressedButtons == 0) {
            if (net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof PaneScreen) return false;
            // A HUD modal would otherwise count as covering the whole screen and take every
            // click meant for it, such as the Respawn button.
            if (Modals.current() != null) return false;
        }
        return interactThroughScreens && (pressedButtons != 0 || pointerOverWindow());
    }

    /** True while a widget holds keyboard focus or a modal is open. With no vanilla screen
     *  open, the keyboard mixin then sends keys and typed characters to Pane instead of the game.
     *  @return whether keyboard input should go to Pane */
    public static boolean wantsKeyboard() {
        return Focus.current() != null || Modals.current() != null;
    }

    /** From KeyboardMixin. Raw ints so the overlay stays version-agnostic; the mixins
     *  extract these from whatever record their MC version wraps them in.
     *  action: 1 = press, 2 = repeat, 0 = release (ignored). ESCAPE closes an open popup
     *  first, as in a {@link PaneScreen}. Otherwise the key goes to the focused widget, then
     *  the open modal; TAB moves focus and ESCAPE closes a dismissable modal when nothing
     *  used them. While a modal is open every key counts as used. Without one, a key the
     *  focused widget does not use is left to the game, so F1, F2, F3, F11 and movement still
     *  work while, say, a Dropdown has the keyboard. A repeat reaches the widget marked as one
     *  ({@link UiEvent.Key#repeat()}), so a Button clicks once however long the key is held.
     *  @param key the GLFW keycode
     *  @param modifiers the GLFW modifier bits, as in {@link UiEvent}
     *  @param action 1 for a press, 2 for a repeat, 0 for a release
     *  @return true if Pane used the key, so the game must not see it */
    public static boolean keyPress(int key, int modifiers, int action) {
        if (action == 0) return false;
        if (key == PaneKeys.ESCAPE && Popups.current() != null) {
            Popups.close();
            return true;
        }
        Component modal = Modals.current();
        Component focus = Focus.current();
        UiEvent.Key event = new UiEvent.Key(key, modifiers, action == 2);
        if (focus != null) {
            boolean consumed = focus.onKey(event);
            if (!consumed && key == PaneKeys.TAB) {
                Focus.traverse(focus.root(), (modifiers & UiEvent.SHIFT) != 0);
                return true;
            }
            if (!consumed && key == PaneKeys.ESCAPE && modal != null && dismissable(modal)) {
                Modals.close();
                return true;
            }
            return consumed || modal != null;   // a modal keeps every key from the game
        }
        if (modal != null) {
            if (key == PaneKeys.ESCAPE && dismissable(modal)) {
                Modals.close();
            } else if (key == PaneKeys.TAB) {
                Focus.traverse(modal, (modifiers & UiEvent.SHIFT) != 0);
            } else {
                modal.onKey(event);
            }
            return true;
        }
        return false;
    }

    /** From KeyboardMixin, for every key event before the game or an open screen handles it. The
     *  game hands a screen a press and its repeats the same way, so a {@link PaneScreen} reads this
     *  to tell them apart.
     *  @param key the key as the game reports it: the GLFW keycode, or from 26.3 the SDL scancode
     *  @param action 1 for a press, 2 for a repeat, 0 for a release */
    public static void noteKeyAction(int key, int action) {
        lastKey = key;
        lastKeyAction = action;
    }

    /** Whether the key a {@link PaneScreen} is handling now is a repeat, going by the last key
     *  event KeyboardMixin noted. A key that did not come through the game's key handler counts
     *  as a press, unless it matches a repeat noted just before.
     *  @param key the GLFW keycode the screen is handling, as Pane numbers keys on every version */
    static boolean isKeyRepeat(int key) {
        //? if >=26.3 {
        /*int noted = net.ethrocky.pane.sdl.SdlInput.fromGameKey(lastKey);
        *///?} else {
        int noted = lastKey;
        //?}
        return lastKeyAction == 2 && noted == key;
    }

    /** From KeyboardMixin, for ESC while no screen is open and {@link #wantsKeyboard()} is false.
     *  A press or repeat made while the debug modifier is held is not passed on: F3+Escape is the game's.
     *  A press closes an open dropdown list or context menu, as ESC does in a
     *  {@link PaneScreen}, instead of opening the pause menu, and the repeats of that press are
     *  taken too. A release is always left to the game.
     *  @param action 1 for a press, 2 for a repeat, 0 for a release
     *  @return true if the overlay used the key, so the game must not see it */
    public static boolean closePopupOnEscape(int action) {
        if (action == 0) {
            escapeTaken = false;
            return false;
        }
        if (action == 1) {
            escapeTaken = Popups.current() != null;
            if (escapeTaken) Popups.close();
        }
        return escapeTaken;
    }

    /** Shared with PaneScreen so a non-dismissable Dialog ignores ESC in either host. */
    static boolean dismissable(Component modal) {
        return !(modal instanceof net.ethrocky.pane.widget.Dialog d) || d.isDismissable();
    }

    /** From KeyboardMixin. Passes a typed character to the focused widget, if any.
     *  @param codepoint the Unicode code point typed */
    public static void charTyped(int codepoint) {
        Component focus = Focus.current();
        if (focus == null) return;
        focus.onChar(new UiEvent.Char(codepoint));
    }

    /** From MouseMixin. action: 1 = press, 0 = release, 2 = repeat (ignored). Routes to the
     *  modal, then the popup, then the windows from the top; a window that takes a press
     *  comes to the front unless {@link #setRaiseOnPress(boolean)} is off. The event is
     *  hit-tested at the live cursor position. A press that arrives through a vanilla screen
     *  never leaves a widget with the keyboard, since that screen gets the keys.
     *  @param button the mouse button, GLFW numbering
     *  @param modifiers the GLFW modifier bits, as in {@link UiEvent}
     *  @param action 1 for a press, 0 for a release, 2 for a repeat */
    public static void mouseButton(int button, int modifiers, int action) {
        syncPointer();
        if (action == 2) return;
        int bit = buttonBit(button);
        Component modal = Modals.current();
        if (modal != null) {
            // Exclusive input: clicks inside route to the modal, outside are swallowed.
            if (action == 1) {
                Component focus = Focus.current();
                if (focus != null && !focus.bounds().contains(mouseX, mouseY)) Focus.clear();
                if (modal.bounds().contains(mouseX, mouseY)) {
                    if (modal.onMouse(UiEvent.Mouse.down(mouseX, mouseY, button, modifiers))) pressedButtons |= bit;
                }
            } else {
                pressedButtons &= ~bit;
                modal.onMouse(UiEvent.Mouse.up(mouseX, mouseY, button, modifiers));
                // The windows under the dim never see this release, so a press that was held on
                // one when the modal opened ends here instead of resuming later.
                for (Window w : windows) w.interruptAll();
            }
            return;
        }
        if (action == 1) {
            // Clicking away from the focus owner surrenders the keyboard.
            Component focus = Focus.current();
            if (focus != null && !focus.bounds().contains(mouseX, mouseY)) Focus.clear();
            Component focusBefore = Focus.current();
            UiEvent.Mouse e = UiEvent.Mouse.down(mouseX, mouseY, button, modifiers);
            Component popup = Popups.current();
            if (popup != null) {
                if (HostChrome.pressPopup(popup, e)) pressedButtons |= bit;   // click-away closes, no click-through
            } else {
                for (int i = windows.size() - 1; i >= 0; i--) {
                    Window w = windows.get(i);
                    if (w.onMouse(e)) {
                        pressedButtons |= bit;
                        // Bring to front, unless the press closed its own window.
                        if (raiseOnPress && windows.remove(w)) windows.add(w);
                        break;
                    }
                }
            }
            // Under a vanilla screen the keys go to that screen, and a focus taken here would
            // keep the keyboard from the game once the screen closes.
            Component focusAfter = Focus.current();
            if (focusAfter != null && focusAfter != focusBefore && underVanillaScreen()) Focus.clear();
        } else {
            pressedButtons &= ~bit;
            UiEvent.Mouse e = UiEvent.Mouse.up(mouseX, mouseY, button, modifiers);
            Component popup = Popups.current();
            if (popup != null && popup.onMouse(e)) return;
            for (int i = windows.size() - 1; i >= 0; i--) {
                if (windows.get(i).onMouse(e)) return;
            }
        }
    }

    /** The bit {@link #pressedButtons} keeps for a button; any number past 30 shares the top bit. */
    private static int buttonBit(int button) {
        return button >= 0 && button < 31 ? 1 << button : 1 << 31;
    }

    /** True while a game screen that is not a {@link PaneScreen} is open, such as chat or a chest. */
    private static boolean underVanillaScreen() {
        var screen = Minecraft.getInstance().gui.screen();
        return screen != null && !(screen instanceof PaneScreen);
    }

    /** Whether the HUD windows follow the pointer this frame (hover, resize cursors, tooltips):
     *  in play while the pointer is active, and under a vanilla screen while windows can be
     *  clicked through it. Never under a Pane screen, whose own tree covers them, nor under
     *  any screen while a modal is open, since then nothing on the HUD takes clicks. */
    private static boolean hudPointerLive(Minecraft mc) {
        var screen = mc.gui.screen();
        if (screen == null) return pointerActive();
        return interactThroughScreens && !(screen instanceof PaneScreen) && Modals.current() == null;
    }

    /** Lays a window out at its own position. While {@link #setClampToScreen(boolean)} is on it
     *  is kept on the screen: no taller than the screen less 8 pixels nor than the room below its
     *  top edge, with its whole width and at least 40 pixels of its height on screen. A corrected
     *  position is written back, so a drag continues from where the window is shown. */
    private static void placeWindow(Window w, McRenderer r, int screenW, int screenH) {
        Size s = w.measure(r);
        int x = w.posX(), y = w.posY(), h = s.h();
        if (clampToScreen) {
            h = Math.min(h, Math.max(0, screenH - 8));
            x = Math.max(0, Math.min(x, screenW - s.w()));
            y = Math.max(0, Math.min(y, screenH - Math.min(h, KEEP_VISIBLE)));
            h = Math.min(h, screenH - y);   // the body scrolls rather than running off the bottom
            if (x != w.posX() || y != w.posY()) w.at(x, y);
        }
        w.layout(new Rect(x, y, s.w(), h), r);
    }

    /** From MouseMixin; only called while wantsMouse().
     *  @param vertical the wheel amount, positive for scrolling up */
    public static void mouseScroll(double vertical) {
        syncPointer();
        UiEvent.Mouse e = UiEvent.Mouse.scroll(mouseX, mouseY, vertical);
        Component modal = Modals.current();
        if (modal != null) {
            modal.onMouse(e);   // exclusive: never scrolls what's behind the scrim
            return;
        }
        Component popup = Popups.current();
        if (popup != null && popup.onMouse(e)) return;
        for (int i = windows.size() - 1; i >= 0; i--) {
            if (windows.get(i).onMouse(e)) return;
        }
    }

    /** HUD layer: poll cursor, route hover, lay out dirty windows, paint bottom-up. Then the
     *  popup, the modal over a dimmed screen, a tooltip and the toasts. The loaders call it
     *  once per frame on the render thread.
     *  @param ctx the game's GUI draw context for this frame */
    public static void render(GuiGraphicsExtractor ctx) {
        long now = System.currentTimeMillis();
        var toasts = Toasts.active(now);
        Minecraft mc = Minecraft.getInstance();
        var mcWin = mc.getWindow();
        syncPointer();
        updateCursorShape(mc);
        Component modal = Modals.current();
        freeCursorForModal(mc, modal);
        if (windows.isEmpty() && Popups.current() == null && modal == null && toasts.isEmpty()) return;
        boolean pointerLive = hudPointerLive(mc);
        Component popup = Popups.current();
        if (pointerLive) {
            UiEvent.Mouse move = UiEvent.Mouse.move(mouseX, mouseY);
            if (modal != null) modal.onMouse(move);
            if (popup != null) popup.onMouse(move);
            for (Window w : windows) w.onMouse(move);
        }
        McRenderer r = new McRenderer(ctx, mc.font);
        int screenW = mcWin.getGuiScaledWidth(), screenH = mcWin.getGuiScaledHeight();
        if (screenW != lastScreenW || screenH != lastScreenH) {
            // A resized game window or a new GUI scale: the height clamp and the popup's
            // place on screen are worked out again.
            lastScreenW = screenW;
            lastScreenH = screenH;
            for (Window w : windows) w.invalidate();
            if (popup != null) popup.invalidate();
        }
        for (Window w : windows) {
            if (w.consumeDirty()) placeWindow(w, r, screenW, screenH);
        }
        for (Window w : windows) w.paint(r, theme);
        HostChrome.paintPopup(r, theme, popup, mcWin.getGuiScaledWidth(), mcWin.getGuiScaledHeight());
        if (modal != null) {
            // Scrim + centered modal, laid out every frame so screen resizes recenter it.
            Rect screen = new Rect(0, 0, mcWin.getGuiScaledWidth(), mcWin.getGuiScaledHeight());
            r.fill(screen, scrimColor);
            modal.consumeDirty();
            Size s = modal.measure(r);
            modal.layout(HostChrome.centred(s, screen.w(), screen.h()), r);
            modal.paint(r, theme);
        }
        if (pointerLive && popup == null && modal == null) {
            // The topmost window under the pointer owns the tooltip, even when it has none there:
            // a widget covered by it is out of sight.
            for (int i = windows.size() - 1; i >= 0; i--) {
                Window w = windows.get(i);
                if (!w.bounds().contains(mouseX, mouseY)) continue;
                Component owner = w.findTooltip(mouseX, mouseY);
                if (owner != null) {
                    HostChrome.paintTooltip(r, theme, owner.tooltipLines(), mouseX, mouseY,
                            mcWin.getGuiScaledWidth(), mcWin.getGuiScaledHeight());
                }
                break;
            }
        }
        HostChrome.paintToasts(r, theme, toasts, now, mcWin.getGuiScaledWidth());
    }

    /** Resize cursor while hovering (or dragging) a window edge; arrow otherwise.
     *  A live resize keeps its shape even when the pointer outruns the edge zone. */
    private static void updateCursorShape(Minecraft mc) {
        int shape = 0;
        if (cursorShapes && hudPointerLive(mc)) {
            int edges = 0;
            for (int i = windows.size() - 1; i >= 0; i--) {
                Window w = windows.get(i);
                edges = w.activeResizeEdges();
                if (edges != 0) break;
                edges = w.resizeEdgesAt(mouseX, mouseY);
                if (edges != 0) break;
                if (w.bounds().contains(mouseX, mouseY)) break;   // topmost window decides
            }
            shape = shapeFor(edges);
        }
        CursorShapes.set(net.ethrocky.pane.PaneBootstrap.windowHandle(), shape);
    }

    private static int shapeFor(int edges) {
        boolean l = (edges & Window.LEFT) != 0, r = (edges & Window.RIGHT) != 0;
        boolean t = (edges & Window.TOP) != 0, b = (edges & Window.BOTTOM) != 0;
        if ((l && t) || (r && b)) return org.lwjgl.glfw.GLFW.GLFW_RESIZE_NWSE_CURSOR;
        if ((r && t) || (l && b)) return org.lwjgl.glfw.GLFW.GLFW_RESIZE_NESW_CURSOR;
        if (l || r) return org.lwjgl.glfw.GLFW.GLFW_RESIZE_EW_CURSOR;
        if (t || b) return org.lwjgl.glfw.GLFW.GLFW_RESIZE_NS_CURSOR;
        return 0;
    }

}
