package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.core.logic.extension.CoreServicesImpl;
import dev.buildpali.core.logic.extension.ExtensionLoader;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ServiceConfigurationError;

/** Starts the installed extension modules (3dio, ai...) and gives them the core's services (history, selections). */
public final class BuildPaliExtensionLoader {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-extensions");

    private BuildPaliExtensionLoader() {}

    public static void loadExtensions(HistoryService historyService) {
        CoreServicesImpl services = new CoreServicesImpl();
        services.setHistoryProvider(() -> historyService);
        services.setSelectionProvider(BuildPaliCoreFabricMod::getPlayerSelection);
        ExtensionLoader loader = ExtensionLoader.getInstance();
        try {
            loader.loadExtensions(services);
        } catch (ServiceConfigurationError | LinkageError broken) {   // one broken extension must not stop the game
            LOGGER.error("Extensions failed to load", broken);
        }
        for (BuildPaliExtension extension : loader.getLoadedExtensions()) {
            LOGGER.info("Extension {} {} loaded", extension.getDisplayName(), extension.getVersion());
        }
    }
}
