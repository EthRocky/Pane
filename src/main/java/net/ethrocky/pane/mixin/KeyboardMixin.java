package net.ethrocky.pane.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.ethrocky.pane.runtime.PaneOverlay;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
//? if >=1.21.9 {
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While a Pane widget holds keyboard focus, keys belong to it: typing in a field
 * must not move the player, and ESC unfocuses instead of opening the pause menu
 * (the widget clears focus on ESC, so the next ESC reaches the game normally).
 *
 * <p>Injects at the head of {@code KeyboardHandler.keyPress} and {@code charTyped}. While
 * {@link PaneOverlay#wantsKeyboard()} is true and no vanilla screen is open, the key or
 * character goes to the overlay. A press the overlay uses is cancelled, and so are its repeats.
 * A press it leaves alone (a key the focused widget has no use for, with no modal open) goes on
 * to the game, and so do that key's repeats and its release, so F1, F3 combinations and
 * movement still work. The release of a key Pane kept is cancelled too, but the game still
 * marks that key as up, so a key held down when a widget took the keyboard cannot stay stuck
 * down. With nothing focused, ESC closes an open popup instead of opening the pause menu,
 * unless the debug modifier is held. With a screen open nothing is captured here: a Pane screen
 * gets its keys through the normal screen path. Every key event is noted for the overlay first
 * ({@link PaneOverlay#noteKeyAction}), because a screen is handed a press and its repeats alike
 * and a Pane screen still has to tell them apart. A repeat reaches Pane as action 2 on every
 * version, although 26.3 reports it as -1.
 */
@Mixin(KeyboardHandler.class)
public class KeyboardMixin {

    /** Keys whose press went on to the game while a widget had the keyboard; null until first used. */
    @Unique
    private static java.util.Set<Integer> pane$passedKeys;

    //? if >=1.21.9 {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void pane$captureKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        action = pane$action(action);
        boolean followsPassedPress = pane$followsPassedPress(event.key(), action);
        PaneOverlay.noteKeyAction(event.key(), action);
        if (Minecraft.getInstance().gui.screen() != null) return;
        if (PaneOverlay.wantsKeyboard()) {
            if (followsPassedPress) return;   // the game saw this key go down, so it sees the rest
            if (action == 0) {
                // Letting the release through would toggle the debug screen on an F3 the game never
                // saw pressed, so only the key state is passed on.
                KeyMapping.set(InputConstants.getKey(event), false);
                ci.cancel();
                return;
            }
            boolean used = PaneOverlay.keyPress(event.key(), event.modifiers(), action);
            if (used || action != 1) ci.cancel();
            else pane$passedKeys.add(event.key());
        } else if (event.key() == InputConstants.KEY_ESCAPE && (action == 0 || !pane$debugModifierDown())
                && PaneOverlay.closePopupOnEscape(action)) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void pane$captureChar(long window, CharacterEvent event, CallbackInfo ci) {
        if (PaneOverlay.wantsKeyboard() && Minecraft.getInstance().gui.screen() == null) {
            PaneOverlay.charTyped(event.codepoint());
            ci.cancel();
        }
    }
    //?} else {
    /*@Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void pane$captureKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        action = pane$action(action);
        boolean followsPassedPress = pane$followsPassedPress(key, action);
        PaneOverlay.noteKeyAction(key, action);
        if (Minecraft.getInstance().gui.screen() != null) return;
        if (PaneOverlay.wantsKeyboard()) {
            if (followsPassedPress) return;   // the game saw this key go down, so it sees the rest
            if (action == 0) {
                // Letting the release through would toggle the debug screen on an F3 the game never
                // saw pressed, so only the key state is passed on.
                KeyMapping.set(InputConstants.getKey(key, scancode), false);
                ci.cancel();
                return;
            }
            boolean used = PaneOverlay.keyPress(key, modifiers, action);
            if (used || action != 1) ci.cancel();
            else pane$passedKeys.add(key);
        } else if (key == InputConstants.KEY_ESCAPE && (action == 0 || !pane$debugModifierDown())
                && PaneOverlay.closePopupOnEscape(action)) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void pane$captureChar(long window, int codePoint, int modifiers, CallbackInfo ci) {
        if (PaneOverlay.wantsKeyboard() && Minecraft.getInstance().gui.screen() == null) {
            PaneOverlay.charTyped(codePoint);
            ci.cancel();
        }
    }
    *///?}

    /** The key action in Pane's numbers, which are the game's up to 26.2: 1 press, 2 repeat,
     *  0 release. From 26.3 the game reports a repeat as -1 ({@code InputConstants.REPEAT}), so it
     *  becomes 2 here, and Pane and the widgets see a repeat as a repeat on every version. */
    @Unique
    private static int pane$action(int action) {
        return action == InputConstants.REPEAT ? 2 : action;
    }

    /** Whether this repeat or release belongs to a press that went on to the game while a widget
     *  had the keyboard. A new press decides afresh and a release ends the key's entry, so the set
     *  only holds keys that are down. */
    @Unique
    private static boolean pane$followsPassedPress(int key, int action) {
        if (pane$passedKeys == null) pane$passedKeys = new java.util.HashSet<>();
        if (action == 2) return pane$passedKeys.contains(key);
        return pane$passedKeys.remove(key) && action == 0;
    }

    /** The debug modifier is held, tested as the game tests it for F3+Escape: F3 before 1.21.11,
     *  the rebindable modifier from then on. The game pauses without the menu on that combo and
     *  marks F3 as used, so ESC is left to it even with a popup open. */
    @Unique
    private static boolean pane$debugModifierDown() {
        //? if >=1.21.11 {
        return Minecraft.getInstance().options.keyDebugModifier.isDown();
        //?} else if >=1.21.9 {
        /*return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), InputConstants.KEY_F3);
        *///?} else {
        /*return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), InputConstants.KEY_F3);
        *///?}
    }
}
