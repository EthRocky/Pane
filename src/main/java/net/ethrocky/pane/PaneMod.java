package net.ethrocky.pane;

//? if fabric {
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Fabric main entry point, run on the client and on a dedicated server alike. It only logs
 *  that Pane loaded; the client wiring is in {@link PaneClient}. */
public class PaneMod implements ModInitializer {
    /** Logger named "pane", used for the start-up message. */
    public static final Logger LOGGER = LoggerFactory.getLogger("pane");

    /** Called once by Fabric at start-up, on either side. It logs that Pane loaded and touches
     *  nothing on the client, so it is safe on a dedicated server. */
    @Override
    public void onInitialize() {
        LOGGER.info("Pane initialised.");
    }
}
//?}
