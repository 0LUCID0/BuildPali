package dev.buildpali.terrain.platform.fabric.v1_21_1.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali Terrain 클라이언트 초기화.
 */
public class BuildPaliTerrainModClient implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-terrain-client");

    @Override
    public void onInitializeClient() {
        LOGGER.debug("BuildPali Terrain client initialized");
        // 클라이언트 전용 기능 (렌더링 등)
    }
}

