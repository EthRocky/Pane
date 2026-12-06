package net.ethrocky.pane;

//? if fabric {
import com.mojang.blaze3d.platform.InputConstants;
import net.ethrocky.pane.runtime.PaneConfig;
import net.ethrocky.pane.runtime.PaneOverlay;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//?} else {
/*import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
*///?}
//? if >=1.21.9 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;
//?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
*///?}
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/** Fabric entry point. The "Toggle Pane overlay" key (Z) is registered only while
 *  {@code toggleKey=true} in {@code config/pane.properties} (the default). Set it to false
 *  and the binding does not exist at all. Even when registered, outside a development run
 *  the key is a no-op unless a Pane window is on screen (or the cursor is already Pane's
 *  and wants relocking), so a press in-world with nothing to click never releases the
 *  mouse; see {@link PaneBootstrap#onToggleKey()}. */
public class PaneClient implements ClientModInitializer {
    /** Null when the key binding is disabled in config. */
    public static KeyMapping TOGGLE_KEY;

    /** Called once by Fabric on the client at start-up. Wires the clipboard and key names, the
     *  toggle key when config allows it with a tick listener that reads it, and the HUD layer
     *  that draws the overlay after the vanilla HUD. */
    @Override
    public void onInitializeClient() {
        PaneBootstrap.initClient();

        if (PaneConfig.toggleKey()) {
            // Z, which no game bind and no Luminary bind uses on any version Pane is built for.
            // P was the game's Social Interactions key. A key the player has saved stays theirs.
            KeyMapping toggle = new KeyMapping(
                    "key.pane.toggle",
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_Z,
                    PaneBootstrap.toggleCategory()
            );
            //? if >=26.1 {
            TOGGLE_KEY = KeyMappingHelper.registerKeyMapping(toggle);
            //?} else {
            /*TOGGLE_KEY = KeyBindingHelper.registerKeyBinding(toggle);
            *///?}
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                while (TOGGLE_KEY.consumeClick()) PaneBootstrap.onToggleKey();
            });
        }

        //? if >=1.21.9 {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("pane", "overlay"),
                (ctx, tickCounter) -> PaneOverlay.render(ctx));
        //?} else {
        /*HudRenderCallback.EVENT.register((ctx, tickCounter) -> PaneOverlay.render(ctx));
        *///?}
    }
}
//?}
