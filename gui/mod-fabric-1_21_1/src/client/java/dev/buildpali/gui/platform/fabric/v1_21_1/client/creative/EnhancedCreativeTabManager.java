package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.client.MinecraftClient;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 개선된 크리에이티브 탭 통합 관리자
 *
 * 10가지 핵심 기능을 통합 관리:
 * 1. ColorFilterSystem - 색상 및 재질 동적 필터링
 * 2. PalettePresetManager - 건축 팔레트 프리셋
 * 3. BlockViewport3D - 3D 뷰포트 실시간 미리보기
 * 4. GradientBuilder - 블록 그라데이션 자동 생성
 * 5. BlockHistoryManager - 히스토리 및 핫바 타임머신
 * 6. BlockPropertyFilter - 시각적 속성 필터 패널
 * 7. RadialVariationMenu - 방사형 베리에이션 퀵 메뉴
 * 8. CustomCollectionManager - 사용자 커스텀 폴더
 * 9. PaletteShareCodec - 문자열 기반 팔레트 공유
 * 10. BlockStateInspector - BlockState/NBT 실시간 에디터
 */
public class EnhancedCreativeTabManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(EnhancedCreativeTabManager.class);
    // 싱글톤 인스턴스
    private static EnhancedCreativeTabManager instance;

    // 각 기능 모듈
    private final BlockHistoryManager historyManager;
    private final BlockPropertyFilter propertyFilter;
    private final RadialVariationMenu radialMenu;
    private final BlockStateInspector stateInspector;
    private final BlockViewport3D viewport3D;

    // 초기화 상태
    private boolean initialized = false;

    private EnhancedCreativeTabManager() {
        this.historyManager = new BlockHistoryManager();
        this.propertyFilter = new BlockPropertyFilter();
        this.radialMenu = new RadialVariationMenu();
        this.stateInspector = new BlockStateInspector();
        this.viewport3D = new BlockViewport3D();
    }

    /**
     * 싱글톤 인스턴스 가져오기
     */
    public static EnhancedCreativeTabManager getInstance() {
        if (instance == null) {
            instance = new EnhancedCreativeTabManager();
        }
        return instance;
    }

    /**
     * 초기화 (클라이언트 시작 시 호출)
     */
    public void initialize() {
        if (initialized) return;

        try {
            MinecraftClient client = MinecraftClient.getInstance();
            Path configDir = client.runDirectory.toPath();

            // 팔레트 프리셋 초기화
            PalettePresetManager.initialize(configDir);
            PalettePresetManager.createDefaultPresets();

            // 커스텀 컬렉션 초기화
            CustomCollectionManager.initialize(configDir);
            CustomCollectionManager.createDefaultCollections();

            initialized = true;
            LOGGER.info("Enhanced Creative Tab initialized with 10 features!");

        } catch (Exception e) {
            LOGGER.error("Failed to initialize Enhanced Creative Tab: {}", e.getMessage(), e);
        }
    }

    /**
     * 히스토리 매니저 가져오기
     */
    public BlockHistoryManager getHistoryManager() {
        return historyManager;
    }

    /**
     * 속성 필터 가져오기
     */
    public BlockPropertyFilter getPropertyFilter() {
        return propertyFilter;
    }

    /**
     * 방사형 메뉴 가져오기
     */
    public RadialVariationMenu getRadialMenu() {
        return radialMenu;
    }

    /**
     * 상태 인스펙터 가져오기
     */
    public BlockStateInspector getStateInspector() {
        return stateInspector;
    }

    /**
     * 3D 뷰포트 가져오기
     */
    public BlockViewport3D getViewport3D() {
        return viewport3D;
    }

    /**
     * 초기화 상태
     */
    public boolean isInitialized() {
        return initialized;
    }

    /**
     * 기능 활성화 상태 체크
     */
    public FeatureStatus getFeatureStatus() {
        return new FeatureStatus(
            true,  // 색상 필터
            PalettePresetManager.getAllPresets().size() > 0,  // 프리셋
            true,  // 3D 뷰포트
            true,  // 그라데이션
            historyManager.getAllHistory().size() > 0,  // 히스토리
            propertyFilter.getSettings().hasActiveFilters(),  // 속성 필터
            radialMenu.isActive(),  // 방사형 메뉴
            CustomCollectionManager.getAllCollections().size() > 0,  // 컬렉션
            true,  // 공유 코덱
            stateInspector.isInspecting()  // 인스펙터
        );
    }

    public static class FeatureStatus {
        public final boolean colorFilter;
        public final boolean palettePresets;
        public final boolean viewport3D;
        public final boolean gradientBuilder;
        public final boolean history;
        public final boolean propertyFilter;
        public final boolean radialMenu;
        public final boolean customCollections;
        public final boolean shareCodec;
        public final boolean stateInspector;

        public FeatureStatus(boolean colorFilter, boolean palettePresets, boolean viewport3D,
                           boolean gradientBuilder, boolean history, boolean propertyFilter,
                           boolean radialMenu, boolean customCollections, boolean shareCodec,
                           boolean stateInspector) {
            this.colorFilter = colorFilter;
            this.palettePresets = palettePresets;
            this.viewport3D = viewport3D;
            this.gradientBuilder = gradientBuilder;
            this.history = history;
            this.propertyFilter = propertyFilter;
            this.radialMenu = radialMenu;
            this.customCollections = customCollections;
            this.shareCodec = shareCodec;
            this.stateInspector = stateInspector;
        }

        /**
         * 활성화된 기능 개수
         */
        public int getActiveCount() {
            int count = 0;
            if (colorFilter) count++;
            if (palettePresets) count++;
            if (viewport3D) count++;
            if (gradientBuilder) count++;
            if (history) count++;
            if (propertyFilter) count++;
            if (radialMenu) count++;
            if (customCollections) count++;
            if (shareCodec) count++;
            if (stateInspector) count++;
            return count;
        }
    }

    /**
     * 디버그 정보 출력
     */
    public String getDebugInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Enhanced Creative Tab Status ===\n");
        sb.append("Initialized: ").append(initialized).append("\n");
        sb.append("History entries: ").append(historyManager.getAllHistory().size()).append("\n");
        sb.append("Palette presets: ").append(PalettePresetManager.getAllPresets().size()).append("\n");
        sb.append("Custom collections: ").append(CustomCollectionManager.getAllCollections().size()).append("\n");
        sb.append("Property filters active: ").append(propertyFilter.getSettings().hasActiveFilters()).append("\n");
        sb.append("Radial menu active: ").append(radialMenu.isActive()).append("\n");
        sb.append("Inspector active: ").append(stateInspector.isInspecting()).append("\n");

        FeatureStatus status = getFeatureStatus();
        sb.append("Active features: ").append(status.getActiveCount()).append("/10\n");

        return sb.toString();
    }
}

