package dev.buildpali.terrain.logic;

import dev.buildpali.api.spi.BrushRegistry;
import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.terrain.logic.brush.ErodeBrush;
import dev.buildpali.terrain.logic.brush.LowerBrush;
import dev.buildpali.terrain.logic.brush.RaiseBrush;
import dev.buildpali.terrain.logic.brush.SmoothBrush;
import dev.buildpali.terrain.logic.brush.TerrainBrush;
import dev.buildpali.terrain.logic.brush.TerrainBrushAdapter;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * BuildPali Terrain 확장 모듈.
 *
 * <p>지형 생성/편집 기능을 Core에 등록한다.</p>
 *
 * <h2>주요 기능</h2>
 * <ul>
 *   <li>Smooth 브러시 - 지형 스무딩</li>
 *   <li>Erode 브러시 - 침식 효과</li>
 *   <li>Raise 브러시 - 지형 높이기</li>
 *   <li>Lower 브러시 - 지형 낮추기</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class BuildPaliTerrainExtension implements BuildPaliExtension {

    private static final Logger LOGGER = Logger.getLogger(BuildPaliTerrainExtension.class.getSimpleName());

    private static final String MODULE_ID = "terrain";
    private static final String DISPLAY_NAME = "BuildPali Terrain";
    private static final String VERSION = "0.2.0";

    private CoreServices coreServices;
    private final Map<String, TerrainBrush> brushes = new HashMap<>();

    @Override
    public String getModuleId() {
        return MODULE_ID;
    }

    @Override
    public String getDisplayName() {
        return DISPLAY_NAME;
    }

    @Override
    public String getVersion() {
        return VERSION;
    }

    @Override
    public void onEnable(CoreServices services) {
        this.coreServices = services;

        // Terrain 브러시 생성
        TerrainBrush[] terrainBrushes = {
            new SmoothBrush(),
            new ErodeBrush(),
            new RaiseBrush(),
            new LowerBrush()
        };

        // 로컬 맵에 등록
        for (TerrainBrush brush : terrainBrushes) {
            brushes.put(brush.getId(), brush);
        }

        // Core의 BrushRegistry에 어댑터로 등록
        if (services != null) {
            BrushRegistry registry = services.getBrushRegistry();
            if (registry != null) {
                for (TerrainBrush brush : terrainBrushes) {
                    TerrainBrushAdapter adapter = new TerrainBrushAdapter(brush);
                    registry.register(adapter.getId(), adapter);
                }
                LOGGER.log(java.util.logging.Level.INFO, "Registered " + terrainBrushes.length
                    + " brushes to Core BrushRegistry");
            }
        }

        LOGGER.log(java.util.logging.Level.INFO, "Extension enabled with " + brushes.size() + " brushes!");
    }

    @Override
    public void onDisable() {
        // Core의 BrushRegistry에서 제거
        if (coreServices != null) {
            BrushRegistry registry = coreServices.getBrushRegistry();
            if (registry != null) {
                for (String id : brushes.keySet()) {
                    registry.unregister("terrain:" + id);
                }
            }
        }

        brushes.clear();
        this.coreServices = null;
        LOGGER.log(java.util.logging.Level.INFO, "Extension disabled!");
    }

    /**
     * 브러시를 등록한다.
     *
     * @param brush 등록할 브러시
     */
    public void registerBrush(TerrainBrush brush) {
        brushes.put(brush.getId(), brush);

        // Core에도 등록
        if (coreServices != null) {
            BrushRegistry registry = coreServices.getBrushRegistry();
            if (registry != null) {
                TerrainBrushAdapter adapter = new TerrainBrushAdapter(brush);
                registry.register(adapter.getId(), adapter);
            }
        }
    }

    /**
     * ID로 브러시를 가져온다.
     *
     * @param id 브러시 ID
     * @return 브러시 또는 null
     */
    public TerrainBrush getBrush(String id) {
        return brushes.get(id);
    }

    /**
     * 등록된 모든 브러시를 반환한다.
     *
     * @return 브러시 맵 (ID -> 브러시)
     */
    public Map<String, TerrainBrush> getBrushes() {
        return new HashMap<>(brushes);
    }

    /**
     * CoreServices 인스턴스를 반환한다.
     *
     * @return CoreServices 또는 null (비활성화 상태)
     */
    public CoreServices getCoreServices() {
        return coreServices;
    }
}

