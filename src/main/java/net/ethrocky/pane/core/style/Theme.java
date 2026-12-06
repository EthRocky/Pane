package net.ethrocky.pane.core.style;

/** Token set every widget paints from. Swapping the theme restyles the whole tree.
 *  Colours are ARGB ints (0xAARRGGBB).
 *
 *  @param surface base background: window bodies, text fields, inactive tabs and pressed
 *                 buttons; also the text colour on accent-filled rows
 *  @param surfaceRaised background of raised controls and floating panels: buttons,
 *                       dropdowns, menus, dialogs, tooltips and toasts
 *  @param text main text colour
 *  @param textDim secondary text: dim labels, placeholders, table headers, scrollbar thumbs
 *  @param accent highlight for hover and focus outlines, selections and slider or
 *                progress fills
 *  @param border outline colour for controls and panels
 *  @param padding inner padding in GUI pixels. Every built-in theme uses 6, the value a
 *                 component falls back to when its style sets none; the built-in widgets
 *                 do not read this token
 *  @param gap space between children in GUI pixels. Every built-in theme uses 4, the value
 *             a component falls back to when its style sets none; the built-in widgets do
 *             not read this token */
public record Theme(int surface, int surfaceRaised, int text, int textDim,
                    int accent, int border, int padding, int gap) {

    /** Dark tool aesthetic: the default for editor-style overlays. */
    public static final Theme STUDIO = new Theme(
            0xE61E1F24, 0xF2292A31, 0xFFE8E8EC, 0xFF9A9AA5,
            0xFF4FA3FF, 0xFF3A3B44, 6, 4);

    /** Matches vanilla Minecraft screens for mods that want to blend in. */
    public static final Theme VANILLA = new Theme(
            0xE8303030, 0xF2404040, 0xFFFFFFFF, 0xFFAAAAAA,
            0xFFFFFF55, 0xFF8B8B8B, 6, 4);

    /** Light companion to STUDIO, with the same geometry and inverted values, so a mod can
     *  ship a dark/light pair by swapping one token set. */
    public static final Theme PAPER = new Theme(
            0xF2F1F2F5, 0xFAFFFFFF, 0xFF1D1E24, 0xFF70717C,
            0xFF2B6FD9, 0xFFC8C9D2, 6, 4);

    // ---- derived tones ----
    // Disabled controls fade their existing colours toward the surface rather than
    // taking two more tokens, so every theme (custom ones included) greys out for free.

    /** Text on a disabled control: the dim tone pulled halfway into the surface, so it
     *  reads as locked rather than merely secondary.
     *  @return the colour as ARGB, with textDim's alpha */
    public int textDisabled() {
        return blend(textDim, surface, 0.5f);
    }

    /** Outline of a disabled control: the border tone pulled halfway into the surface.
     *  @return the colour as ARGB, with border's alpha */
    public int borderDisabled() {
        return blend(border, surface, 0.5f);
    }

    /** Channel-wise blend of {@code from} toward {@code to} by {@code t}, keeping
     *  {@code from}'s alpha (text must stay opaque for the font renderer). */
    private static int blend(int from, int to, float t) {
        int a = from >>> 24;
        int r = lerp((from >> 16) & 0xFF, (to >> 16) & 0xFF, t);
        int g = lerp((from >> 8) & 0xFF, (to >> 8) & 0xFF, t);
        int b = lerp(from & 0xFF, to & 0xFF, t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int lerp(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }
}
