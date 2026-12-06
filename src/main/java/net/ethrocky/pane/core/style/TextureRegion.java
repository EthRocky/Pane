package net.ethrocky.pane.core.style;

/**
 * A rectangle of a texture sheet, addressed the way vanilla GUI sheets are: the sheet id
 * ("namespace:path"), the region's top-left (u, v) and size on the sheet, and the sheet's
 * full size. Kept as plain data so core never imports Minecraft; McRenderer resolves the
 * id when it draws, so an id that is not a valid resource location fails only at that point.
 *
 * @param sheet the sheet's resource id, "namespace:path", for example
 *              "minecraft:textures/gui/container/generic_54.png"
 * @param u left edge of the region on the sheet, in texels
 * @param v top edge of the region on the sheet, in texels
 * @param w width of the region in texels; also its drawn width when not stretched
 * @param h height of the region in texels; also its drawn height when not stretched
 * @param texW full width of the sheet in texels
 * @param texH full height of the sheet in texels
 */
public record TextureRegion(String sheet, int u, int v, int w, int h, int texW, int texH) {

    /** A region of a standard 256x256 GUI sheet.
     *  @param sheet the sheet's resource id, "namespace:path"
     *  @param u left edge of the region on the sheet, in texels
     *  @param v top edge of the region on the sheet, in texels
     *  @param w width of the region in texels
     *  @param h height of the region in texels
     *  @return a new region with a sheet size of 256 by 256 */
    public static TextureRegion of(String sheet, int u, int v, int w, int h) {
        return new TextureRegion(sheet, u, v, w, h, 256, 256);
    }

    /** A region of a sheet of any size. Same as the constructor, named to match the
     *  256x256 shortcut.
     *  @param sheet the sheet's resource id, "namespace:path"
     *  @param u left edge of the region on the sheet, in texels
     *  @param v top edge of the region on the sheet, in texels
     *  @param w width of the region in texels
     *  @param h height of the region in texels
     *  @param texW full width of the sheet in texels
     *  @param texH full height of the sheet in texels
     *  @return a new region */
    public static TextureRegion of(String sheet, int u, int v, int w, int h, int texW, int texH) {
        return new TextureRegion(sheet, u, v, w, h, texW, texH);
    }
}
