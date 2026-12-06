package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** Horizontal bar filled with the theme accent in proportion to a State. Display only: it
 *  takes no input. The natural size is 140 by 8, and the style's width and height replace it. */
public class ProgressBar extends Component {
    private final State<Float> progress;

    private ProgressBar(State<Float> progress) {
        this.progress = progress;
    }

    /** A bar that shows {@code progress}. The value is read on every paint, so changes show on
     *  the next frame.
     *  @param progress fraction done from 0 to 1; values outside are clamped and null draws empty
     *  @return a new progress bar */
    public static ProgressBar of(State<Float> progress) {
        return new ProgressBar(progress);
    }

    /** The style's width and height where set, otherwise 140 by 8 pixels. */
    @Override
    public Size measure(TextMeasurer tm) {
        return new Size(style.width != null ? style.width : 140,
                style.height != null ? style.height : 8);
    }

    /** Draws the track in theme colours and fills it with the accent colour from the left, in
     *  proportion to the State. The style's background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        r.fill(bounds, theme.surface());
        r.border(bounds, theme.border(), 1);
        Float p = progress.get();
        float t = p == null ? 0f : Math.max(0f, Math.min(1f, p));
        int fillW = Math.round((bounds.w() - 2) * t);
        if (fillW > 0) r.fill(new Rect(bounds.x() + 1, bounds.y() + 1, fillW, bounds.h() - 2), theme.accent());
    }
}
