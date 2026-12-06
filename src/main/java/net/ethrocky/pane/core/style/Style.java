package net.ethrocky.pane.core.style;

/** Nullable-field property bag. A null field means "not set": {@link #mergedOver(Style)}
 *  takes it from the base style, and painting falls back to the theme or a built-in
 *  default. So a Style only ever states what it changes. Colours are ARGB ints
 *  (0xAARRGGBB). Fields are public and mutable, and one Style may be shared by several
 *  components, so a change shows on all of them. */
public final class Style {
    /** Background fill colour as ARGB. The default paint fills the bounds with it; null
     *  draws no fill (some widgets then paint their own theme colour). */
    public Integer bg;
    /** Text colour as ARGB. Label uses it in place of the theme's text colour; null keeps
     *  the theme colour. */
    public Integer fg;
    /** Border colour as ARGB. The default paint draws a border only when this is set. */
    public Integer borderColor;
    /** Border thickness in GUI pixels. Null means 1. Only used when {@link #borderColor} is set. */
    public Integer borderWidth;
    /** Inner padding on each side in GUI pixels. Null means 6. */
    public Integer padding;
    /** Space between neighbouring children in GUI pixels. Null means 4. */
    public Integer gap;
    /** Width in GUI pixels that replaces the measured width. Null keeps the measured width.
     *  The parent can still stretch or grow the component past it. */
    public Integer width;
    /** Height in GUI pixels that replaces the measured height. Null keeps the measured
     *  height. The parent can still stretch or grow the component past it. */
    public Integer height;
    /** Flex grow weight: this component's share of the parent's spare main-axis space.
     *  Null or 0 keeps the measured size. A negative value makes the next layout throw. */
    public Integer grow;
    /** Sprite drawn as the background, over {@link #bg} and under the border. */
    public TextureRegion bgTexture;
    /** Whether {@link #bgTexture} stretches to the component's bounds (default: drawn 1:1
     *  at the component's origin, the way vanilla draws its GUI sheets). */
    public Boolean bgTextureStretch;

    private Style() {
    }

    /** Creates a style with every field unset, so everything falls back to the defaults.
     *  @return a new, empty style */
    public static Style empty() {
        return new Style();
    }

    /** Sets the background fill colour.
     *  @param argb the colour as 0xAARRGGBB
     *  @return this style, for chaining */
    public Style bg(int argb)          { this.bg = argb; return this; }
    /** Sets the text colour, used by Label in place of the theme's.
     *  @param argb the colour as 0xAARRGGBB
     *  @return this style, for chaining */
    public Style fg(int argb)          { this.fg = argb; return this; }
    /** Sets the border colour, which turns the default border on.
     *  @param argb the colour as 0xAARRGGBB
     *  @return this style, for chaining */
    public Style borderColor(int argb) { this.borderColor = argb; return this; }
    /** Sets the border thickness.
     *  @param px thickness in GUI pixels
     *  @return this style, for chaining */
    public Style borderWidth(int px)   { this.borderWidth = px; return this; }
    /** Sets the inner padding on each side.
     *  @param px padding in GUI pixels
     *  @return this style, for chaining */
    public Style padding(int px)       { this.padding = px; return this; }
    /** Sets the space between neighbouring children.
     *  @param px gap in GUI pixels
     *  @return this style, for chaining */
    public Style gap(int px)           { this.gap = px; return this; }
    /** Sets a width that replaces the measured one.
     *  @param px width in GUI pixels
     *  @return this style, for chaining */
    public Style width(int px)         { this.width = px; return this; }
    /** Sets a height that replaces the measured one.
     *  @param px height in GUI pixels
     *  @return this style, for chaining */
    public Style height(int px)        { this.height = px; return this; }
    /** Sets the flex grow weight. A component normally calls this through
     *  {@code Component.grow(int)}, which also marks the tree for layout.
     *  @param weight 0 or more, where 0 keeps the measured size
     *  @return this style, for chaining */
    public Style grow(int weight)      { this.grow = weight; return this; }

    /** Texture-sheet background: the region is drawn 1:1 at the component's origin
     *  unless {@link #bgTextureStretch(boolean)} is set.
     *  @param region the sprite to draw, or null to remove it
     *  @return this style, for chaining */
    public Style bgTexture(TextureRegion region) { this.bgTexture = region; return this; }

    /** Convenience for the common vanilla case: a region of a sheet whose full size is known.
     *  Same as {@code bgTexture(new TextureRegion(sheet, u, v, w, h, texW, texH))}.
     *  @param sheet the sheet's resource id, "namespace:path"
     *  @param u left edge of the region on the sheet, in texels
     *  @param v top edge of the region on the sheet, in texels
     *  @param w width of the region in texels
     *  @param h height of the region in texels
     *  @param texW full width of the sheet in texels
     *  @param texH full height of the sheet in texels
     *  @return this style, for chaining */
    public Style bgTexture(String sheet, int u, int v, int w, int h, int texW, int texH) {
        return bgTexture(new TextureRegion(sheet, u, v, w, h, texW, texH));
    }

    /** Chooses how the background texture is drawn.
     *  @param stretch true to stretch it over the whole bounds, false to draw it 1:1 at
     *                 the component's top-left corner
     *  @return this style, for chaining */
    public Style bgTextureStretch(boolean stretch) { this.bgTextureStretch = stretch; return this; }

    /** New Style where this wins wherever it has a value, falling back to base. Neither
     *  input is changed. Style sheets use it to layer rules under a component's own style.
     *  @param base the style to take unset values from, not null
     *  @return a new style holding the merged values */
    public Style mergedOver(Style base) {
        Style out = new Style();
        out.bg          = bg          != null ? bg          : base.bg;
        out.fg          = fg          != null ? fg          : base.fg;
        out.borderColor = borderColor != null ? borderColor : base.borderColor;
        out.borderWidth = borderWidth != null ? borderWidth : base.borderWidth;
        out.padding     = padding     != null ? padding     : base.padding;
        out.gap         = gap         != null ? gap         : base.gap;
        out.width       = width       != null ? width       : base.width;
        out.height      = height      != null ? height      : base.height;
        out.grow        = grow        != null ? grow        : base.grow;
        out.bgTexture        = bgTexture        != null ? bgTexture        : base.bgTexture;
        out.bgTextureStretch = bgTextureStretch != null ? bgTextureStretch : base.bgTextureStretch;
        return out;
    }
}
