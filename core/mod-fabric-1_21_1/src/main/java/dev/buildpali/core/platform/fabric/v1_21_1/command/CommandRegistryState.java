package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.logic.command.alias.AliasStorage;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;

import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Supplier;

/**
 * Shared state for command registry.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public final class CommandRegistryState {
    private CommandRegistryState() {}

    private static final CommandAliasRegistry aliasRegistry = new CommandAliasRegistry();
    private static Supplier<BuildPaliConfig> configSupplier;
    private static Path aliasStoragePath = null;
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

        // 🆕 Initialize CommandServices with the same config and history
        CommandServices.init(configSup, history, aliasRegistry);
    }

    public static void initAliasStorage(Path serverConfigDir) {
        aliasStoragePath = serverConfigDir.resolve("buildpali_aliases.json");
        loadAliases();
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
            AliasStorage.load(aliasStoragePath, aliasRegistry);
        }
    }
}
