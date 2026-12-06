package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.layout.Flex;

/** Bare flex container for free-form composition. */
public class Panel extends Component {
    private Panel() {
    }

    /** A panel that lays its children out left to right, with the default padding and gap.
     *  @return a new empty row */
    public static Panel row() {
        Panel p = new Panel();
        p.direction(Flex.Direction.ROW);
        return p;
    }

    /** A panel that stacks its children top to bottom, with the default padding and gap.
     *  @return a new empty column */
    public static Panel column() {
        return new Panel();
    }
}
