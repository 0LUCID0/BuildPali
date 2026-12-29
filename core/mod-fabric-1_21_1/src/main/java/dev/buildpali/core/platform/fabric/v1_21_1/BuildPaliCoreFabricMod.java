package dev.buildpali.core.platform.fabric.v1_21_1;

import dev.buildpali.core.logic.edit.UserFunctions;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.platform.PermissionUtil;
import dev.buildpali.api.ui.ProgressDisplay;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.clipboard.transform.TransformRegistryBootstrap;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.history.HistoryStorageMode;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandExecutionHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.StopResult;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ArgumentTypeRegistration;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfigLoader;
import dev.buildpali.core.platform.fabric.v1_21_1.service.*;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.JobControlService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionPersistenceService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ServerClipboardHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.ServerSelectionCoordinator;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.util.RaycastHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockInfo;
import net.fabricmc.api.ModInitializer;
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
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import dev.buildpali.core.platform.fabric.v1_21_1.command.AliasSync;

/**
 * BuildPali Core Fabric Mod Initializer
 * Lightweight mod entry point and system orchestrator.
 * Delegates specialized subdomains to ServerSelectionCoordinator, JobControlService,
 * CommandExecutionHelper, ServerClipboardHandler, BuildPaliExtensionLoader, and CoreLifecycleBootstrap.
 */
public class BuildPaliCoreFabricMod implements ModInitializer {

    public static final String MOD_ID = "buildpali-core";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private BuildPaliConfig config;
    private static BuildPaliConfig staticConfig;
    private HistoryServiceImpl historyService;
    private static volatile HistoryServiceImpl staticHistoryService;
    private static ProgressDisplay progressDisplay = null;

    private static ClipboardManager clipboardManager;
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

    public static void setProgressDisplay(ProgressDisplay display) {
        progressDisplay = display;
    }

    public static MinecraftServer getServer() {
        return BuildPaliServerLifecycle.getServer();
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

    public static boolean startBridge(String url) {
        return BuildPaliServerLifecycle.startBridge(url, LOGGER);
    }

    public static void stopBridge() {
        BuildPaliServerLifecycle.stopBridge(LOGGER);
    }

    public static boolean isBridgeConnected() {
        return BuildPaliServerLifecycle.isBridgeConnected();
    }

    public static String getBridgeUrl() {
        return BuildPaliServerLifecycle.getBridgeUrl();
    }

    public static CommandAliasRegistry getAliasRegistry() {
        return CommandRegistryState.getAliasRegistry();
    }

    public static void saveAliases() {
        CommandRegistryState.saveAliases();
        // every change saves: the editors' alias lists follow
        AliasSync.sendAll(getServer());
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
        return JobControlService.stopAllJobs(playerId);
    }

    public static StopResult stopCurrentJob(String playerId) {
        return JobControlService.stopCurrentJob(playerId);
    }

    public static int resumeAllJobs(String playerId) {
        return JobControlService.resumeAllJobs(playerId);
    }

    public static int resumeCurrentJob(String playerId) {
        return JobControlService.resumeCurrentJob(playerId);
    }

    public static int pauseAllJobs(String playerId) {
        return JobControlService.pauseAllJobs(playerId);
    }

    public static int pauseCurrentJob(String playerId) {
        return JobControlService.pauseCurrentJob(playerId);
    }

    public static int cancelAllJobs(String playerId) {
        return JobControlService.cancelAllJobs(playerId);
    }

    public static int cancelCurrentJob(String playerId) {
        return JobControlService.cancelCurrentJob(playerId);
    }

    public static PlayerWorkQueue getOrCreatePlayerWorkQueue(String playerId) {
        return JobControlService.getOrCreatePlayerWorkQueue(playerId);
    }

    // ========== Command Utility Methods ==========


    public static void recordCommand(ServerCommandSource source, String command) {
        CommandExecutionHelper.recordCommand(source, command);
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs) {
        return CommandExecutionHelper.executeShapeCommand(ctx, commandArgs);
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs, String commandMask) {
        return CommandExecutionHelper.executeShapeCommand(ctx, commandArgs, commandMask);
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs,
                                          String commandMask, BlockPos3i[] boxOverride) {
        return CommandExecutionHelper.executeShapeCommand(ctx, commandArgs, commandMask, boxOverride);
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs, Runnable onComplete) {
        return CommandExecutionHelper.executeShapeCommand(ctx, commandArgs, onComplete);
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

    /** The list files ({@code config/buildpali/lists}) that {@code n=list(names)} reads. */
    public static dev.buildpali.core.logic.command.syntax.ValueListFiles valueLists() {
        return new dev.buildpali.core.logic.command.syntax.ValueListFiles(
            FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("lists"));
    }

    private static void loadUserFunctions() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("buildpali/functions.json");
        try (java.io.Reader reader = java.nio.file.Files.exists(file)
                ? java.nio.file.Files.newBufferedReader(file) : new java.io.StringReader("[]")) {
            UserFunctions.load(reader);
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException("Could not read " + file, ex);
        }
    }

    public static HistoryStorageMode resolveHistoryStorageMode(BuildPaliConfig config) {
        String prop = System.getProperty("buildpali.historyMode");
        if (prop != null && !prop.isBlank()) {
            try {
                return HistoryStorageMode.valueOf(prop.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }
        BuildPaliConfig.HistoryPersistenceMode mode = config != null
                ? config.getHistoryPersistenceMode()
                : BuildPaliConfig.HistoryPersistenceMode.HYBRID;
        return switch (mode) {
            case MEMORY -> HistoryStorageMode.MEMORY;
            case DISK -> HistoryStorageMode.DISK;
            case HYBRID -> HistoryStorageMode.HYBRID;
        };
    }

    public static Path resolveHistoryDiskDir(BuildPaliConfig config) {
        String raw = config != null ? config.getHistoryDiskPath() : "buildpali/history";
        Path p = Path.of(raw != null && !raw.isBlank() ? raw : "buildpali/history");
        return p.isAbsolute() ? p : FabricLoader.getInstance().getConfigDir().resolve(p);
    }

    public static BuildPaliConfig reloadConfig() {
        loadUserFunctions();
        BuildPaliConfig fresh = new BuildPaliConfigLoader(FabricLoader.getInstance().getConfigDir()).load();
        staticConfig = fresh;
        HistoryServiceImpl hist = staticHistoryService;
        if (hist != null) {
            hist.setMaxDepth(fresh.getHistoryMaxUndoCount());
            hist.configureStorage(
                    resolveHistoryStorageMode(fresh),
                    resolveHistoryDiskDir(fresh),
                    fresh.getHistoryMaxInMemory(),
                    (long) fresh.getHistoryMaxMemoryMb() * 1024L * 1024L);
        }
        return fresh;
    }

    /**
     * Builds every {@code DirectionTransformation}'s lazy direction table now, before any world generation thread runs.
     * Vanilla publishes the table empty and fills it after, so two threads placing jigsaw structures at once could
     * read a missing entry (a null direction): with parallel chunk generation (Moonrise) that stopped the server.
     */
    static void fillDirectionTables() {
        for (net.minecraft.util.math.DirectionTransformation t : net.minecraft.util.math.DirectionTransformation.values()) {
            for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.values()) {
                t.map(d);
            }
        }
    }

    @Override
    public void onInitialize() {
        LogLevels.apply();
        LOGGER.info("BuildPali Core starting");
        fillDirectionTables();
        // the typed command list and validator other modules read (the ai module cannot see the command code)
        dev.buildpali.core.logic.command.form.CommandCatalog.setReader(
            dev.buildpali.core.platform.fabric.v1_21_1.command.argument.FormReader::signaturesOf);
        dev.buildpali.api.command.syntax.CommandValidation.setValidator(
            dev.buildpali.core.platform.fabric.v1_21_1.command.argument.FormReader::validate);
        dev.buildpali.api.command.syntax.CommandValidation.setFormula(
            dev.buildpali.core.logic.expression.ExpressionParser.VALUES);
        dev.buildpali.api.command.syntax.CommandValidation.setLineRunner(
            dev.buildpali.core.platform.fabric.v1_21_1.command.LineRuns.OUTSIDE);

        BuildPaliConfigLoader configLoader = new BuildPaliConfigLoader(FabricLoader.getInstance().getConfigDir());
        this.config = configLoader.load();
        staticConfig = this.config;

        try {
            Path cfg = FabricLoader.getInstance().getConfigDir();
            Path lmDir = cfg.resolve("buildpali").resolve("legacy-mappings");
            Files.createDirectories(lmDir);
            System.setProperty("bp.legacy.mappings.dir", lmDir.toString());
            LOGGER.debug("Legacy mapping directory set to: {}", lmDir);
        } catch (Throwable t) {
            LOGGER.debug("Could not initialize legacy mapping dir: {}", t.getMessage());
        }

        this.historyService = new HistoryServiceImpl(
                config.getHistoryMaxUndoCount(),
                resolveHistoryStorageMode(config),
                resolveHistoryDiskDir(config),
                config.getHistoryMaxInMemory(),
                (long) config.getHistoryMaxMemoryMb() * 1024L * 1024L) {
            @Override
            protected void stepAdded(String sourceId) {
                UnifiedHistoryService.recordBlockEdit(sourceId);
            }
        };
        staticHistoryService = this.historyService;
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            HistoryServiceImpl hist = staticHistoryService;
            if (hist != null) {
                hist.shutdown();
                hist.clearAll();
            }
        });

        clipboardManager = new ClipboardManager(FabricLoader.getInstance().getConfigDir());
        clipboardManager.setMaxBlocks(config.getClipboardMaxBlocks());
        clipboardManager.setDiskThreshold(config.getClipboardDiskThreshold());

        brushManager = new BrushManager();

        ArgumentTypeRegistration.register();
        BuildRules.register();
        dev.buildpali.core.logic.command.syntax.PosOption.setSelectionReader((player, point) -> {
            SelectionService selection = getPlayerSelection(player);
            return selection == null ? null : point == 1 ? selection.getPos1() : selection.getPos2();
        });
        PlatformBlockInfo.install(new FabricBlockInfo());
        PermissionUtil.install((source, node, level) ->
            source instanceof ServerCommandSource s && PermissionService.hasPermission(s, node, level));
        try {
            loadUserFunctions();
        } catch (RuntimeException ex) {
            LOGGER.error("Could not load buildpali/functions.json", ex);
        }
        dev.buildpali.api.command.syntax.ValueTemplate.setLists(valueLists());
        Capabilities.register();

        try {
            TransformRegistryBootstrap.init();
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize TransformRegistry", t);
        }

        CoreLifecycleBootstrap.registerCommands(() -> this.config, this.historyService);
        CoreLifecycleBootstrap.registerEventHandlers(LOGGER);
        SelectionPersistenceService.registerPersistenceHooks();

        BuildPaliExtensionLoader.loadExtensions(this.historyService);
        BuildPaliNetworking.register(LOGGER);
    }
}
