package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;

import java.util.function.Supplier;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Central service locator for command-related services.
 * Independent from BuildPaliCommandRegistry.
 */
public final class CommandServices {
    private CommandServices() {}

    // Shared scheduler for lightweight periodic tasks
    private static final ScheduledExecutorService SHARED_SCHEDULER =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "bp-shared-scheduler");
            t.setDaemon(true);
            return t;
        });

    private static HistoryService historyService;
    private static Supplier<BuildPaliConfig> configSupplier;
    private static CommandAliasRegistry aliasRegistry;

    public static void init(Supplier<BuildPaliConfig> config, HistoryService history, CommandAliasRegistry aliases) {
        configSupplier = config;
        historyService = history;
        aliasRegistry = aliases;
    }

    public static HistoryService getHistoryService() {
        return historyService;
    }

    public static ScheduledExecutorService getSharedScheduler() {
        return SHARED_SCHEDULER;
    }

    public static Supplier<BuildPaliConfig> getConfigSupplier() {
        return configSupplier;
    }

    public static PlayerWorkQueue getOrCreatePlayerWorkQueue(String playerId) {
        return PlayerWorkQueue.getOrCreate(playerId);
    }

    public static CommandAliasRegistry getAliasRegistry() {
        return aliasRegistry;
    }
}
