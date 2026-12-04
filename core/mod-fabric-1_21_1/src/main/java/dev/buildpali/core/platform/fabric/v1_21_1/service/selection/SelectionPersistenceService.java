package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;


import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Keeps players' selections across rejoins and restarts by restoring on join and autosaving to selections.json.
 */
public final class SelectionPersistenceService {

    /**
     * How long a player's saved selection is kept since it was saved, and how many are kept at most (the newest). The
     * TTL was read from a config getter that does not exist: nothing was ever dropped - every player who ever joined
     * (the harness joins as a new one each run) stayed in selections.json, 367 in eight days.
     */
    static final long KEEP_MS = 30L * 24 * 60 * 60 * 1000;
    static final int KEEP_MAX = 1000;

    /** The selections worth keeping: players' (a UUID), saved within KEEP_MS, the newest KEEP_MAX. */
    static Map<String, SelectionStorage.PersistedSelection> kept(Map<String, SelectionStorage.PersistedSelection> all, long now) {
        List<Map.Entry<String, SelectionStorage.PersistedSelection>> ok = new ArrayList<>();
        for (Map.Entry<String, SelectionStorage.PersistedSelection> e : all.entrySet()) {
            if (e.getValue() == null || !isPlayerId(e.getKey())) continue;
            if (now - e.getValue().getTimestampMs() > KEEP_MS) continue;
            ok.add(e);
        }
        ok.sort((a, b) -> Long.compare(b.getValue().getTimestampMs(), a.getValue().getTimestampMs()));
        Map<String, SelectionStorage.PersistedSelection> out = new HashMap<>();
        for (int i = 0; i < ok.size() && i < KEEP_MAX; i++) out.put(ok.get(i).getKey(), ok.get(i).getValue());
        return out;
    }

    static boolean isPlayerId(String id) {
        try {
            UUID.fromString(id);
            return true;
        } catch (RuntimeException notAPlayer) {
            return false;
        }
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-persistence");

    // In-memory persisted selection cache (playerId -> PersistedSelection)
    private static final Map<String, SelectionStorage.PersistedSelection> persistedSelectionsCache = new ConcurrentHashMap<>();

    private static ScheduledExecutorService persistenceScheduler = null;
    private static ScheduledFuture<?> persistenceFuture = null;

    private SelectionPersistenceService() {}

    private static synchronized ScheduledExecutorService getScheduler() {
        if (persistenceScheduler == null || persistenceScheduler.isShutdown() || persistenceScheduler.isTerminated()) {
            persistenceScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "bp-selection-save");
                t.setDaemon(true);
                return t;
            });
        }
        return persistenceScheduler;
    }

    public static Map<String, SelectionStorage.PersistedSelection> getPersistedSelectionsCache() {
        return persistedSelectionsCache;
    }

    public static void registerPersistenceHooks() {
        try {
            // On player join, attempt to restore persisted selection for that player
            ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
                try {
                    server.execute(() -> {
                        try {
                            var player = handler.getPlayer();
                            if (player == null) return;
                            String pid = player.getUuidAsString();
                            // Restore from in-memory cache if present
                            var ps = persistedSelectionsCache.get(pid);
                            if (ps != null) {
                                try {
                                    SelectionStorage.applyToService(ps, pid, BuildPaliCoreFabricMod.getPlayerSelection(pid));
                                    LOGGER.debug("Restored selection for player {} from in-memory cache", pid);
                                } catch (Throwable t) {
                                    LOGGER.warn("Failed to apply persisted selection for {}", pid, t);
                                }
                            }
                        } catch (Throwable ignored) {}
                    });
                } catch (Throwable ignored) {}
            });

            // On player disconnect, persist that player's selection into the file
            ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
                try {
                    server.execute(() -> {
                        try {
                            var player = handler.getPlayer();
                            if (player == null) return;
                            String pid = player.getUuidAsString();
                            SelectionService s = BuildPaliCoreFabricMod.getPlayerSelection(pid);
                            if (s == null) return;
                            // Update in-memory cache; actual disk flush is done by autosave or server stopping
                            persistedSelectionsCache.put(pid, SelectionStorage.fromService(s));
                            // If config requests immediate flush on disconnect, perform it
                            try {
                                BuildPaliConfig cfgLocal = BuildPaliCoreFabricMod.getConfig();
                                boolean flushOnDisconnect = false;
                                if (cfgLocal != null) {
                                    try {
                                        Method m = cfgLocal.getClass().getMethod("isSelectionPersistenceFlushOnDisconnect");
                                        Object r = m.invoke(cfgLocal);
                                        if (r instanceof Boolean) flushOnDisconnect = (Boolean) r;
                                    } catch (Throwable ignored) {}
                                }
                                if (flushOnDisconnect) {
                                    try {
                                        Path cfgp = FabricLoader.getInstance().getConfigDir();
                                        Path file = cfgp.resolve("buildpali").resolve("selections.json");
                                        Map<String, SelectionStorage.PersistedSelection> toSaveNow = new HashMap<>(persistedSelectionsCache);
                                        saveWithRetry(file, toSaveNow);
                                        LOGGER.debug("Performed immediate flush of selection for player {} on disconnect", pid);
                                    } catch (Throwable t) {
                                        LOGGER.warn("Immediate flush on disconnect failed", t);
                                    }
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
    public static void startPersistenceAutosave() {
        try {
            BuildPaliConfig cfg = BuildPaliCoreFabricMod.getConfig();
            boolean enabled = true;
            int intervalSeconds = 30;
            if (cfg != null) {
                try {
                    Method m = cfg.getClass().getMethod("isSelectionPersistenceEnabled");
                    Object r = m.invoke(cfg);
                    if (r instanceof Boolean) enabled = (Boolean) r;
                } catch (Throwable ignored) {}
                try {
                    Method m2 = cfg.getClass().getMethod("getSelectionPersistenceIntervalSeconds");
                    Object r2 = m2.invoke(cfg);
                    if (r2 instanceof Number) intervalSeconds = Math.max(5, ((Number) r2).intValue());
                } catch (Throwable ignored) {}
            }
            if (!enabled) {
                LOGGER.debug("Selection persistence disabled by config");
                return;
            }
            if (persistenceFuture != null && !persistenceFuture.isCancelled()) persistenceFuture.cancel(false);
            persistenceFuture = getScheduler().scheduleAtFixedRate(() -> {
                try {
                    Path cfgp = FabricLoader.getInstance().getConfigDir();
                    Path file = cfgp.resolve("buildpali").resolve("selections.json");
                    Map<String, SelectionStorage.PersistedSelection> toSave = kept(persistedSelectionsCache, System.currentTimeMillis());
                    saveWithRetry(file, toSave);
                    LOGGER.debug("Autosaved {} persisted selections to {}", toSave.size(), file);
                } catch (Throwable t) {
                    LOGGER.warn("Autosave failed", t);
                }
            }, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
        } catch (Throwable ignored) {}
    }

    public static void onServerStarted(MinecraftServer server) {
        try {
            Path cfg = FabricLoader.getInstance().getConfigDir();
            Path file = cfg.resolve("buildpali").resolve("selections.json");
            Map<String, SelectionStorage.PersistedSelection> loaded = SelectionStorage.load(file);
            if (loaded != null && !loaded.isEmpty()) {
                persistedSelectionsCache.putAll(kept(loaded, System.currentTimeMillis()));
                try {
                    for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                        try {
                            String pid = p.getUuidAsString();
                            var ps = loaded.get(pid);
                            if (ps != null) {
                                SelectionStorage.applyToService(ps, pid, BuildPaliCoreFabricMod.getPlayerSelection(pid));
                                LOGGER.debug("Applied persisted selection for online player {}", pid);
                            }
                        } catch (Throwable ignored) {}
                    }
                } catch (Throwable ignored) {}
            }
            startPersistenceAutosave();
        } catch (Throwable ignored) {}
    }

    public static void onServerStopping(MinecraftServer server) {
        try {
            Path cfg = FabricLoader.getInstance().getConfigDir();
            Path file = cfg.resolve("buildpali").resolve("selections.json");
            Map<String, SelectionStorage.PersistedSelection> toSave = new HashMap<>(persistedSelectionsCache);
            try {
                // Ensure we also capture any in-memory playerSelections not yet cached
                for (Map.Entry<String, SelectionService> e : BuildPaliCoreFabricMod.getPlayerSelections().entrySet()) {
                    try {
                        if (e.getValue() == null) continue;
                        toSave.put(e.getKey(), SelectionStorage.fromService(e.getValue()));
                    } catch (Throwable failure) {
                        LOGGER.debug("Selection of {} not saved", e.getKey(), failure);
                    }
                }
            } catch (Throwable failure) {
                LOGGER.debug("Could not gather the selections to save", failure);
            }
            SelectionStorage.save(file, kept(toSave, System.currentTimeMillis()));
            if (persistenceFuture != null) {
                persistenceFuture.cancel(false);
            }
            try {
                if (persistenceScheduler != null) {
                    persistenceScheduler.shutdownNow();
                    persistenceScheduler = null;
                }
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            LOGGER.warn("Failed to persist selections", t);
        }
    }

    // helper to save with retries using exponential backoff
    private static void saveWithRetry(Path file, Map<String, SelectionStorage.PersistedSelection> toSave) {
        final int maxRetries = 4;
        final long initialDelayMs = 1000L;
        AtomicInteger attempt = new AtomicInteger(0);
        Runnable trySave = new Runnable() {
            @Override
            public void run() {
                try {
                    boolean ok = SelectionStorage.saveAtomicWithResult(file, toSave);
                    if (ok) {
                        LOGGER.debug("Saved selections (attempt {}) to {}", attempt.get() + 1, file);
                    } else {
                        int a = attempt.getAndIncrement();
                        if (a < maxRetries) {
                            long delay = initialDelayMs * (1L << a);
                            LOGGER.warn("Selection save failed, scheduling retry #{} in {}ms", a + 1, delay);
                            getScheduler().schedule(this, delay, TimeUnit.MILLISECONDS);
                        } else {
                            LOGGER.error("Selection save failed after {} attempts, giving up", maxRetries + 1);
                        }
                    }
                } catch (Throwable t) {
                    int a = attempt.getAndIncrement();
                    if (a < maxRetries) {
                        long delay = initialDelayMs * (1L << a);
                        LOGGER.warn("Selection save threw exception, scheduling retry #{} in {}ms", a + 1, delay, t);
                        getScheduler().schedule(this, delay, TimeUnit.MILLISECONDS);
                    } else {
                        LOGGER.error("Selection save threw exception after {} attempts", maxRetries + 1, t);
                    }
                }
            }
        };
        try {
            getScheduler().execute(trySave);
        } catch (Throwable t) {
            LOGGER.warn("Failed to execute saveWithRetry task", t);
        }
    }
}
