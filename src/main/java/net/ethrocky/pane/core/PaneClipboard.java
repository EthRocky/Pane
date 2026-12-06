package net.ethrocky.pane.core;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Clipboard access for text widgets. Headless-safe: without an installed provider
 *  copies live in-process, which already covers field-to-field copying. Game runtimes
 *  install the OS clipboard, through the game's keyboard handler, at startup so text also
 *  moves in and out of the game. */
public final class PaneClipboard {
    private static String memory = "";
    private static Supplier<String> getter;
    private static Consumer<String> setter;

    private PaneClipboard() {
    }

    /** Point at the OS clipboard. Either side may fail (no window yet, non-text
     *  content); the in-process copy is the standing fallback.
     *  @param get reads the OS clipboard; it may return null or throw, and null leaves
     *             reads in-process only
     *  @param set writes to the OS clipboard; errors are ignored, and null leaves writes
     *             in-process only */
    public static void install(Supplier<String> get, Consumer<String> set) {
        getter = get;
        setter = set;
    }

    /** Current clipboard text: the OS clipboard when installed and readable, otherwise the
     *  last text passed to {@link #set(String)}.
     *  @return the clipboard text, never null */
    public static String get() {
        if (getter != null) {
            try {
                String s = getter.get();
                if (s != null) return s;
            } catch (Throwable ignored) {
            }
        }
        return memory;
    }

    /** Copies text to the in-process clipboard and, when installed, to the OS clipboard.
     *  An error from the OS side is swallowed.
     *  @param s the text to copy; null is stored as an empty string */
    public static void set(String s) {
        memory = s == null ? "" : s;
        if (setter != null) {
            try {
                setter.accept(memory);
            } catch (Throwable ignored) {
            }
        }
    }
}
