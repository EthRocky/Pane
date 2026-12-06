package net.ethrocky.pane.core;

import java.util.ArrayList;
import java.util.List;

/** Who owns the keyboard. One client, one focus: a static holder keeps widgets
 *  able to request focus without reaching into any host. Hosts (overlay, screen)
 *  read it to decide whether keys go to the UI or the game. Not synchronised, so use
 *  it from the client thread. */
public final class Focus {
    private static Component current;

    private Focus() {
    }

    /** Gives the keyboard to {@code c}, taking it from any previous owner, which is then told
     *  through {@link Component#focusLost()}. It does not check {@link Component#focusable()}
     *  or whether {@code c} is enabled; use {@link Component#activate()} for that.
     *  @param c the new focus owner; null behaves like {@link #clear()} */
    public static void request(Component c) {
        moveTo(c);
    }

    /** Releases the keyboard, so keys go back to the host or the game. The previous owner is
     *  told through {@link Component#focusLost()}. */
    public static void clear() {
        moveTo(null);
    }

    /** The owner changes first, so a widget told it lost focus already reads as unfocused. */
    private static void moveTo(Component c) {
        Component old = current;
        current = c;
        if (old != null && old != c) old.focusLost();
    }

    /** The component that owns the keyboard.
     *  @return the focus owner, or null when none has it */
    public static Component current() {
        return current;
    }

    /** Moves focus to the next (or previous) focusable widget under {@code root},
     *  in tree order, wrapping at the ends. Hosts call this on TAB / shift-TAB when
     *  the focused widget didn't consume the key. No-op if nothing is focusable.
     *  @param root the subtree to cycle through, such as a window or the open modal
     *  @param backward true to go to the previous widget (shift-TAB), false for the next */
    public static void traverse(Component root, boolean backward) {
        List<Component> order = new ArrayList<>();
        collect(root, order);
        if (order.isEmpty()) return;
        int i = order.indexOf(current);
        int n = order.size();
        int next = i < 0
                ? (backward ? n - 1 : 0)
                : (i + (backward ? -1 : 1) + n) % n;
        moveTo(order.get(next));
    }

    private static void collect(Component c, List<Component> out) {
        if (c.focusable()) out.add(c);
        for (int i = 0; i < c.childCount(); i++) collect(c.childAt(i), out);
    }
}
