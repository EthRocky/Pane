package net.ethrocky.pane.core;

/** The one floating component painted above every window (dropdown lists and context
 *  menus). Widgets open it; the host lays it out at (x, y), routes input to it first, and
 *  closes it on click-away. Opening replaces any previous popup. Not synchronised, so use
 *  it from the client thread. */
public final class Popups {
    private static Component popup;
    private static int x, y;
    private static Runnable onClose;

    private Popups() {
    }

    /** Opens {@code p} as the popup with its top-left corner at (px, py), replacing any open
     *  popup. The host slides it back on screen if it would cross an edge.
     *  @param p the component to show; null just closes the current one
     *  @param px requested left edge in GUI pixels
     *  @param py requested top edge in GUI pixels */
    public static void open(Component p, int px, int py) {
        open(p, px, py, null);
    }

    /** As {@link #open(Component, int, int)}, and runs {@code onClose} once when this popup goes,
     *  however it goes: {@link #close()}, the host closing it on a click-away or ESC, or another
     *  popup opening in its place.
     *  @param p the component to show; null just closes the current one
     *  @param px requested left edge in GUI pixels
     *  @param py requested top edge in GUI pixels
     *  @param onClose run once when the popup closes or is replaced; null for nothing */
    public static void open(Component p, int px, int py, Runnable onClose) {
        Runnable previous = takeOnClose();
        popup = p;
        x = px;
        y = py;
        Popups.onClose = p != null ? onClose : null;
        // A component shown before keeps its old layout until it is dirty, so a reused menu
        // would open where it opened last time.
        if (p != null) p.invalidate();
        if (previous != null) previous.run();
    }

    /** Closes the popup, running the close action it was opened with. Safe to call when none is
     *  open. */
    public static void close() {
        popup = null;
        Runnable previous = takeOnClose();
        if (previous != null) previous.run();
    }

    /** The close action of the popup going now, cleared first so it runs only once even if it
     *  opens or closes a popup itself. */
    private static Runnable takeOnClose() {
        Runnable r = onClose;
        onClose = null;
        return r;
    }

    /** The popup on screen.
     *  @return the open popup, or null when there is none */
    public static Component current() {
        return popup;
    }

    /** Requested left edge, as passed to {@link #open}.
     *  @return the x in GUI pixels, before the host keeps it on screen */
    public static int x() {
        return x;
    }

    /** Requested top edge, as passed to {@link #open}.
     *  @return the y in GUI pixels, before the host keeps it on screen */
    public static int y() {
        return y;
    }
}
