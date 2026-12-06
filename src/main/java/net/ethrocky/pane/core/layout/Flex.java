package net.ethrocky.pane.core.layout;

/** Enums for the flexbox subset. Phase 1 has no wrap: one run per container. */
public final class Flex {
    private Flex() {
    }

    /** The main axis children are laid out along. */
    public enum Direction {/** Left to right. */ ROW,/** Top to bottom. */ COLUMN }

    /** Where a run of children sits on the main axis when there is spare space and no child
     *  grows. Growing children take the spare space, so justify then has no effect. */
    public enum Justify {/** Packed at the start. */ START,/** Centred, with equal space before and after. */ CENTER,/** Packed at the end. */ END,/** First and last child at the edges, spare space shared between children; a single child sits at the start. */ SPACE_BETWEEN }

    /** Where each child sits across the main axis. */
    public enum Align {/** Against the start edge (top or left). */ START,/** Centred. */ CENTER,/** Against the end edge (bottom or right). */ END,/** Stretched to the container's full cross size. */ STRETCH }
}
