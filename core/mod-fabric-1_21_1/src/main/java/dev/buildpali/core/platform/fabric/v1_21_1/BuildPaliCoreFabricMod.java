package dev.buildpali.core.platform.fabric.v1_21_1;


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
    // In-memory persisted selection cache (playerId -> PersistedSelection)
    private static final java.util.Map<String, dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.PersistedSelection> persistedSelectionsCache = new java.util.concurrent.ConcurrentHashMap<>();
    // Autosave scheduler
    private static final java.util.concurrent.ScheduledExecutorService persistenceScheduler = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "bp-selection-save"); t.setDaemon(true); return t; });
    private static java.util.concurrent.ScheduledFuture<?> persistenceFuture = null;

    private BuildPaliConfig config;
    // Static reference to config for static helper methods
    private static BuildPaliConfig staticConfig;
    private dev.buildpali.core.logic.history.HistoryServiceImpl historyService;
    private static ProgressDisplay progressDisplay = null;
    private static net.minecraft.server.MinecraftServer serverInstance;
    private static dev.buildpali.core.platform.fabric.v1_21_1.network.BuildPaliBridge bridge;

    // Optimized clipboard manager with palette compression and disk swap
    private static ClipboardManager clipboardManager;

    // Brush manager for player brush bindings
    private static dev.buildpali.core.logic.brush.BrushManager brushManager;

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
    public static net.minecraft.server.MinecraftServer getServer() {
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
                    net.minecraft.util.math.BlockPos p1 = new net.minecraft.util.math.BlockPos(b1.getX(), b1.getY(), b1.getZ());
                    net.minecraft.util.math.BlockPos p2 = new net.minecraft.util.math.BlockPos(b2.getX(), b2.getY(), b2.getZ());
                    // Default to CUBOID region type for now
                    dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionPackets.RegionType type =
                        dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionPackets.RegionType.CUBOID;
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
                    .markPlayerAsMod(java.util.UUID.fromString(playerId));
            } catch (Exception ignored) {}

            net.minecraft.util.math.BlockPos bp1 = new net.minecraft.util.math.BlockPos(p1.getX(), p1.getY(), p1.getZ());
            net.minecraft.util.math.BlockPos bp2 = new net.minecraft.util.math.BlockPos(p2.getX(), p2.getY(), p2.getZ());
            VisualizerNetworkHandler
                .sendSelectionToPlayer(playerId, bp1, bp2,
                    dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionPackets.RegionType.CUBOID);
        } catch (Exception ignored) {
            // Network may not be ready — silently skip
        }
    }

    /**
     * Gets the brush manager for brush bindings
     */
    public static dev.buildpali.core.logic.brush.BrushManager getBrushManager() {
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
    public static dev.buildpali.core.logic.command.alias.CommandAliasRegistry getAliasRegistry() {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState.getAliasRegistry();
    }

    /**
     * Saves aliases to disk
     */
    public static void saveAliases() {
        dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState.saveAliases();
    }

    /**
     * Initialize the command registry
     */
    public static void initCommandRegistry(java.util.function.Supplier<dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig> cfg, dev.buildpali.api.history.HistoryService history) {
        dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState.init(cfg, history);
    }

    /**
     * Initialize alias storage
     */
    public static void initAliasStorage(java.nio.file.Path serverConfigDir) {
        dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState.initAliasStorage(serverConfigDir);
    }

    /**
     * 매크로 녹화 및 $변수 치환 유틸리티
     * 모든 명령어 실행 전에 호출하면 녹화됩니다.
     */
    public static String prepareCommand(net.minecraft.server.command.ServerCommandSource source, String command) {
        try {
            var player = source.getPlayer();
            if (player != null) {
                String playerId = player.getUuidAsString();

                // 매크로 녹화
                var macroService = dev.buildpali.core.platform.fabric.v1_21_1.service.MacroService.getInstance();
                if (macroService.isRecording(playerId)) {
                    macroService.recordCommand(playerId, command);
                }

                // $변수 치환
                var argsService = dev.buildpali.core.platform.fabric.v1_21_1.service.ArgsService.getInstance();
                return argsService.resolveArgs(playerId, command);
            }
        } catch (Exception ignored) {}
        return command;
    }

    /**
     * 명령어 녹화만 (치환 없이)
     */
    public static void recordCommand(net.minecraft.server.command.ServerCommandSource source, String command) {
        try {
            var player = source.getPlayer();
            if (player != null) {
                String playerId = player.getUuidAsString();
                var macroService = dev.buildpali.core.platform.fabric.v1_21_1.service.MacroService.getInstance();
                if (macroService.isRecording(playerId)) {
                    macroService.recordCommand(playerId, command);
                }
            }
        } catch (Exception ignored) {}
    }

    /**
     * Execute a shape command (delegates to ShapeCommandExecutor)
     */
    public static int executeShapeCommand(com.mojang.brigadier.context.CommandContext<net.minecraft.server.command.ServerCommandSource> ctx, String commandArgs) {
        // 매크로 녹화 및 $변수 치환
        commandArgs = prepareCommand(ctx.getSource(), commandArgs);
        // Limit 경고 체크 (선택 영역 크기가 제한을 초과하면 경고)
        checkAndWarnLimit(ctx.getSource());
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor.execute(ctx, commandArgs);
    }

    /**
     * Execute a shape command with completion callback
     * @param onComplete callback to invoke when command execution completes (success or failure)
     */
    public static int executeShapeCommand(com.mojang.brigadier.context.CommandContext<net.minecraft.server.command.ServerCommandSource> ctx, String commandArgs, Runnable onComplete) {
        // 매크로 녹화 및 $변수 치환
        commandArgs = prepareCommand(ctx.getSource(), commandArgs);
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor.execute(ctx, commandArgs, null, onComplete);
    }

    // ========== Job Control Methods ==========

    // ─────────────────────────────────────────────────────────────────────────
    //  Sculpt Action handler — receives SculptActionPayload (C2S) and directly
    //  applies the mesh-deform logic WITHOUT going through the command parser.
    //  This is the authoritative server-side handler for sculpt/mesh-deform.
    // ─────────────────────────────────────────────────────────────────────────

    /** Per-player sculpt rate limiter (ms timestamp of last handled packet). */
    private static final java.util.Map<java.util.UUID, Long> SCULPT_LAST_MS =
        new java.util.concurrent.ConcurrentHashMap<>();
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
            net.minecraft.server.network.ServerPlayerEntity player,
            dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload payload) {
        try {
            // ── 1. Server-side rate limit ─────────────────────────────────────
            long now = System.currentTimeMillis();
            Long last = SCULPT_LAST_MS.put(player.getUuid(), now);
            if (last != null && (now - last) < SCULPT_MIN_INTERVAL_MS) return;

            // ── 2. Permission check ───────────────────────────────────────────
            if (!hasPermission(player.getCommandSource(), "buildpali.sculpt", 2)) return;

            // ── 3. Parse & validate params ────────────────────────────────────
            int radius = Math.max(1, Math.min(64, payload.radius()));
            double strength = Math.max(0.1, Math.min(50.0, payload.strength()));

            MeshDeformEngine.Op op;
            try {
                op = MeshDeformEngine.Op
                    .valueOf(payload.op().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                op = MeshDeformEngine.Op.RAISE;
            }

            MeshDeformEngine.Falloff falloff;
            try {
                falloff = MeshDeformEngine.Falloff
                    .valueOf(payload.falloff().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                falloff = MeshDeformEngine.Falloff.COSINE;
            }

            String material = (payload.material() == null || payload.material().isBlank())
                ? "minecraft:grass_block" : payload.material();

            net.minecraft.server.world.ServerWorld world = player.getServerWorld();
            net.minecraft.util.math.BlockPos centre = payload.center();
            BlockPos3i centerBp =
                new BlockPos3i(centre.getX(), centre.getY(), centre.getZ());

            // ── 4. Surface finder ─────────────────────────────────────────────
            java.util.function.BiFunction<Integer, Integer, Integer> surfaceFinder = (bx, bz) -> {
                for (int y = world.getTopY() - 1; y >= world.getBottomY(); y--) {
                    if (!world.getBlockState(new net.minecraft.util.math.BlockPos(bx, y, bz)).isAir())
                        return y;
                }
                return -1;
            };

            // ── 5. World accessor ─────────────────────────────────────────────
            java.util.function.BiFunction<BlockPos3i, String, String> accessor =
                (pos, ignored) -> net.minecraft.registry.Registries.BLOCK
                    .getId(world.getBlockState(new net.minecraft.util.math.BlockPos(
                        pos.getX(), pos.getY(), pos.getZ())).getBlock()).toString();

            // ── 6. Compute deformation ────────────────────────────────────────
            java.util.List<MeshDeformEngine.BlockChange> changes =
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
                net.minecraft.util.math.BlockPos mcPos =
                    new net.minecraft.util.math.BlockPos(p.getX(), p.getY(), p.getZ());
                if (!world.isInBuildLimit(mcPos)) continue;
                try {
                    String id = c.blockId().contains(":") ? c.blockId() : "minecraft:" + c.blockId();
                    net.minecraft.block.Block block = net.minecraft.registry.Registries.BLOCK
                        .getOrEmpty(net.minecraft.util.Identifier.of(id)).orElse(null);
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
    private static void checkAndWarnLimit(net.minecraft.server.command.ServerCommandSource source) {        try {
            net.minecraft.server.network.ServerPlayerEntity player = source.getPlayer();
            if (player == null) return;
            String id = player.getUuidAsString();
            int limit = UtilCommands.getPlayerLimit(id);
            if (limit < 0) return; // unlimited

            SelectionService sel = getPlayerSelection(id);
            if (sel == null || !sel.isComplete()) return;
            // Compute volume inline (SelectionService has getMin/getMax)
            dev.buildpali.api.world.BlockPos3i min = sel.getMin();
            dev.buildpali.api.world.BlockPos3i max = sel.getMax();
            if (min == null || max == null) return;
            long vol = (long)(Math.abs(max.getX()-min.getX())+1)
                     * (Math.abs(max.getY()-min.getY())+1)
                     * (Math.abs(max.getZ()-min.getZ())+1);
            if (vol > limit) {
                final long v = vol; final int l = limit;
                player.sendMessage(net.minecraft.text.Text.literal(
                    "§e⚠ [BuildPali] §r선택 영역 §b" + v + "§r 블록 > 제한 §b" + l
                    + "§r 블록. §7/bp util limit unlimited§r 으로 해제 가능."), false);
            }
        } catch (Exception ignored) {}
    }

    public static dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.StopResult stopAllJobs(String playerId) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.get(playerId);
        return queue != null ? queue.stopAllJobs() : new dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.StopResult(0, 0);
    }

    public static dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.StopResult stopCurrentJob(String playerId) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.get(playerId);
        return queue != null ? queue.stopCurrentJob() : new dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.StopResult(0, 0);
    }

    public static int resumeAllJobs(String playerId) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.get(playerId);
        return queue != null ? queue.resumeAllJobs() : 0;
    }

    public static int resumeCurrentJob(String playerId) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.get(playerId);
        return queue != null ? queue.resumeCurrentJob() : 0;
    }

    public static int pauseAllJobs(String playerId) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.get(playerId);
        return queue != null ? queue.pauseAllJobs() : 0;
    }

    public static int pauseCurrentJob(String playerId) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.get(playerId);
        return queue != null ? queue.pauseCurrentJob() : 0;
    }

    public static int cancelAllJobs(String playerId) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.get(playerId);
        return queue != null ? queue.cancelAllJobs() : 0;
    }

    public static int cancelCurrentJob(String playerId) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.get(playerId);
        return queue != null ? queue.cancelCurrentJob() : 0;
    }

    public static dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue getOrCreatePlayerWorkQueue(String playerId) {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.getOrCreate(playerId);
    }

    private static dev.buildpali.api.edit.operation.BatchQueue serverBatchQueue = null;

    // Create or get BatchQueue (lazy)
    private static dev.buildpali.api.edit.operation.BatchQueue getOrCreateBatchQueue() {
        if (serverBatchQueue != null) return serverBatchQueue;
        try {
            net.minecraft.server.MinecraftServer srv = getServer();
            if (srv == null) return null;
            // Create FabricWorldAccess for the overworld
            net.minecraft.server.world.ServerWorld sw = srv.getOverworld();
            dev.buildpali.api.io.WorldAccess wa = new dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess(sw);
            dev.buildpali.api.concurrency.Scheduler sched = new dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler(srv);
            serverBatchQueue = dev.buildpali.core.logic.edit.CoreEditModule.getInstance().createBatchQueue(sched, wa);
            // Configure queue from config
            try {
                BuildPaliConfig cfg = getConfig();
                if (cfg != null) {
                    if (serverBatchQueue instanceof dev.buildpali.core.logic.edit.operation.BatchQueueImpl) {
                        ((dev.buildpali.core.logic.edit.operation.BatchQueueImpl)serverBatchQueue).setMsBudgetPerTick(cfg.getTickTimeBudgetMs());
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

        BuildPaliConfigLoader configLoader = new BuildPaliConfigLoader(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());
        this.config = configLoader.load();
        // expose static config for static callers
        staticConfig = this.config;
        // Ensure legacy mapping dir system property points to config/buildpali/legacy-mappings
        try {
            java.nio.file.Path cfg = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
            java.nio.file.Path lmDir = cfg.resolve("buildpali").resolve("legacy-mappings");
            java.nio.file.Files.createDirectories(lmDir);
            System.setProperty("bp.legacy.mappings.dir", lmDir.toString());
            LOGGER.info("Legacy mapping directory set to: " + lmDir.toString());
        } catch (Throwable t) {
            LOGGER.debug("Could not initialize legacy mapping dir: {}", t.getMessage());
        }

        this.historyService = new dev.buildpali.core.logic.history.HistoryServiceImpl(config.getHistoryMaxUndoCount());

        // Initialize optimized clipboard manager
        clipboardManager = new ClipboardManager(
            net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());
        clipboardManager.setMaxBlocks(config.getClipboardMaxBlocks());
        clipboardManager.setDiskThreshold(config.getClipboardDiskThreshold());

        // Initialize brush manager
        brushManager = new dev.buildpali.core.logic.brush.BrushManager();

        // Register custom argument types so they sync to client
        dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ArgumentTypeRegistration.register();

        // Initialize Transform registry (logic module) so platform commands can list/apply them
        try {
            dev.buildpali.core.logic.clipboard.transform.TransformRegistryBootstrap.init();
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize TransformRegistry: " + t.getMessage());
        }

        registerCommands();
        registerWandHandlers();
        registerToolHandlers();
        registerBrushHandlers();
        registerPersistenceHooks();

        // Load extension modules (3dio, terrain, ai, etc.)
        loadExtensions();

        // Register server-side receiver for visualizer handshake using CustomPayload API
        try {
            // Register payload codec for play C2S
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
                dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerHandshakePayload.ID,
                dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerHandshakePayload.CODEC
            );

            // Register receiver using the payload id
            ServerPlayNetworking.registerGlobalReceiver(
                dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerHandshakePayload.ID,
                (payload, context) -> {
                    var player = context.player();
                    if (player == null) return;
                    var srv = player.getServer();
                    if (srv == null) return;
                    srv.execute(() -> {
                        try {
                            VisualizerNetworkHandler.markPlayerAsMod(player.getUuid());
                            LOGGER.info("Visualizer handshake from " + player.getName().getString());
                        } catch (Exception e) {
                            LOGGER.warn("Error handling visualizer handshake: " + e.getMessage());
                        }
                    });
                }
            );

            // Register Ghost Block (clipboard preview) S2C payload
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
                SelectionCustomPayloads.GHOST_ID,
                SelectionCustomPayloads.GHOST_CODEC
            );

            // Register Selection Visualizer S2C payload (selection box rendering on client)
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
                SelectionCustomPayloads.SELECTION_ID,
                SelectionCustomPayloads.SELECTION_CODEC
            );

            // Register Schematic Verification S2C payload
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
                SelectionCustomPayloads.VERIFY_ID,
                SelectionCustomPayloads.VERIFY_CODEC
            );

            // ── Sculpt Action (C2S) ─────────────────────────────────────────────
            // Client sends compact sculpt/deform packets instead of command strings.
            // Server handles them directly — no command parser overhead.
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
                dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload.ID,
                dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload.CODEC
            );
            ServerPlayNetworking.registerGlobalReceiver(
                dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload.ID,
                (payload, context) -> {
                    var player = context.player();
                    var server = player.getServer();
                    if (server == null) return;
                    server.execute(() -> handleSculptAction(player, payload));
                }
            );

            // Register receiver for wand actions (compass toggle / super pickaxe)
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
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
                java.lang.reflect.Method mHist = coreServicesClass.getMethod("setHistoryProvider", java.util.function.Supplier.class);
                mHist.invoke(coreServices, (java.util.function.Supplier<?>) () -> this.historyService);
            } catch (Throwable ignored) {}
            try {
                java.lang.reflect.Method mClip = coreServicesClass.getMethod("setClipboardProvider", java.util.function.Function.class);
                mClip.invoke(coreServices, (java.util.function.Function<String, Object>) (playerId) -> null);
            } catch (Throwable ignored) {}
            try {
                java.lang.reflect.Method mSel = coreServicesClass.getMethod("setSelectionProvider", java.util.function.Function.class);
                mSel.invoke(coreServices, (java.util.function.Function<String, Object>) (playerId) -> null);
            } catch (Throwable ignored) {}

            try {
                Class<?> extLoaderClass = Class.forName("dev.buildpali.core.logic.extension.ExtensionLoader");
                java.lang.reflect.Method getInstance = extLoaderClass.getMethod("getInstance");
                Object loader = getInstance.invoke(null);
                java.lang.reflect.Method loadExt = extLoaderClass.getMethod("loadExtensions", coreServicesClass.getInterfaces()[0]);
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
                        java.lang.reflect.Method getLoaded = extLoaderClass.getMethod("getLoadedExtensions");
                        Object list = getLoaded.invoke(loader);
                        java.util.Collection<?> coll = null;
                        if (list instanceof java.util.Collection) coll = (java.util.Collection<?>) list;
                        if (coll != null) {
                            for (Object ext : coll) {
                                try {
                                    java.lang.reflect.Method getDisplay = ext.getClass().getMethod("getDisplayName");
                                    java.lang.reflect.Method getVer = ext.getClass().getMethod("getVersion");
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
                java.lang.reflect.Method mHist = coreServicesClass.getMethod("setHistoryProvider", java.util.function.Supplier.class);
                mHist.invoke(coreServices, (java.util.function.Supplier<?>) () -> this.historyService);
            } catch (Throwable ignored) {}
            try {
                java.lang.reflect.Method mClip = coreServicesClass.getMethod("setClipboardProvider", java.util.function.Function.class);
                mClip.invoke(coreServices, (java.util.function.Function<String, Object>) (playerId) -> null);
            } catch (Throwable ignored) {}
            try {
                java.lang.reflect.Method mSel = coreServicesClass.getMethod("setSelectionProvider", java.util.function.Function.class);
                mSel.invoke(coreServices, (java.util.function.Function<String, Object>) (playerId) -> null);
            } catch (Throwable ignored) {}

            try {
                Class<?> extLoaderClass = Class.forName("dev.buildpali.core.logic.extension.ExtensionLoader");
                java.lang.reflect.Method getInstance = extLoaderClass.getMethod("getInstance");
                Object loader = getInstance.invoke(null);
                java.lang.reflect.Method loadExt = extLoaderClass.getMethod("loadExtensions", coreServicesClass.getInterfaces()[0]);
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
                        java.lang.reflect.Method getLoaded = extLoaderClass.getMethod("getLoadedExtensions");
                        Object list = getLoaded.invoke(loader);
                        java.util.Collection<?> coll = null;
                        if (list instanceof java.util.Collection) coll = (java.util.Collection<?>) list;
                        if (coll != null) {
                            for (Object ext : coll) {
                                try {
                                    java.lang.reflect.Method getDisplay = ext.getClass().getMethod("getDisplayName");
                                    java.lang.reflect.Method getVer = ext.getClass().getMethod("getVersion");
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
        dev.buildpali.core.platform.fabric.v1_21_1.event.BrushEventHandler.register();
        LOGGER.info("Brush event handlers registered");
    }

    /**
     * Register wand (selection) event handlers
     */
    private void registerWandHandlers() {
        dev.buildpali.core.platform.fabric.v1_21_1.event.WandEventHandler.register();
        // Compass interactions map to navigation commands (jumpto/thru)
        try {
            dev.buildpali.core.platform.fabric.v1_21_1.event.CompassEventHandler.register();
            LOGGER.info("Compass event handlers registered");
        } catch (Throwable ignored) {}
        LOGGER.info("Wand event handlers registered");
    }

    /**
     * Register tool event handlers (tree, deltree, info, cycler, etc.)
     */
    private void registerToolHandlers() {
        dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.register();
        LOGGER.info("Tool event handlers registered");
    }

    /**
     * Register persistence hooks for selections and other data - placeholder implementation
     */
    private void registerPersistenceHooks() {
        // Hook into server lifecycle to load/save selection data; kept minimal for now.
        ServerLifecycleEvents.SERVER_STARTED.register(BuildPaliCoreFabricMod::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(BuildPaliCoreFabricMod::onServerStopping);

        // Hook into server tick to run the WebSocket bridge sync
        try {
            net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
                if (bridge != null) {
                    try {
                        bridge.sync();
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}

        // Register player join/disconnect handlers to restore/save per-player selections
        try {
            // On player join, attempt to restore persisted selection for that player
            net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
                try {
                    server.execute(() -> {
                        try {
                            var player = handler.getPlayer();
                            if (player == null) return;
                            String pid = player.getUuidAsString();
                            // Restore from in-memory cache if present
                            var ps = persistedSelectionsCache.get(pid);
                            if (ps != null) {
                                try { dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.applyToService(ps, getPlayerSelection(pid));
                                    LOGGER.debug("Restored selection for player {} from in-memory cache", pid);
                                } catch (Throwable t) { LOGGER.warn("Failed to apply persisted selection for {}: {}", pid, t.getMessage()); }
                            } else {
                                // No cache entry; nothing to restore
                            }
                        } catch (Throwable ignored) {}
                    });
                } catch (Throwable ignored) {}
            });

            // On player disconnect, persist that player's selection into the file
            net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
                try {
                    server.execute(() -> {
                        try {
                            var player = handler.getPlayer();
                            if (player == null) return;
                            String pid = player.getUuidAsString();
                            SelectionService s = getPlayerSelection(pid);
                            if (s == null) return;
                            // Update in-memory cache; actual disk flush is done by autosave or server stopping
                            persistedSelectionsCache.put(pid, dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.fromService(s));
                            // If config requests immediate flush on disconnect, perform it
                            try {
                                BuildPaliConfig cfgLocal = getConfig();
                                boolean flushOnDisconnect = false;
                                if (cfgLocal != null) {
                                    try { java.lang.reflect.Method m = cfgLocal.getClass().getMethod("isSelectionPersistenceFlushOnDisconnect"); Object r = m.invoke(cfgLocal); if (r instanceof Boolean) flushOnDisconnect = (Boolean) r; } catch (Throwable ignored) {}
                                }
                                if (flushOnDisconnect) {
                                    try {
                                        java.nio.file.Path cfgp = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
                                        java.nio.file.Path file = cfgp.resolve("buildpali").resolve("selections.json");
                                        Map<String, dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.PersistedSelection> toSaveNow = new java.util.HashMap<>(persistedSelectionsCache);
                                        saveWithRetry(file, toSaveNow);
                                        LOGGER.debug("Performed immediate flush of selection for player {} on disconnect", pid);
                                    } catch (Throwable t) { LOGGER.warn("Immediate flush on disconnect failed: {}", t.getMessage()); }
                                }
                            } catch (Throwable ignored) {}
                            LOGGER.debug("Cached selection for player {} on disconnect (will be flushed by autosave)", pid);
                        } catch (Throwable ignored) {}
                    });
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
    }

    // Schedule periodic autosave of persistedSelectionsCache if enabled in config
    private static void startPersistenceAutosave() {
        try {
            BuildPaliConfig cfg = getConfig();
            boolean enabled = true;
            int intervalSeconds = 30;
            if (cfg != null) {
                try {
                    java.lang.reflect.Method m = cfg.getClass().getMethod("isSelectionPersistenceEnabled");
                    Object r = m.invoke(cfg);
                    if (r instanceof Boolean) enabled = (Boolean) r;
                } catch (Throwable ignored) {}
                try {
                    java.lang.reflect.Method m2 = cfg.getClass().getMethod("getSelectionPersistenceIntervalSeconds");
                    Object r2 = m2.invoke(cfg);
                    if (r2 instanceof Number) intervalSeconds = Math.max(5, ((Number) r2).intValue());
                } catch (Throwable ignored) {}
            }
             if (!enabled) {
                LOGGER.info("Selection persistence disabled by config");
                return;
            }
            if (persistenceFuture != null && !persistenceFuture.isCancelled()) persistenceFuture.cancel(false);
            persistenceFuture = persistenceScheduler.scheduleAtFixedRate(() -> {
                try {
                    java.nio.file.Path cfgp = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
                    java.nio.file.Path file = cfgp.resolve("buildpali").resolve("selections.json");
                    // Optionally prune entries older than TTL if configured
                    int ttlSeconds = -1;
                    try {
                        if (cfg != null) {
                            java.lang.reflect.Method mTtl = cfg.getClass().getMethod("getSelectionPersistenceTtlSeconds");
                            Object rttl = mTtl.invoke(cfg);
                            if (rttl instanceof Number) ttlSeconds = ((Number) rttl).intValue();
                        }
                    } catch (Throwable ignored) {}
                    Map<String, dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.PersistedSelection> toSave = new java.util.HashMap<>();
                    long now = System.currentTimeMillis();
                    for (Map.Entry<String, dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.PersistedSelection> e : persistedSelectionsCache.entrySet()) {
                        try {
                            if (ttlSeconds > 0) {
                                long ageSec = (now - e.getValue().getTimestampMs()) / 1000L;
                                if (ageSec > ttlSeconds) continue; // prune
                            }
                            toSave.put(e.getKey(), e.getValue());
                        } catch (Throwable ignored) {}
                    }
                     // instead of direct save, use saveWithRetry
                    saveWithRetry(file, toSave);
                     LOGGER.debug("Autosaved {} persisted selections to {}", toSave.size(), file);
                } catch (Throwable t) { LOGGER.warn("Autosave failed: {}", t.getMessage()); }
            }, intervalSeconds, intervalSeconds, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Throwable ignored) {}
    }

    private static void onServerStarted(net.minecraft.server.MinecraftServer server) {
        serverInstance = server;
        LOGGER.debug("Server started - persistence hooks placeholder");
        try {
            bridge = new dev.buildpali.core.platform.fabric.v1_21_1.network.BuildPaliBridge(server);
            String bridgeUrl = System.getProperty("buildpali.bridgeUrl", "ws://localhost:3000");
            bridge.connect(bridgeUrl, "Minecraft_BuildPali", "");
        } catch (Throwable t) {
            LOGGER.error("Failed to start BuildPaliBridge: {}", t.getMessage());
        }
        try {
            java.nio.file.Path cfg = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
            java.nio.file.Path file = cfg.resolve("buildpali").resolve("selections.json");
            Map<String, dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.PersistedSelection> loaded = dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.load(file);
            if (loaded != null && !loaded.isEmpty()) {
                // Prime in-memory cache
                persistedSelectionsCache.putAll(loaded);
                try {
                    for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                        try {
                            String pid = p.getUuidAsString();
                            var ps = loaded.get(pid);
                            if (ps != null) {
                                dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.applyToService(ps, getPlayerSelection(pid));
                                LOGGER.debug("Applied persisted selection for online player {}", pid);
                            }
                        } catch (Throwable ignored) {}
                    }
                } catch (Throwable ignored) {}
            }
            // Start autosave
            startPersistenceAutosave();
        } catch (Throwable ignored) {}
    }

    private static void onServerStopping(net.minecraft.server.MinecraftServer server) {
        LOGGER.debug("Server stopping - persistence hooks placeholder");
        if (bridge != null) {
            try {
                bridge.disconnect();
            } catch (Throwable ignored) {}
            bridge = null;
        }
        try {
            messageScheduler.shutdownNow();
        } catch (Throwable ignored) {}
        // Persist all cached player selections
        try {
            java.nio.file.Path cfg = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
            java.nio.file.Path file = cfg.resolve("buildpali").resolve("selections.json");
            Map<String, dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.PersistedSelection> toSave = new java.util.HashMap<>(persistedSelectionsCache);
            try {
                // Ensure we also capture any in-memory playerSelections not yet cached
                for (Map.Entry<String, SelectionService> e : playerSelections.entrySet()) {
                    try {
                        if (e.getValue() == null) continue;
                        toSave.put(e.getKey(), dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.fromService(e.getValue()));
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) {}
            dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.save(file, toSave);
            if (persistenceFuture != null) { persistenceFuture.cancel(false); }
            try { persistenceScheduler.shutdownNow(); } catch (Throwable ignored) {}
        } catch (Throwable t) {
            LOGGER.warn("Failed to persist selections: {}", t.getMessage());
        }
        // Dump collected unmapped legacy keys for operator review
        try {
            String dir = System.getProperty("bp.legacy.mappings.dir");
            if (dir != null && !dir.isBlank()) {
                java.nio.file.Path p = java.nio.file.Paths.get(dir).getParent(); // config/buildpali
                if (p == null) p = java.nio.file.Paths.get(dir);
                java.nio.file.Path out = p.resolve("unmapped-legacy-" + System.currentTimeMillis() + ".txt");
                int written = dev.buildpali.core.logic.materials.UnmappedLegacyCollector.dumpToFile(out);
                if (written > 0) LOGGER.info("Dumped " + written + " unmapped legacy keys to " + out.toString());
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to dump unmapped legacy keys: {}", t.getMessage());
        }
    }

    /**
     * 모든 명령어 등록
     */
    private void registerCommands() {
        CommandRegistryState.init(() -> this.config, this.historyService);

        // Initialize alias storage with config directory
        Path configDir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
        CommandRegistryState.initAliasStorage(configDir);

        // Initialize schematic manager
        Path schematicsDir = configDir.resolve("buildpali").resolve("schematics");
        SchematicManagerState.initSchematicManager(schematicsDir);

        // Initialize permission mapping CSV
        try { dev.buildpali.core.logic.permission.PermissionMapper.loadFrom(configDir); } catch (Throwable ignored) {}

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            ModCommandRegister.register(dispatcher);
        });
    }

    // Simple clipboard storage per-player (in-memory)
    private static final java.util.Map<String, dev.buildpali.api.clipboard.Clipboard> playerClipboards = new java.util.concurrent.ConcurrentHashMap<>();
    public static dev.buildpali.api.clipboard.Clipboard getPlayerClipboard(String playerId) { return playerClipboards.get(playerId); }
    public static void setPlayerClipboard(String playerId, dev.buildpali.api.clipboard.Clipboard clipboard) { if (clipboard == null) playerClipboards.remove(playerId); else playerClipboards.put(playerId, clipboard); }

    // Map to track compass mode per-player
    private static final java.util.Map<UUID, Boolean> compassEnabled = new ConcurrentHashMap<>();
    private static final java.util.Map<UUID, Long> compassLastMessageAt = new ConcurrentHashMap<>();
    private static final java.util.Map<UUID, String> compassLastMessageContent = new ConcurrentHashMap<>();
    private static final java.util.Map<UUID, PendingMessage> compassPendingMessages = new ConcurrentHashMap<>();
    private static final java.util.Map<UUID, java.util.concurrent.ScheduledFuture<?>> compassPendingFutures = new ConcurrentHashMap<>();

    private static final class PendingMessage {
        final String key;
        final Object[] args;
        PendingMessage(String key, Object... args) { this.key = key; this.args = args; }
    }

    // Scheduled executor to debounce rapid messages per-player
    private static final java.util.concurrent.ScheduledExecutorService messageScheduler =
        java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "bp-msg-scheduler"); t.setDaemon(true); return t; });

    // Lightweight message helper used by many command sites
    public static MutableText msg(String key, Object... args) { return Text.literal(getLocalizedString(key, args)); }

    // Permission helper: try Fabric Permissions API or LuckPerms via reflection, then fallback to hasPermissionLevel
    private static final class PermCacheEntry { final boolean allowed; final long expiresAt; PermCacheEntry(boolean allowed, long expiresAt) { this.allowed = allowed; this.expiresAt = expiresAt; } }
    // Simple TTL cache: key = node + '|' + uuid(or 'console') -> PermCacheEntry
    private static final java.util.concurrent.ConcurrentHashMap<String, PermCacheEntry> PERM_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean hasPermission(ServerCommandSource source, String node, int fallbackLevel) {
        if (source == null) return false;
        // If no node specified, fallback to level
        if (node == null || node.isBlank()) {
            try { return source.hasPermissionLevel(fallbackLevel); } catch (Throwable t) { return false; }
        }

        // Build cache key
        String actor = "console";
        try {
            var player = source.getPlayer();
            if (player != null) actor = player.getUuidAsString();
        } catch (Throwable ignored) {}
        String key = node + "|" + actor;

        // TTL from system property (ms) or default 2000ms
        long ttlMs = 2000L;
        try { ttlMs = Long.parseLong(System.getProperty("bp.perm.cache.ttl_ms", "2000")); } catch (Throwable ignored) {}

        // Check cache
        PermCacheEntry e = PERM_CACHE.get(key);
        long now = System.currentTimeMillis();
        if (e != null && e.expiresAt > now) return e.allowed;

        boolean result = false;

        // 1) Try Fabric Permissions API (me.lucko.fabric.api.permissions.v0.Permissions.hasPermission)
        try {
            Class<?> permCls = Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            java.lang.reflect.Method m = permCls.getMethod("hasPermission", ServerCommandSource.class, String.class);
            Object r = m.invoke(null, source, node);
            if (r instanceof Boolean) result = (Boolean) r;
        } catch (Throwable ignored) {}

        // 2) Try LuckPerms API (net.luckperms.api.LuckPermsProvider.get()) if not yet determined
        if (!result) {
            try {
                Class<?> lpProv = Class.forName("net.luckperms.api.LuckPermsProvider");
                java.lang.reflect.Method getLp = lpProv.getMethod("get");
                Object lp = getLp.invoke(null);
                if (lp != null) {
                    java.lang.reflect.Method getUserManager = lp.getClass().getMethod("getUserManager");
                    Object userManager = getUserManager.invoke(lp);
                    if (userManager != null) {
                        java.util.UUID uuid = null;
                        try {
                            Object player = source.getPlayer();
                            if (player != null) {
                                java.lang.reflect.Method getUuid = player.getClass().getMethod("getUuid");
                                Object uo = getUuid.invoke(player);
                                if (uo instanceof java.util.UUID) uuid = (java.util.UUID) uo;
                            }
                        } catch (Throwable ignored) {}
                        if (uuid != null) {
                            java.lang.reflect.Method getUser = userManager.getClass().getMethod("getUser", java.util.UUID.class);
                            Object user = getUser.invoke(userManager, uuid);
                            if (user != null) {
                                java.lang.reflect.Method getCached = user.getClass().getMethod("getCachedData");
                                Object cached = getCached.invoke(user);
                                if (cached != null) {
                                    java.lang.reflect.Method getPermData = cached.getClass().getMethod("getPermissionData");
                                    Object permData = getPermData.invoke(cached);
                                    if (permData != null) {
                                        try {
                                            java.lang.reflect.Method check = permData.getClass().getMethod("checkPermission", String.class);
                                            Object res = check.invoke(permData, node);
                                            if (res instanceof Boolean) result = (Boolean) res;
                                            else {
                                                try {
                                                    java.lang.reflect.Method asBoolean = res.getClass().getMethod("asBoolean");
                                                    Object b = asBoolean.invoke(res);
                                                    if (b instanceof Boolean) result = (Boolean) b;
                                                } catch (Throwable ignored2) {}
                                            }
                                        } catch (Throwable ignored3) {}
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }

        // 3) Fallback to server op-level check if still undetermined
        if (!result) {
            try { result = source.hasPermissionLevel(fallbackLevel); } catch (Throwable t) { result = false; }
        }

        // Store in cache
        PERM_CACHE.put(key, new PermCacheEntry(result, now + Math.max(100L, ttlMs)));
        return result;
    }

    // Localization helper (simplified)
    public static String getLocalizedString(String key, Object... args) {
        try {
            try {
                net.minecraft.text.Text tt = net.minecraft.text.Text.translatable(key);
                String translated = tt.getString();
                if (translated != null && !translated.isEmpty() && !translated.equals(key)) {
                    String res = translated;
                    java.util.Map<String, String> replacements = new java.util.HashMap<>();
                    if (args != null) {
                        for (int i = 0; i + 1 < args.length; i += 2) replacements.put(Objects.toString(args[i], ""), Objects.toString(args[i+1], ""));
                    }
                    if (res.contains("{prefix}") && !replacements.containsKey("prefix")) {
                        String prefix = net.minecraft.text.Text.translatable("msg.prefix").getString();
                        if (prefix == null || prefix.isEmpty() || prefix.equals("msg.prefix")) prefix = "[BuildPali]";
                        replacements.put("prefix", prefix);
                    }
                    for (var e : replacements.entrySet()) res = res.replace("{" + e.getKey() + "}", e.getValue());
                    return res;
                }
            } catch (Throwable ignored) {}
            String res = key;
            java.util.Map<String, String> replacements = new java.util.HashMap<>();
            if (args != null) {
                for (int i = 0; i + 1 < args.length; i += 2) replacements.put(Objects.toString(args[i], ""), Objects.toString(args[i+1], ""));
            }
            if (res.contains("{prefix}") && !replacements.containsKey("prefix")) {
                String prefix = net.minecraft.text.Text.translatable("msg.prefix").getString();
                if (prefix == null || prefix.isEmpty() || prefix.equals("msg.prefix")) prefix = "[BuildPali]";
                replacements.put("prefix", prefix);
            }
            for (var e : replacements.entrySet()) res = res.replace("{" + e.getKey() + "}", e.getValue());
            return res;
        } catch (Throwable t) {
            return key;
        }
    }

    // Compute HPos target (hit-position) from player - placeholder uses player's block position
    public static BlockPos3i getHPosTarget(ServerPlayerEntity player) {
        if (player == null) return BlockPos3i.of(0,0,0);
        BlockPos pos = player.getBlockPos();
        return BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ());
    }

    // Helper: perform a block-only raycast (ignore entities) using RaycastContext
    private static BlockHitResult raycastBlockOnly(ServerPlayerEntity player, double maxDistance, boolean includeFluids) {
        try {
            Vec3d start = player.getCameraPosVec(1.0F);
            Vec3d look = player.getRotationVec(1.0F);
            Vec3d end = start.add(look.x * maxDistance, look.y * maxDistance, look.z * maxDistance);
            RaycastContext.FluidHandling fluid = includeFluids ? RaycastContext.FluidHandling.ANY : RaycastContext.FluidHandling.NONE;
            RaycastContext ctx = new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER, fluid, player);
            HitResult res = player.getWorld().raycast(ctx);
            if (res instanceof BlockHitResult) return (BlockHitResult) res;
        } catch (Throwable ignored) {}
        return null;
    }

    // 플레이어가 바라보는 블록을 pos1으로 설정
    private static void performHPos1(ServerPlayerEntity player) {
        double dist = 256.0;
        boolean includeFluids = false;
        try { BuildPaliConfig c = getConfig(); if (c != null) { dist = c.getRayTraceDistance(); includeFluids = c.isIncludeFluids(); } } catch (Throwable ignored) {}
        net.minecraft.util.hit.HitResult hit = player.raycast((float)dist, 0, includeFluids);
         if (hit instanceof net.minecraft.util.hit.BlockHitResult blockHit) {
             BlockPos pos = blockHit.getBlockPos();
             if (setPlayerPos1(player.getUuidAsString(), new BlockPos3i(pos.getX(), pos.getY(), pos.getZ()))) {
                 sendCompassMessage(player, "msg.pos1.set", "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
                 sendSelectionInfoIfComplete(player);
              }
          } else {
            // If initial ray hit an entity or nothing, retry with block-only raycast to ignore entities
            BlockHitResult retry = raycastBlockOnly(player, dist, includeFluids);
            if (retry != null) {
                BlockPos pos = retry.getBlockPos();
                if (setPlayerPos1(player.getUuidAsString(), new BlockPos3i(pos.getX(), pos.getY(), pos.getZ()))) {
                    sendCompassMessage(player, "msg.pos1.set", "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
                    sendSelectionInfoIfComplete(player);
                }
            } else {
                sendCompassMessage(player, "msg.no.block");
            }
         }
    }

    // 플레이어가 바라보는 블록을 pos2로 설정
    private static void performHPos2(ServerPlayerEntity player) {
        double dist = 256.0;
        boolean includeFluids = false;
        try { BuildPaliConfig c = getConfig(); if (c != null) { dist = c.getRayTraceDistance(); includeFluids = c.isIncludeFluids(); } } catch (Throwable ignored) {}
        net.minecraft.util.hit.HitResult hit = player.raycast((float)dist, 0, includeFluids);
         if (hit instanceof net.minecraft.util.hit.BlockHitResult blockHit) {
             BlockPos pos = blockHit.getBlockPos();
             if (setPlayerPos2(player.getUuidAsString(), new BlockPos3i(pos.getX(), pos.getY(), pos.getZ()))) {
                 sendCompassMessage(player, "msg.pos2.set", "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
                sendSelectionInfoIfComplete(player);
              }
          } else {
            BlockHitResult retry = raycastBlockOnly(player, dist, includeFluids);
            if (retry != null) {
                BlockPos pos = retry.getBlockPos();
                if (setPlayerPos2(player.getUuidAsString(), new BlockPos3i(pos.getX(), pos.getY(), pos.getZ()))) {
                    sendCompassMessage(player, "msg.pos2.set", "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
                    sendSelectionInfoIfComplete(player);
                }
            } else {
                sendCompassMessage(player, "msg.no.block");
            }
         }
    }

    // Compass message/send helpers
    public static void sendCompassMessage(ServerPlayerEntity player, String key, Object... args) {
        if (player == null) return;
        try {
            StringBuilder sbc = new StringBuilder();
            sbc.append(key);
            if (args != null) {
                for (int i = 0; i + 1 < args.length; i += 2) sbc.append('|').append(Objects.toString(args[i], "")).append('=').append(Objects.toString(args[i+1], ""));
            }
            String contentSig = sbc.toString();
            long now = System.currentTimeMillis();
            long cooldown = 1000L; // default 1s
            try { cooldown = Long.parseLong(System.getProperty("bp.nav.cooldown_ms", "1000")); } catch (Throwable ignored) {}
            UUID id = player.getUuid();
            String lastContent = compassLastMessageContent.get(id);
            if (lastContent != null && lastContent.equals(contentSig)) return;
            PendingMessage pending = compassPendingMessages.get(id);
            if (pending != null) {
                StringBuilder pbs = new StringBuilder();
                pbs.append(pending.key);
                if (pending.args != null) {
                    for (int i = 0; i + 1 < pending.args.length; i += 2) pbs.append('|').append(Objects.toString(pending.args[i], "")).append('=').append(Objects.toString(pending.args[i+1], ""));
                }
                if (pbs.toString().equals(contentSig)) return;
            }
            long last = compassLastMessageAt.getOrDefault(id, 0L);
            if (last > 0 && now - last < cooldown) {
                compassPendingMessages.put(id, new PendingMessage(key, args));
                java.util.concurrent.ScheduledFuture<?> prev = compassPendingFutures.get(id);
                if (prev != null) prev.cancel(false);
                long delay = cooldown - (now - last);
                long scheduleDelay = Math.max(20L, delay);
                java.util.concurrent.ScheduledFuture<?> fut = messageScheduler.schedule(() -> {
                    try {
                        PendingMessage pm = compassPendingMessages.remove(id);
                        compassPendingFutures.remove(id);
                        if (pm == null) return;
                        StringBuilder sb = new StringBuilder();
                        sb.append(pm.key);
                        if (pm.args != null) {
                            for (int i = 0; i + 1 < pm.args.length; i += 2) sb.append('|').append(Objects.toString(pm.args[i], "")).append('=').append(Objects.toString(pm.args[i+1], ""));
                        }
                        String pmContent = sb.toString();
                        try {
                            net.minecraft.server.MinecraftServer srv = getServer();
                            if (srv != null) {
                                srv.execute(() -> {
                                    try {
                                        ServerPlayerEntity p = srv.getPlayerManager().getPlayer(id);
                                        if (p != null) {
                                            p.sendMessage(msg(pm.key, pm.args), false);
                                            compassLastMessageAt.put(id, System.currentTimeMillis());
                                            compassLastMessageContent.put(id, pmContent);
                                        }
                                    } catch (Throwable ignored) {}
                                });
                            } else {
                                ServerPlayerEntity fallbackPlayer = player;
                                if (fallbackPlayer != null) {
                                    fallbackPlayer.sendMessage(msg(pm.key, pm.args), false);
                                    compassLastMessageAt.put(id, System.currentTimeMillis());
                                    compassLastMessageContent.put(id, pmContent);
                                }
                            }
                        } catch (Throwable t) {
                            try { if (player != null) { player.sendMessage(msg(pm.key, pm.args), false); compassLastMessageAt.put(id, System.currentTimeMillis()); compassLastMessageContent.put(id, pmContent); } } catch (Throwable ignored) {}
                        }
                    } catch (Throwable ignored) {}
                }, scheduleDelay, java.util.concurrent.TimeUnit.MILLISECONDS);
                compassPendingFutures.put(id, fut);
                return;
            }
            compassLastMessageAt.put(id, now);
            compassLastMessageContent.put(id, contentSig);
            player.sendMessage(msg(key, args), false);
        } catch (Throwable t) {}
    }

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
            UUID id = player.getUuid();
            StringBuilder sb = new StringBuilder();
            sb.append("msg.sel.info");
            sb.append('|').append("x1=").append(p1.getX());
            sb.append('|').append("y1=").append(p1.getY());
            sb.append('|').append("z1=").append(p1.getZ());
            sb.append('|').append("x2=").append(p2.getX());
            sb.append('|').append("y2=").append(p2.getY());
            sb.append('|').append("z2=").append(p2.getZ());
            compassLastMessageContent.put(id, sb.toString());
            compassLastMessageAt.put(id, System.currentTimeMillis());
        } catch (Throwable ignored) {}
    }

    // Remaining helpers (rotate/flip clipboard placeholders)
    public static int copyToClipboard(ServerPlayerEntity player) { if (player == null) return 0; dev.buildpali.api.clipboard.Clipboard cb = getPlayerClipboard(player.getUuidAsString()); return cb == null ? 0 : cb.getBlockCount(); }
    public static int cutToClipboard(ServerPlayerEntity player) { return copyToClipboard(player); }
    public static int pasteFromClipboard(ServerPlayerEntity player, BlockPos3i target) { if (player == null) return 0; dev.buildpali.api.clipboard.Clipboard cb = getPlayerClipboard(player.getUuidAsString()); if (cb == null) return 0; // preflight: check clipboard size vs config maxSelectionVolume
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
                dev.buildpali.api.edit.operation.BatchQueue bq = getOrCreateBatchQueue();
                if (bq != null) {
                    // Build SimpleBatchOperation from clipboard
                    String batchId = "paste-" + java.util.UUID.randomUUID();
                    dev.buildpali.core.logic.edit.operation.SimpleBatchOperation.Builder builder = new dev.buildpali.core.logic.edit.operation.SimpleBatchOperation.Builder(batchId, player.getUuidAsString()).priority(5);
                    Map<BlockPos3i, String> data = null;
                    try { data = clipboardManager != null ? clipboardManager.getClipboard(player.getUuidAsString()) : null; } catch (Throwable ignored) {}
                    if (data == null) {
                        try {
                            java.util.Map<BlockPos3i, String> collected = new java.util.HashMap<>();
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
                            dev.buildpali.api.world.Block pb = new dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock(e.getValue());
                            builder.addChange(e.getKey(), pb);
                        }
                    }
                    dev.buildpali.core.logic.edit.operation.SimpleBatchOperation batch = builder.build();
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
    public static int getClipboardSize(String playerId) { dev.buildpali.api.clipboard.Clipboard cb = getPlayerClipboard(playerId); return cb == null ? 0 : cb.getBlockCount(); }

    // Pending per-player preflight actions (playerId -> PendingAction)
    private static final java.util.Map<String, PendingAction> pendingActions = new java.util.concurrent.ConcurrentHashMap<>();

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
            net.minecraft.server.MinecraftServer srv = getServer();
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
                String coords = action.substring("thru:".length()); String[] parts = coords.split(","); if (parts.length == 3) { int x = Integer.parseInt(parts[0]); int y = Integer.parseInt(parts[1]); int z = Integer.parseInt(parts[2]); dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeThruDirect(player, x, y, z); } return;
            }
            if (action.startsWith("jumpto:")) {
                String coords = action.substring("jumpto:".length()); String[] parts = coords.split(","); if (parts.length == 3) { int x = Integer.parseInt(parts[0]); int y = Integer.parseInt(parts[1]); int z = Integer.parseInt(parts[2]); dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeJumptoDirect(player, x, y, z); } return;
            }
            if (action.equalsIgnoreCase("hpos1")) { performHPos1(player); return; }
            if (action.equalsIgnoreCase("hpos2")) { performHPos2(player); return; }
            if (action.startsWith("pos1:")) { String coords = action.substring("pos1:".length()); String[] parts = coords.split(","); if (parts.length == 3) { int x = Integer.parseInt(parts[0]); int y = Integer.parseInt(parts[1]); int z = Integer.parseInt(parts[2]); if (setPlayerPos1(player.getUuidAsString(), new BlockPos3i(x,y,z))) { sendCompassMessage(player, "msg.pos1.set", "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z)); sendSelectionInfoIfComplete(player); } } return; }
            if (action.startsWith("pos2:")) { String coords = action.substring("pos2:".length()); String[] parts = coords.split(","); if (parts.length == 3) { int x = Integer.parseInt(parts[0]); int y = Integer.parseInt(parts[1]); int z = Integer.parseInt(parts[2]); if (setPlayerPos2(player.getUuidAsString(), new BlockPos3i(x,y,z))) { sendCompassMessage(player, "msg.pos2.set", "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z)); sendSelectionInfoIfComplete(player); } } return; }
        } catch (Throwable t) { LOGGER.warn("handleWandAction error: {}", t.getMessage()); }
    }

    // Toggle compass
    private static void toggleCompassForPlayer(ServerPlayerEntity player) {
        UUID id = player.getUuid(); boolean enabled = compassEnabled.getOrDefault(id, Boolean.FALSE); enabled = !enabled; compassEnabled.put(id, enabled); sendCompassMessage(player, "msg.compass.toggle", "state", enabled ? "enabled" : "disabled"); if (enabled) { SelectionService s = getPlayerSelection(player.getUuidAsString()); if (s != null && s.isComplete()) { BlockPos3i b1 = s.getPos1(); BlockPos3i b2 = s.getPos2(); if (b1 != null && b2 != null) { int cx = (b1.getX() + b2.getX()) / 2; int cy = (b1.getY() + b2.getY()) / 2; int cz = (b1.getZ() + b2.getZ()) / 2; BlockPos center = new BlockPos(cx, cy, cz); BlockPos p = player.getBlockPos(); double dx = center.getX() - p.getX(); double dz = center.getZ() - p.getZ(); double dist = Math.sqrt(dx*dx + dz*dz); String dir = dx == 0 && dz == 0 ? "here" : (Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north")); sendCompassMessage(player, "msg.compass.selection_center", "x", String.valueOf(cx), "y", String.valueOf(cy), "z", String.valueOf(cz), "dir", dir, "dist", String.format("%.1f", dist)); } } }
    }

    // helper to save with retries using exponential backoff
    private static void saveWithRetry(java.nio.file.Path file, Map<String, dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.PersistedSelection> toSave) {
        final int maxRetries = 4;
        final long initialDelayMs = 1000L;
        AtomicInteger attempt = new AtomicInteger(0);
        Runnable trySave = new Runnable() {
            @Override
            public void run() {
                try {
                    boolean ok = dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage.saveAtomicWithResult(file, toSave);
                    if (ok) {
                        LOGGER.debug("Saved selections (attempt {}) to {}", attempt.get() + 1, file);
                    } else {
                        int a = attempt.getAndIncrement();
                        if (a < maxRetries) {
                            long delay = initialDelayMs * (1L << a); // exponential backoff
                            LOGGER.warn("Selection save failed, scheduling retry #{} in {}ms", a + 1, delay);
                            persistenceScheduler.schedule(this, delay, java.util.concurrent.TimeUnit.MILLISECONDS);
                        } else {
                            LOGGER.error("Selection save failed after {} attempts, giving up", maxRetries + 1);
                        }
                    }
                } catch (Throwable t) {
                    int a = attempt.getAndIncrement();
                    if (a < maxRetries) {
                        long delay = initialDelayMs * (1L << a);
                        LOGGER.warn("Selection save threw exception, scheduling retry #{} in {}ms: {}", a + 1, delay, t.getMessage());
                        persistenceScheduler.schedule(this, delay, java.util.concurrent.TimeUnit.MILLISECONDS);
                    } else {
                        LOGGER.error("Selection save threw exception after {} attempts: {}", maxRetries + 1, t.getMessage());
                    }
                }
            }
        };
        // submit first attempt immediately
        persistenceScheduler.execute(trySave);
    }

}


