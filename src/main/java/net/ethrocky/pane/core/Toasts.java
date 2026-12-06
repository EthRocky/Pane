package net.ethrocky.pane.core;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Transient notifications. Anything may call show(); the host paints whatever
 *  is still alive and this holder expires the rest. */
public final class Toasts {
    /** How long a toast stays alive, in milliseconds. The built-in hosts fade it out over
     *  the last 600 ms. */
    public static final long TTL_MS = 3000;

    /** One notification.
     *
     *  @param message the text shown
     *  @param shownAt when it was shown, in {@link System#currentTimeMillis()} milliseconds */
    public record Toast(String message, long shownAt) {
    }

    private static final List<Toast> active = new CopyOnWriteArrayList<>();

    private Toasts() {
    }

    /** Shows a toast from now for {@link #TTL_MS}. Safe to call from any thread. Toasts
     *  stack with no limit until they expire.
     *  @param message the text to show, not null */
    public static void show(String message) {
        active.add(new Toast(message, System.currentTimeMillis()));
    }

    /** Live toasts at {@code now}, oldest first; expired ones are dropped.
     *  @param now the current time in {@link System#currentTimeMillis()} milliseconds
     *  @return an unmodifiable snapshot of the live toasts */
    public static List<Toast> active(long now) {
        active.removeIf(t -> now - t.shownAt() > TTL_MS);
        return List.copyOf(active);
    }
}
