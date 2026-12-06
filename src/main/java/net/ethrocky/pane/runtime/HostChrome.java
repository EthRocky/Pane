package net.ethrocky.pane.runtime;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Popups;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.Toasts;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

import java.util.List;

/** The chrome every host paints the same way (the popup layer, toasts and tooltips), plus
 *  the popup's click rule. PaneOverlay (HUD) and PaneScreen (vanilla Screen) both route
 *  through here so the two hosts cannot drift apart; a custom host may use it too. Every
 *  method runs on the render thread. */
public final class HostChrome {
    /** Extra pixels between tooltip lines; the font's line height already carries the descender. */
    private static final int LINE_GAP = 1;

    private HostChrome() {
    }

    /** Lays out the popup at its requested position (only when dirty), slid on-screen so a
     *  menu opened near an edge is never cut off, then paints it. A popup taller than the
     *  screen gets the screen's height; a dropdown list scrolls inside it. Null popup: no-op.
     *  @param r the renderer for this frame, also used to measure the popup
     *  @param theme the active theme
     *  @param popup the open popup, usually {@link Popups#current()}, or null
     *  @param screenW the GUI-scaled screen width in pixels
     *  @param screenH the GUI-scaled screen height in pixels */
    public static void paintPopup(PaneRenderer r, Theme theme, Component popup, int screenW, int screenH) {
        if (popup == null) return;
        if (popup.consumeDirty()) {
            Size s = popup.measure(r);
            int h = screenH > 0 ? Math.min(s.h(), screenH) : s.h();
            int px = Math.max(0, Math.min(Popups.x(), screenW - s.w()));
            int py = Math.max(0, Math.min(Popups.y(), screenH - h));
            popup.layout(new Rect(px, py, s.w(), h), r);
        }
        popup.paint(r, theme);
    }

    /** Where both hosts put a modal, and a Pane screen its root: centred on the screen, but never
     *  above or left of the screen's corner, so a tree larger than the screen keeps its top and
     *  left edge, its title among them, in view. */
    static Rect centred(Size s, int screenW, int screenH) {
        return new Rect(Math.max(0, (screenW - s.w()) / 2), Math.max(0, (screenH - s.h()) / 2), s.w(), s.h());
    }

    /** A press while a popup is open never reaches anything beneath it. Inside the popup's
     *  bounds the popup handles it (true when consumed, which the host counts as a live
     *  press); outside, the popup closes and the press is dropped: click-away, no
     *  click-through. Callers check {@link Popups#current()} first.
     *  @param popup the open popup, not null
     *  @param press the DOWN event, in GUI-scaled coordinates
     *  @return true if the popup consumed the press; false when it was outside or ignored.
     *          Either way the host must not pass the press on */
    public static boolean pressPopup(Component popup, UiEvent.Mouse press) {
        if (popup.bounds().contains(press.x(), press.y())) return popup.onMouse(press);
        Popups.close();
        return false;
    }

    /** Multi-line tooltip beside the cursor, kept fully on-screen. Null or empty: no-op.
     *  @param r the renderer for this frame
     *  @param theme the active theme
     *  @param lines the lines to show, usually from {@link Component#tooltipLines()}, or null
     *  @param mouseX pointer x in GUI pixels; the box starts 8 pixels right of it
     *  @param mouseY pointer y in GUI pixels; the box starts 8 pixels below it
     *  @param screenW the GUI-scaled screen width in pixels
     *  @param screenH the GUI-scaled screen height in pixels */
    public static void paintTooltip(PaneRenderer r, Theme theme, List<String> lines,
                                    double mouseX, double mouseY, int screenW, int screenH) {
        if (lines == null || lines.isEmpty()) return;
        int textW = 0;
        for (String line : lines) textW = Math.max(textW, r.width(line));
        int lineH = r.height();
        int w = textW + 8;
        int h = lines.size() * lineH + (lines.size() - 1) * LINE_GAP + 6;
        int x = (int) mouseX + 8;
        int y = (int) mouseY + 8;
        if (x + w > screenW) x = screenW - w;
        if (y + h > screenH) y = screenH - h;
        x = Math.max(0, x);
        y = Math.max(0, y);
        Rect box = new Rect(x, y, w, h);
        r.fill(box, theme.surfaceRaised());
        r.border(box, theme.border(), 1);
        int ty = y + 3;
        for (String line : lines) {
            r.text(line, x + 4, ty, theme.text());
            ty += lineH + LINE_GAP;
        }
    }

    /** Toasts stack down from the top-right corner, oldest first, fading over their last 600 ms.
     *  @param r the renderer for this frame
     *  @param theme the active theme
     *  @param toasts the live toasts, usually {@code Toasts.active(now)}
     *  @param now the current time in {@link System#currentTimeMillis()} milliseconds
     *  @param screenW the GUI-scaled screen width in pixels */
    public static void paintToasts(PaneRenderer r, Theme theme, List<Toasts.Toast> toasts, long now, int screenW) {
        int y = 8;
        for (Toasts.Toast t : toasts) {
            long age = now - t.shownAt();
            float alpha = age > Toasts.TTL_MS - 600 ? (Toasts.TTL_MS - age) / 600f : 1f;
            if (alpha < 0.05f) continue;
            int w = r.width(t.message()) + 12;
            int h = r.height() + 8;
            Rect box = new Rect(screenW - w - 8, y, w, h);
            r.fill(box, fade(theme.surfaceRaised(), alpha));
            r.border(box, fade(theme.accent(), alpha), 1);
            r.text(t.message(), box.x() + 6, box.y() + 4, fade(theme.text(), alpha));
            y += h + 4;
        }
    }

    private static int fade(int argb, float alpha) {
        int a = Math.round((argb >>> 24) * alpha);
        return (Math.max(a, 8) << 24) | (argb & 0xFFFFFF);
    }
}
