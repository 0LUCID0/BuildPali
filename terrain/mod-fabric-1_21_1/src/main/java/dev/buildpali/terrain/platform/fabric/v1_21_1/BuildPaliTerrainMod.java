package dev.buildpali.terrain.platform.fabric.v1_21_1;

import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali Terrain 모듈 - Fabric 1.21.1 구현.
 *
 * <p>지형 생성 및 조작 기능을 제공한다:</p>
 * <ul>
 *   <li>지형 브러시 (smooth, erode, raise, lower)</li>
 *   <li>바이옴 편집</li>
 *   <li>노이즈 기반 지형 생성</li>
 *   <li>자연 구조물 생성</li>
 * </ul>
 */
public class BuildPaliTerrainMod implements ModInitializer, BuildPaliExtension {

    public static final String MOD_ID = "buildpali-terrain";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("BuildPali Terrain initializing...");
        // Extension은 Core에 의해 로드됨
        LOGGER.info("BuildPali Terrain initialized - waiting for Core to load extension");
    }

    // ========== BuildPaliExtension 구현 ==========

    @Override
    public String getModuleId() {
        return "terrain";
    }

    @Override
    public String getDisplayName() {
        return "BuildPali Terrain";
    }

    @Override
    public String getVersion() {
        return "0.1.0";
    }

    @Override
    public void onEnable(CoreServices services) {
        LOGGER.info("BuildPali Terrain extension enabled!");

        registerBrushes();
        registerCommands();
    }

    @Override
    public void onDisable() {
        LOGGER.info("BuildPali Terrain extension disabled");
    }

    private void registerBrushes() {
        // TODO: 브러시 등록
        // services.getBrushRegistry().register("smooth", new SmoothBrush());
        // services.getBrushRegistry().register("erode", new ErodeBrush());
        // services.getBrushRegistry().register("raise", new RaiseBrush());
        // services.getBrushRegistry().register("lower", new LowerBrush());
        LOGGER.info("Terrain brushes registered (placeholder)");
    }

    private void registerCommands() {
        // TODO: 명령어 등록
        // /bp terrain smooth
        // /bp biome set
        // /bp gen tree
        LOGGER.info("Terrain commands registered (placeholder)");
    }
}

