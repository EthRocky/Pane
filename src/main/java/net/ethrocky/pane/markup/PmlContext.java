package net.ethrocky.pane.markup;

import net.ethrocky.pane.core.State;

import java.util.HashMap;
import java.util.Map;

/** Behaviour stays in Java: markup references these states and actions by name.
 *  This is the whole scripting story for v1: there is no embedded language. Create one with
 *  {@code new PmlContext()}, register everything the markup names, then build. Not thread-safe;
 *  finish registering before a build starts. */
public final class PmlContext {
    private final Map<String, State<?>> states = new HashMap<>();
    private final Map<String, Runnable> actions = new HashMap<>();

    /** Registers {@code state} under {@code name}, for markup to bind with {@code bind="name"}.
     *  A later call with the same name replaces it. The value type is checked when the markup
     *  is built: text widgets want a String, checkbox a Boolean, slider and progress a Float,
     *  colorpicker an Integer. Returns this context.
     *  @param name the name markup uses, case-sensitive
     *  @param state the state to bind
     *  @return this context, for chaining */
    public PmlContext state(String name, State<?> state) {
        states.put(name, state);
        return this;
    }

    /** Registers {@code action} under {@code name}, for onclick and onsubmit attributes. A later
     *  call with the same name replaces it. Returns this context.
     *  @param name the name markup uses, case-sensitive
     *  @param action runs on the client thread when the button is clicked or Enter is pressed
     *  @return this context, for chaining */
    public PmlContext action(String name, Runnable action) {
        actions.put(name, action);
        return this;
    }

    @SuppressWarnings("unchecked")
    <T> State<T> state(String name, Class<T> type, String element) {
        State<?> s = states.get(name);
        if (s == null) {
            throw new PmlException("<" + element + "> binds '" + name + "' but the context has no such state");
        }
        Object v = s.get();
        if (v != null && !type.isInstance(v)) {
            throw new PmlException("<" + element + "> binds '" + name + "' expecting " + type.getSimpleName()
                    + " but it holds " + v.getClass().getSimpleName());
        }
        return (State<T>) s;
    }

    Runnable action(String name, String element) {
        Runnable a = actions.get(name);
        if (a == null) {
            throw new PmlException("<" + element + "> references action '" + name + "' but the context has no such action");
        }
        return a;
    }
}
