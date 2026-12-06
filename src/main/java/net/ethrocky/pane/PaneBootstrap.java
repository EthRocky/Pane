package net.ethrocky.pane;

import com.mojang.blaze3d.platform.InputConstants;
import net.ethrocky.pane.runtime.PaneOverlay;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Loader-agnostic client wiring shared by the Fabric and NeoForge entry points. */
public final class PaneBootstrap {

    private PaneBootstrap() {
    }

    /** The toggle keybind's category: even its type changed across versions. */
    //? if >=1.21.9 {
    public static KeyMapping.Category toggleCategory() {
        return KeyMapping.Category.MISC;
    }
    //?} else {
    /*public static String toggleCategory() {
        return "key.categories.pane";
    }
    *///?}

    /** OS clipboard + localized key names. Lazy lambdas: the window need not exist yet. The
     *  clipboard goes through the game's keyboard handler on every version, as the game's own
     *  fields do: it hides the error logged when the clipboard holds no text, such as an image,
     *  and gives "" then, so a paste inserts nothing rather than older text. */
    public static void initClient() {
        net.ethrocky.pane.core.PaneClipboard.install(
                () -> Minecraft.getInstance().keyboardHandler.getClipboard(),
                s -> Minecraft.getInstance().keyboardHandler.setClipboard(s));
        net.ethrocky.pane.widget.KeybindField.setKeyNames(code -> code < 0 ? "None"
                : InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString());
    }

    /** What the toggle key does, shared by both loaders. A development run opens the widget
     *  gallery. Otherwise the key flips the overlay cursor, but only when a Pane window is
     *  on screen, or the cursor is already Pane's and wants relocking. A bare press in-world
     *  with nothing to click is a no-op, so the key can never release the mouse to an empty
     *  HUD. Whether the key exists at all is {@link net.ethrocky.pane.runtime.PaneConfig#toggleKey()}. */
    public static void onToggleKey() {
        // While Pane has the mouse, a press with Ctrl held is a shortcut, not the toggle: the key
        // starts on Z, and Ctrl+Z is undo in the windows Pane draws, so it must not lock the mouse
        // back as well. While the game has the mouse it still frees it, as Ctrl is also the game's
        // Sprint key and a player sprinting or flying fast still wants Z to work.
        if (ctrlDown() && PaneOverlay.cursorActive()) return;
        if (devEnvironment()) {
            net.ethrocky.pane.gallery.Gallery.toggle();
        } else if (PaneOverlay.cursorActive() || PaneOverlay.hasWindows()) {
            PaneOverlay.toggleCursor();
        }
    }

    /** True while either Ctrl key is held. 26.3 reads the keyboard through SDL with no window, the
     *  versions from 1.21.9 take the window, the older ones its GLFW pointer. */
    static boolean ctrlDown() {
        //? if >=26.3 {
        /*return InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
        *///?} else if >=1.21.9 {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), InputConstants.KEY_LCONTROL)
                || InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), InputConstants.KEY_RCONTROL);
        //?} else {
        /*return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), InputConstants.KEY_LCONTROL)
                || InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), InputConstants.KEY_RCONTROL);
        *///?}
    }

    /** True in a development run (gradle runClient); gates the widget gallery. */
    public static boolean devEnvironment() {
        //? if fabric {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment();
        //?} else {
        /*try {
            // Reflection dodges FMLLoader's static-to-instance rework: isProduction() is a
            // static through FML 9 and an instance method on getCurrent() from FML 10.
            Class<?> c = Class.forName("net.neoforged.fml.loading.FMLLoader");
            java.lang.reflect.Method isProduction = c.getMethod("isProduction");
            Object target = java.lang.reflect.Modifier.isStatic(isProduction.getModifiers())
                    ? null : c.getMethod("getCurrent").invoke(null);
            return !((Boolean) isProduction.invoke(target));
        } catch (Throwable t) {
            return false;   // unknown loader era: behave like production
        }
        *///?}
    }

    /** The GLFW window pointer. The accessor was renamed in the 1.21.9 input rework. */
    public static long windowHandle() {
        //? if >=1.21.9 {
        return Minecraft.getInstance().getWindow().handle();
        //?} else {
        /*return Minecraft.getInstance().getWindow().getWindow();
        *///?}
    }
}
