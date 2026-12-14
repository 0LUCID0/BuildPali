package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Coalesces bulk-edited chunks and dispatches them through Starlight's chunk relighter when ScalableLux or Moonrise is active.
 */
public final class StarlightChunkRelighter {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-world-io");

    private static final int TICKET_RADIUS = 2;
    private static final int TICKET_EXPIRY_TICKS = 20 * 30;
    private static final ChunkTicketType<ChunkPos> RELIGHT_TICKET =
        ChunkTicketType.create("buildpali_relight", Comparator.comparingLong(ChunkPos::toLong), TICKET_EXPIRY_TICKS);

    private enum Kind { NONE, MOONRISE, SCALABLELUX }

    private static final class Backend {
        static final Backend NONE = new Backend(Kind.NONE, null, null, null, null, null, null, null, null, null, null, 0);

        final Kind kind;
        // Moonrise
        final Method moonriseServerRelightChunks;
        // ScalableLux
        final Method slGetLightEngine;
        final Method slRelightChunks;
        final Field slInstanceIdField;
        final Field slGlobalEnabledField;
        final Object slPrioritizedScheduler;
        final Method slSchedule;
        final Constructor<?> slSimpleTaskCtor;
        final Constructor<?> slLockTokenImplCtor;
        final Class<?> slLockTokenClass;
        final Method slGetChunkKey;
        final int slTaskPriority;

        private Backend(Kind kind,
                        Method moonriseServerRelightChunks,
                        Method slGetLightEngine,
                        Method slRelightChunks,
                        Field slInstanceIdField,
                        Field slGlobalEnabledField,
                        Object slPrioritizedScheduler,
                        Method slSchedule,
                        Constructor<?> slSimpleTaskCtor,
                        Constructor<?> slLockTokenImplCtor,
                        Class<?> slLockTokenClass,
                        int slTaskPriority) {
            this.kind = kind;
            this.moonriseServerRelightChunks = moonriseServerRelightChunks;
            this.slGetLightEngine = slGetLightEngine;
            this.slRelightChunks = slRelightChunks;
            this.slInstanceIdField = slInstanceIdField;
            this.slGlobalEnabledField = slGlobalEnabledField;
            this.slPrioritizedScheduler = slPrioritizedScheduler;
            this.slSchedule = slSchedule;
            this.slSimpleTaskCtor = slSimpleTaskCtor;
            this.slLockTokenImplCtor = slLockTokenImplCtor;
            this.slLockTokenClass = slLockTokenClass;
            this.slGetChunkKey = null;
            this.slTaskPriority = slTaskPriority;
        }

        private Backend(Method slGetLightEngine,
                        Method slRelightChunks,
                        Field slInstanceIdField,
                        Field slGlobalEnabledField,
                        Object slPrioritizedScheduler,
                        Method slSchedule,
                        Constructor<?> slSimpleTaskCtor,
                        Constructor<?> slLockTokenImplCtor,
                        Class<?> slLockTokenClass,
                        Method slGetChunkKey,
                        int slTaskPriority) {
            this.kind = Kind.SCALABLELUX;
            this.moonriseServerRelightChunks = null;
            this.slGetLightEngine = slGetLightEngine;
            this.slRelightChunks = slRelightChunks;
            this.slInstanceIdField = slInstanceIdField;
            this.slGlobalEnabledField = slGlobalEnabledField;
            this.slPrioritizedScheduler = slPrioritizedScheduler;
            this.slSchedule = slSchedule;
            this.slSimpleTaskCtor = slSimpleTaskCtor;
            this.slLockTokenImplCtor = slLockTokenImplCtor;
            this.slLockTokenClass = slLockTokenClass;
            this.slGetChunkKey = slGetChunkKey;
            this.slTaskPriority = slTaskPriority;
        }
    }

    private static final class WorldState {
        final LongOpenHashSet dirtyChunks = new LongOpenHashSet();
        long lastWriteTick;
        final AtomicInteger inFlight = new AtomicInteger();
    }

    private static final Map<Class<?>, Backend> BACKENDS = new ConcurrentHashMap<>();
    private static final Map<ServerWorld, WorldState> STATES = new WeakHashMap<>();

    private StarlightChunkRelighter() {}

    /** Registers tick flush and server shutdown hooks. */
    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(StarlightChunkRelighter::onServerTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAll());
    }

    /** Returns whether ScalableLux or Moonrise bulk chunk relighting is active for {@code world}. */
    public static boolean isAvailable(ServerWorld world) {
        if (world == null) {
            return false;
        }
        LightingProvider provider = world.getChunkManager().getLightingProvider();
        return provider != null && resolveBackend(provider).kind != Kind.NONE;
    }

    /** Queues chunk {@code (cx, cz)} for coalesced bulk relighting. */
    public static synchronized void markChunkDirty(ServerWorld world, int cx, int cz) {
        if (world == null) {
            return;
        }
        WorldState state = STATES.computeIfAbsent(world, ignored -> new WorldState());
        state.dirtyChunks.add(ChunkPos.toLong(cx, cz));
        state.lastWriteTick = currentTick(world);
    }

    /** Returns whether {@code world} has dirty chunks waiting to flush or an active Starlight batch in flight. */
    public static synchronized boolean hasPending(ServerWorld world) {
        if (world == null) {
            return false;
        }
        WorldState state = STATES.get(world);
        return state != null && (!state.dirtyChunks.isEmpty() || state.inFlight.get() > 0);
    }

    /** Clears all queued per-world dirty sets (used on server stop and in tests). */
    public static synchronized void clearAll() {
        STATES.clear();
    }

    /** Expands each packed chunk key by its 3x3 chunk neighborhood, deduplicated. */
    static LongSet expandWithHalo(LongSet dirtyChunks) {
        LongOpenHashSet expanded = new LongOpenHashSet();
        if (dirtyChunks == null || dirtyChunks.isEmpty()) {
            return expanded;
        }
        LongIterator it = dirtyChunks.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    expanded.add(ChunkPos.toLong(cx + dx, cz + dz));
                }
            }
        }
        return expanded;
    }

    private static long currentTick(ServerWorld world) {
        MinecraftServer server = world.getServer();
        return server != null ? server.getTicks() : world.getTime();
    }

    private static void onServerTick(MinecraftServer server) {
        for (ServerWorld world : server.getWorlds()) {
            long now = currentTick(world);
            LongOpenHashSet snapshot = null;
            WorldState state;
            synchronized (StarlightChunkRelighter.class) {
                state = STATES.get(world);
                if (state == null || state.dirtyChunks.isEmpty() || state.inFlight.get() > 0) {
                    continue;
                }
                if (now <= state.lastWriteTick || FabricWorldAccess.hasPendingWritesFor(world)) {
                    continue;
                }
                int activeJobs = PlayerWorkQueue.getServerActiveJobs().get();
                if (activeJobs > 0 && now - state.lastWriteTick < 2) {
                    continue;
                }
                snapshot = new LongOpenHashSet(state.dirtyChunks);
                state.dirtyChunks.clear();
            }
            dispatchBatch(server, world, state, snapshot);
        }
    }

    private static void dispatchBatch(MinecraftServer server, ServerWorld world, WorldState state, LongOpenHashSet dirty) {
        Backend backend = resolveBackend(world.getChunkManager().getLightingProvider());
        if (backend.kind == Kind.NONE) {
            return;
        }
        LongSet halo = expandWithHalo(dirty);
        Set<ChunkPos> batch = new LinkedHashSet<>(halo.size());
        LongIterator it = halo.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
            if (chunk != null && chunk.isLightOn() && chunk.getStatus().isAtLeast(ChunkStatus.LIGHT)) {
                batch.add(new ChunkPos(cx, cz));
            }
        }
        if (batch.isEmpty()) {
            return;
        }
        if (backend.kind == Kind.MOONRISE) {
            dispatchMoonrise(world, state, backend, batch);
        } else if (backend.kind == Kind.SCALABLELUX) {
            dispatchScalableLux(server, world, state, backend, batch);
        }
    }

    private static void dispatchMoonrise(ServerWorld world, WorldState state, Backend backend, Set<ChunkPos> batch) {
        LightingProvider provider = world.getChunkManager().getLightingProvider();
        state.inFlight.incrementAndGet();
        AtomicBoolean completed = new AtomicBoolean(false);
        IntConsumer onAllDone = count -> {
            if (completed.compareAndSet(false, true)) {
                state.inFlight.decrementAndGet();
            }
        };
        try {
            Object scheduled = backend.moonriseServerRelightChunks.invoke(provider, batch, null, onAllDone);
            if (scheduled instanceof Integer count && count <= 0 && completed.compareAndSet(false, true)) {
                state.inFlight.decrementAndGet();
            }
        } catch (Throwable t) {
            LOGGER.warn("Moonrise bulk chunk relight failed for {} chunks; clearing in-flight guard", batch.size(), t);
            if (completed.compareAndSet(false, true)) {
                state.inFlight.decrementAndGet();
            }
        }
    }

    private static void dispatchScalableLux(MinecraftServer server, ServerWorld world, WorldState state,
                                            Backend backend, Set<ChunkPos> batch) {
        LightingProvider provider = world.getChunkManager().getLightingProvider();
        Object lightEngine;
        int instanceId;
        Object lockTokens;
        try {
            lightEngine = backend.slGetLightEngine.invoke(provider);
            if (lightEngine == null) {
                return;
            }
            instanceId = backend.slInstanceIdField.getInt(lightEngine);
            LongOpenHashSet lockKeys = new LongOpenHashSet(batch.size() * 9);
            for (ChunkPos pos : batch) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        long lk = (long) backend.slGetChunkKey.invoke(null, pos.x + dx, pos.z + dz);
                        lockKeys.add(lk);
                    }
                }
            }
            lockTokens = Array.newInstance(backend.slLockTokenClass, lockKeys.size());
            int idx = 0;
            LongIterator keyIt = lockKeys.iterator();
            while (keyIt.hasNext()) {
                long lk = keyIt.nextLong();
                Array.set(lockTokens, idx++, backend.slLockTokenImplCtor.newInstance(instanceId, lk));
            }
        } catch (Throwable t) {
            LOGGER.warn("ScalableLux relight preparation failed for {} chunks", batch.size(), t);
            return;
        }

        var cm = world.getChunkManager();
        for (ChunkPos pos : batch) {
            cm.addTicket(RELIGHT_TICKET, pos, TICKET_RADIUS, pos);
        }
        state.inFlight.incrementAndGet();

        Runnable taskBody = () -> {
            try {
                backend.slRelightChunks.invoke(lightEngine, batch, (Consumer<ChunkPos>) null, (IntConsumer) n -> {});
            } catch (Throwable t) {
                LOGGER.warn("ScalableLux relightChunks failed for {} chunks", batch.size(), t);
            } finally {
                releaseScalableLuxBatch(server, world, state, batch);
            }
        };

        try {
            Object simpleTask = backend.slSimpleTaskCtor.newInstance(taskBody, lockTokens, backend.slTaskPriority);
            backend.slSchedule.invoke(backend.slPrioritizedScheduler, simpleTask);
        } catch (Throwable t) {
            LOGGER.warn("Failed to enqueue ScalableLux relight task for {} chunks", batch.size(), t);
            for (ChunkPos pos : batch) {
                cm.removeTicket(RELIGHT_TICKET, pos, TICKET_RADIUS, pos);
            }
            state.inFlight.decrementAndGet();
        }
    }

    private static void releaseScalableLuxBatch(MinecraftServer server, ServerWorld world,
                                                WorldState state, Set<ChunkPos> batch) {
        try {
            server.execute(() -> {
                try {
                    var cm = world.getChunkManager();
                    for (ChunkPos pos : batch) {
                        cm.removeTicket(RELIGHT_TICKET, pos, TICKET_RADIUS, pos);
                    }
                } finally {
                    state.inFlight.decrementAndGet();
                }
            });
        } catch (Throwable t) {
            // Server is shutting down or rejecting tasks; clear in-flight immediately.
            state.inFlight.decrementAndGet();
        }
    }

    private static Backend resolveBackend(LightingProvider provider) {
        return BACKENDS.computeIfAbsent(provider.getClass(), StarlightChunkRelighter::detectBackend);
    }

    private static Backend detectBackend(Class<?> providerClass) {
        ClassLoader cl = providerClass.getClassLoader();
        try {
            Class<?> moonriseIface = Class.forName(
                "ca.spottedleaf.moonrise.patches.starlight.light.StarLightLightingProvider", false, cl);
            if (moonriseIface.isAssignableFrom(providerClass)) {
                Method relight = moonriseIface.getMethod(
                    "starlight$serverRelightChunks", java.util.Collection.class, Consumer.class, IntConsumer.class);
                return new Backend(Kind.MOONRISE, relight, null, null, null, null, null, null, null, null, null, 0);
            }
        } catch (Throwable ignored) {}

        try {
            Class<?> slIface = Class.forName(
                "ca.spottedleaf.starlight.common.light.StarLightLightingProvider", false, cl);
            if (slIface.isAssignableFrom(providerClass)) {
                Class<?> slEngineClass = Class.forName("ca.spottedleaf.starlight.common.light.StarLightInterface", false, cl);
                Class<?> globalExecutorsClass = Class.forName("ca.spottedleaf.starlight.common.thread.GlobalExecutors", false, cl);
                Field enabledField = globalExecutorsClass.getField("ENABLED");
                if (!enabledField.getBoolean(null)) {
                    return Backend.NONE;
                }
                Field schedulerField = globalExecutorsClass.getField("prioritizedScheduler");
                Object scheduler = schedulerField.get(null);
                if (scheduler == null) {
                    return Backend.NONE;
                }
                Class<?> executorMgrClass = Class.forName(
                    "ca.spottedleaf.starlight.interndep.flowsched.executor.ExecutorManager", false, cl);
                Class<?> taskClass = Class.forName(
                    "ca.spottedleaf.starlight.interndep.flowsched.executor.Task", false, cl);
                Class<?> lockTokenClass = Class.forName(
                    "ca.spottedleaf.starlight.interndep.flowsched.executor.LockToken", false, cl);
                Class<?> simpleTaskClass = Class.forName("ca.spottedleaf.starlight.common.thread.SimpleTask", false, cl);
                Class<?> lockTokenImplClass = Class.forName("ca.spottedleaf.starlight.common.thread.LockTokenImpl", false, cl);
                Class<?> coordUtilsClass = Class.forName("ca.spottedleaf.starlight.common.util.CoordinateUtils", false, cl);

                Method getLightEngine = slIface.getMethod("getLightEngine");
                Method relightChunks = slEngineClass.getMethod("relightChunks", Set.class, Consumer.class, IntConsumer.class);
                Field instanceIdField = slEngineClass.getDeclaredField("instanceId");
                instanceIdField.setAccessible(true);
                Method schedule = executorMgrClass.getMethod("schedule", taskClass);
                Object lockTokenArraySample = Array.newInstance(lockTokenClass, 0);
                Constructor<?> simpleTaskCtor = simpleTaskClass.getConstructor(
                    Runnable.class, lockTokenArraySample.getClass(), int.class);
                Constructor<?> lockTokenImplCtor = lockTokenImplClass.getConstructor(int.class, long.class);
                Method getChunkKey = coordUtilsClass.getMethod("getChunkKey", int.class, int.class);

                return new Backend(
                    getLightEngine,
                    relightChunks,
                    instanceIdField,
                    enabledField,
                    scheduler,
                    schedule,
                    simpleTaskCtor,
                    lockTokenImplCtor,
                    lockTokenClass,
                    getChunkKey,
                    60);
            }
        } catch (Throwable t) {
            LOGGER.warn("ScalableLux detected but bulk relight reflection failed; falling back to vanilla checks", t);
        }
        return Backend.NONE;
    }
}
