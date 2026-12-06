package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** Fixed-height viewport over a COLUMN of children. The children are laid out in
 *  real screen space, just shifted up by the scroll offset, so hit-testing and
 *  every widget behaviour work unchanged; paint clips them to the viewport. A thin
 *  scrollbar on the right appears when the content is taller than the viewport; it can be
 *  dragged or clicked, and one wheel tick scrolls 12 pixels. */
public class ScrollContainer extends Component {
    private static final int BAR_W = 4;
    private static final int WHEEL_STEP = 12;

    private int scrollY;
    private int contentH;
    private boolean draggingThumb;
    private double dragGrabY;
    // Navigation targets wait for a layout with fresh content metrics: right after a
    // setItems/rebuild the content height is stale and any clamp done now would be wrong.
    private Integer pendingScrollY;
    private Component pendingReveal;

    private ScrollContainer(int viewportHeight) {
        style.height(viewportHeight);
    }

    /** A scroll container of a fixed height. Its width follows the widest child unless the
     *  style sets one.
     *  @param viewportHeight the container's full height in GUI pixels, padding included; it
     *                        is written into this container's style as its height
     *  @return a new, empty scroll container */
    public static ScrollContainer of(int viewportHeight) {
        return new ScrollContainer(viewportHeight);
    }

    /** How far the content is scrolled.
     *  @return the offset in GUI pixels from the top, 0 when not scrolled */
    public int scrollY() {
        return scrollY;
    }

    /** Scrolls the content to offset {@code y}, clamped to the scroll range. Safe to call
     *  before layout has run: the target is applied at the start of the next layout.
     *  @param y the wanted offset from the top in GUI pixels
     *  @return this container, for chaining */
    public ScrollContainer scrollTo(int y) {
        pendingScrollY = y;
        pendingReveal = null;
        invalidate();
        return this;
    }

    /** Scrolls the least distance that brings {@code child} (any descendant) fully into the
     *  viewport; one taller than the viewport aligns its top. Like scrollTo, fine to call
     *  before layout: the child's bounds are read once the next layout has placed it.
     *  A component that isn't inside this container is ignored.
     *  @param child the component to bring into view
     *  @return this container, for chaining */
    public ScrollContainer scrollToChild(Component child) {
        pendingReveal = child;
        pendingScrollY = null;
        invalidate();
        return this;
    }

    /** The style's width, or the widest child plus padding and 6 pixels for the scrollbar, by the
     *  style's height, which {@link #of(int)} sets; 150 if a replaced style has none. It also
     *  records the content's height, which sets the scroll range. */
    @Override
    public Size measure(TextMeasurer tm) {
        int maxW = 0;
        contentH = 0;
        for (Component c : children) {
            Size s = c.measure(tm);
            maxW = Math.max(maxW, s.w());
            contentH += s.h();
        }
        if (children.size() > 1) contentH += gapPx() * (children.size() - 1);
        int w = style.width != null ? style.width : maxW + pad() * 2 + BAR_W + 2;
        int h = style.height != null ? style.height : 150;
        return new Size(w, h);
    }

    private int viewportH() {
        return Math.max(0, bounds.h() - pad() * 2);
    }

    private int maxScroll() {
        return Math.max(0, contentH - viewportH());
    }

    private int clampScroll(int value) {
        return Math.max(0, Math.min(value, maxScroll()));
    }

    /** Applies a waiting {@link #scrollTo} or {@link #scrollToChild}, clamps the scroll to the
     *  content height from the last measure and places the children. */
    @Override
    public void layout(Rect b, TextMeasurer tm) {
        // Re-clamp against the new viewport before children take positions from it.
        int limit = Math.max(0, contentH - (b.h() - pad() * 2));
        if (pendingScrollY != null) {
            scrollY = pendingScrollY;
            pendingScrollY = null;
        }
        scrollY = Math.max(0, Math.min(scrollY, limit));
        super.layout(b, tm);
        if (pendingReveal != null) {
            Component target = pendingReveal;
            pendingReveal = null;
            int shift = revealShift(target);
            if (shift != 0) {
                scrollY = Math.max(0, Math.min(scrollY + shift, limit));
                super.layout(b, tm);    // children take their positions from scrollY
            }
        }
    }

    /** How far to scroll (positive = down) so {@code target}'s laid-out bounds sit inside
     *  the viewport; 0 when it already does or it isn't one of ours. */
    private int revealShift(Component target) {
        if (target == null || target == this || !target.isDescendantOf(this)) return 0;
        Rect c = target.bounds();
        int top = bounds.y() + pad();
        int bottom = top + viewportH();
        int shift = 0;
        if (c.bottom() > bottom) shift = c.bottom() - bottom;
        if (c.y() - shift < top) shift = c.y() - top;    // the top edge wins when both overflow
        return shift;
    }

    /** The padded area moved up by the scroll, as tall as the content or the viewport, whichever is
     *  larger. 6 pixels on the right stay free for the scrollbar even while it is hidden. */
    @Override
    protected Rect innerRect() {
        return new Rect(bounds.x() + pad(), bounds.y() + pad() - scrollY,
                Math.max(0, bounds.w() - pad() * 2 - BAR_W - 2),
                Math.max(contentH, viewportH()));
    }

    private Rect trackRect() {
        return new Rect(bounds.right() - pad() - BAR_W, bounds.y() + pad(), BAR_W, viewportH());
    }

    private Rect thumbRect() {
        Rect track = trackRect();
        if (maxScroll() == 0) return track;
        int th = Math.max(16, track.h() * viewportH() / Math.max(1, contentH));
        int ty = track.y() + (int) ((track.h() - th) * (scrollY / (double) maxScroll()));
        return new Rect(track.x(), ty, BAR_W, th);
    }

    /** The visible strip the children are clipped to: the full width, between the top and
     *  bottom padding. */
    private Rect viewportRect() {
        return new Rect(bounds.x(), bounds.y() + pad(), bounds.w(), viewportH());
    }

    /** DOWN and SCROLL only count inside the container; MOVE and UP always flow so a
     *  drag that leaves the container still updates and releases. In the top and bottom
     *  padding, where the children are clipped out of sight, they reach only the container. */
    @Override
    public boolean onMouse(UiEvent.Mouse e) {
        boolean gated = e.kind() == UiEvent.Kind.DOWN || e.kind() == UiEvent.Kind.SCROLL;
        if (gated && !e.inside(bounds)) return false;
        // Only for an enabled container: a disabled one takes the base path, which keeps the
        // press and leaves the wheel to an enclosing scroller.
        if (gated && !e.inside(viewportRect()) && isEffectivelyEnabled()) return handleMouse(e);
        return super.onMouse(e);
    }

    /** As in the base class, but in the top and bottom padding only the container's own tooltip
     *  shows, since the children there are clipped out of sight. */
    @Override
    public Component findTooltip(double x, double y) {
        if (bounds.contains(x, y) && !viewportRect().contains(x, y)) {
            return tooltipLines() != null ? this : null;
        }
        return super.findTooltip(x, y);
    }

    /** Ends a drag of the scrollbar thumb. The scroll stays where it is. */
    @Override
    protected void interrupt() {
        draggingThumb = false;
    }

    /** Handles what no child took: the wheel scrolls, the thumb drags and a press on the track jumps
     *  there. Every press and wheel turn inside the bounds is consumed, even with nothing to scroll. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        switch (e.kind()) {
            case SCROLL -> {
                scrollY = clampScroll(scrollY - (int) Math.round(e.scrollY() * WHEEL_STEP));
                invalidate();
                return true;
            }
            case DOWN -> {
                Rect thumb = thumbRect();
                if (maxScroll() > 0 && e.inside(thumb)) {
                    draggingThumb = true;
                    dragGrabY = e.y() - thumb.y();
                    return true;
                }
                if (maxScroll() > 0 && e.inside(trackRect())) {
                    jumpTo(e.y() - thumbRect().h() / 2.0);
                    return true;
                }
                return e.inside(bounds);
            }
            case MOVE -> {
                if (draggingThumb) {
                    jumpTo(e.y() - dragGrabY);
                    return true;
                }
            }
            case UP -> {
                if (draggingThumb) {
                    draggingThumb = false;
                    return true;
                }
            }
        }
        return false;
    }

    /** Positions the thumb's top edge at the given y and derives the scroll. */
    private void jumpTo(double thumbTop) {
        Rect track = trackRect();
        int th = thumbRect().h();
        int span = track.h() - th;
        if (span <= 0) return;
        double t = (thumbTop - track.y()) / span;
        scrollY = clampScroll((int) Math.round(t * maxScroll()));
        invalidate();
    }

    /** Draws the container's own style, then the children clipped between the top and bottom
     *  padding, then the scrollbar when there is something to scroll. */
    @Override
    public void paint(PaneRenderer r, Theme theme) {
        paintSelf(r, theme);
        r.pushClip(viewportRect());
        for (Component c : children) c.paint(r, theme);
        r.popClip();
        if (maxScroll() > 0) {
            r.fill(trackRect(), theme.border());
            r.fill(thumbRect(), draggingThumb ? theme.accent() : theme.textDim());
        }
    }
}
