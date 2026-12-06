package net.ethrocky.pane.widget;

import net.ethrocky.pane.core.PaneKeys;
import net.ethrocky.pane.core.State;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.core.style.Theme;
import net.ethrocky.pane.render.PaneRenderer;

import java.util.function.IntPredicate;

/** Typed numeric entry with drag-to-scrub and scroll-to-nudge like a drag-float:
 *  - clean click focuses for typing (Enter, TAB or clicking away commits what was typed;
 *    ESC and bad input revert; Enter with nothing typed changes nothing)
 *  - press and drag horizontally to scrub the value (dragStep per pixel); {@link #scrubOnDrag}
 *    turns it off
 *  - mouse wheel nudges by scrollStep while unfocused; {@link #nudgeOnScroll} turns it off and
 *    leaves the wheel to an enclosing scroller
 *  Shows the live value while unfocused, so a paired Slider updates it in real
 *  time. Typed values are unbounded unless a range is given, so they may exceed a
 *  paired slider's drag range (e.g. negative brightness).
 *
 *  Two flavours share the widget. The float factories ({@link #of}, {@link #unbounded})
 *  bind a State&lt;Float&gt; and show two decimals. The integer factories
 *  ({@link #integer}) bind a State&lt;Integer&gt;, admit only digits and a minus, show
 *  plain integers, and by default let an emptied field commit null ("unset"), so a
 *  caller can tell "0" from "not given". Pair with {@link #placeholder} for a hint. */
public class NumberField extends TextInput {
    private static final double DRAG_THRESHOLD = 3;
    private static final IntPredicate INTEGER_CHARS = cp -> (cp >= '0' && cp <= '9') || cp == '-';

    private final State<String> buffer;
    private final State<Float> value;       // float mode
    private final State<Integer> intValue;  // integer mode; exactly one of the two is bound
    private final Float min, max;
    private float dragStep, scrollStep;
    private boolean allowBlank;
    private boolean nudgeOnScroll = true;
    private boolean scrubOnDrag = true;
    private boolean pressed, scrubbing;
    private double pressX;
    private float pressValue;
    /** Typed into since the field took focus or last committed. */
    private boolean edited;

    private NumberField(State<String> buffer, State<Float> value, State<Integer> intValue,
                        Float min, Float max) {
        super(buffer);
        this.buffer = buffer;
        this.value = value;
        this.intValue = intValue;
        this.min = min;
        this.max = max;
        boolean integer = intValue != null;
        // Integers scrub a little faster per pixel and never scroll by less than one.
        this.dragStep = min != null && max != null ? (max - min) / 150f : (integer ? 0.1f : 0.05f);
        this.scrollStep = integer ? Math.max(1f, dragStep * 5f) : dragStep * 5f;
        this.allowBlank = integer;
        tag("numberfield");
        if (integer) {
            filter(INTEGER_CHARS);
            intValue.onChange(v -> {
                if (!focused()) buffer.set(fmtInt(v));
            });
        } else {
            value.onChange(v -> {
                if (!focused()) buffer.set(fmtFloat(v));
            });
        }
        onSubmit(this::submitTyped);
        // Only the keyboard changes the buffer while focused.
        buffer.onChange(v -> {
            if (focused()) edited = true;
        });
    }

    /** Unbounded field: typed/scrubbed values can go anywhere (negative, huge).
     *  Named differently from of() because TextInput.of(State&lt;String&gt;) is
     *  inherited and Java forbids the same-erasure overload. The drag step is 0.05 per pixel
     *  and the scroll step 0.25 per tick.
     *  @param value the bound value; null shows an empty field
     *  @return a new float field */
    public static NumberField unbounded(State<Float> value) {
        return new NumberField(State.of(fmtFloat(value.get())), value, null, null, null);
    }

    /** Float field clamped to [min, max] on commit, scrub and scroll alike. A drag across 150
     *  pixels covers the whole range, and one scroll tick moves five drag steps.
     *  @param value the bound value; null shows an empty field
     *  @param min the lowest value the field writes
     *  @param max the highest value the field writes, not below {@code min}
     *  @return a new float field */
    public static NumberField of(State<Float> value, float min, float max) {
        return new NumberField(State.of(fmtFloat(value.get())), value, null, min, max);
    }

    /** Unbounded integer field. Blank commits null unless {@link #allowBlank} says otherwise.
     *  The drag step is 0.1 per pixel, rounded on commit, and a scroll tick moves by 1.
     *  @param value the bound value; null shows an empty field
     *  @return a new integer field */
    public static NumberField integer(State<Integer> value) {
        return new NumberField(State.of(fmtInt(value.get())), null, value, null, null);
    }

    /** Integer field clamped to [min, max] on commit, scrub and scroll alike. A drag across
     *  150 pixels covers the whole range.
     *  @param value the bound value; null shows an empty field
     *  @param min the lowest value the field writes
     *  @param max the highest value the field writes, not below {@code min}
     *  @return a new integer field */
    public static NumberField integer(State<Integer> value, int min, int max) {
        return new NumberField(State.of(fmtInt(value.get())), null, value, (float) min, (float) max);
    }

    /** Value change per horizontal drag pixel. Also rescales the scroll step (which an
     *  integer field keeps at one or more, so every wheel tick still lands). Call
     *  {@link #scrollStep} afterwards to set the scroll step separately.
     *  @param step the change per pixel; negative reverses the drag direction
     *  @return this field, for chaining */
    public NumberField dragStep(float step) {
        this.dragStep = step;
        this.scrollStep = intValue != null ? Math.max(1f, step * 5f) : step * 5f;
        return this;
    }

    /** Value change per scroll tick. Integer fields round the result, so a step under 0.5
     *  can leave them unchanged. A step of 0 leaves the wheel to an enclosing scroller, as
     *  {@link #nudgeOnScroll(boolean) nudgeOnScroll(false)} does.
     *  @param step the change per wheel tick, scaled by the wheel amount
     *  @return this field, for chaining */
    public NumberField scrollStep(float step) {
        this.scrollStep = step;
        return this;
    }

    /** Whether the mouse wheel over the unfocused field nudges the value. Default true. Off, the
     *  field does not take the wheel, so a window or scroll container around it keeps scrolling
     *  when the field passes under the pointer.
     *  @param on false to leave the wheel to the scroller around the field
     *  @return this field, for chaining */
    public NumberField nudgeOnScroll(boolean on) {
        this.nudgeOnScroll = on;
        return this;
    }

    /** Whether pressing and dragging sideways scrubs the value. Default true. Off, a press and
     *  release over the field only gives it the keyboard, however far the pointer moved.
     *  @param on false to turn scrubbing off
     *  @return this field, for chaining */
    public NumberField scrubOnDrag(boolean on) {
        this.scrubOnDrag = on;
        if (!on) scrubbing = false;
        return this;
    }

    /** Whether an emptied field commits null to the State on Enter; the caller reads
     *  null as "unset". Off, a blank reverts to the previous value like any other input
     *  that fails to parse. Default on for the integer factories, off for the float ones.
     *  @param allow true to let a blank commit null
     *  @return this field, for chaining */
    public NumberField allowBlank(boolean allow) {
        this.allowBlank = allow;
        return this;
    }

    // Covariant overrides keep the chain typed: integer(n).placeholder("auto").allowBlank(false)

    /** As {@link TextInput#placeholder(String)}; there is no hint by default. A null value shows as an
     *  empty field, so the hint shows for it. */
    @Override
    public NumberField placeholder(String hint) {
        super.placeholder(hint);
        return this;
    }

    /** As {@link TextInput#filter(IntPredicate)}. By default an integer field admits digits and a minus,
     *  which this replaces, and a float field admits everything printable. Null admits everything
     *  printable on both; text that is not a number still reverts on commit. */
    @Override
    public NumberField filter(IntPredicate codepointAllowed) {
        super.filter(codepointAllowed);
        return this;
    }

    /** As {@link TextInput#maxLength(int)}; unlimited by default. It limits typing and pasting only, so
     *  a scrub, the wheel or the State can still show a longer number. */
    @Override
    public NumberField maxLength(int max) {
        super.maxLength(max);
        return this;
    }

    /** As {@link TextInput#releaseOnSubmit(boolean)}; on by default. Off, Enter applies what was typed
     *  and the field keeps the keyboard. */
    @Override
    public NumberField releaseOnSubmit(boolean on) {
        super.releaseOnSubmit(on);
        return this;
    }

    /** As {@link TextInput#clipboard(boolean)}; on by default. */
    @Override
    public NumberField clipboard(boolean on) {
        super.clipboard(on);
        return this;
    }

    /** As {@link TextInput#flattenPaste(boolean)}; on by default. Text that is not a number still
     *  reverts on commit. */
    @Override
    public NumberField flattenPaste(boolean on) {
        super.flattenPaste(on);
        return this;
    }

    /** Enter applies what was typed. With nothing typed since the field took the keyboard it only
     *  shows the value again: parsing the two decimal text shown would round the value. */
    private void submitTyped() {
        if (edited) {
            commitTyped();
        } else {
            buffer.set(fmtCurrent());
            edited = false;   // the buffer listener counts that write as typing
        }
    }

    private void commitTyped() {
        String typed = buffer.get().trim();
        try {
            if (typed.isEmpty() && allowBlank) {
                if (intValue != null) intValue.set(null);
                else value.set(null);
            } else if (intValue != null) {
                intValue.set(clampInt(Integer.parseInt(typed)));
            } else {
                // A decimal comma is taken too, as typed on many keyboards.
                float f = Float.parseFloat(typed.replace(',', '.'));
                if (!Float.isFinite(f)) throw new NumberFormatException(typed);
                value.set(clamp(f));
            }
        } catch (NumberFormatException e) {
            // Unparseable (including a bare "-", NaN, Infinity or a blank that isn't allowed): revert below.
        }
        buffer.set(fmtCurrent());   // canonical form even when value was already equal
        edited = false;
    }

    /** ESC drops what was typed, so the focus loss that follows does not apply it. */
    @Override
    public boolean onKey(UiEvent.Key e) {
        if (e.key() == PaneKeys.ESCAPE && focused()) edited = false;
        return super.onKey(e);
    }

    /** Leaving the field another way than Enter or ESC (a click elsewhere, TAB, a host letting
     *  go) applies what was typed, as Enter would; a disabled field drops it instead. Either
     *  way the field shows the live value again, never a number the value does not hold. */
    @Override
    protected void focusLost() {
        if (edited && isEffectivelyEnabled()) commitTyped();
        else buffer.set(fmtCurrent());
        edited = false;
    }

    /** The bound value as a float for scrub/scroll arithmetic; a blank field counts as 0
     *  (clamped into range), so a nudge on an unset field starts it somewhere sensible. */
    private float current() {
        // Not a ternary: Integer vs Float operands would be numerically promoted, which
        // unboxes the chosen one and throws on a blank (null) field.
        Number n;
        if (intValue != null) n = intValue.get();
        else n = value.get();
        return n == null ? clamp(0f) : n.floatValue();
    }

    /** Writes a scrubbed/scrolled value back through the bound State, rounding for integers. */
    private void commit(float v) {
        v = clamp(v);
        if (intValue != null) intValue.set(Math.round(v));
        else value.set(v);
    }

    private float clamp(float v) {
        if (Float.isNaN(v)) v = min != null ? min : 0f;   // Math.max and min pass NaN through
        if (min != null) v = Math.max(min, v);
        if (max != null) v = Math.min(max, v);
        return v;
    }

    private int clampInt(int v) {
        if (min != null) v = Math.max(Math.round(min), v);
        if (max != null) v = Math.min(Math.round(max), v);
        return v;
    }

    /** Ends a press or scrub. The State keeps the last value the scrub wrote. */
    @Override
    protected void interrupt() {
        pressed = false;
        scrubbing = false;
    }

    /** A press with any mouse button becomes a scrub once the pointer has moved more than 3 pixels
     *  sideways; released before that, it takes the keyboard. While the field has the keyboard,
     *  dragging changes nothing and the wheel is left to an enclosing scroller, and so it is
     *  while {@link #nudgeOnScroll(boolean)} is off or the scroll step is 0. With
     *  {@link #scrubOnDrag(boolean)} off a press never scrubs, and a release over the field gives
     *  it the keyboard. */
    @Override
    protected boolean handleMouse(UiEvent.Mouse e) {
        switch (e.kind()) {
            case DOWN -> {
                if (e.inside(bounds) && isEffectivelyEnabled()) {
                    pressed = true;
                    scrubbing = false;
                    pressX = e.x();
                    pressValue = current();
                    return true;
                }
            }
            case MOVE -> {
                if (pressed && scrubOnDrag) {
                    if (!scrubbing && Math.abs(e.x() - pressX) > DRAG_THRESHOLD) scrubbing = true;
                    if (scrubbing && !focused() && isEffectivelyEnabled()) {
                        commit(pressValue + (float) (e.x() - pressX) * dragStep);
                    }
                    return true;
                }
            }
            case UP -> {
                if (pressed) {
                    pressed = false;
                    // A clean click edits by typing; without scrubbing, any release over the field.
                    boolean click = scrubOnDrag ? !scrubbing : e.inside(bounds);
                    if (click && isEffectivelyEnabled()) takeFocus();
                    scrubbing = false;
                    return true;
                }
            }
            case SCROLL -> {
                if (nudgeOnScroll && scrollStep != 0 && !focused() && e.inside(bounds) && isEffectivelyEnabled()) {
                    commit(current() + (float) e.scrollY() * scrollStep);
                    return true;
                }
            }
        }
        return false;
    }

    /** Draws as {@link TextInput} does, and drops a press or scrub while the field or a container
     *  around it is disabled. */
    @Override
    protected void paintSelf(PaneRenderer r, Theme theme) {
        if (!isEffectivelyEnabled()) {
            // A scrub interrupted by enabled(false) must not resume on the next move.
            pressed = false;
            scrubbing = false;
        }
        super.paintSelf(r, theme);
    }

    private String fmtCurrent() {
        return intValue != null ? fmtInt(intValue.get()) : fmtFloat(value.get());
    }

    private static String fmtFloat(Float v) {
        // Always a decimal point, whatever the system language, so the shown text parses back.
        return v == null ? "" : String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    private static String fmtInt(Integer v) {
        return v == null ? "" : Integer.toString(v);
    }
}
