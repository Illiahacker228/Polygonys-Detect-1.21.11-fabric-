package dev.polygonys.detect;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PolygonysDetectClient implements ClientModInitializer {
    public static final String MOD_ID = "polygonys_detect";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("Polygonys Detect loaded. Behaviour indicators are not yet enabled in this starter build.");
    }
}
