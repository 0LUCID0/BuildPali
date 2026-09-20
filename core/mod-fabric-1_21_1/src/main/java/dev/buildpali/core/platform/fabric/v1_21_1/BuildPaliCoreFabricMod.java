package dev.buildpali.core.platform.fabric.v1_21_1;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.ui.ProgressDisplay;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.clipboard.transform.TransformRegistryBootstrap;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.materials.UnmappedLegacyCollector;
import dev.buildpali.core.logic.permission.PermissionMapper;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.StopResult;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ArgumentTypeRegistration;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.ModCommandRegister;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfigLoader;
import dev.buildpali.core.platform.fabric.v1_21_1.event.BrushEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.CompassEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.WandEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.network.BuildPaliBridge;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerHandshakePayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.network.WandActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.service.*;
import dev.buildpali.core.platform.fabric.v1_21_1.util.RaycastHelper;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.util.hit.BlockHitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import com.mojang.brigadier.Command;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.platform.fabric.v1_21_1.event.LongRangeClickHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.network.BlueprintInstallPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BlueprintInstall;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BuildRules;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Capabilities;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ServerEditorActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UnifiedHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockInfo;

/**
 * BuildPali Core Fabric Mod Initializer
 * 순수 모드 진입점 및 시스템 조율자로 경량화되었습니다.
 * 세부 도메인은 ServerSelectionCoordinator, ServerSculptHandler, ServerPreflightManager,
 * ServerClipboardHandler, BuildPaliExtensionLoader 등으로 위임됩니다.
 */
public class BuildPaliCoreFabricMod implements ModInitializer {

    public static final String MOD_ID = "buildpali-core";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private BuildPaliConfig config;
    private static BuildPaliConfig staticConfig;
    private HistoryServiceImpl historyService;
    private static ProgressDisplay progressDisplay = null;
    private static MinecraftServer serverInstance;
    private static BuildPaliBridge bridge;

    // Optimized clipboard manager with palette compression and disk swap
    private static ClipboardManager clipboardManager;
    // Brush manager for player brush bindings
    private static BrushManager brushManager;

    // ========== Public State & Delegation Accessors ==========

    public static Map<String, SelectionService> getPlayerSelections() {
        return ServerSelectionCoordinator.getPlayerSelections();
    }

    public static SelectionService getPlayerSelection(String playerId) {
        return ServerSelectionCoordinator.getPlayerSelection(playerId);
    }

    public static boolean setPlayerPos1(String playerId, BlockPos3i pos) {
        return ServerSelectionCoordinator.setPlayerPos1(playerId, pos);
    }

    public static boolean setPlayerPos2(String playerId, BlockPos3i pos) {
        return ServerSelectionCoordinator.setPlayerPos2(playerId, pos);
    }

    public static void sendSelectionInfoIfComplete(ServerPlayerEntity player) {
        ServerSelectionCoordinator.sendSelectionInfoIfComplete(player);
    }

    public static ProgressDisplay getProgressDisplay() {
        return progressDisplay;
    }

    @SuppressWarnings("unused")
    public static void setProgressDisplay(ProgressDisplay display) {
        progressDisplay = display;
    }

    public static MinecraftServer getServer() {
        return serverInstance;
    }

    public static BuildPaliConfig getConfig() {
        return staticConfig;
    }

    public static BrushManager getBrushManager() {
        return brushManager;
    }

    public static ClipboardManager getClipboardManager() {
        return clipboardManager;
    }

    // ========== Bridge Runtime Control ==========

    /** Start the external WebSocket bridge connection at runtime. */
    public static boolean startBridge(String url) {
        if (serverInstance == null) return false;
        String bridgeUrl = (url != null && !url.isBlank()) ? url.trim() : "ws://localhost:3000";
        try {
            if (bridge != null) {
                try { bridge.disconnect(); } catch (Throwable ignored) {}
            }
            bridge = new BuildPaliBridge(serverInstance);
            bridge.connect(bridgeUrl, "Minecraft_BuildPali", "");
            LOGGER.info("Bridge started: {}", bridgeUrl);
            return true;
        } catch (Throwable t) {
            LOGGER.error("Failed to start bridge: {}", t.getMessage());
            return false;
        }
    }

    /** Stop the external WebSocket bridge connection at runtime. */
    public static void stopBridge() {
        if (bridge != null) {
            try { bridge.disconnect(); } catch (Throwable ignored) {}
            bridge = null;
            LOGGER.info("Bridge stopped");
        }
    }

    /** Check if the bridge is currently connected. */
    public static boolean isBridgeConnected() {
        return bridge != null && bridge.isConnected();
    }

    /** Get the current bridge URL (null if bridge is not active). */
    public static String getBridgeUrl() {
        if (bridge == null) return null;
        String prop = System.getProperty("buildpali.bridgeUrl");
        return (prop != null && !prop.isBlank()) ? prop : "ws://localhost:3000";
    }

    public static CommandAliasRegistry getAliasRegistry() {
        return CommandRegistryState.getAliasRegistry();
    }

    public static void saveAliases() {
        CommandRegistryState.saveAliases();
    }

    public static void initCommandRegistry(Supplier<BuildPaliConfig> cfg, HistoryService history) {
        CommandRegistryState.init(cfg, history);
    }

    public static void initAliasStorage(Path serverConfigDir) {
        CommandRegistryState.initAliasStorage(serverConfigDir);
    }

    // ========== Clipboard Delegation ==========

    public static Clipboard getPlayerClipboard(String playerId) {
        return ServerClipboardHandler.getPlayerClipboard(playerId);
    }

    public static void setPlayerClipboard(String playerId, Clipboard clipboard) {
        ServerClipboardHandler.setPlayerClipboard(playerId, clipboard);
    }

    public static int copyToClipboard(ServerPlayerEntity player) {
        return ServerClipboardHandler.copyToClipboard(player);
    }

    public static int cutToClipboard(ServerPlayerEntity player) {
        return ServerClipboardHandler.cutToClipboard(player);
    }

    public static int pasteFromClipboard(ServerPlayerEntity player, BlockPos3i target) {
        return ServerClipboardHandler.pasteFromClipboard(player, target);
    }

    public static boolean rotateClipboard(ServerPlayerEntity player, int angle) {
        return ServerClipboardHandler.rotateClipboard(player, angle);
    }

    public static boolean flipClipboard(ServerPlayerEntity player, String axis) {
        return ServerClipboardHandler.flipClipboard(player, axis);
    }

    public static int getClipboardSize(String playerId) {
        return ServerClipboardHandler.getClipboardSize(playerId);
    }

    // ========== Preflight & Limit Delegation ==========

    public static boolean queuePreflightAction(ServerPlayerEntity player, String description, int blocks, Runnable action) {
        return ServerPreflightManager.queuePreflightAction(player, description, blocks, action);
    }

    public static boolean confirmPendingAction(ServerPlayerEntity player) {
        return ServerPreflightManager.confirmPendingAction(player);
    }

    // ========== Job Control Delegation ==========

    public static StopResult stopAllJobs(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.stopAllJobs() : new StopResult(0, 0);
    }

    public static StopResult stopCurrentJob(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.stopCurrentJob() : new StopResult(0, 0);
    }

    public static int resumeAllJobs(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.resumeAllJobs() : 0;
    }

    public static int resumeCurrentJob(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.resumeCurrentJob() : 0;
    }

    public static int pauseAllJobs(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.pauseAllJobs() : 0;
    }

    public static int pauseCurrentJob(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.pauseCurrentJob() : 0;
    }

    public static int cancelAllJobs(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.cancelAllJobs() : 0;
    }

    public static int cancelCurrentJob(String playerId) {
        var queue = PlayerWorkQueue.get(playerId);
        return queue != null ? queue.cancelCurrentJob() : 0;
    }

    public static PlayerWorkQueue getOrCreatePlayerWorkQueue(String playerId) {
        return PlayerWorkQueue.getOrCreate(playerId);
    }

    // ========== Command Utility Methods ==========

    public static String prepareCommand(ServerCommandSource source, String command) {
        try {
            var player = source.getPlayer();
            if (player != null) {
                String playerId = player.getUuidAsString();
                var macroService = MacroService.getInstance();
                if (macroService.isRecording(playerId)) {
                    macroService.recordCommand(playerId, command);
                }
                var argsService = ArgsService.getInstance();
                return argsService.resolveArgs(playerId, command);
            }
        } catch (Exception ignored) {}
        return command;
    }

    public static void recordCommand(ServerCommandSource source, String command) {
        try {
            var player = source.getPlayer();
            if (player != null) {
                String playerId = player.getUuidAsString();
                var macroService = MacroService.getInstance();
                if (macroService.isRecording(playerId)) {
                    macroService.recordCommand(playerId, command);
                }
            }
        } catch (Exception ignored) {}
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs) {
        final String command = prepareCommand(ctx.getSource(), commandArgs);
        // over the player's /bp util limit: held for /bp util confirm (it used to warn and run anyway)
        if (ServerPreflightManager.holdOverLimit(ctx.getSource(), command, () -> ShapeCommandExecutor.execute(ctx, command))) {
            return Command.SINGLE_SUCCESS;
        }
        return ShapeCommandExecutor.execute(ctx, command);
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs, Runnable onComplete) {
        commandArgs = prepareCommand(ctx.getSource(), commandArgs);
        return ShapeCommandExecutor.execute(ctx, commandArgs, null, onComplete);
    }

    // ========== Service Helper Delegates ==========

    public static void sendCompassMessage(ServerPlayerEntity player, String key, Object... args) {
        CompassService.sendCompassMessage(player, key, args);
    }

    public static void toggleCompassForPlayer(ServerPlayerEntity player) {
        CompassService.toggleCompassForPlayer(player);
    }

    public static boolean isCompassEnabled(UUID playerId) {
        return CompassService.isCompassEnabled(playerId);
    }

    public static MutableText msg(String key, Object... args) {
        return LocalizationService.msg(key, args);
    }

    public static String getLocalizedString(String key, Object... args) {
        return LocalizationService.getLocalizedString(key, args);
    }

    public static boolean hasPermission(ServerCommandSource source, String node, int fallbackLevel) {
        return PermissionService.hasPermission(source, node, fallbackLevel);
    }

    public static BlockPos3i getHPosTarget(ServerPlayerEntity player) {
        return RaycastHelper.getHPosTarget(player);
    }

    public static BlockHitResult raycastBlockOnly(ServerPlayerEntity player, double maxDistance, boolean includeFluids) {
        return RaycastHelper.raycastBlockOnly(player, maxDistance, includeFluids);
    }

    public static void performHPos1(ServerPlayerEntity player) {
        RaycastHelper.performHPos1(player);
    }

    public static void performHPos2(ServerPlayerEntity player) {
        RaycastHelper.performHPos2(player);
    }

    // ========== Mod Initializer Lifecycle ==========

    /**
     * Re-reads the config file (WorldEdit's /we reload): whatever reads {@link #getConfig()}
     * sees the new values from its next use.
     */
    public static BuildPaliConfig reloadConfig() {
        BuildPaliConfig fresh = new BuildPaliConfigLoader(FabricLoader.getInstance().getConfigDir()).load();
        staticConfig = fresh;
        return fresh;
    }

    @Override
    public void onInitialize() {
        LOGGER.info("================================");
        LOGGER.info("BuildPali Core Initializing");
        LOGGER.info("================================");

        BuildPaliConfigLoader configLoader = new BuildPaliConfigLoader(FabricLoader.getInstance().getConfigDir());
        this.config = configLoader.load();
        staticConfig = this.config;

        try {
            Path cfg = FabricLoader.getInstance().getConfigDir();
            Path lmDir = cfg.resolve("buildpali").resolve("legacy-mappings");
            Files.createDirectories(lmDir);
            System.setProperty("bp.legacy.mappings.dir", lmDir.toString());
            LOGGER.info("Legacy mapping directory set to: {}", lmDir);
        } catch (Throwable t) {
            LOGGER.debug("Could not initialize legacy mapping dir: {}", t.getMessage());
        }

        this.historyService = new HistoryServiceImpl(config.getHistoryMaxUndoCount()) {
            @Override
            public void record(String sourceId, ChangeSet changeSet) {
                super.record(sourceId, changeSet);
                // Ctrl+Z ("history undo" = auto) undoes whichever came last: a selection
                // change or a block edit. Only sculpt ever reported its edits, so after
                // any set/shape/brush/paste, Ctrl+Z undid the selection instead.
                UnifiedHistoryService.recordBlockEdit(sourceId);
            }
        };

        clipboardManager = new ClipboardManager(FabricLoader.getInstance().getConfigDir());
        clipboardManager.setMaxBlocks(config.getClipboardMaxBlocks());
        clipboardManager.setDiskThreshold(config.getClipboardDiskThreshold());

        brushManager = new BrushManager();

        ArgumentTypeRegistration.register();
        BuildRules.register();
        // blocks, tags, states and biomes for mask/pattern syntax (##wool, *oak_log, #solid, $plains)
        PlatformBlockInfo.install(
            new FabricBlockInfo());
        Capabilities.register();

        try {
            TransformRegistryBootstrap.init();
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize TransformRegistry: {}", t.getMessage());
        }

        registerCommands();
        registerEventHandlers();
        SelectionPersistenceService.registerPersistenceHooks();

        // 확장 모듈 로드 위임
        BuildPaliExtensionLoader.loadExtensions(this.historyService);

        // 네트워크 패킷 등록
        registerNetworking();
    }

    private void registerEventHandlers() {
        BrushEventHandler.register();
        LOGGER.info("Brush event handlers registered");

        WandEventHandler.register();
        try {
            CompassEventHandler.register();
            LOGGER.info("Compass event handlers registered");
        } catch (Throwable ignored) {}
        LOGGER.info("Wand event handlers registered");

        ToolEventHandler.register();
        LongRangeClickHandler.register();
        LOGGER.info("Tool event handlers registered");

        ServerLifecycleEvents.SERVER_STARTED.register(BuildPaliCoreFabricMod::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(BuildPaliCoreFabricMod::onServerStopping);
        DeferredLighting.register();
        dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPregenHandler.register();

        try {
            ServerTickEvents.END_SERVER_TICK.register(server -> {
                if (bridge != null) {
                    try {
                        bridge.sync();
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    private void registerNetworking() {
        try {
            // Visualizer Handshake: Configuration & Play Phase
            try {
                PayloadTypeRegistry.configurationC2S().register(
                    VisualizerHandshakePayload.ID,
                    VisualizerHandshakePayload.CODEC
                );
                ServerConfigurationNetworking.registerGlobalReceiver(
                    VisualizerHandshakePayload.ID,
                    (payload, context) -> LOGGER.info("Visualizer configuration handshake received (v{}, ts={}, flags={})",
                        payload.version(), payload.timestamp(), payload.flags())
                );
            } catch (Throwable t) {
                LOGGER.warn("Failed to register configuration phase handshake: {}", t.getMessage());
            }

            PayloadTypeRegistry.playC2S().register(
                VisualizerHandshakePayload.ID,
                VisualizerHandshakePayload.CODEC
            );
            ServerPlayNetworking.registerGlobalReceiver(
                VisualizerHandshakePayload.ID,
                (payload, context) -> {
                    var player = context.player();
                    if (player == null) return;
                    var srv = player.getServer();
                    if (srv == null) return;
                    srv.execute(() -> {
                        try {
                            VisualizerNetworkHandler.markPlayerAsMod(player.getUuid());
                            LOGGER.info("Visualizer handshake from {} (v{}, ts={}, flags={})",
                                player.getName().getString(), payload.version(), payload.timestamp(), payload.flags());
                        } catch (Exception e) {
                            LOGGER.warn("Error handling visualizer handshake: {}", e.getMessage());
                        }
                    });
                }
            );

            // S2C Payloads
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.GHOST_ID, SelectionCustomPayloads.GHOST_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SELECTION_ID, SelectionCustomPayloads.SELECTION_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.VERIFY_ID, SelectionCustomPayloads.VERIFY_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SCHEM_LIST_ID, SelectionCustomPayloads.SCHEM_LIST_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.HISTORY_LIST_ID, SelectionCustomPayloads.HISTORY_LIST_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.WORLD_RULES_ID, SelectionCustomPayloads.WORLD_RULES_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.JOBS_ID, SelectionCustomPayloads.JOBS_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.CLIP_HISTORY_ID, SelectionCustomPayloads.CLIP_HISTORY_CODEC);
            PayloadTypeRegistry.playS2C().register(dev.buildpali.core.platform.fabric.v1_21_1.network.NbtViewPayload.ID,
                dev.buildpali.core.platform.fabric.v1_21_1.network.NbtViewPayload.CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SCHEM_THUMB_ID, SelectionCustomPayloads.SCHEM_THUMB_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SELECTION_SHAPE_ID, SelectionCustomPayloads.SELECTION_SHAPE_CODEC);

            // C2S Sculpt Action -> ServerSculptHandler 위임
            PayloadTypeRegistry.playC2S().register(SculptActionPayload.ID, SculptActionPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(SculptActionPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null) return;
                var server = player.getServer();
                if (server == null) return;
                server.execute(() -> ServerSculptHandler.handleSculptAction(player, payload));
            });

            // C2S Editor Action (GUI interactive brush/shape/stroke) -> ServerEditorActionHandler 위임
            PayloadTypeRegistry.playC2S().register(
                EditorActionPayload.ID,
                EditorActionPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(
                EditorActionPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null) return;
                var server = player.getServer();
                if (server == null) return;
                server.execute(() ->
                    ServerEditorActionHandler.handle(player, payload));
            });

            // C2S NBT editor: read or merge a block entity's / entity's NBT; answered with nbt_view
            PayloadTypeRegistry.playC2S().register(
                dev.buildpali.core.platform.fabric.v1_21_1.network.NbtEditPayload.ID,
                dev.buildpali.core.platform.fabric.v1_21_1.network.NbtEditPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(
                dev.buildpali.core.platform.fabric.v1_21_1.network.NbtEditPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null || player.getServer() == null) return;
                player.getServer().execute(() ->
                    dev.buildpali.core.platform.fabric.v1_21_1.service.NbtEdit.handle(player, payload.target(), payload.snbt()));
            });

            // C2S Blueprint install (Axiom's Clipboard Installation): a share code from the OS clipboard
            PayloadTypeRegistry.playC2S().register(
                BlueprintInstallPayload.ID,
                BlueprintInstallPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(
                BlueprintInstallPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null || player.getServer() == null) return;
                player.getServer().execute(() ->
                    BlueprintInstall.install(player, payload.code()));
            });

            // C2S Wand Action -> ServerWandActionHandler 위임
            PayloadTypeRegistry.playC2S().register(WandActionPayload.ID, WandActionPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(WandActionPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null) return;
                var srv = player.getServer();
                if (srv == null) return;
                String action = payload.action();
                srv.execute(() -> ServerWandActionHandler.handleWandAction(player, action));
            });
        } catch (Throwable t) {
            LOGGER.warn("Visualizer networking registration failed: {}", t.getMessage());
        }
    }

    private static void onServerStarted(MinecraftServer server) {
        try {
            serverInstance = server;
            FabricBlockInfo.setServer(server);   // $biome masks
            LOGGER.debug("Server started - persistence hooks placeholder");
            try {
                String bridgeProp = System.getProperty("buildpali.bridgeUrl");
                boolean bridgeEnabled = Boolean.getBoolean("buildpali.bridge.enabled") || (bridgeProp != null && !bridgeProp.isBlank());
                if (bridgeEnabled) {
                    bridge = new BuildPaliBridge(server);
                    String bridgeUrl = (bridgeProp != null && !bridgeProp.isBlank()) ? bridgeProp : "ws://localhost:3000";
                    bridge.connect(bridgeUrl, "Minecraft_BuildPali", "");
                }
            } catch (Throwable t) {
                LOGGER.error("Failed to start BuildPaliBridge: {}", t.getMessage());
            }
            try {
                SelectionPersistenceService.onServerStarted(server);
            } catch (Throwable t) {
                LOGGER.error("Failed SelectionPersistenceService onServerStarted: {}", t.getMessage());
            }
        } catch (Throwable t) {
            LOGGER.error("Error in onServerStarted: {}", t.getMessage());
        }
    }

    private static void onServerStopping(MinecraftServer server) {
        FabricBlockInfo.setServer(null);
        try {
            LOGGER.debug("Server stopping - persistence hooks placeholder");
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
                LOGGER.error("Failed SelectionPersistenceService onServerStopping: {}", t.getMessage());
            }
            try {
                String dir = System.getProperty("bp.legacy.mappings.dir");
                if (dir != null && !dir.isBlank()) {
                    Path p = Paths.get(dir).getParent();
                    if (p == null) p = Paths.get(dir);
                    Path out = p.resolve("unmapped-legacy-" + System.currentTimeMillis() + ".txt");
                    int written = UnmappedLegacyCollector.dumpToFile(out);
                    if (written > 0) LOGGER.info("Dumped {} unmapped legacy keys to {}", written, out);
                }
            } catch (Throwable t) {
                LOGGER.warn("Failed to dump unmapped legacy keys: {}", t.getMessage());
            }
        } catch (Throwable t) {
            LOGGER.error("Error in onServerStopping: {}", t.getMessage());
        }
    }

    private void registerCommands() {
        CommandRegistryState.init(() -> this.config, this.historyService);

        Path configDir = FabricLoader.getInstance().getConfigDir();
        CommandRegistryState.initAliasStorage(configDir);

        Path schematicsDir = configDir.resolve("buildpali").resolve("schematics");
        SchematicManagerState.initSchematicManager(schematicsDir);

        try {
            PermissionMapper.loadFrom(configDir);
        } catch (Throwable ignored) {}

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> ModCommandRegister.register(dispatcher));
    }
}
