package net.ethrocky.pane.runtime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Pane's own settings: {@code pane.properties} in the loader's config folder, read once on
 *  first use. A missing file is written with defaults and a comment header; a garbled one is
 *  tolerated key by key, so nothing here can keep the game from starting. Every setting
 *  defaults to on. */
public final class PaneConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("pane");
    private static final String FILE_NAME = "pane.properties";
    private static final String DEFAULTS = """
            # Pane settings. Changes apply on the next game start.
            #
            # toggleKey: register the "Toggle Pane overlay" key binding (Z by default). Set to
            # false and Pane registers no key binding at all. Outside a development run the key
            # already does nothing unless a Pane window is on screen, so it never releases the
            # mouse in-world for no reason.
            toggleKey=true
            """;

    private static boolean loaded;
    private static boolean toggleKey = true;

    private PaneConfig() {
    }

    /** Whether the loaders register the overlay toggle key binding at all. Default true.
     *  The first call reads the file, or writes it with defaults when it is missing.
     *  @return the {@code toggleKey} setting; only the value false (in any case) turns it off */
    public static boolean toggleKey() {
        load();
        return toggleKey;
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        Path file;
        try {
            file = configDir().resolve(FILE_NAME);
        } catch (Throwable t) {
            LOGGER.warn("Pane: config folder unavailable, using defaults", t);
            return;
        }
        if (!Files.exists(file)) {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, DEFAULTS, StandardCharsets.UTF_8);
            } catch (IOException e) {
                LOGGER.warn("Pane: could not write default {}", file, e);
            }
            return;
        }
        Properties props = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(in);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Pane: could not read {}, using defaults", file, e);
            return;
        }
        toggleKey = flag(props, "toggleKey", true);
    }

    /** Only an explicit true/false counts; anything else keeps the default, so a typo can
     *  never silently strip a feature. */
    private static boolean flag(Properties props, String key, boolean fallback) {
        String v = props.getProperty(key);
        if (v == null) return fallback;
        v = v.trim();
        if (v.equalsIgnoreCase("true")) return true;
        if (v.equalsIgnoreCase("false")) return false;
        return fallback;
    }

    private static Path configDir() {
        //? if fabric {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
        //?} else {
        /*return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get();
        *///?}
    }
}
