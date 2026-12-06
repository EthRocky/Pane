package net.ethrocky.pane.core;

/** Key codes widgets react to, numerically equal to GLFW's. They are defined here so core
 *  needs no LWJGL on the test classpath. Compare them with {@link UiEvent.Key#key()}. */
public final class PaneKeys {
    /** The space bar. */
    public static final int SPACE = 32;
    /** The Escape key. Hosts use it to close the open popup or a dismissable modal. */
    public static final int ESCAPE = 256;
    /** The main Enter key; see {@link #KP_ENTER} for the keypad one. */
    public static final int ENTER = 257;
    /** The Tab key. Hosts use it to move focus when the focused widget ignores it. */
    public static final int TAB = 258;
    /** The Backspace key. */
    public static final int BACKSPACE = 259;
    /** The forward Delete key. */
    public static final int DELETE = 261;
    /** The right arrow key. */
    public static final int RIGHT = 262;
    /** The left arrow key. */
    public static final int LEFT = 263;
    /** The down arrow key. */
    public static final int DOWN = 264;
    /** The up arrow key. */
    public static final int UP = 265;
    /** The Home key. */
    public static final int HOME = 268;
    /** The End key. */
    public static final int END = 269;
    /** The Enter key on the numeric keypad. */
    public static final int KP_ENTER = 335;
    // Letter keys carry their ASCII code in GLFW; named for the clipboard shortcuts.
    /** The C key, for Ctrl+C copy. */
    public static final int C = 67;
    /** The V key, for Ctrl+V paste. */
    public static final int V = 86;
    /** The X key, for Ctrl+X cut. */
    public static final int X = 88;

    private PaneKeys() {
    }
}
