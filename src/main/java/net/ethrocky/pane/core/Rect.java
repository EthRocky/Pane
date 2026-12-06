package net.ethrocky.pane.core;

/** Integer rectangle in GUI-scaled coordinates. Half-open: contains() includes the left/top
 *  edges and excludes the right/bottom ones, so adjacent rects never both claim a point.
 *
 *  @param x left edge in GUI pixels
 *  @param y top edge in GUI pixels
 *  @param w width in GUI pixels; 0 or less contains no point
 *  @param h height in GUI pixels; 0 or less contains no point */
public record Rect(int x, int y, int w, int h) {

    /** Whether a point lies inside, using the half-open rule above.
     *  @param px point x in GUI pixels
     *  @param py point y in GUI pixels
     *  @return true if the point is inside this rect */
    public boolean contains(double px, double py) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    /** The x just past the right edge ({@code x + w}), which contains() excludes.
     *  @return the right edge in GUI pixels */
    public int right()  { return x + w; }
    /** The y just past the bottom edge ({@code y + h}), which contains() excludes.
     *  @return the bottom edge in GUI pixels */
    public int bottom() { return y + h; }

    /** This rect shrunk by {@code amount} on every side (never inverting). Width and height
     *  stop at 0; a negative amount grows the rect instead.
     *  @param amount pixels to take off each side
     *  @return a new rect; this one is unchanged */
    public Rect inset(int amount) {
        int nw = Math.max(0, w - amount * 2);
        int nh = Math.max(0, h - amount * 2);
        return new Rect(x + amount, y + amount, nw, nh);
    }
}
