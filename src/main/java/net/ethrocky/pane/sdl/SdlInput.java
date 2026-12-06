package net.ethrocky.pane.sdl;

//? if >=26.3 {
/*import com.mojang.blaze3d.platform.InputConstants;
import net.ethrocky.pane.core.Focus;
import net.ethrocky.pane.core.UiEvent;
import net.ethrocky.pane.runtime.PaneScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.sdl.SDLScancode;

import java.util.HashMap;
import java.util.Map;

/^* Translates between the game's input numbers and Pane's where game input enters Pane. Exists
 *  from Minecraft 26.3, on both loaders.
 *
 *  <p>26.3 replaced GLFW with SDL3. Key values became SDL scancodes, and the mouse button numbers
 *  and modifier bits changed as well. Pane's own numbers stay GLFW's on every version, so
 *  widgets, stored binds and mods built on Pane see no difference. The rules that call this
 *  class are in {@code stonecutter.gradle.kts}. ^/
public final class SdlInput {
    // A scancode with no GLFW number still has to survive a trip through a KeybindField.
    private static final int UNMAPPED = 0x10000;
    private static final Object TEXT_OWNER = new Object();

    private static final int SDL_SHIFT = InputConstants.MOD_SHIFT;
    private static final int SDL_CTRL = InputConstants.MOD_CONTROL;
    private static final int SDL_ALT = InputConstants.MOD_ALT;
    private static final int SDL_SUPER = InputConstants.MOD_SUPER;
    private static final int SDL_CAPS = InputConstants.MOD_CAPS_LOCK;
    private static final int SDL_NUM = InputConstants.MOD_NUM_LOCK;
    // GLFW's modifier bits for Super, Caps Lock and Num Lock, which UiEvent has no names for.
    private static final int GLFW_SUPER = 8, GLFW_CAPS = 16, GLFW_NUM = 32;

    // Table of GLFW key codes to SDL scancodes, filled from the InputConstants names on 26.2 and 26.3.
    // Numpad decimal and Menu are set by hand: the names pair them with scancodes those keys do not send.
    private static final int[][] KEYS = {
            {32, InputConstants.KEY_SPACE}, {39, InputConstants.KEY_APOSTROPHE}, {44, InputConstants.KEY_COMMA}, {45, InputConstants.KEY_MINUS},
            {46, InputConstants.KEY_PERIOD}, {47, InputConstants.KEY_SLASH}, {48, InputConstants.KEY_0}, {49, InputConstants.KEY_1},
            {50, InputConstants.KEY_2}, {51, InputConstants.KEY_3}, {52, InputConstants.KEY_4}, {53, InputConstants.KEY_5},
            {54, InputConstants.KEY_6}, {55, InputConstants.KEY_7}, {56, InputConstants.KEY_8}, {57, InputConstants.KEY_9},
            {59, InputConstants.KEY_SEMICOLON}, {61, InputConstants.KEY_EQUALS}, {65, InputConstants.KEY_A}, {66, InputConstants.KEY_B},
            {67, InputConstants.KEY_C}, {68, InputConstants.KEY_D}, {69, InputConstants.KEY_E}, {70, InputConstants.KEY_F},
            {71, InputConstants.KEY_G}, {72, InputConstants.KEY_H}, {73, InputConstants.KEY_I}, {74, InputConstants.KEY_J},
            {75, InputConstants.KEY_K}, {76, InputConstants.KEY_L}, {77, InputConstants.KEY_M}, {78, InputConstants.KEY_N},
            {79, InputConstants.KEY_O}, {80, InputConstants.KEY_P}, {81, InputConstants.KEY_Q}, {82, InputConstants.KEY_R},
            {83, InputConstants.KEY_S}, {84, InputConstants.KEY_T}, {85, InputConstants.KEY_U}, {86, InputConstants.KEY_V},
            {87, InputConstants.KEY_W}, {88, InputConstants.KEY_X}, {89, InputConstants.KEY_Y}, {90, InputConstants.KEY_Z},
            {91, InputConstants.KEY_LBRACKET}, {92, InputConstants.KEY_BACKSLASH}, {93, InputConstants.KEY_RBRACKET}, {96, InputConstants.KEY_GRAVE},
            {161, 100}, {162, 50}, {256, InputConstants.KEY_ESCAPE}, {257, InputConstants.KEY_RETURN},
            {258, InputConstants.KEY_TAB}, {259, InputConstants.KEY_BACKSPACE}, {260, InputConstants.KEY_INSERT}, {261, InputConstants.KEY_DELETE},
            {262, InputConstants.KEY_RIGHT}, {263, InputConstants.KEY_LEFT}, {264, InputConstants.KEY_DOWN}, {265, InputConstants.KEY_UP},
            {266, InputConstants.KEY_PAGEUP}, {267, InputConstants.KEY_PAGEDOWN}, {268, InputConstants.KEY_HOME}, {269, InputConstants.KEY_END},
            {280, InputConstants.KEY_CAPSLOCK}, {281, InputConstants.KEY_SCROLLLOCK}, {282, InputConstants.KEY_NUMLOCK}, {283, InputConstants.KEY_PRINTSCREEN},
            {284, InputConstants.KEY_PAUSE}, {290, InputConstants.KEY_F1}, {291, InputConstants.KEY_F2}, {292, InputConstants.KEY_F3},
            {293, InputConstants.KEY_F4}, {294, InputConstants.KEY_F5}, {295, InputConstants.KEY_F6}, {296, InputConstants.KEY_F7},
            {297, InputConstants.KEY_F8}, {298, InputConstants.KEY_F9}, {299, InputConstants.KEY_F10}, {300, InputConstants.KEY_F11},
            {301, InputConstants.KEY_F12}, {302, InputConstants.KEY_F13}, {303, InputConstants.KEY_F14}, {304, InputConstants.KEY_F15},
            {305, InputConstants.KEY_F16}, {306, InputConstants.KEY_F17}, {307, InputConstants.KEY_F18}, {308, InputConstants.KEY_F19},
            {309, InputConstants.KEY_F20}, {310, InputConstants.KEY_F21}, {311, InputConstants.KEY_F22}, {312, InputConstants.KEY_F23},
            {313, InputConstants.KEY_F24}, {320, InputConstants.KEY_NUMPAD0}, {321, InputConstants.KEY_NUMPAD1}, {322, InputConstants.KEY_NUMPAD2},
            {323, InputConstants.KEY_NUMPAD3}, {324, InputConstants.KEY_NUMPAD4}, {325, InputConstants.KEY_NUMPAD5}, {326, InputConstants.KEY_NUMPAD6},
            {327, InputConstants.KEY_NUMPAD7}, {328, InputConstants.KEY_NUMPAD8}, {329, InputConstants.KEY_NUMPAD9}, {330, SDLScancode.SDL_SCANCODE_KP_PERIOD},
            {331, 84}, {332, InputConstants.KEY_MULTIPLY}, {333, 86}, {334, InputConstants.KEY_ADD},
            {335, InputConstants.KEY_NUMPADENTER}, {336, InputConstants.KEY_NUMPADEQUALS}, {340, InputConstants.KEY_LSHIFT}, {341, InputConstants.KEY_LCONTROL},
            {342, InputConstants.KEY_LALT}, {343, InputConstants.KEY_LGUI}, {344, InputConstants.KEY_RSHIFT}, {345, InputConstants.KEY_RCONTROL},
            {346, InputConstants.KEY_RALT}, {347, InputConstants.KEY_RGUI}, {348, SDLScancode.SDL_SCANCODE_APPLICATION},
    };

    private static final Map<Integer, Integer> FROM_GAME = new HashMap<>();
    private static final Map<Integer, Integer> TO_GAME = new HashMap<>();

    static {
        for (int[] pair : KEYS) {
            TO_GAME.put(pair[0], pair[1]);
            FROM_GAME.put(pair[1], pair[0]);
        }
    }

    private SdlInput() {
    }

    /^* Turns an SDL scancode into Pane's GLFW key number. A scancode with no GLFW number comes back
     *  as 0x10000 plus the scancode, so {@link #toGameKey(int)} can turn it back. ^/
    public static int fromGameKey(int scancode) {
        Integer key = FROM_GAME.get(scancode);
        return key != null ? key : UNMAPPED + scancode;
    }

    /^* Turns Pane's GLFW key number into the SDL scancode the game uses, for example to look up a
     *  key name. A number with no scancode gives 0. ^/
    public static int toGameKey(int key) {
        if (key >= UNMAPPED) return key - UNMAPPED;
        return TO_GAME.getOrDefault(key, 0);
    }

    /^* Turns SDL modifier bits into GLFW's: shift, control, alt, super, caps lock and num lock. Any
     *  other bit is dropped. ^/
    public static int fromGameModifiers(int mods) {
        int out = 0;
        if ((mods & SDL_SHIFT) != 0) out |= UiEvent.SHIFT;
        if ((mods & SDL_CTRL) != 0) out |= UiEvent.CTRL;
        if ((mods & SDL_ALT) != 0) out |= UiEvent.ALT;
        if ((mods & SDL_SUPER) != 0) out |= GLFW_SUPER;
        if ((mods & SDL_CAPS) != 0) out |= GLFW_CAPS;
        if ((mods & SDL_NUM) != 0) out |= GLFW_NUM;
        return out;
    }

    /^* Turns an SDL mouse button into GLFW's number. SDL counts left, middle, right from 1. GLFW
     *  counts left, right, middle from 0, then the side buttons in order. Component and the
     *  widgets test for 0 and 1. ^/
    public static int fromGameButton(int button) {
        return switch (button) {
            case InputConstants.MOUSE_BUTTON_LEFT -> 0;
            case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
            default -> button - 1;
        };
    }

    /^* A copy of the event with its key and modifiers in Pane's numbers. The game's own handling
     *  keeps the original. ^/
    public static KeyEvent fromGame(KeyEvent event) {
        return new KeyEvent(fromGameKey(event.key()), event.keycode(), fromGameModifiers(event.modifiers()));
    }

    /^* Keeps SDL text input in step with Pane's keyboard focus: on while a Pane widget has focus and
     *  Pane has the keyboard (no screen, or a Pane screen). Otherwise it turns off only what Pane
     *  turned on, so the game's own edit boxes keep theirs. SDL only delivers typed characters while it
     *  is on, and the game only turns it on for its own edit boxes.
     *
     *  <p>The overlay calls this on every HUD frame, even with nothing to draw, and a Pane screen on
     *  every frame, on the render thread. The game drops text input on every screen change, so this
     *  has to keep asking; asking while it is already on only makes Pane the owner. ^/
    public static void syncTextInput() {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.gui.screen();
        if (Focus.current() != null && (screen == null || screen instanceof PaneScreen)) {
            mc.textInputManager().startTextInput(TEXT_OWNER);
        } else {
            mc.textInputManager().stopTextInput(TEXT_OWNER);
        }
    }
}
*///?}
