package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.Component;
import net.ethrocky.pane.core.Modals;
import net.ethrocky.pane.core.Size;
import net.ethrocky.pane.core.layout.Flex;
import net.ethrocky.pane.core.style.Style;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

/** Modal dialog: title, body text, and a row of buttons that each close the dialog
 *  before running their action. Opens on the modal layer: the host centres it,
 *  dims everything behind it, and gives it exclusive input; ESCAPE closes it
 *  (call {@code dismissable(false)} for dialogs that must be answered).
 *
 *  <pre>
 *  Dialog.confirm("Delete light?", "This cannot be undone.", () -> delete());
 *
 *  Dialog.of("Export")
 *        .body("Overwrite stage.json?")
 *        .button("Overwrite", () -> save(true))
 *        .button("Keep both", () -> save(false))
 *        .button("Cancel", null)
 *        .open();
 *  </pre> */
public class Dialog extends Component {
    private static final int MIN_WIDTH = 160;

    private final Panel buttons;
    private boolean dismissable = true;

    private Dialog(String title) {
        style(Style.empty().padding(10).gap(8));
        align(Flex.Align.STRETCH);
        add(Label.of(title));
        buttons = Panel.row();
        buttons.style(Style.empty().padding(0).gap(6));
        buttons.justify(Flex.Justify.END);
    }

    /** A dialog with a title and nothing else yet, at least 160 pixels wide. It is not shown
     *  until {@link #open()} is called.
     *  @param title the heading on the first line
     *  @return a new dialog */
    public static Dialog of(String title) {
        return new Dialog(title);
    }

    /** One-call yes/no. "Confirm" runs the action; "Cancel" just closes. The dialog is opened
     *  straight away.
     *  @param title the heading
     *  @param message one line of body text
     *  @param onConfirm runs after the dialog closes when Confirm is pressed; null makes both
     *                   buttons just close it
     *  @return the open dialog */
    public static Dialog confirm(String title, String message, Runnable onConfirm) {
        return of(title).body(message).button("Confirm", onConfirm).button("Cancel", null).open();
    }

    /** Adds a line of body text (call repeatedly for multiple lines). Lines are drawn in the
     *  dim text colour and do not wrap.
     *  @param text the line to add
     *  @return this dialog, for chaining */
    public Dialog body(String text) {
        add(Label.of(text).dim(true));
        return this;
    }

    /** Adds a custom component between the body and the buttons (inputs, etc.). It is
     *  stretched to the dialog's width.
     *  @param c the component to add
     *  @return this dialog, for chaining */
    public Dialog content(Component c) {
        add(c);
        return this;
    }

    /** Adds a button. Every button closes the dialog first, then runs its action
     *  (null action = plain close, i.e. a Cancel button). Buttons sit right-aligned in the
     *  order they were added.
     *  @param label the button text
     *  @param action runs after the dialog closes, or null
     *  @return this dialog, for chaining */
    public Dialog button(String label, Runnable action) {
        buttons.add(Button.of(label).onClick(() -> {
            Modals.close();
            if (action != null) action.run();
        }));
        return this;
    }

    /** Off: ESCAPE no longer closes the dialog, so a button must be pressed. Default on.
     *  Clicks outside the dialog never close it either way.
     *  @param value false to ignore ESCAPE
     *  @return this dialog, for chaining */
    public Dialog dismissable(boolean value) {
        this.dismissable = value;
        return this;
    }

    /** Whether ESCAPE closes this dialog. Hosts check it before closing the modal.
     *  @return the value set by {@link #dismissable(boolean)}, true by default */
    public boolean isDismissable() {
        return dismissable;
    }

    /** Shows the dialog on the modal layer (replacing any previous modal). This also closes
     *  any open popup and clears keyboard focus. The buttons always sit last, below content
     *  added after an earlier open. Call it on the client thread.
     *  @return this dialog */
    public Dialog open() {
        if (childAt(childCount() - 1) != buttons) {
            // Moved, not added again: content added after an earlier open would otherwise leave
            // the button row in the dialog twice.
            remove(buttons);
            add(buttons);
        }
        Modals.open(this);
        return this;
    }

    /** Closes the dialog without running any button action. Does nothing if this dialog is
     *  not the open modal. */
    public void close() {
        if (Modals.current() == this) Modals.close();
    }

    /** The column of title, body, content and buttons, at least 160 pixels wide. */
    @Override
    public Size measure(TextMeasurer tm) {
        Size s = super.measure(tm);
        return s.w() >= MIN_WIDTH ? s : new Size(MIN_WIDTH, s.h());
    }

    /** Fills the dialog with the theme's raised surface colour and outlines it. The style's
     *  background and border are not drawn. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        r.fill(bounds, theme.surfaceRaised());
        r.border(bounds, theme.border(), 1);
    }
}
