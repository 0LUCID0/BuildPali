package dev.buildpali.core.platform.fabric.v1_21_1.util;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Lighting side effect {@code delayed}: a write skips its light check and leaves its cell here; the
 * world rechecks them all at the end of the first tick in which nothing more arrived, i.e. once the
 * edit (written over several ticks) has stopped writing. All on the server thread.
 */
public final class DeferredLighting {

    private static final class Pending {
        final Set<BlockPos> cells = new HashSet<>();
        int lastTick;
    }

    private static final Map<ServerWorld, Pending> PENDING = new WeakHashMap<>();

    private DeferredLighting() {}

    public static synchronized void add(ServerWorld world, BlockPos pos) {
        Pending p = PENDING.computeIfAbsent(world, w -> new Pending());
        p.cells.add(pos.toImmutable());
        p.lastTick = world.getServer().getTicks();
    }

    /** Registered once, from the mod's init. */
    public static void register() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_WORLD_TICK.register(DeferredLighting::endTick);
    }

    private static void endTick(ServerWorld world) {
        Set<BlockPos> due;
        synchronized (DeferredLighting.class) {
            Pending p = PENDING.get(world);
            if (p == null || p.lastTick >= world.getServer().getTicks()) return;
            PENDING.remove(world);
            due = p.cells;
        }
        var light = world.getChunkManager().getLightingProvider();
        for (BlockPos pos : due) light.checkBlock(pos);
    }

    /** Cells still waiting in {@code world} (tests). */
    public static synchronized int pending(ServerWorld world) {
        Pending p = PENDING.get(world);
        return p == null ? 0 : p.cells.size();
    }
}
