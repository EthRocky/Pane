package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;
import net.minecraft.world.item.ItemStack;

/** A stock 18×18 item slot: sunken chrome from the theme, the stack drawn 16×16 inside it,
 *  its count and durability on top. A click (press and release inside, button 0) fires
 *  {@link #onClick(Runnable)}. Disabling the slot, or anything above it, tints it dark and
 *  swallows the click. Tooltips come from {@link Component#tooltip(java.util.List)} as on any
 *  widget.
 *
 *  A style with {@code bg} or {@code bgTexture} replaces the theme chrome, so the vanilla slot
 *  sprite drops in through {@code Style.bgTexture(...)}. */
public class ItemSlot extends Component {
    private static final int SIZE = 18;

    private static final Runnable NOTHING = () -> {};

    private ItemStack stack;
    private Runnable onClick = NOTHING;
    private boolean showCount = true;
    private String countText;
    private boolean hoverRing = true;
    private boolean pressed;

    private ItemSlot(ItemStack stack) {
        this.stack = stack;
    }

    /** A slot showing {@code stack}. The stack is kept by reference, not copied, so changes
     *  to it show on the next frame.
     *  @param stack the stack to show; null or empty leaves the slot bare
     *  @return a new slot that does nothing on click until {@link #onClick} is set */
    public static ItemSlot of(ItemStack stack) {
        return new ItemSlot(stack);
    }

    /** Replaces the displayed stack; null or empty leaves the slot bare.
     *  @param stack the stack to show, kept by reference
     *  @return this slot, for chaining */
    public ItemSlot stack(ItemStack stack) {
        this.stack = stack;
        return this;
    }

    /** The stack this slot shows.
     *  @return the stack as last set, which may be null or empty */
    public ItemStack stack() {
        return stack;
    }

    /** Sets what runs on a left click (press and release both inside the slot), replacing the
     *  previous action. It does not run while the slot is disabled.
     *  @param action the action to run, or null for nothing
     *  @return this slot, for chaining */
    public ItemSlot onClick(Runnable action) {
        this.onClick = action == null ? NOTHING : action;
        return this;
    }

    /** Whether the count / durability overlay is drawn. Default true.
     *  @param show false to draw the item alone
     *  @return this slot, for chaining */
    public ItemSlot showCount(boolean show) {
        this.showCount = show;
        return this;
    }

    /** Text drawn in place of the stack's own count (null restores the count). The
     *  durability bar is still drawn. Nothing shows while {@link #showCount} is off.
     *  @param text the text to draw at the count position, or null
     *  @return this slot, for chaining */
    public ItemSlot countText(String text) {
        this.countText = text;
        return this;
    }

    /** Whether the item area lightens under the cursor. Default true.
     *  @param ring false to keep the slot unchanged on hover
     *  @return this slot, for chaining */
    public ItemSlot hoverRing(boolean ring) {
        this.hoverRing = ring;
        return this;
    }

    /** The style's width and height where set, otherwise 18 by 18 pixels. */
    @Override
    public Size measure(TextMeasurer tm) {
        int w = style.width != null ? style.width : SIZE;
        int h = style.height != null ? style.height : SIZE;
        return new Size(w, h);
    }

    /** A left press on the slot arms it and a left release over it clicks; the release is consumed
     *  wherever it lands while the slot is armed. Other buttons are not used. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        if (!isEffectivelyEnabled()) return false;
        switch (e.kind()) {
            case DOWN -> {
                if (e.button() == 0 && e.inside(bounds)) {
                    pressed = true;
                    return true;
                }
            }
            case UP -> {
                if (pressed && e.button() == 0) {
                    pressed = false;
                    if (e.inside(bounds)) onClick.run();
                    return true;
                }
            }
            default -> { }
        }
        return false;
    }

    /** Disarms a press, so a release that arrives later cannot click. */
    @Override
    protected void interrupt() {
        pressed = false;
    }

    /** Draws the sunken theme chrome unless the style sets a background or texture, then the
     *  style's own background, the stack and its overlay, the hover light, and a dark tint while
     *  disabled. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        boolean enabled = isEffectivelyEnabled();
        // Disabled subtrees never see the release, so a press must not outlive the lock.
        if (!enabled) pressed = false;
        if (style.bg == null && style.bgTexture == null) {
            // Sunken: the window surface pulled darker inside the standard border.
            r.fill(bounds, theme.surface());
            r.fill(bounds.inset(1), 0x30000000);
            r.border(bounds, theme.border(), 1);
        }
        super.paintSelf(r, theme);
        Rect itemRect = new Rect(bounds.x() + 1, bounds.y() + 1, 16, 16);
        if (stack != null && !stack.isEmpty()) {
            r.item(stack, itemRect.x(), itemRect.y());
            if (showCount) r.itemDecorations(stack, itemRect.x(), itemRect.y(), countText);
        }
        if (hoverRing && hovered && enabled) r.fill(itemRect, 0x80FFFFFF);
        if (!enabled) r.fill(bounds, 0x80000000);
    }
}
