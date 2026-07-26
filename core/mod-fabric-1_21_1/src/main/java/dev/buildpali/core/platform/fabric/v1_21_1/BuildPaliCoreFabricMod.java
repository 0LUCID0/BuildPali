package dev.buildpali.core.platform.fabric.v1_21_1;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.clipboard.transform.TransformRegistryBootstrap;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.logic.edit.CoreEditModule;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.SimpleBatchOperation;
import dev.buildpali.core.logic.edit.operation.SimpleBatchOperation.Builder;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.materials.UnmappedLegacyCollector;
import dev.buildpali.core.logic.permission.PermissionMapper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.StopResult;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ArgumentTypeRegistration;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.BrushEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.CompassEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.WandEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.network.BuildPaliBridge;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionPackets.RegionType;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerHandshakePayload;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ArgsService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.LocalizationService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.MacroService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionPersistenceService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.PersistedSelection;
import dev.buildpali.core.platform.fabric.v1_21_1.util.RaycastHelper;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;



import java.util.Map;
import java.util.Objects;

import java.util.concurrent.ConcurrentHashMap;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;


import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.ModCommandRegister;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.ui.ProgressDisplay;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import com.mojang.authlib.GameProfile;

import net.minecraft.server.network.ServerPlayerEntity;

import net.minecraft.text.Text;
import net.minecraft.text.MutableText;
import net.minecraft.server.command.ServerCommandSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfigLoader;



import net.minecraft.util.math.BlockPos;
import dev.buildpali.core.platform.fabric.v1_21_1.network.WandActionPayload;
import java.util.UUID;

import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.BlockHitResult;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.MeshDeformEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.UtilCommands;

/**
 * BuildPali Core Fabric Mod Initializer
 */
public class BuildPaliCoreFabricMod implements ModInitializer {

    public static final String MOD_ID = "buildpali-core";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final Map<String, SelectionService> playerSelections = new ConcurrentHashMap<>();

    public static Map<String, SelectionService> getPlayerSelections() {
        return playerSelections;
    }

    private BuildPaliConfig config;
    // Static reference to config for static helper methods
    private static BuildPaliConfig staticConfig;
    private HistoryServiceImpl historyService;
    private static ProgressDisplay progressDisplay = null;
    private static MinecraftServer serverInstance;
    private static BuildPaliBridge bridge;

    // Optimized clipboard manager with palette compression and disk swap
    private static ClipboardManager clipboardManager;

    // Brush manager for player brush bindings
    private static BrushManager brushManager;

    /**
     * Gets the progress display for multi-job progress sidebar.
     */
    public static ProgressDisplay getProgressDisplay() {
        return progressDisplay;
    }

    /**
     * Set the platform-specific ProgressDisplay implementation (called by platform init code).
     */
    @SuppressWarnings("unused")
    public static void setProgressDisplay(ProgressDisplay display) {
        progressDisplay = display;
    }

    /**
     * Returns the server instance (set during SERVER_STARTING), or null if not available.
     */
    public static MinecraftServer getServer() {
        return serverInstance;
    }

    /**
     * Static accessor for loaded configuration (may be null during early init).
     */
    public static BuildPaliConfig getConfig() {
        return staticConfig;
    }

    /**
     * Gets the selection service for a player
     */
    public static SelectionService getPlayerSelection(String playerId) {
        return playerSelections.computeIfAbsent(playerId, k -> {
            SelectionService s = new SelectionService();
            // Register listener to notify visualizer-capable clients when selection changes
            s.addChangeListener(sel -> {
                try {
                    if (!sel.isComplete()) return;
                    BlockPos3i b1 = sel.getPos1();
                    BlockPos3i b2 = sel.getPos2();
                    if (b1 == null || b2 == null) return;
                    BlockPos p1 = new BlockPos(b1.getX(), b1.getY(), b1.getZ());
                    BlockPos p2 = new BlockPos(b2.getX(), b2.getY(), b2.getZ());
                    // Default to CUBOID region type for now
                    RegionType type =
                        RegionType.CUBOID;
                    VisualizerNetworkHandler.sendSelectionToPlayer(k, p1, p2, type);
                } catch (Throwable ignored) {}
            });
            return s;
        });
    }

    /**
     * Sets the player's pos1. Returns true if changed.
     * Also triggers a S2C visualizer packet so the client can render the selection box.
     */
    public static boolean setPlayerPos1(String playerId, BlockPos3i pos) {
        SelectionService s = getPlayerSelection(playerId);
        if (s == null) return false;
        BlockPos3i cur = s.getPos1();
        if (cur != null && cur.equals(pos)) return false;
        s.setPos1(pos);
        sendSelectionPacketIfReady(playerId, s);
        return true;
    }

    /**
     * Sets the player's pos2. Returns true if changed.
     * Also triggers a S2C visualizer packet so the client can render the selection box.
     */
    public static boolean setPlayerPos2(String playerId, BlockPos3i pos) {
        SelectionService s = getPlayerSelection(playerId);
        if (s == null) return false;
        BlockPos3i cur = s.getPos2();
        if (cur != null && cur.equals(pos)) return false;
        s.setPos2(pos);
        sendSelectionPacketIfReady(playerId, s);
        return true;
    }

    /**
     * Sends a selection visualizer packet to the player if both positions are set.
     * Marks the player as a mod user automatically.
     */
    private static void sendSelectionPacketIfReady(String playerId, SelectionService sel) {
        try {
            if (sel == null || !sel.isComplete()) return;
            BlockPos3i p1 = sel.getPos1();
            BlockPos3i p2 = sel.getPos2();
            if (p1 == null || p2 == null) return;

            // Auto-mark player as mod user so packets are sent
            try {
                VisualizerNetworkHandler
                    .markPlayerAsMod(UUID.fromString(playerId));
            } catch (Exception ignored) {}

            BlockPos bp1 = new BlockPos(p1.getX(), p1.getY(), p1.getZ());
            BlockPos bp2 = new BlockPos(p2.getX(), p2.getY(), p2.getZ());
            VisualizerNetworkHandler
                .sendSelectionToPlayer(playerId, bp1, bp2,
                    RegionType.CUBOID);
        } catch (Exception ignored) {
            // Network may not be ready — silently skip
        }
    }

    /**
     * Gets the brush manager for brush bindings
     */
    public static BrushManager getBrushManager() {
        return brushManager;
    }

    /**
     * Gets the clipboard manager for clipboard operations
     */
    public static ClipboardManager getClipboardManager() {
        return clipboardManager;
    }


    /**
     * Gets the alias registry for alias management
     */
    public static CommandAliasRegistry getAliasRegistry() {
        return CommandRegistryState.getAliasRegistry();
    }

    /**
     * Saves aliases to disk
     */
    public static void saveAliases() {
        CommandRegistryState.saveAliases();
    }

    /**
     * Initialize the command registry
     */
    public static void initCommandRegistry(Supplier<BuildPaliConfig> cfg, HistoryService history) {
        CommandRegistryState.init(cfg, history);
    }

    /**
     * Initialize alias storage
     */
    public static void initAliasStorage(Path serverConfigDir) {
        CommandRegistryState.initAliasStorage(serverConfigDir);
    }

    /**
     * 매크로 녹화 및 $변수 치환 유틸리티
     * 모든 명령어 실행 전에 호출하면 녹화됩니다.
     */
    public static String prepareCommand(ServerCommandSource source, String command) {
        try {
            var player = source.getPlayer();
            if (player != null) {
                String playerId = player.getUuidAsString();

                // 매크로 녹화
                var macroService = MacroService.getInstance();
                if (macroService.isRecording(playerId)) {
                    macroService.recordCommand(playerId, command);
                }

                // $변수 치환
                var argsService = ArgsService.getInstance();
                return argsService.resolveArgs(playerId, command);
            }
        } catch (Exception ignored) {}
        return command;
    }

    /**
     * 명령어 녹화만 (치환 없이)
     */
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

    /**
     * Execute a shape command (delegates to ShapeCommandExecutor)
     */
    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs) {
        // 매크로 녹화 및 $변수 치환
        commandArgs = prepareCommand(ctx.getSource(), commandArgs);
        // Limit 경고 체크 (선택 영역 크기가 제한을 초과하면 경고)
        checkAndWarnLimit(ctx.getSource());
        return ShapeCommandExecutor.execute(ctx, commandArgs);
    }

    /**
     * Execute a shape command with completion callback
     * @param onComplete callback to invoke when command execution completes (success or failure)
     */
    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs, Runnable onComplete) {
        // 매크로 녹화 및 $변수 치환
        commandArgs = prepareCommand(ctx.getSource(), commandArgs);
        return ShapeCommandExecutor.execute(ctx, commandArgs, null, onComplete);
    }

    // ========== Job Control Methods ==========

    // ─────────────────────────────────────────────────────────────────────────
    //  Sculpt Action handler — receives SculptActionPayload (C2S) and directly
    //  applies the mesh-deform logic WITHOUT going through the command parser.
    //  This is the authoritative server-side handler for sculpt/mesh-deform.
    // ─────────────────────────────────────────────────────────────────────────

    /** Per-player sculpt rate limiter (ms timestamp of last handled packet). */
    private static final Map<UUID, Long> SCULPT_LAST_MS =
        new ConcurrentHashMap<>();
    /** Minimum ms between sculpt packets per player (server-side rate limiting). */
    private static final long SCULPT_MIN_INTERVAL_MS = 100L; // 100ms = 2 ticks

    /**
     * Handles a {@link dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload}
     * received from the client.
     *
     * <p><strong>Server responsibility</strong>: validate the request,
     * rate-limit, resolve block registry, run the deformation engine,
     * apply changes to the world.</p>
     */
    private static void handleSculptAction(
            ServerPlayerEntity player,
            SculptActionPayload payload) {
        try {
            // ── 1. Server-side rate limit ─────────────────────────────────────
            long now = System.currentTimeMillis();
            Long last = SCULPT_LAST_MS.put(player.getUuid(), now);
            if (last != null && (now - last) < SCULPT_MIN_INTERVAL_MS) return;

            // ── 2. Permission check ───────────────────────────────────────────
            if (!hasPermission(player.getCommandSource(), "buildpali.sculpt", 2)) return;

            // ── 3. Parse & validate params ────────────────────────────────────
            int radius = Math.clamp(payload.radius(), 1, 64);
            double strength = Math.clamp(payload.strength(), 0.1, 50.0);

            MeshDeformEngine.Op op;
            try {
                op = MeshDeformEngine.Op
                    .valueOf(payload.op().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                op = MeshDeformEngine.Op.RAISE;
            }

            MeshDeformEngine.Falloff falloff;
            try {
                falloff = MeshDeformEngine.Falloff
                    .valueOf(payload.falloff().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                falloff = MeshDeformEngine.Falloff.COSINE;
            }

            String material = (payload.material() == null || payload.material().isBlank())
                ? "minecraft:grass_block" : payload.material();

            ServerWorld world = player.getServerWorld();
            BlockPos centre = payload.center();
            BlockPos3i centerBp =
                new BlockPos3i(centre.getX(), centre.getY(), centre.getZ());

            // ── 4. Surface finder ─────────────────────────────────────────────
            BiFunction<Integer, Integer, Integer> surfaceFinder = (bx, bz) -> {
                for (int y = world.getTopY() - 1; y >= world.getBottomY(); y--) {
                    if (!world.getBlockState(new BlockPos(bx, y, bz)).isAir())
                        return y;
                }
                return -1;
            };

            // ── 5. World accessor ─────────────────────────────────────────────
            BiFunction<BlockPos3i, String, String> accessor =
                (pos, ignored) -> Registries.BLOCK
                    .getId(world.getBlockState(new BlockPos(
                        pos.getX(), pos.getY(), pos.getZ())).getBlock()).toString();

            // ── 6. Compute deformation ────────────────────────────────────────
            List<MeshDeformEngine.BlockChange> changes =
                MeshDeformEngine.compute(
                    surfaceFinder, accessor, centerBp,
                    radius, strength, op, falloff, material, centre.getY());

            // ── 7. Apply changes (fast mode aware) ───────────────────────────
            boolean fastMode = UtilCommands
                .isFastMode(player.getUuidAsString());
            int flags = fastMode
                ? (net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE)
                : net.minecraft.block.Block.NOTIFY_ALL;

            for (MeshDeformEngine.BlockChange c : changes) {
                BlockPos3i p = c.pos();
                BlockPos mcPos =
                    new BlockPos(p.getX(), p.getY(), p.getZ());
                if (!world.isInBuildLimit(mcPos)) continue;
                try {
                    String id = c.blockId().contains(":") ? c.blockId() : "minecraft:" + c.blockId();
                    net.minecraft.block.Block block = Registries.BLOCK
                        .getOrEmpty(Identifier.of(id)).orElse(null);
                    if (block != null) world.setBlockState(mcPos, block.getDefaultState(), flags);
                } catch (Exception ignored) {}
            }

        } catch (Exception e) {
            LOGGER.warn("handleSculptAction error for {}: {}", player.getName().getString(), e.getMessage());
        }
    }

    /**
     * Checks the player's block limit against the current selection volume.
     * If the limit would be exceeded, sends a warning message.
     * (Does NOT block the operation — limit is advisory.)
     */
    private static void checkAndWarnLimit(ServerCommandSource source) {        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player == null) return;
            String id = player.getUuidAsString();
            int limit = UtilCommands.getPlayerLimit(id);
            if (limit < 0) return; // unlimited

            SelectionService sel = getPlayerSelection(id);
            if (sel == null || !sel.isComplete()) return;
            // Compute volume inline (SelectionService has getMin/getMax)
            BlockPos3i min = sel.getMin();
            BlockPos3i max = sel.getMax();
            if (min == null || max == null) return;
            long vol = (long)(Math.abs(max.getX()-min.getX())+1)
                     * (Math.abs(max.getY()-min.getY())+1)
                     * (Math.abs(max.getZ()-min.getZ())+1);
            if (vol > limit) {
                final long v = vol; final int l = limit;
                player.sendMessage(Text.literal(
                    "§e⚠ [BuildPali] §r선택 영역 §b" + v + "§r 블록 > 제한 §b" + l
                    + "§r 블록. §7/bp util limit unlimited§r 으로 해제 가능."), false);
            }
        } catch (Exception ignored) {}
    }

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

    private static BatchQueue serverBatchQueue = null;

    // Create or get BatchQueue (lazy)
    private static BatchQueue getOrCreateBatchQueue() {
        if (serverBatchQueue != null) return serverBatchQueue;
        try {
            MinecraftServer srv = getServer();
            if (srv == null) return null;
            // Create FabricWorldAccess for the overworld
            ServerWorld sw = srv.getOverworld();
            WorldAccess wa = new FabricWorldAccess(sw);
            Scheduler sched = new FabricScheduler(srv);
            serverBatchQueue = CoreEditModule.getInstance().createBatchQueue(sched, wa);
            // Configure queue from config
            try {
                BuildPaliConfig cfg = getConfig();
                if (cfg != null) {
                    if (serverBatchQueue instanceof BatchQueueImpl) {
                        ((BatchQueueImpl)serverBatchQueue).setMsBudgetPerTick(cfg.getTickTimeBudgetMs());
                    }
                }
            } catch (Throwable ignored) {}
            return serverBatchQueue;
        } catch (Throwable t) { return null; }
    }

    @Override
    public void onInitialize() {
        LOGGER.info("================================");
        LOGGER.info("BuildPali Core Initializing");
        LOGGER.info("================================");

        BuildPaliConfigLoader configLoader = new BuildPaliConfigLoader(FabricLoader.getInstance().getConfigDir());
        this.config = configLoader.load();
        // expose static config for static callers
        staticConfig = this.config;
        // Ensure legacy mapping dir system property points to config/buildpali/legacy-mappings
        try {
            Path cfg = FabricLoader.getInstance().getConfigDir();
            Path lmDir = cfg.resolve("buildpali").resolve("legacy-mappings");
            Files.createDirectories(lmDir);
            System.setProperty("bp.legacy.mappings.dir", lmDir.toString());
            LOGGER.info("Legacy mapping directory set to: " + lmDir.toString());
        } catch (Throwable t) {
            LOGGER.debug("Could not initialize legacy mapping dir: {}", t.getMessage());
        }

        this.historyService = new HistoryServiceImpl(config.getHistoryMaxUndoCount());

        // Initialize optimized clipboard manager
        clipboardManager = new ClipboardManager(
            FabricLoader.getInstance().getConfigDir());
        clipboardManager.setMaxBlocks(config.getClipboardMaxBlocks());
        clipboardManager.setDiskThreshold(config.getClipboardDiskThreshold());

        // Initialize brush manager
        brushManager = new BrushManager();

        // Register custom argument types so they sync to client
        ArgumentTypeRegistration.register();

        // Initialize Transform registry (logic module) so platform commands can list/apply them
        try {
            TransformRegistryBootstrap.init();
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize TransformRegistry: " + t.getMessage());
        }

        registerCommands();
        registerWandHandlers();
        registerToolHandlers();
        registerBrushHandlers();
        SelectionPersistenceService.registerPersistenceHooks();

        // Load extension modules (3dio, terrain, ai, etc.)
        loadExtensions();

        // Register server-side receiver for visualizer handshake using CustomPayload API (both configuration and play phases)
        try {
            // Register in Configuration Phase (C2S)
            try {
                PayloadTypeRegistry.configurationC2S().register(
                    VisualizerHandshakePayload.ID,
                    VisualizerHandshakePayload.CODEC
                );
                ServerConfigurationNetworking.registerGlobalReceiver(
                    VisualizerHandshakePayload.ID,
                    (payload, context) -> {
                        int ver = payload.version();
                        long ts = payload.timestamp();
                        short flags = payload.flags();
                        LOGGER.info("Visualizer configuration handshake received (v{}, ts={}, flags={})", ver, ts, flags);
                    }
                );
            } catch (Throwable t) {
                LOGGER.warn("Failed to register configuration phase handshake: {}", t.getMessage());
            }

            // Register in Play Phase (C2S)
            PayloadTypeRegistry.playC2S().register(
                VisualizerHandshakePayload.ID,
                VisualizerHandshakePayload.CODEC
            );

            // Register receiver using the payload id
            ServerPlayNetworking.registerGlobalReceiver(
                VisualizerHandshakePayload.ID,
                (payload, context) -> {
                    var player = context.player();
                    if (player == null) return;
                    var srv = player.getServer();
                    if (srv == null) return;
                    int ver = payload.version();
                    long ts = payload.timestamp();
                    short flags = payload.flags();
                    srv.execute(() -> {
                        try {
                            VisualizerNetworkHandler.markPlayerAsMod(player.getUuid());
                            LOGGER.info("Visualizer handshake from {} (v{}, ts={}, flags={})",
                                player.getName().getString(), ver, ts, flags);
                        } catch (Exception e) {
                            LOGGER.warn("Error handling visualizer handshake: " + e.getMessage());
                        }
                    });
                }
            );

            // Register Ghost Block (clipboard preview) S2C payload
            PayloadTypeRegistry.playS2C().register(
                SelectionCustomPayloads.GHOST_ID,
                SelectionCustomPayloads.GHOST_CODEC
            );

            // Register Selection Visualizer S2C payload (selection box rendering on client)
            PayloadTypeRegistry.playS2C().register(
                SelectionCustomPayloads.SELECTION_ID,
                SelectionCustomPayloads.SELECTION_CODEC
            );

            // Register Schematic Verification S2C payload
            PayloadTypeRegistry.playS2C().register(
                SelectionCustomPayloads.VERIFY_ID,
                SelectionCustomPayloads.VERIFY_CODEC
            );

            // ── Sculpt Action (C2S) ─────────────────────────────────────────────
            // Client sends compact sculpt/deform packets instead of command strings.
            // Server handles them directly — no command parser overhead.
            PayloadTypeRegistry.playC2S().register(
                SculptActionPayload.ID,
                SculptActionPayload.CODEC
            );
            ServerPlayNetworking.registerGlobalReceiver(
                SculptActionPayload.ID,
                (payload, context) -> {
                    var player = context.player();
                    var server = player.getServer();
                    if (server == null) return;
                    server.execute(() -> handleSculptAction(player, payload));
                }
            );

            // Register receiver for wand actions (compass toggle / super pickaxe)
            PayloadTypeRegistry.playC2S().register(
                WandActionPayload.ID,                WandActionPayload.CODEC
            );
            ServerPlayNetworking.registerGlobalReceiver(WandActionPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null) return;
                var srv = player.getServer();
                if (srv == null) return;
                String action = payload.action();
                srv.execute(() -> {
                    try {
                        handleWandAction(player, action);
                    } catch (Throwable t) {
                        LOGGER.warn("Error handling wand action: {}", t.getMessage());
                    }
                });
            });
        } catch (Throwable t) {
            LOGGER.warn("Visualizer networking registration failed: " + t.getMessage());
        }

        // Initialize small player state maps
        // compassEnabled tracks whether a player has compass mode enabled
        // superPickaxeActive tracks whether the super pickaxe (vein miner) is active
        try {
            Class<?> coreServicesClass = Class.forName("dev.buildpali.core.logic.extension.CoreServicesImpl");
            Object coreServices = coreServicesClass.getDeclaredConstructor().newInstance();
            // set providers via reflection if methods exist
            try {
                Method mHist = coreServicesClass.getMethod("setHistoryProvider", Supplier.class);
                mHist.invoke(coreServices, (Supplier<?>) () -> this.historyService);
            } catch (Throwable ignored) {}
            try {
                Method mClip = coreServicesClass.getMethod("setClipboardProvider", Function.class);
                mClip.invoke(coreServices, (Function<String, Object>) (playerId) -> null);
            } catch (Throwable ignored) {}
            try {
                Method mSel = coreServicesClass.getMethod("setSelectionProvider", Function.class);
                mSel.invoke(coreServices, (Function<String, Object>) (playerId) -> null);
            } catch (Throwable ignored) {}

            try {
                Class<?> extLoaderClass = Class.forName("dev.buildpali.core.logic.extension.ExtensionLoader");
                Method getInstance = extLoaderClass.getMethod("getInstance");
                Object loader = getInstance.invoke(null);
                Method loadExt = extLoaderClass.getMethod("loadExtensions", coreServicesClass.getInterfaces()[0]);
                // Fallback: call loadExtensions(Object) if signature differs
                int count = 0;
                try {
                    Object res = loadExt.invoke(loader, coreServices);
                    if (res instanceof Integer) count = (Integer) res;
                } catch (Throwable nsme) {
                    // ignore reflection/invocation failures
                }
                if (count > 0) {
                    LOGGER.info("Loaded {} extension(s):", count);
                    try {
                        Method getLoaded = extLoaderClass.getMethod("getLoadedExtensions");
                        Object list = getLoaded.invoke(loader);
                        Collection<?> coll = null;
                        if (list instanceof Collection) coll = (Collection<?>) list;
                        if (coll != null) {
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
            LOGGER.warn("Failed to load extensions reflectively: {}", t.getMessage());
        }
    }

    /**
     * 확장 모듈 로드
     */
    private void loadExtensions() {
        // Load extensions using reflection so core.logic classes are optional at compile time
        try {
            Class<?> coreServicesClass = Class.forName("dev.buildpali.core.logic.extension.CoreServicesImpl");
            Object coreServices = coreServicesClass.getDeclaredConstructor().newInstance();
            // set providers via reflection if methods exist
            try {
                Method mHist = coreServicesClass.getMethod("setHistoryProvider", Supplier.class);
                mHist.invoke(coreServices, (Supplier<?>) () -> this.historyService);
            } catch (Throwable ignored) {}
            try {
                Method mClip = coreServicesClass.getMethod("setClipboardProvider", Function.class);
                mClip.invoke(coreServices, (Function<String, Object>) (playerId) -> null);
            } catch (Throwable ignored) {}
            try {
                Method mSel = coreServicesClass.getMethod("setSelectionProvider", Function.class);
                mSel.invoke(coreServices, (Function<String, Object>) (playerId) -> null);
            } catch (Throwable ignored) {}

            try {
                Class<?> extLoaderClass = Class.forName("dev.buildpali.core.logic.extension.ExtensionLoader");
                Method getInstance = extLoaderClass.getMethod("getInstance");
                Object loader = getInstance.invoke(null);
                Method loadExt = extLoaderClass.getMethod("loadExtensions", coreServicesClass.getInterfaces()[0]);
                // Fallback: call loadExtensions(Object) if signature differs
                int count = 0;
                try {
                    Object res = loadExt.invoke(loader, coreServices);
                    if (res instanceof Integer) count = (Integer) res;
                } catch (Throwable nsme) {
                    // ignore reflection/invocation failures
                }
                if (count > 0) {
                    LOGGER.info("Loaded {} extension(s):", count);
                    try {
                        Method getLoaded = extLoaderClass.getMethod("getLoadedExtensions");
                        Object list = getLoaded.invoke(loader);
                        Collection<?> coll = null;
                        if (list instanceof Collection) coll = (Collection<?>) list;
                        if (coll != null) {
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
            LOGGER.warn("Failed to load extensions reflectively: {}", t.getMessage());
        }
    }

    /**
     * Register brush event handlers
     */
    private void registerBrushHandlers() {
        BrushEventHandler.register();
        LOGGER.info("Brush event handlers registered");
    }

    /**
     * Register wand (selection) event handlers
     */
    private void registerWandHandlers() {
        WandEventHandler.register();
        // Compass interactions map to navigation commands (jumpto/thru)
        try {
            CompassEventHandler.register();
            LOGGER.info("Compass event handlers registered");
        } catch (Throwable ignored) {}
        LOGGER.info("Wand event handlers registered");
    }

    /**
     * Register tool event handlers (tree, deltree, info, cycler, etc.)
     */
    private void registerToolHandlers() {
        ToolEventHandler.register();
        LOGGER.info("Tool event handlers registered");
    }

    /**
     * Register persistence hooks for selections and other data
     */
    private void registerPersistenceHooks() {
        ServerLifecycleEvents.SERVER_STARTED.register(BuildPaliCoreFabricMod::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(BuildPaliCoreFabricMod::onServerStopping);

        // Hook into server tick to run the WebSocket bridge sync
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

    private static void onServerStarted(MinecraftServer server) {
        try {
            serverInstance = server;
            LOGGER.debug("Server started - persistence hooks placeholder");
            try {
                bridge = new BuildPaliBridge(server);
                String bridgeUrl = System.getProperty("buildpali.bridgeUrl", "ws://localhost:3000");
                bridge.connect(bridgeUrl, "Minecraft_BuildPali", "");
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
            // Dump collected unmapped legacy keys for operator review
            try {
                String dir = System.getProperty("bp.legacy.mappings.dir");
                if (dir != null && !dir.isBlank()) {
                    Path p = Paths.get(dir).getParent(); // config/buildpali
                    if (p == null) p = Paths.get(dir);
                    Path out = p.resolve("unmapped-legacy-" + System.currentTimeMillis() + ".txt");
                    int written = UnmappedLegacyCollector.dumpToFile(out);
                    if (written > 0) LOGGER.info("Dumped " + written + " unmapped legacy keys to " + out.toString());
                }
            } catch (Throwable t) {
                LOGGER.warn("Failed to dump unmapped legacy keys: {}", t.getMessage());
            }
        } catch (Throwable t) {
            LOGGER.error("Error in onServerStopping: {}", t.getMessage());
        }
    }

    /**
     * 모든 명령어 등록
     */
    private void registerCommands() {
        CommandRegistryState.init(() -> this.config, this.historyService);

        // Initialize alias storage with config directory
        Path configDir = FabricLoader.getInstance().getConfigDir();
        CommandRegistryState.initAliasStorage(configDir);

        // Initialize schematic manager
        Path schematicsDir = configDir.resolve("buildpali").resolve("schematics");
        SchematicManagerState.initSchematicManager(schematicsDir);

        // Initialize permission mapping CSV
        try { PermissionMapper.loadFrom(configDir); } catch (Throwable ignored) {}

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            ModCommandRegister.register(dispatcher);
        });
    }

    // Delegate compass mode methods
    public static void sendCompassMessage(ServerPlayerEntity player, String key, Object... args) {
        CompassService.sendCompassMessage(player, key, args);
    }

    public static void toggleCompassForPlayer(ServerPlayerEntity player) {
        CompassService.toggleCompassForPlayer(player);
    }

    public static boolean isCompassEnabled(UUID playerId) {
        return CompassService.isCompassEnabled(playerId);
    }

    // Delegate message methods
    public static MutableText msg(String key, Object... args) {
        return LocalizationService.msg(key, args);
    }

    public static String getLocalizedString(String key, Object... args) {
        return LocalizationService.getLocalizedString(key, args);
    }

    // Delegate permissions
    public static boolean hasPermission(ServerCommandSource source, String node, int fallbackLevel) {
        return PermissionService.hasPermission(source, node, fallbackLevel);
    }

    // Delegate raycasting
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

    // Simple clipboard storage per-player (in-memory)
    private static final Map<String, Clipboard> playerClipboards = new ConcurrentHashMap<>();
    public static Clipboard getPlayerClipboard(String playerId) { return playerClipboards.get(playerId); }
    public static void setPlayerClipboard(String playerId, Clipboard clipboard) { if (clipboard == null) playerClipboards.remove(playerId); else playerClipboards.put(playerId, clipboard); }


    // send selection info
    public static void sendSelectionInfoIfComplete(ServerPlayerEntity player) {
        if (player == null) return;
        try {
            String playerId = player.getUuidAsString();
            SelectionService s = getPlayerSelection(playerId);
            if (s == null || !s.isComplete()) return;
            BlockPos3i p1 = s.getPos1();
            BlockPos3i p2 = s.getPos2();
            if (p1 == null || p2 == null) return;
            int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
            int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
            int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
            long blocks = (long) sizeX * sizeY * sizeZ;
            player.sendMessage(msg("msg.sel.info",
                "x1", String.valueOf(p1.getX()), "y1", String.valueOf(p1.getY()), "z1", String.valueOf(p1.getZ()),
                "x2", String.valueOf(p2.getX()), "y2", String.valueOf(p2.getY()), "z2", String.valueOf(p2.getZ()),
                "sizeX", String.valueOf(sizeX), "sizeY", String.valueOf(sizeY), "sizeZ", String.valueOf(sizeZ),
                "blocks", String.valueOf(blocks)), false);

        } catch (Throwable ignored) {}
    }

    // Remaining helpers (rotate/flip clipboard placeholders)
    public static int copyToClipboard(ServerPlayerEntity player) { if (player == null) return 0; Clipboard cb = getPlayerClipboard(player.getUuidAsString()); return cb == null ? 0 : cb.getBlockCount(); }
    public static int cutToClipboard(ServerPlayerEntity player) { return copyToClipboard(player); }
    public static int pasteFromClipboard(ServerPlayerEntity player, BlockPos3i target) { if (player == null) return 0; Clipboard cb = getPlayerClipboard(player.getUuidAsString()); if (cb == null) return 0; // preflight: check clipboard size vs config maxSelectionVolume
        try {
            int blocks = cb.getBlockCount();
            BuildPaliConfig cfg = getConfig();
            int maxSel = cfg != null ? cfg.getMaxSelectionVolume() : 200_000;
            Runnable doPaste = () -> {
                try { LOGGER.info("Executing paste of " + blocks + " blocks for " + player.getUuidAsString()); } catch (Throwable ignored) {}
            };
            if (blocks > maxSel) {
                boolean queued = queuePreflightAction(player, "paste-clipboard", blocks, doPaste);
                if (queued) return 0; // indicate not executed (caller can treat 0 as deferred)
            }

            // Submit to BatchQueue
            try {
                BatchQueue bq = getOrCreateBatchQueue();
                if (bq != null) {
                    // Build SimpleBatchOperation from clipboard
                    String batchId = "paste-" + UUID.randomUUID();
                    Builder builder = new Builder(batchId, player.getUuidAsString()).priority(5);
                    Map<BlockPos3i, String> data = null;
                    try { data = clipboardManager != null ? clipboardManager.getClipboard(player.getUuidAsString()) : null; } catch (Throwable ignored) {}
                    if (data == null) {
                        try {
                            Map<BlockPos3i, String> collected = new HashMap<>();
                            cb.streamBlocks().forEach(be -> {
                                try {
                                    collected.put(be.position(), be.block() != null ? be.block().getId() : "minecraft:air");
                                } catch (Throwable ignored) {}
                            });
                            data = collected.isEmpty() ? null : collected;
                        } catch (Throwable ignored) { data = null; }
                    }
                    if (data != null) {
                        for (Map.Entry<BlockPos3i, String> e : data.entrySet()) {
                            dev.buildpali.api.world.Block pb = new PlatformBlock(e.getValue());
                            builder.addChange(e.getKey(), pb);
                        }
                    }
                    SimpleBatchOperation batch = builder.build();
                    bq.submit(batch).thenAccept(result -> {
                        try { sendCompassMessage(player, "msg.paste.success", "count", String.valueOf(result.getSuccessCount())); } catch (Throwable ignored) {}
                    }).exceptionally(err -> { sendCompassMessage(player, "msg.paste.failed"); return null; });
                    return blocks;
                } else {
                    // no queue: fallback to immediate placeholder
                    doPaste.run();
                    return blocks;
                }
            } catch (Throwable t) { doPaste.run(); return blocks; }
        } catch (Throwable t) { return 0; }
    }
    public static boolean rotateClipboard(ServerPlayerEntity player, int angle) { if (player == null) return false; return getPlayerClipboard(player.getUuidAsString()) != null; }
    public static boolean flipClipboard(ServerPlayerEntity player, String axis) { if (player == null) return false; return getPlayerClipboard(player.getUuidAsString()) != null; }
    public static int getClipboardSize(String playerId) { Clipboard cb = getPlayerClipboard(playerId); return cb == null ? 0 : cb.getBlockCount(); }

    // Pending per-player preflight actions (playerId -> PendingAction)
    private static final Map<String, PendingAction> pendingActions = new ConcurrentHashMap<>();

    private static final class PendingAction {
        final Runnable action;
        final String description;
        final long expiresAtMs;
        final int blocks;
        PendingAction(Runnable action, String description, int blocks, long ttlMs) {
            this.action = action;
            this.description = description;
            this.blocks = blocks;
            this.expiresAtMs = System.currentTimeMillis() + ttlMs;
        }
        boolean isExpired() { return System.currentTimeMillis() > expiresAtMs; }
    }

    /**
     * Queue a preflight-required action for the player and send a confirmation message.
     * Returns true if queued (caller should NOT execute action), false if action can proceed immediately.
     */
    public static boolean queuePreflightAction(ServerPlayerEntity player, String description, int blocks, Runnable action) {
        if (player == null) return false;
        try {
            BuildPaliConfig cfg = getConfig();
            int max = cfg != null ? cfg.getMaxSelectionVolume() : 200_000;
            if (blocks <= max) {
                return false; // No preflight required
            }
            String pid = player.getUuidAsString();
            // TTL 60s for confirmation
            pendingActions.put(pid, new PendingAction(action, description, blocks, 60_000L));
            sendCompassMessage(player, "msg.preflight.required", "desc", description, "blocks", String.valueOf(blocks), "max", String.valueOf(max));
            sendCompassMessage(player, "msg.preflight.how_to_confirm", "cmd", "wand:confirm or /bp confirm");
            return true;
        } catch (Throwable ignored) {}
        return false;
    }

    /**
     * Confirm and execute any pending preflight action for the player. Returns true if executed.
     */
    public static boolean confirmPendingAction(ServerPlayerEntity player) {
        if (player == null) return false;
        String pid = player.getUuidAsString();
        PendingAction pa = pendingActions.remove(pid);
        if (pa == null) {
            sendCompassMessage(player, "msg.preflight.none");
            return false;
        }
        if (pa.isExpired()) {
            sendCompassMessage(player, "msg.preflight.expired");
            return false;
        }
        try {
            // Run the action on server thread if available
            MinecraftServer srv = getServer();
            if (srv != null) {
                srv.execute(() -> {
                    try { pa.action.run(); } catch (Throwable t) { /* ignore */ }
                });
            } else {
                pa.action.run();
            }
            sendCompassMessage(player, "msg.preflight.executed", "desc", pa.description, "blocks", String.valueOf(pa.blocks));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // Handle wand action (compass/hpos/pos commands)
    private static void handleWandAction(ServerPlayerEntity player, String action) {
        if (action == null) return;
        try {
            if (action.equalsIgnoreCase("compass")) { toggleCompassForPlayer(player); return; }
            if (action.equalsIgnoreCase("confirm")) {
                confirmPendingAction(player);
                return;
            }
            if (action.startsWith("thru:")) {
                String coords = action.substring("thru:".length()); String[] parts = coords.split(","); if (parts.length == 3) { int x = Integer.parseInt(parts[0]); int y = Integer.parseInt(parts[1]); int z = Integer.parseInt(parts[2]); NavCommandExecutor.executeThruDirect(player, x, y, z); } return;
            }
            if (action.startsWith("jumpto:")) {
                String coords = action.substring("jumpto:".length()); String[] parts = coords.split(","); if (parts.length == 3) { int x = Integer.parseInt(parts[0]); int y = Integer.parseInt(parts[1]); int z = Integer.parseInt(parts[2]); NavCommandExecutor.executeJumptoDirect(player, x, y, z); } return;
            }
            if (action.equalsIgnoreCase("hpos1")) { performHPos1(player); return; }
            if (action.equalsIgnoreCase("hpos2")) { performHPos2(player); return; }
            if (action.startsWith("pos1:")) { String coords = action.substring("pos1:".length()); String[] parts = coords.split(","); if (parts.length == 3) { int x = Integer.parseInt(parts[0]); int y = Integer.parseInt(parts[1]); int z = Integer.parseInt(parts[2]); if (setPlayerPos1(player.getUuidAsString(), new BlockPos3i(x,y,z))) { sendCompassMessage(player, "msg.pos1.set", "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z)); sendSelectionInfoIfComplete(player); } } return; }
            if (action.startsWith("pos2:")) { String coords = action.substring("pos2:".length()); String[] parts = coords.split(","); if (parts.length == 3) { int x = Integer.parseInt(parts[0]); int y = Integer.parseInt(parts[1]); int z = Integer.parseInt(parts[2]); if (setPlayerPos2(player.getUuidAsString(), new BlockPos3i(x,y,z))) { sendCompassMessage(player, "msg.pos2.set", "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z)); sendSelectionInfoIfComplete(player); } } return; }
        } catch (Throwable t) { LOGGER.warn("handleWandAction error: {}", t.getMessage()); }
    }



}


