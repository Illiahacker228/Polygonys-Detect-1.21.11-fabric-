package dev.polygonys.detect;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Which checks are shown. Saved to config/polygonys_detect.properties. */
public final class Config {
    public static final String[] CHECKS = {"KillAura", "AimAssist", "TriggerBot", "NoSlow", "Reach", "Total"};
    private static final Properties VALUES = new Properties();

    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("polygonys_detect.properties");
    }

    public static void load() {
        if (!Files.exists(file())) return;
        try (Reader reader = Files.newBufferedReader(file())) {
            VALUES.load(reader);
        } catch (IOException e) {
            PolygonysDetectClient.LOGGER.warn("Could not read config", e);
        }
    }

    public static boolean enabled(String check) {
        return Boolean.parseBoolean(VALUES.getProperty(check, "true"));
    }

    public static void toggle(String check) {
        VALUES.setProperty(check, Boolean.toString(!enabled(check)));
        try (Writer writer = Files.newBufferedWriter(file())) {
            VALUES.store(writer, "Polygonys Detect");
        } catch (IOException e) {
            PolygonysDetectClient.LOGGER.warn("Could not save config", e);
        }
    }
}
