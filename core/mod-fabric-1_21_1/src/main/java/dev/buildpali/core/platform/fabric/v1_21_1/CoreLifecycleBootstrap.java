package dev.buildpali.core.platform.fabric.v1_21_1;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.logic.permission.PermissionMapper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.ModCommandRegister;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPregenHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.event.*;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.function.Supplier;

/**
 * Encapsulates mod lifecycle registration (event handlers, commands, server callbacks).
 */
final class CoreLifecycleBootstrap {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-core");

    private CoreLifecycleBootstrap() {}

    static void registerEventHandlers(Logger logger) {
        BrushEventHandler.register();
        logger.debug("Brush event handlers registered");

        WandEventHandler.register();
        try {
            CompassEventHandler.register();
            logger.debug("Compass event handlers registered");
        } catch (Throwable failure) {
            LOG.warn("Compass handlers not registered", failure);
        }
        logger.debug("Wand event handlers registered");

        ToolEventHandler.register();
        LongRangeClickHandler.register();
        logger.debug("Tool event handlers registered");

        ServerLifecycleEvents.SERVER_STARTED.register(server -> BuildPaliServerLifecycle.onServerStarted(server, logger));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> BuildPaliServerLifecycle.onServerStopping(server, logger));
        DeferredLighting.register();
        UtilPregenHandler.register();

        try {
            ServerTickEvents.END_SERVER_TICK.register(server -> {
                var br = BuildPaliServerLifecycle.getBridge();
                if (br != null) {
                    try {
                        br.sync();
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    static void registerCommands(Supplier<BuildPaliConfig> configSupplier, HistoryService historyService) {
        CommandRegistryState.init(configSupplier, historyService);

        Path configDir = FabricLoader.getInstance().getConfigDir();
        CommandRegistryState.initAliasStorage(configDir);

        Path schematicsDir = configDir.resolve("buildpali").resolve("schematics");
        SchematicManagerState.initSchematicManager(schematicsDir);

        try {
            PermissionMapper.loadFrom(configDir);
        } catch (Throwable failure) {
            LOG.warn("Could not load the permission mapping from {}; defaults apply", configDir, failure);
        }

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> ModCommandRegister.register(dispatcher));
    }
}
