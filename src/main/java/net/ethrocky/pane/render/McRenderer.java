package net.ethrocky.pane.render;

import net.ethrocky.pane.core.Rect;
import net.ethrocky.pane.core.style.TextureRegion;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The one class that knows how Minecraft draws. Porting Pane to another game
 *  version means re-checking the calls in here and nothing else. */
public final class McRenderer implements PaneRenderer {
    /** Sheet ids parsed once: a renderer is built per frame and a sprite-heavy tree
     *  would otherwise re-parse every id every frame. Render thread only. */
    private static final Map<String, Identifier> SHEETS = new HashMap<>();

    private final GuiGraphicsExtractor ctx;
    private final Font font;

    /** Wraps the game's GUI draw context for the current frame, with {@code font} for drawing
     *  and measuring text. Hosts build a new renderer every frame and do not keep it past
     *  that frame. Render thread only.
     *  @param ctx the game's GUI draw context for this frame
     *  @param font the font text is drawn and measured with, usually the game's default font */
    public McRenderer(GuiGraphicsExtractor ctx, Font font) {
        this.ctx = ctx;
        this.font = font;
    }

    /** Fills the rectangle with the game's own GUI fill. */
    @Override
    public void fill(Rect r, int argb) {
        ctx.fill(r.x(), r.y(), r.right(), r.bottom(), argb);
    }

    /** Four fills that do not overlap at the corners, so a see-through colour blends only once there. */
    @Override
    public void border(Rect r, int argb, int width) {
        ctx.fill(r.x(), r.y(), r.right(), r.y() + width, argb);
        ctx.fill(r.x(), r.bottom() - width, r.right(), r.bottom(), argb);
        ctx.fill(r.x(), r.y() + width, r.x() + width, r.bottom() - width, argb);
        ctx.fill(r.right() - width, r.y() + width, r.right(), r.bottom() - width, argb);
    }

    /** Draws with the font given to the constructor. From 26.1 the text has the game's drop
     *  shadow; before that it has none. A colour with an alpha below 4, such as 0x55FF55 given
     *  without alpha, is drawn opaque on every version, as the game itself did before 26.1; from
     *  26.1 the game would draw it see-through or not at all. */
    @Override
    public void text(String s, int x, int y, int argb) {
        if ((argb & 0xFC000000) == 0) argb |= 0xFF000000;
        //? if >=26.1 {
        ctx.text(font, s, x, y, argb);
        //?} else {
        /*ctx.drawString(font, s, x, y, argb, false);
        *///?}
    }

    /** Fills the rectangle with the game's own GUI gradient. */
    @Override
    public void gradientV(Rect r, int topArgb, int bottomArgb) {
        ctx.fillGradient(r.x(), r.y(), r.right(), r.bottom(), topArgb, bottomArgb);
    }

    /** Pushes onto the game's scissor stack, shared with vanilla GUI code drawing in the same frame. */
    @Override
    public void pushClip(Rect r) {
        ctx.enableScissor(r.x(), r.y(), r.right(), r.bottom());
    }

    /** Pops the game's scissor stack. */
    @Override
    public void popClip() {
        ctx.disableScissor();
    }

    /** Measured with the font given to the constructor. */
    @Override
    public int width(String s) {
        return font.width(s);
    }

    /** The line height of the font given to the constructor. */
    @Override
    public int height() {
        return font.lineHeight;
    }

    // ---- sprites + items ----

    /** Sheet ids that failed to parse, so the error is logged once and not thrown every frame. */
    private static final Set<String> BAD_SHEETS = new HashSet<>();

    /** The parsed sheet id, or null for a malformed one, which is logged the first time. */
    private static Identifier sheetId(String id) {
        Identifier sheet = SHEETS.get(id);
        if (sheet != null || BAD_SHEETS.contains(id)) return sheet;
        try {
            sheet = Identifier.parse(id);
        } catch (RuntimeException e) {
            BAD_SHEETS.add(id);
            LoggerFactory.getLogger("pane").error("Pane skips a texture with a malformed sheet id '{}': {}", id, e.getMessage());
            return null;
        }
        SHEETS.put(id, sheet);
        return sheet;
    }

    /** Parses the region's sheet id on first use and keeps it. A malformed id is logged once and
     *  draws nothing, so one bad texture cannot break the HUD. */
    @Override
    public void blit(TextureRegion region, int x, int y, int w, int h) {
        Identifier sheet = sheetId(region.sheet());
        if (sheet == null) return;
        //? if >=1.21.6 {
        ctx.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sheet, x, y,
                (float) region.u(), (float) region.v(), w, h,
                region.w(), region.h(), region.texW(), region.texH());
        //?} else if >=1.21.2 {
        /*ctx.blit(net.minecraft.client.renderer.RenderType::guiTextured, sheet, x, y,
                (float) region.u(), (float) region.v(), w, h,
                region.w(), region.h(), region.texW(), region.texH());
        *///?} else {
        /*ctx.blit(sheet, x, y, w, h, (float) region.u(), (float) region.v(),
                region.w(), region.h(), region.texW(), region.texH());
        *///?}
    }

    /** Draws nothing for null or an empty stack; anything else that is not an {@code ItemStack}
     *  throws {@link ClassCastException}. Before 1.21.6 it also resets the depth under the item (the
     *  whole depth buffer on 1.21.5), so later drawing covers it. */
    @Override
    public void item(Object itemStack, int x, int y) {
        if (itemStack == null) return;
        ItemStack stack = (ItemStack) itemStack;
        if (stack.isEmpty()) return;
        //? if >=26.1 {
        ctx.item(stack, x, y);
        //?} else {
        /*ctx.renderItem(stack, x, y);
        *///?}
        //? if <1.21.6 {
        /*flattenDepth(x, y, 16, 16);
        *///?}
    }

    /** Draws the game's item overlay with the font given to the constructor. Null, empty and
     *  wrong-type stacks and the depth reset before 1.21.6 work as in {@link #item}. */
    @Override
    public void itemDecorations(Object itemStack, int x, int y, String countText) {
        if (itemStack == null) return;
        ItemStack stack = (ItemStack) itemStack;
        if (stack.isEmpty()) return;
        //? if >=26.1 {
        ctx.itemDecorations(font, stack, x, y, countText);
        //?} else {
        /*ctx.renderItemDecorations(font, stack, x, y, countText);
        *///?}
        //? if <1.21.6 {
        /*// The count is right-aligned to the slot and overhangs it by a pixel either way.
        flattenDepth(x - 8, y, 26, 18);
        *///?}
    }

    // Through 1.21.5 the GUI draws immediately with a depth test: an item sits at z=150 and
    // its count at z=200, so anything Pane paints over them afterwards at z=0 (hover ring,
    // disabled tint, a tooltip or popup) would lose the test. Resetting the depth under the
    // item restores painter's order. The 1.21.6+ gui renderer draws in submission order and
    // needs none of this.

    //? if <1.21.5 {
    /*private void flattenDepth(int x, int y, int w, int h) {
        // The count text is still queued in the buffer source at this point; it must land
        // before the clear, or it is drawn afterwards at its own depth on top of everything.
        ctx.flush();
        // Scoped through the GuiGraphics scissor stack so it nests inside any Pane clip.
        ctx.enableScissor(x, y, x + w, y + h);
        org.lwjgl.opengl.GL11.glClear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
        ctx.disableScissor();
    }
    *///?}

    //? if >=1.21.5 && <1.21.6 {
    /*private void flattenDepth(int x, int y, int w, int h) {
        // 1.21.5 only exposes whole-texture clears (its scissor state lives per render pass).
        // Flush first: the queued count text must be drawn before the depth reset, not after.
        ctx.flush();
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(
                net.minecraft.client.Minecraft.getInstance().getMainRenderTarget().getDepthTexture(), 1.0);
    }
    *///?}
}
