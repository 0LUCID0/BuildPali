package dev.buildpali.core.platform.fabric.v1_21_1;

import dev.buildpali.core.logic.materials.UnmappedLegacyCollector;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionPersistenceService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockInfo;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * What the mod does when the server starts and stops, and the server it runs in.
 */
final class BuildPaliServerLifecycle {

    private static MinecraftServer serverInstance;

    private BuildPaliServerLifecycle() {}

    static MinecraftServer getServer() {
        return serverInstance;
    }

    static void onServerStarted(MinecraftServer server, Logger logger) {
        LogLevels.apply();   // again: for *, the loggers made since launch
        try {
            serverInstance = server;
            new FabricScheduler(server);
            FabricBlockInfo.setServer(server);
            FabricLandProtectionService.onServerStarted(server);
            logger.debug("Server started - persistence hooks placeholder");
            try {
                SelectionPersistenceService.onServerStarted(server);
            } catch (Throwable t) {
                logger.error("Failed SelectionPersistenceService onServerStarted", t);
            }
        } catch (Throwable t) {
            logger.error("Error in onServerStarted", t);
        }
    }

    static void onServerStopping(MinecraftServer server, Logger logger) {
        if (serverInstance == server) {
            serverInstance = null;
        }
        FabricBlockInfo.setServer(null);
        try {
            logger.debug("Server stopping - persistence hooks placeholder");
            try {
                CompassService.shutdown();
            } catch (Throwable ignored) {}
            try {
                SelectionPersistenceService.onServerStopping(server);
            } catch (Throwable t) {
                logger.error("Failed SelectionPersistenceService onServerStopping", t);
            }
            try {
                String dir = System.getProperty("bp.legacy.mappings.dir");
                if (dir != null && !dir.isBlank()) {
                    Path p = Paths.get(dir).getParent();
                    if (p == null) p = Paths.get(dir);
                    Path out = p.resolve("unmapped-legacy-" + System.currentTimeMillis() + ".txt");
                    int written = UnmappedLegacyCollector.dumpToFile(out);
                    if (written > 0) logger.info("Dumped {} unmapped legacy keys to {}", written, out);
                }
            } catch (Throwable t) {
                logger.warn("Failed to dump unmapped legacy keys", t);
            }
        } catch (Throwable t) {
            logger.error("Error in onServerStopping", t);
        }
    }
}
