package dev.buildpali.core.platform.fabric.v1_21_1.util;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.HashMap;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Lighting side effect {@code delayed}: a write skips its light check and leaves its cell here; the
 * world rechecks them all at the end of the first tick in which nothing more arrived, i.e. once the
 * edit (written over several ticks) has stopped writing. All on the server thread.
 */
public final class DeferredLighting {

    private static final class Pending {
        final Set<BlockPos> cells = new HashSet<>();
        /** Sections a write emptied: marked empty for the light engine just before the checks, never earlier
         *  (see FabricBulkPlacementHelper.sectionStatus). */
        final Map<Long, WorldChunk> emptied = new HashMap<>();
        final Map<Long, Integer> emptiedIndex = new HashMap<>();
        int lastTick;
    }

    private static final Map<ServerWorld, Pending> PENDING = new WeakHashMap<>();

    private DeferredLighting() {}

    public static synchronized void add(ServerWorld world, BlockPos pos) {
        Pending p = PENDING.computeIfAbsent(world, w -> new Pending());
        p.cells.add(pos.toImmutable());
        p.lastTick = world.getServer().getTicks();
    }

    public static synchronized void addEmptied(ServerWorld world, WorldChunk chunk, int sectionIndex, long sectionKey) {
        Pending p = PENDING.computeIfAbsent(world, w -> new Pending());
        p.emptied.put(sectionKey, chunk);
        p.emptiedIndex.put(sectionKey, sectionIndex);
        p.lastTick = world.getServer().getTicks();
    }

    /** Registered once, from the mod's init. */
    public static void register() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_WORLD_TICK.register(DeferredLighting::endTick);
    }

    private static void endTick(ServerWorld world) {
        Pending p;
        synchronized (DeferredLighting.class) {
            p = PENDING.get(world);
            if (p == null || p.lastTick >= world.getServer().getTicks()) return;
            PENDING.remove(world);
        }
        var light = world.getChunkManager().getLightingProvider();
        // section status first, then the checks: both PRE_UPDATE tasks, so one light cycle takes them in this order
        p.emptied.forEach((key, chunk) -> {
            if (chunk.getSection(p.emptiedIndex.get(key)).isEmpty()) {
                light.setSectionStatus(ChunkSectionPos.from(key), true);
            }
        });
        for (BlockPos pos : p.cells) light.checkBlock(pos);
    }

    /** Cells still waiting in {@code world} (tests). */
    public static synchronized int pending(ServerWorld world) {
        Pending p = PENDING.get(world);
        return p == null ? 0 : p.cells.size() + p.emptied.size();
    }
}
