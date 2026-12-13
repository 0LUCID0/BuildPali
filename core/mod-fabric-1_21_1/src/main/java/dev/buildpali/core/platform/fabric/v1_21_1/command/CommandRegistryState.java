package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.logic.command.alias.AliasStorage;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Supplier;
import dev.buildpali.core.logic.command.alias.PresetAliasLoader;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.MacroService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;

/**
 * Shared state for command registry.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public final class CommandRegistryState {
    private CommandRegistryState() {}

    private static final CommandAliasRegistry aliasRegistry = new CommandAliasRegistry();
    private static Supplier<BuildPaliConfig> configSupplier;
    private static Path aliasStoragePath = null;
    private static Path flagStoragePath = null;

    /** Writes players' own flags (/bp system flag) to buildpali_flags.json. */
    public static void saveFlags() {
        if (flagStoragePath != null) {
            dev.buildpali.core.logic.command.syntax.FlagStorage.save(flagStoragePath, aliasRegistry.flags());
        }
    }
    private static HistoryService historyService;

    private static final ScheduledExecutorService SHARED_SCHEDULER =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "bp-shared-scheduler");
            t.setDaemon(true);
            return t;
        });

    // ========== Getters ==========

    public static CommandAliasRegistry getAliasRegistry() {
        return aliasRegistry;
    }

    public static Supplier<BuildPaliConfig> getConfigSupplier() {
        return configSupplier;
    }

    public static HistoryService getHistoryService() {
        return historyService;
    }

    public static ScheduledExecutorService getSharedScheduler() {
        return SHARED_SCHEDULER;
    }

    // ========== Initialization ==========

    public static void init(Supplier<BuildPaliConfig> configSup, HistoryService history) {
        configSupplier = configSup;
        historyService = history;

        //  Initialize CommandServices with the same config and history
        CommandServices.init(configSup, history, aliasRegistry);
    }

    private static Path presetStorageDir = null;

    public static void initAliasStorage(Path serverConfigDir) {
        aliasStoragePath = serverConfigDir.resolve("buildpali_aliases.json");
        loadAliases();
        flagStoragePath = serverConfigDir.resolve("buildpali_flags.json");
        dev.buildpali.core.logic.command.syntax.FlagStorage.load(flagStoragePath, aliasRegistry.flags());
        // the $variables beside the aliases (they were in memory only: gone after a restart)
        ArgsService.getInstance().load(serverConfigDir.resolve("buildpali_args.json"));
        initPresetStorage(serverConfigDir);
        initMacroStorage(serverConfigDir);
    }

    public static void initPresetStorage(Path serverConfigDir) {
        presetStorageDir = serverConfigDir.resolve("buildpali").resolve("presets");
        loadPresets();
    }

    public static void loadPresets() {
        if (presetStorageDir != null) {
            dev.buildpali.core.platform.fabric.v1_21_1.service.macro.PresetPackService.getInstance()
                .init(presetStorageDir, aliasRegistry);
        }
    }

    public static void initMacroStorage(Path serverConfigDir) {
        Path macroPath = serverConfigDir.resolve("buildpali_macros.json");
        MacroService.getInstance().initStorage(macroPath);
    }

    public static void saveAliases() {
        if (aliasStoragePath != null) {
            AliasStorage.save(aliasStoragePath, aliasRegistry);
        }
    }

    public static void loadAliases() {
        if (aliasStoragePath != null) {
            AliasStorage.load(aliasStoragePath, aliasRegistry);
        }
    }

    public static void reloadAliases() {
        if (aliasStoragePath != null) {
            aliasRegistry.clearAllAliases();
            loadPresets();
            AliasStorage.load(aliasStoragePath, aliasRegistry);
        }
    }
}
