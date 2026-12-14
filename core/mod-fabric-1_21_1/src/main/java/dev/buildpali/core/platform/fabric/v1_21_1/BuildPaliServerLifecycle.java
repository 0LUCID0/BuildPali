package dev.buildpali.core.platform.fabric.v1_21_1;

import dev.buildpali.core.logic.materials.UnmappedLegacyCollector;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.network.BuildPaliBridge;
import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionPersistenceService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockInfo;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Handles MinecraftServer lifecycle events and external WebSocket bridge.
 */
final class BuildPaliServerLifecycle {

    private static MinecraftServer serverInstance;
    private static BuildPaliBridge bridge;

    private BuildPaliServerLifecycle() {}

    static MinecraftServer getServer() {
        return serverInstance;
    }

    static boolean startBridge(String url, Logger logger) {
        if (serverInstance == null) return false;
        String bridgeUrl = (url != null && !url.isBlank()) ? url.trim() : "ws://localhost:3000";
        try {
            if (bridge != null) {
                try { bridge.disconnect(); } catch (Throwable ignored) {}
            }
            bridge = new BuildPaliBridge(serverInstance);
            bridge.connect(bridgeUrl, "Minecraft_BuildPali", "");
            logger.info("Bridge started: {}", bridgeUrl);
            return true;
        } catch (Throwable t) {
            logger.error("Failed to start bridge", t);
            return false;
        }
    }

    static void stopBridge(Logger logger) {
        if (bridge != null) {
            try { bridge.disconnect(); } catch (Throwable ignored) {}
            bridge = null;
            logger.info("Bridge stopped");
        }
    }

    static boolean isBridgeConnected() {
        return bridge != null && bridge.isConnected();
    }

    static String getBridgeUrl() {
        if (bridge == null) return null;
        String prop = System.getProperty("buildpali.bridgeUrl");
        return (prop != null && !prop.isBlank()) ? prop : "ws://localhost:3000";
    }

    static BuildPaliBridge getBridge() {
        return bridge;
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
                String bridgeProp = System.getProperty("buildpali.bridgeUrl");
                boolean bridgeEnabled = Boolean.getBoolean("buildpali.bridge.enabled") || (bridgeProp != null && !bridgeProp.isBlank());
                if (bridgeEnabled) {
                    bridge = new BuildPaliBridge(server);
                    String bridgeUrl = (bridgeProp != null && !bridgeProp.isBlank()) ? bridgeProp : "ws://localhost:3000";
                    bridge.connect(bridgeUrl, "Minecraft_BuildPali", "");
                }
            } catch (Throwable t) {
                logger.error("Failed to start BuildPaliBridge", t);
            }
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
        FabricBlockInfo.setServer(null);
        try {
            logger.debug("Server stopping - persistence hooks placeholder");
            if (bridge != null) {
                try {
                    bridge.disconnect();
                } catch (Throwable ignored) {}
                bridge = null;
            }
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
