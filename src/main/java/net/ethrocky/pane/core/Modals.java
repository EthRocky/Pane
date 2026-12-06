package net.ethrocky.pane.core;

/** The one component painted above everything else with exclusive input, used for dialogs.
 *  While a modal is open the host centres it, dims everything behind it, routes all
 *  mouse and key input to it, and swallows clicks that land outside it. ESCAPE closes it
 *  unless it is a Dialog set not to be dismissable. The host checks ESCAPE and TAB before
 *  the modal sees a key, so the modal itself cannot keep ESCAPE; a focused widget inside it
 *  gets ESCAPE first, and the modal closes only when that widget does not use the key.
 *  The HUD overlay frees the game cursor while a modal is open, so a modal that opened during
 *  play can still be answered. Opening replaces any previous modal and closes any popup. Not
 *  synchronised, so use it from the client thread. */
public final class Modals {
    private static Component modal;

    private Modals() {
    }

    /** Opens {@code m} as the modal, replacing any open one. The popup is closed and
     *  keyboard focus is cleared first.
     *  @param m the component to show, usually a Dialog; null just closes the current one */
    public static void open(Component m) {
        Popups.close();
        Focus.clear();
        modal = m;
    }

    /** Closes the modal and clears keyboard focus. Safe to call when none is open. */
    public static void close() {
        modal = null;
        Focus.clear();
    }

    /** The modal on screen.
     *  @return the open modal, or null when there is none */
    public static Component current() {
        return modal;
    }
}
