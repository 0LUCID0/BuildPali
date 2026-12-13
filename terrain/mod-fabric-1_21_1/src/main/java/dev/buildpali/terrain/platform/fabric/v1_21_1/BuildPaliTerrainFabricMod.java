package dev.buildpali.terrain.platform.fabric.v1_21_1;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali Terrain 모드 - Fabric 1.21.1 구현.
 *
 * <p>지형 편집 브러시와 노이즈 생성기를 제공한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class BuildPaliTerrainFabricMod implements ModInitializer {

    public static final String MOD_ID = "buildpali-terrain";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.debug("[BuildPali Terrain] Initializing...");

        // Register commands
        TerrainCommands.register();

        LOGGER.debug("[BuildPali Terrain] Loaded successfully!");
    }

}
