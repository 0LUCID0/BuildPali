package dev.buildpali.io.logic;

import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;

/**
 * BuildPali 3D I/O 확장 모듈.
 *
 * <p>Schematic 파일 입출력 기능을 Core에 등록한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class BuildPali3dioExtension implements BuildPaliExtension {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-io");

    private static final String MODULE_ID = "3dio";
    private static final String DISPLAY_NAME = "BuildPali 3D I/O";
    private static final String VERSION = "0.2.0";

    private CoreServices coreServices;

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

        // 향후 구현:
        // 1. ClipboardIO 포맷 등록 (schematic)
        // 2. 추가 포맷 지원 (litematic, nbt)

        LOG.debug("3D I/O extension enabled");
    }

    @Override
    public void onDisable() {
        this.coreServices = null;
        LOG.debug("3D I/O extension disabled");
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

