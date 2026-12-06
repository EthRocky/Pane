package net.ethrocky.pane.core;

import net.ethrocky.pane.core.layout.Flex;
import net.ethrocky.pane.core.layout.FlexLayout;
import net.ethrocky.pane.core.style.Style;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Base of the retained tree. Default behaviour is a flex container: measure
 *  derives size from children, layout runs FlexLayout over them, paint draws
 *  the style background/border then recurses. Widgets override the pieces
 *  they change. */
public abstract class Component {

    /** Text metrics without dragging Minecraft into core; McRenderer implements it. */
    public interface TextMeasurer {
        /** Width of a string in GUI pixels when drawn in the UI font.
         *  @param s the text to measure
         *  @return its width in GUI pixels */
        int width(String s);

        /** Height of one line of text in GUI pixels (the font's line height).
         *  @return the line height in GUI pixels */
        int height();
    }

    /** The container this component was added to, or null for a root or a removed component. */
    protected Component parent;
    /** Direct children in paint order: the last one draws on top and sees mouse events first.
     *  Code that edits this list directly should call {@link #invalidate()} afterwards. */
    protected final List<Component> children = new ArrayList<>();
    /** The style this component measures and paints with. Starts empty; must not be null. */
    protected Style style = Style.empty();
    /** Axis the children are laid out along. Defaults to COLUMN. */
    protected Flex.Direction direction = Flex.Direction.COLUMN;
    /** Where children sit along the main axis when none of them grows. Defaults to START. */
    protected Flex.Justify justify = Flex.Justify.START;
    /** Where children sit across the main axis. Defaults to START. */
    protected Flex.Align align = Flex.Align.START;
    /** Rectangle from the last layout pass, in GUI-scaled pixels. Empty until the first layout. */
    protected Rect bounds = new Rect(0, 0, 0, 0);
    /** True while the pointer is over this component. Updated on every MOVE event and
     *  cleared when the component is disabled. */
    protected boolean hovered;
    private boolean dirty = true;

    // ---- tree ----

    /** Appends a child, which then paints above its earlier siblings, and marks the tree
     *  for layout. The child is not taken out of any previous parent, so remove it there
     *  first when moving it.
     *  @param child the component to add, not null
     *  @return this component, for chaining */
    public Component add(Component child) {
        child.parent = this;
        children.add(child);
        invalidate();
        return this;
    }

    /** The rectangle this component was given by the last layout pass.
     *  @return the bounds in GUI-scaled pixels, empty before the first layout */
    public Rect bounds() {
        return bounds;
    }

    /** Removes every child (for rows rebuilt from changing data). Unlike
     *  {@link #remove(Component)}, the children keep their parent link and keyboard focus
     *  held inside them is not released.
     *  @return this component, for chaining */
    public Component clearChildren() {
        children.clear();
        invalidate();
        return this;
    }

    /** Removes one child (no-op if it isn't ours). A focused widget inside it lets go of
     *  the keyboard, so removing a row can't leave a phantom focus owner behind, and any press
     *  or drag held inside it ends through {@link #interruptAll()}, since its release can no
     *  longer reach it.
     *  @param child the child to remove
     *  @return this component, for chaining */
    public Component remove(Component child) {
        if (!children.remove(child)) return this;
        Component focus = Focus.current();
        if (focus != null && focus.isDescendantOf(child)) Focus.clear();
        child.parent = null;
        child.interruptAll();
        invalidate();
        return this;
    }

    /** Number of direct children.
     *  @return the child count */
    public int childCount() {
        return children.size();
    }

    /** A direct child by position, in the order they were added.
     *  @param index position from 0 to {@code childCount() - 1}
     *  @return the child at that position
     *  @throws IndexOutOfBoundsException if {@code index} is out of range */
    public Component childAt(int index) {
        return children.get(index);
    }

    // ---- fluent config ----

    /** Replaces this component's style and marks the tree for layout. The object is kept,
     *  not copied, so later changes to it apply here too.
     *  @param s the new style, not null
     *  @return this component, for chaining */
    public Component style(Style s)                  { this.style = s; invalidate(); return this; }
    /** Sets the flex grow weight: this component's share of the spare main-axis space in its
     *  parent. It writes into the current Style object, so a Style shared with other
     *  components changes for them as well.
     *  @param weight 0 or more, where 0 keeps the measured size; a negative weight makes the
     *                next layout throw
     *  @return this component, for chaining */
    public Component grow(int weight)                { style.grow(weight); invalidate(); return this; }
    /** Sets the axis the children are laid out along.
     *  @param d ROW or COLUMN
     *  @return this component, for chaining */
    public Component direction(Flex.Direction d)     { this.direction = d; invalidate(); return this; }
    /** Sets where the children sit along the main axis when none of them grows.
     *  @param j the main-axis placement
     *  @return this component, for chaining */
    public Component justify(Flex.Justify j)         { this.justify = j; invalidate(); return this; }
    /** Sets where the children sit across the main axis.
     *  @param a the cross-axis placement
     *  @return this component, for chaining */
    public Component align(Flex.Align a)             { this.align = a; invalidate(); return this; }

    // ---- enabled ----

    private boolean enabled = true;

    /** A disabled component paints greyed (widgets decide how), swallows clicks that land
     *  on it without routing them inside, and cannot take focus. Disabling a container
     *  disables everything in it. Default true. Disabling also releases keyboard focus held
     *  inside, clears hover and calls {@link #interrupt()} on the whole subtree.
     *  @param enabled false to disable
     *  @return this component, for chaining */
    public Component enabled(boolean enabled) {
        if (this.enabled == enabled) return this;
        this.enabled = enabled;
        if (!enabled) {
            Component focus = Focus.current();
            if (focus != null && focus.isDescendantOf(this)) Focus.clear();
            clearHover();
            interruptTree();
        }
        return this;
    }

    /** Drops hover on this component and everything under it. */
    private void clearHover() {
        hovered = false;
        for (Component c : children) c.clearHover();
    }

    /** Called on this component and every descendant when a disable arrives. A widget that
     *  holds a live press or drag lets go of it here, so the gesture cannot resume when the
     *  widget is re-enabled: the release that would have ended it never reaches a disabled
     *  subtree. */
    protected void interrupt() {
    }

    /** Ends every press or drag held in this component or below it, without clicking anything:
     *  {@link #interrupt()} runs on the whole subtree. Hosts call it when the release of a held
     *  press can no longer arrive, such as when the cursor is locked again or a window is
     *  removed. Focus, hover and the enabled flag are left as they are. */
    public void interruptAll() {
        interruptTree();
    }

    private void interruptTree() {
        interrupt();
        for (Component c : children) c.interruptTree();
    }

    /** This component's own flag; see {@link #isEffectivelyEnabled()} for the inherited answer.
     *  @return false only if {@link #enabled(boolean)} turned this component off */
    public boolean isEnabled() {
        return enabled;
    }

    /** False if this component or any ancestor is disabled.
     *  @return true when this component and all its ancestors are enabled */
    public boolean isEffectivelyEnabled() {
        for (Component c = this; c != null; c = c.parent) {
            if (!c.enabled) return false;
        }
        return true;
    }

    /** Inner padding in GUI pixels: the style's padding, or 6 when it has none. Every
     *  built-in theme uses padding 6 / gap 4, so those are the unstyled defaults.
     *  @return the padding on each side */
    protected int pad()   { return style.padding != null ? style.padding : 6; }
    /** Space between neighbouring children in GUI pixels: the style's gap, or 4 when it has none.
     *  @return the gap between children */
    protected int gapPx() { return style.gap != null ? style.gap : 4; }

    // ---- lifecycle ----

    /** The size this component would like, in GUI pixels. The default adds up the children
     *  along the main axis with gaps between them, takes the largest across it, adds padding,
     *  then lets the style's width and height replace either side. The parent may still
     *  stretch or grow the result. It runs on every layout pass.
     *  @param tm text metrics for anything that draws text
     *  @return the preferred size */
    public Size measure(TextMeasurer tm) {
        boolean row = direction == Flex.Direction.ROW;
        int main = 0, cross = 0;
        for (Component c : children) {
            Size s = c.measure(tm);
            main += row ? s.w() : s.h();
            cross = Math.max(cross, row ? s.h() : s.w());
        }
        if (children.size() > 1) main += gapPx() * (children.size() - 1);
        int w = (row ? main : cross) + pad() * 2;
        int h = (row ? cross : main) + pad() * 2;
        if (style.width != null) w = style.width;
        if (style.height != null) h = style.height;
        return new Size(w, h);
    }

    /** Takes the rectangle the parent assigned, clears the dirty flag and lays the children out
     *  inside {@link #innerRect()} with {@link FlexLayout}, measuring each one again. Overrides
     *  must keep {@link #bounds} up to date, since painting and hit tests read it.
     *  @param bounds the assigned rectangle in GUI pixels
     *  @param tm text metrics passed on to the children's measure */
    public void layout(Rect bounds, TextMeasurer tm) {
        this.bounds = bounds;
        dirty = false;
        if (children.isEmpty()) return;
        boolean row = direction == Flex.Direction.ROW;
        List<FlexLayout.Item> items = new ArrayList<>(children.size());
        for (Component c : children) {
            Size s = c.measure(tm);
            int grow = c.style.grow != null ? c.style.grow : 0;
            items.add(new FlexLayout.Item(row ? s.w() : s.h(), row ? s.h() : s.w(), grow));
        }
        List<Rect> rects = FlexLayout.layout(innerRect(), direction, justify, align, gapPx(), items);
        for (int i = 0; i < children.size(); i++) {
            children.get(i).layout(rects.get(i), tm);
        }
    }

    /** Region children lay out in. Widgets with chrome (e.g. a title bar) override.
     *  @return the bounds inset by the padding, by default */
    protected Rect innerRect() {
        return bounds.inset(pad());
    }

    /** Draws this component with {@link #paintSelf}, then each child in order, so later
     *  children cover earlier ones. Hosts call it on the render thread every frame.
     *  @param r the renderer to draw with
     *  @param theme the active theme */
    public void paint(PaneRenderer r, Theme theme) {
        paintSelf(r, theme);
        for (Component c : children) c.paint(r, theme);
    }

    /** Draws this component's own look, before its children. The default fills the style
     *  background, draws the background texture over it, then the border. Widgets override it.
     *  @param r the renderer to draw with
     *  @param theme the active theme */
    protected void paintSelf(PaneRenderer r, Theme theme) {
        if (style.bg != null) r.fill(bounds, style.bg);
        if (style.bgTexture != null) {
            boolean stretch = style.bgTextureStretch != null && style.bgTextureStretch;
            r.blit(style.bgTexture, bounds.x(), bounds.y(),
                    stretch ? bounds.w() : style.bgTexture.w(),
                    stretch ? bounds.h() : style.bgTexture.h());
        }
        if (style.borderColor != null) {
            r.border(bounds, style.borderColor, style.borderWidth != null ? style.borderWidth : 1);
        }
    }

    // ---- events ----

    /** Routes to children topmost (last-added) first. MOVE visits every child so
     *  hover state stays honest; other kinds stop at the first consumer.
     *  @param e the event, in GUI-scaled coordinates
     *  @return true if this component or a child consumed it */
    public boolean onMouse(UiEvent.Mouse e) {
        if (!enabled) {
            // Disabled subtree: nothing inside sees the event. Only a PRESS that lands on it
            // is consumed (no click-through to whatever sits underneath); a release must
            // still reach whichever widget holds the press, and a wheel tick belongs to the
            // enclosing scroller.
            if (e.kind() == UiEvent.Kind.MOVE) { clearHover(); return false; }
            return e.kind() == UiEvent.Kind.DOWN && e.inside(bounds);
        }
        if (e.kind() == UiEvent.Kind.MOVE) hovered = e.inside(bounds);
        boolean consumed = false;
        for (int i = children.size() - 1; i >= 0; i--) {
            if (children.get(i).onMouse(e)) {
                consumed = true;
                if (e.kind() != UiEvent.Kind.MOVE) return true;
            }
        }
        return consumed || openContextMenu(e) || handleMouse(e);
    }

    private java.util.function.Supplier<Component> contextMenuSupplier;

    /** A right-click on this widget (that no child consumed) opens the supplied menu
     *  at the cursor, on the shared popup layer, where click-away closes it for free.
     *  The supplier runs per open, so the menu can reflect current state.
     *  @param menu builds the menu on each right-click; it may return null to open nothing
     *              (the click is still consumed). Null removes the context menu.
     *  @return this component, for chaining */
    public Component contextMenu(java.util.function.Supplier<Component> menu) {
        this.contextMenuSupplier = menu;
        return this;
    }

    private boolean openContextMenu(UiEvent.Mouse e) {
        if (contextMenuSupplier == null) return false;
        if (e.kind() != UiEvent.Kind.DOWN || e.button() != 1 || !e.inside(bounds)) return false;
        Component menu = contextMenuSupplier.get();
        if (menu != null) Popups.open(menu, (int) e.x(), (int) e.y());
        return true;
    }

    /** Widget-level handling after children had their chance.
     *  @param e the event, in GUI-scaled coordinates
     *  @return true to consume the event; the default returns false */
    protected boolean handleMouse(UiEvent.Mouse e) {
        return false;
    }

    /** Whether this widget can own the keyboard (see Focus). TAB traversal visits only
     *  focusable widgets. Default false.
     *  @return true if this widget accepts keyboard focus */
    public boolean focusable() {
        return false;
    }

    /**
     * What clicking a {@link net.ethrocky.pane.widget.Label} that targets this widget does: by
     * default a focusable widget takes the keyboard. Widgets with a main action override it, such as
     * a Dropdown opening its list. Returns whether anything happened.
     *
     * @return true if the widget took focus or ran its action
     */
    public boolean activate() {
        if (!focusable()) return false;
        Focus.request(this);
        return true;
    }

    /** A key press/repeat routed to the focus owner.
     *  @param e the key event
     *  @return true to consume the key; false lets the host act on it (TAB moves focus) */
    public boolean onKey(UiEvent.Key e) {
        return false;
    }

    /** A typed character routed to the focus owner.
     *  @param e the character event
     *  @return true to consume it; the default returns false */
    public boolean onChar(UiEvent.Char e) {
        return false;
    }

    /** Whether this component owns the keyboard right now.
     *  @return true if it is {@link Focus#current()} */
    public boolean focused() {
        return Focus.current() == this;
    }

    /** Called once this component has lost keyboard focus, however that happened: a click
     *  elsewhere, ESC, TAB, a disable, or a host letting go. {@link Focus#current()} already
     *  names the new owner, or null. The default does nothing. */
    protected void focusLost() {
    }

    /** Whether this component sits inside {@code ancestor}. A component counts as its own
     *  descendant.
     *  @param ancestor the possible ancestor
     *  @return true if {@code ancestor} is this component or one of its parents */
    public boolean isDescendantOf(Component ancestor) {
        for (Component c = this; c != null; c = c.parent) {
            if (c == ancestor) return true;
        }
        return false;
    }

    /** Topmost ancestor (the window or dialog this widget lives in).
     *  @return the topmost ancestor, or this component when it has no parent */
    public Component root() {
        Component c = this;
        while (c.parent != null) c = c.parent;
        return c;
    }

    // ---- markup metadata (selector matching + tree lookup) ----

    private String tag;
    private String id;
    private final Set<String> cssClasses = new LinkedHashSet<>();

    /** Sets the selector type name that style sheets match, replacing the default taken from
     *  the class name. Markup sets it to the element name. Null restores the default.
     *  @param tag the type name
     *  @return this component, for chaining */
    public Component tag(String tag) {
        this.tag = tag;
        return this;
    }

    /** Selector type name: the PML element name when built from markup, otherwise
     *  the lowercased class name (Label gives "label").
     *  @return the type name, never null */
    public String tag() {
        if (tag != null) return tag;
        String simple = getClass().getSimpleName().toLowerCase();
        return simple.isEmpty() ? "component" : simple;
    }

    /** Sets the id matched by {@code #id} selectors in style sheets. Null clears it. Ids are
     *  not checked for uniqueness.
     *  @param id the id
     *  @return this component, for chaining */
    public Component id(String id) {
        this.id = id;
        return this;
    }

    /** The id set by {@link #id(String)} or by markup.
     *  @return the id, or null when there is none */
    public String id() {
        return id;
    }

    /** Adds a class name matched by {@code .name} selectors. Style sheets are matched when
     *  they are applied, so a class added later does not restyle the component by itself.
     *  @param name the class name
     *  @return this component, for chaining */
    public Component cssClass(String name) {
        cssClasses.add(name);
        return this;
    }

    /** The class names in the order they were added. This is the live set, so changes to it
     *  affect selector matching.
     *  @return the mutable set of class names */
    public Set<String> cssClasses() {
        return cssClasses;
    }

    /** The style in use. This is the live object: a change to it shows on the next paint,
     *  and a change that affects size also needs {@link #invalidate()}.
     *  @return the current style */
    public Style style() {
        return style;
    }

    // ---- tooltip ----

    private List<String> tooltip;

    /** Hover text drawn by the host near the cursor.
     *  @param text the single line to show, or null to clear it
     *  @return this component, for chaining */
    public Component tooltip(String text) {
        this.tooltip = text == null ? null : List.of(text);
        return this;
    }

    /** Multi-line hover text; each entry is one line. Null or empty clears it.
     *  @param lines the lines to show, copied on entry; no entry may be null
     *  @return this component, for chaining */
    public Component tooltip(List<String> lines) {
        this.tooltip = lines == null || lines.isEmpty() ? null : List.copyOf(lines);
        return this;
    }

    /** First line of the tooltip (kept for hosts that only paint one line).
     *  @return the first line, or null when there is no tooltip */
    public String tooltipText() {
        return tooltip == null ? null : tooltip.get(0);
    }

    /** Every tooltip line, or null when there is none.
     *  @return an unmodifiable list of lines, or null */
    public List<String> tooltipLines() {
        return tooltip;
    }

    /** Deepest component under (x, y) that carries a tooltip, topmost child first.
     *  Disabled components still report theirs: "why is this greyed out" is the most
     *  useful tooltip a locked control can have.
     *  @param x pointer x in GUI pixels
     *  @param y pointer y in GUI pixels
     *  @return the component whose tooltip to show, or null */
    public Component findTooltip(double x, double y) {
        if (!bounds.contains(x, y)) return null;
        for (int i = children.size() - 1; i >= 0; i--) {
            Component hit = children.get(i).findTooltip(x, y);
            if (hit != null) return hit;
        }
        return tooltip != null ? this : null;
    }

    /** Marks the tree dirty; the host re-measures and re-lays out the root next frame. */
    public void invalidate() {
        if (parent != null) parent.invalidate();
        else dirty = true;
    }

    /** Host-side: returns and clears the root dirty flag.
     *  @return true if the tree needs measuring and laying out again */
    public boolean consumeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }
}
