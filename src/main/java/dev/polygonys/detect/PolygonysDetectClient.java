package dev.polygonys.detect;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PolygonysDetectClient implements ClientModInitializer {
    public static final String MOD_ID = "polygonys_detect";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        Config.load();
        Protocols.load();
        ClientTickEvents.END_CLIENT_TICK.register(Detector::tick);
        LOGGER.info("Polygonys Detect loaded.");
    }
}
