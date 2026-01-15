package dev.buildpali.io.platform.fabric.v1_21_1;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali 3D I/O 모드 - Fabric 1.21.1 구현.
 *
 * <p>Schematic 파일 저장/로드 기능을 제공한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class BuildPali3dioFabricMod implements ModInitializer {

    public static final String MOD_ID = "buildpali-3dio";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("[BuildPali 3D I/O] Initializing...");

        // 명령어 등록
        SchematicCommands.register();

        LOGGER.info("[BuildPali 3D I/O] Loaded successfully!");
    }
}

