package net.ethrocky.pane;

//? if neoforge {
/*import com.mojang.blaze3d.platform.InputConstants;
import net.ethrocky.pane.runtime.PaneConfig;
import net.ethrocky.pane.runtime.PaneOverlay;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/^* NeoForge entry point. The mod is client only, so the constructor never runs on a dedicated server.
 *
 *  <p>The "Toggle Pane overlay" key (Z) is registered only while {@code toggleKey=true} in
 *  {@code config/pane.properties} (the default). With false the binding does not exist at all.
 *  Even when registered, outside a development run the key is a no-op unless a Pane window is
 *  on screen (or the cursor is already Pane's and wants relocking), so a press in-world with
 *  nothing to click never releases the mouse; see {@link PaneBootstrap#onToggleKey()}. ^/
@Mod(value = "pane", dist = Dist.CLIENT)
public final class PaneNeoForge {
    // Logger named "pane", used for the start-up message.
    public static final Logger LOGGER = LoggerFactory.getLogger("pane");
    // Null when the key binding is disabled in config.
    public static KeyMapping TOGGLE_KEY;

    // Called by NeoForge with the mod event bus. Wires the clipboard and key names, the toggle
    // key when config allows it, and the HUD layer that draws the overlay after the vanilla HUD.
    public PaneNeoForge(IEventBus modBus) {
        LOGGER.info("Pane initialised.");
        PaneBootstrap.initClient();

        if (PaneConfig.toggleKey()) {
            modBus.addListener((RegisterKeyMappingsEvent event) -> {
                // Z, which no game bind and no Luminary bind uses on any version Pane is built for.
                // P was the game's Social Interactions key. A key the player has saved stays theirs.
                TOGGLE_KEY = new KeyMapping(
                        "key.pane.toggle",
                        InputConstants.Type.KEYSYM,
                        GLFW.GLFW_KEY_Z,
                        PaneBootstrap.toggleCategory()
                );
                event.register(TOGGLE_KEY);
            });
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
                while (TOGGLE_KEY != null && TOGGLE_KEY.consumeClick()) PaneBootstrap.onToggleKey();
            });
        }

        // Post fires after the whole HUD, so windows draw above it.
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post event) ->
                PaneOverlay.render(event.getGuiGraphics()));
    }
}
*///?}
