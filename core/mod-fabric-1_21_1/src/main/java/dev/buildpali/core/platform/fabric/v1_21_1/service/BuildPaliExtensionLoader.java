package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.history.HistoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 리플렉션을 통한 BuildPali 확장 모듈(3dio, terrain, ai 등) 동적 탐색 및 로더.
 */
public final class BuildPaliExtensionLoader {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-extensions");

    private BuildPaliExtensionLoader() {}

    /**
     * core.logic 확장 모듈 및 외부 익스텐션을 동적으로 로드합니다.
     */
    public static void loadExtensions(HistoryService historyService) {
        try {
            Class<?> coreServicesClass = Class.forName("dev.buildpali.core.logic.extension.CoreServicesImpl");
            Object coreServices = coreServicesClass.getDeclaredConstructor().newInstance();

            // set providers via reflection if methods exist
            try {
                Method mHist = coreServicesClass.getMethod("setHistoryProvider", Supplier.class);
                mHist.invoke(coreServices, (Supplier<?>) () -> historyService);
            } catch (Throwable failure) {
                LOGGER.debug("Extensions get no history provider", failure);
            }

            try {
                Method mClip = coreServicesClass.getMethod("setClipboardProvider", Function.class);
                mClip.invoke(coreServices, (Function<String, Object>) (playerId) -> null);
            } catch (Throwable failure) {
                LOGGER.debug("Extensions get no clipboard provider", failure);
            }

            try {
                Method mSel = coreServicesClass.getMethod("setSelectionProvider", Function.class);
                mSel.invoke(coreServices, (Function<String, Object>) (playerId) -> null);
            } catch (Throwable failure) {
                LOGGER.debug("Extensions get no selection provider", failure);
            }

            try {
                Class<?> extLoaderClass = Class.forName("dev.buildpali.core.logic.extension.ExtensionLoader");
                Method getInstance = extLoaderClass.getMethod("getInstance");
                Object loader = getInstance.invoke(null);
                Method loadExt = extLoaderClass.getMethod("loadExtensions", coreServicesClass.getInterfaces()[0]);

                int count = 0;
                try {
                    Object res = loadExt.invoke(loader, coreServices);
                    if (res instanceof Integer) count = (Integer) res;
                } catch (Throwable failure) {
                    LOGGER.error("Extensions failed to load", failure);
                }

                if (count > 0) {
                    LOGGER.info("Loaded {} extension(s):", count);
                    try {
                        Method getLoaded = extLoaderClass.getMethod("getLoadedExtensions");
                        Object list = getLoaded.invoke(loader);
                        if (list instanceof Collection<?> coll) {
                            for (Object ext : coll) {
                                try {
                                    Method getDisplay = ext.getClass().getMethod("getDisplayName");
                                    Method getVer = ext.getClass().getMethod("getVersion");
                                    LOGGER.info("  - {} v{}", getDisplay.invoke(ext), getVer.invoke(ext));
                                } catch (Throwable ignored) {}
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable t) {
                LOGGER.debug("ExtensionLoader not available: {}", t.getMessage());
            }
        } catch (ClassNotFoundException cnfe) {
            LOGGER.debug("CoreServicesImpl not found in core.logic; skipping extension load");
        } catch (Throwable t) {
            LOGGER.warn("Failed to load extensions reflectively", t);
        }
    }
}
