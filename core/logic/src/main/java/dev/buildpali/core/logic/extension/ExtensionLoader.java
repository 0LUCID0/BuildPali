package dev.buildpali.core.logic.extension;

import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali 확장 모듈 로더.
 *
 * <p>ServiceLoader를 통해 {@link BuildPaliExtension} 구현체를 자동으로 발견하고 로드한다.</p>
 *
 * <h2>사용 예시</h2>
 * <pre>
 * ExtensionLoader loader = ExtensionLoader.getInstance();
 * loader.loadExtensions(coreServices);
 *
 * // 로드된 확장 목록 확인
 * loader.getLoadedExtensions().forEach(ext ->
 *     System.out.println("Loaded: " + ext.getDisplayName())
 * );
 * </pre>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public final class ExtensionLoader {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-extensions");

    private static volatile ExtensionLoader instance;

    private final List<BuildPaliExtension> loadedExtensions = new CopyOnWriteArrayList<>();
    private final List<Consumer<BuildPaliExtension>> loadListeners = new CopyOnWriteArrayList<>();
    private volatile boolean initialized = false;

    private ExtensionLoader() {}

    /**
     * 싱글턴 인스턴스를 반환한다.
     *
     * @return ExtensionLoader 인스턴스
     */
    public static ExtensionLoader getInstance() {
        if (instance == null) {
            synchronized (ExtensionLoader.class) {
                if (instance == null) {
                    instance = new ExtensionLoader();
                }
            }
        }
        return instance;
    }

    /**
     * 모든 확장 모듈을 로드한다.
     *
     * <p>ServiceLoader를 사용하여 classpath에서 {@link BuildPaliExtension} 구현체를 찾는다.</p>
     *
     * @param coreServices 확장에 전달할 CoreServices 인스턴스
     * @return 로드된 확장 수
     */
    public int loadExtensions(CoreServices coreServices) {
        if (initialized) {
            return loadedExtensions.size();
        }

        synchronized (this) {
            if (initialized) {
                return loadedExtensions.size();
            }

            ServiceLoader<BuildPaliExtension> loader = ServiceLoader.load(BuildPaliExtension.class);
            List<BuildPaliExtension> discovered = new ArrayList<>();

            for (BuildPaliExtension extension : loader) {
                discovered.add(extension);
            }

            // 정렬 (priority 기반, 향후 확장 가능)
            // discovered.sort(Comparator.comparingInt(BuildPaliExtension::getPriority));

            for (BuildPaliExtension extension : discovered) {
                try {
                    extension.onEnable(coreServices);
                    loadedExtensions.add(extension);

                    // 리스너 알림
                    for (Consumer<BuildPaliExtension> listener : loadListeners) {
                        try {
                            listener.accept(extension);
                        } catch (Exception failure) {
                            LOG.debug("An extension load listener failed", failure);
                        }
                    }
                } catch (Exception e) {
                    // 개별 확장 로드 실패는 다른 확장에 영향을 주지 않음
                    LOG.error("Failed to load extension {}", extension.getModuleId(), e);
                }
            }

            initialized = true;
            return loadedExtensions.size();
        }
    }

    /**
     * 모든 확장 모듈을 언로드한다.
     */
    public void unloadExtensions() {
        synchronized (this) {
            for (BuildPaliExtension extension : loadedExtensions) {
                try {
                    extension.onDisable();
                } catch (Exception e) {
                    LOG.warn("Failed to unload extension {}", extension.getModuleId(), e);
                }
            }
            loadedExtensions.clear();
            initialized = false;
        }
    }

    /**
     * 로드된 확장 목록을 반환한다.
     *
     * @return 로드된 확장의 불변 목록
     */
    public List<BuildPaliExtension> getLoadedExtensions() {
        return Collections.unmodifiableList(new ArrayList<>(loadedExtensions));
    }

    /**
     * 특정 ID의 확장을 찾는다.
     *
     * @param moduleId 모듈 ID
     * @return 확장 인스턴스 또는 null
     */
    public BuildPaliExtension findExtension(String moduleId) {
        for (BuildPaliExtension ext : loadedExtensions) {
            if (ext.getModuleId().equals(moduleId)) {
                return ext;
            }
        }
        return null;
    }

    /**
     * 확장이 로드되었는지 확인한다.
     *
     * @param moduleId 모듈 ID
     * @return 로드되었으면 true
     */
    public boolean isLoaded(String moduleId) {
        return findExtension(moduleId) != null;
    }

    /**
     * 확장 로드 리스너를 등록한다.
     *
     * @param listener 새 확장이 로드될 때 호출될 리스너
     */
    public void addLoadListener(Consumer<BuildPaliExtension> listener) {
        loadListeners.add(listener);
    }

    /**
     * 초기화 여부를 반환한다.
     *
     * @return 초기화되었으면 true
     */
    public boolean isInitialized() {
        return initialized;
    }

    /**
     * 로드된 확장 수를 반환한다.
     *
     * @return 확장 수
     */
    public int getExtensionCount() {
        return loadedExtensions.size();
    }
}

