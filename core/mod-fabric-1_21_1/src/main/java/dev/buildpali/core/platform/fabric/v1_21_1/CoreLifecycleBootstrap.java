package dev.buildpali.core.platform.fabric.v1_21_1;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.logic.permission.PermissionMapper;
import dev.buildpali.core.platform.fabric.v1_21_1.bench.DedicatedBenchProbe;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.ModCommandRegister;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPregenHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WorldRelight;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.object.WorldObjectTreeStore;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.event.*;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricChunkUpdatePacer;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.function.Supplier;
import dev.buildpali.core.platform.fabric.v1_21_1.command.AliasSync;
import dev.buildpali.core.platform.fabric.v1_21_1.command.MacroSync;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.RootAliasCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VersionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionSyncService;
import net.minecraft.util.Identifier;
import org.slf4j.LoggerFactory;

/**
 * Encapsulates mod lifecycle registration (event handlers, commands, server callbacks).
 */
final class CoreLifecycleBootstrap {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-core");

    private CoreLifecycleBootstrap() {}

    /** After the default phase, where the mods register their commands. */
    private static final Identifier ROOT_ALIAS_PHASE = Identifier.of("buildpali", "root_aliases");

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
        // the aliases and permission summary a joining player has, for their editor's command palette & locks
        VersionPayload.register();
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
            server.execute(() -> {
                VersionPayload.sendTo(handler.getPlayer());
                AliasSync.sendTo(handler.getPlayer());
                MacroSync.sendAll(handler.getPlayer());
                PermissionSyncService.sendTo(handler.getPlayer(), true);
                FabricLandProtectionService.warnManager(handler.getPlayer());
            }));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> BuildPaliServerLifecycle.onServerStopping(server, logger));
        DeferredLighting.register();
        StarlightChunkRelighter.register();
        VanillaBulkRelighter.register();
        FabricChunkUpdatePacer.register();
        DedicatedBenchProbe.registerEvents();
        WorldRelight.register();
        EntityHistory.register();
        WorldObjectTreeStore.register();
        UtilPregenHandler.register();

        try {
            ServerTickEvents.END_SERVER_TICK.register(server -> {
                PermissionSyncService.tickServer(server);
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
            // node renames for the server's permission setup (it was loaded and dropped: the file did nothing)
            PermissionService.setMapper(PermissionMapper.loadFrom(configDir));
        } catch (Throwable failure) {
            LOG.warn("Could not load the permission mapping from {}; defaults apply", configDir, failure);
        }

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            ModCommandRegister.register(dispatcher);
            DedicatedBenchProbe.registerCommand(dispatcher);
        });
        // The aliases as root commands after every mod has registered its own: in the same phase the mods' order varies
        // by launch, and a name WorldEdit registered after us merged into our node (its command over ours, our
        // arguments left) - 63 aliases mounted on one launch, 44 on the next.
        CommandRegistrationCallback.EVENT.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, ROOT_ALIAS_PHASE);
        CommandRegistrationCallback.EVENT.register(ROOT_ALIAS_PHASE,
            (dispatcher, registryAccess, environment) -> RootAliasCommands.register(dispatcher));
    }
}
