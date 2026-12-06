package net.ethrocky.pane.core;

/** Input events as the component tree sees them: already in GUI-scaled coordinates,
 *  already stripped of anything the host decided the game should keep. */
public final class UiEvent {
    private UiEvent() {
    }

    /** What a mouse event reports. */
    public enum Kind {/** The pointer moved. */ MOVE,/** A button was pressed. */ DOWN,/** A button was released. */ UP,/** The wheel turned; see {@link UiEvent.Mouse#scrollY()}. */ SCROLL }

    /** Modifier bits, numerically equal to GLFW's. Combine them with bitwise OR. */
    public static final int SHIFT = 1, CTRL = 2, ALT = 4;

    /** A mouse event. scrollY is 0 unless kind == SCROLL; button is -1 unless DOWN/UP.
     *
     *  @param x pointer x in GUI pixels
     *  @param y pointer y in GUI pixels
     *  @param button GLFW button number (0 left, 1 right, 2 middle), or -1 for MOVE and SCROLL
     *  @param kind what happened
     *  @param scrollY wheel amount, positive when the wheel turns up (towards the top of the
     *                 content), 0 for every other kind
     *  @param modifiers {@link UiEvent#SHIFT}, {@link UiEvent#CTRL} and {@link UiEvent#ALT} bits held at the time;
     *                   the move and scroll factories leave it 0 */
    public record Mouse(double x, double y, int button, Kind kind, double scrollY, int modifiers) {
        /** A pointer move with no button or modifiers.
         *  @param x pointer x in GUI pixels
         *  @param y pointer y in GUI pixels
         *  @return the event */
        public static Mouse move(double x, double y)              { return new Mouse(x, y, -1, Kind.MOVE, 0, 0); }
        /** A button press with no modifiers.
         *  @param x pointer x in GUI pixels
         *  @param y pointer y in GUI pixels
         *  @param button GLFW button number (0 left, 1 right, 2 middle)
         *  @return the event */
        public static Mouse down(double x, double y, int button)   { return new Mouse(x, y, button, Kind.DOWN, 0, 0); }
        /** A button release with no modifiers.
         *  @param x pointer x in GUI pixels
         *  @param y pointer y in GUI pixels
         *  @param button GLFW button number (0 left, 1 right, 2 middle)
         *  @return the event */
        public static Mouse up(double x, double y, int button)     { return new Mouse(x, y, button, Kind.UP, 0, 0); }
        /** A wheel turn with no button or modifiers.
         *  @param x pointer x in GUI pixels
         *  @param y pointer y in GUI pixels
         *  @param sy wheel amount, positive when the wheel turns up
         *  @return the event */
        public static Mouse scroll(double x, double y, double sy)  { return new Mouse(x, y, -1, Kind.SCROLL, sy, 0); }

        /** A button press with modifier keys.
         *  @param x pointer x in GUI pixels
         *  @param y pointer y in GUI pixels
         *  @param button GLFW button number (0 left, 1 right, 2 middle)
         *  @param modifiers {@link UiEvent#SHIFT}, {@link UiEvent#CTRL} and {@link UiEvent#ALT} bits
         *  @return the event */
        public static Mouse down(double x, double y, int button, int modifiers) {
            return new Mouse(x, y, button, Kind.DOWN, 0, modifiers);
        }

        /** A button release with modifier keys.
         *  @param x pointer x in GUI pixels
         *  @param y pointer y in GUI pixels
         *  @param button GLFW button number (0 left, 1 right, 2 middle)
         *  @param modifiers {@link UiEvent#SHIFT}, {@link UiEvent#CTRL} and {@link UiEvent#ALT} bits
         *  @return the event */
        public static Mouse up(double x, double y, int button, int modifiers) {
            return new Mouse(x, y, button, Kind.UP, 0, modifiers);
        }

        /** Whether the pointer is inside a rectangle, using {@link Rect#contains}.
         *  @param r the rectangle to test
         *  @return true if (x, y) lies inside {@code r} */
        public boolean inside(Rect r) { return r.contains(x, y); }

        /** Whether Ctrl was held.
         *  @return true if the {@link UiEvent#CTRL} bit is set */
        public boolean ctrl()  { return (modifiers & CTRL) != 0; }
        /** Whether Shift was held.
         *  @return true if the {@link UiEvent#SHIFT} bit is set */
        public boolean shift() { return (modifiers & SHIFT) != 0; }
        /** Whether Alt was held.
         *  @return true if the {@link UiEvent#ALT} bit is set */
        public boolean alt()   { return (modifiers & ALT) != 0; }
    }

    /** A key press or repeat; releases are never routed. Codes match PaneKeys. A widget that runs
     *  an action on a key, as a Button clicks on Enter, should skip repeats, so holding the key
     *  runs the action once.
     *
     *  @param key GLFW key code, as listed in {@link PaneKeys}
     *  @param modifiers {@link UiEvent#SHIFT}, {@link UiEvent#CTRL} and {@link UiEvent#ALT} bits held at the time
     *  @param repeat true when the key is held down and this is the keyboard's repeat of it,
     *                false for the press itself */
    public record Key(int key, int modifiers, boolean repeat) {
        /** A press, not a repeat.
         *  @param key GLFW key code, as listed in {@link PaneKeys}
         *  @param modifiers {@link UiEvent#SHIFT}, {@link UiEvent#CTRL} and {@link UiEvent#ALT} bits held at the time */
        public Key(int key, int modifiers) {
            this(key, modifiers, false);
        }
    }

    /** A typed character (already layout- and modifier-resolved by the OS).
     *
     *  @param codepoint the Unicode code point typed */
    public record Char(int codepoint) {
    }
}
