package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.core.logic.edit.operation.ChunkUpdatePacer;
import dev.buildpali.core.logic.edit.operation.ClientUpdateBudget;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.ChunkHolderLookupInvoker;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.ChunkDataSenderAccessor;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.ChunkHolderUpdatesAccessor;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter;
import dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter;
import it.unimi.dsi.fastutil.shorts.ShortOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Per-world coordinator that drains queued section deltas to watching players closest-first within per-tick caps.
 */
public final class FabricChunkUpdatePacer {

    // BuildPaliMixinPlugin skips this accessor on Moonrise. Even instanceof would load the disabled mixin.
    private static final boolean DIRECT_SECTION_UPDATES = !FabricLoader.getInstance().isModLoaded("moonrise");
    private static final Map<ServerWorld, ChunkUpdatePacer> PACERS = new WeakHashMap<>();

    private FabricChunkUpdatePacer() {}

    public static void register() {
        ServerTickEvents.START_WORLD_TICK.register(FabricChunkUpdatePacer::onWorldTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAll());
    }

    private static synchronized ChunkUpdatePacer pacerFor(ServerWorld world) {
        return PACERS.computeIfAbsent(world, w -> new ChunkUpdatePacer());
    }

    private static long currentTick(ServerWorld world) {
        return world.getServer() != null ? world.getServer().getTicks() : world.getTime();
    }

    public static void markSectionFull(ServerWorld world, int cx, int cz, int sectionIndex) {
        pacerFor(world).markSectionFull(cx, cz, sectionIndex, currentTick(world));
    }

    public static void markSectionRangeFull(ServerWorld world, int cx, int cz, int minSectionIndex, int maxSectionIndex) {
        pacerFor(world).markSectionRangeFull(cx, cz, minSectionIndex, maxSectionIndex, currentTick(world));
    }

    public static ChunkUpdatePacer.SectionDelta acquireSectionDelta(ServerWorld world, int cx, int cz, int sectionIndex) {
        return pacerFor(world).acquireSectionDelta(cx, cz, sectionIndex, currentTick(world));
    }

    public static void markLocalBlock(ServerWorld world, int cx, int cz, int sectionIndex, short packedLocal) {
        pacerFor(world).markLocalBlock(cx, cz, sectionIndex, packedLocal, currentTick(world));
    }

    public static synchronized int pendingChunks(ServerWorld world) {
        ChunkUpdatePacer pacer = PACERS.get(world);
        return pacer == null ? 0 : pacer.pendingChunkCount();
    }

    public static synchronized void clearAll() {
        for (ChunkUpdatePacer pacer : PACERS.values()) {
            pacer.clear();
        }
        PACERS.clear();
    }

    private static void onWorldTick(ServerWorld world) {
        ChunkUpdatePacer pacer;
        synchronized (FabricChunkUpdatePacer.class) {
            pacer = PACERS.get(world);
        }
        if (pacer == null || pacer.pendingChunkCount() == 0) {
            return;
        }
        BuildPaliConfig cfg = BuildPaliCoreFabricMod.getConfig();
        int ceilingChunks = cfg != null ? cfg.getMaxClientChunksPerTick() : ClientUpdateBudget.DEFAULT_CHUNKS_PER_TICK;
        int ceilingBytes = cfg != null ? cfg.getMaxClientBytesPerTick() : ClientUpdateBudget.DEFAULT_BYTES_PER_TICK;
        int maxChunks = ClientUpdateBudget.effectiveChunks(ceilingChunks, slowestClientRate(world));
        int maxBytes = ClientUpdateBudget.effectiveBytes(ceilingBytes, ceilingChunks, maxChunks);
        boolean lightBusy = world.getChunkManager().getLightingProvider().hasUpdates()
            || DeferredLighting.pending(world) > 0
            || VanillaBulkRelighter.hasPending(world);
        // A bulk relight finishes chunk by chunk: the ones already lit go out while the rest are computed.
        ChunkUpdatePacer.LightQuery light = lightBusy ? (cx, cz) -> true
            : StarlightChunkRelighter.hasPending(world) ? (cx, cz) -> StarlightChunkRelighter.isChunkPending(world, cx, cz)
            : (cx, cz) -> false;
        long tick = currentTick(world);
        var clm = world.getChunkManager().chunkLoadingManager;
        Map<Long, List<ServerPlayerEntity>> watcherCache = new HashMap<>();

        ChunkUpdatePacer.WatcherQuery query = new ChunkUpdatePacer.WatcherQuery() {
            private List<ServerPlayerEntity> watchers(int cx, int cz) {
                long key = ChunkPos.toLong(cx, cz);
                return watcherCache.computeIfAbsent(key, k -> clm.getPlayersWatchingChunk(new ChunkPos(cx, cz), false));
            }

            @Override
            public int watcherCount(int cx, int cz) {
                return watchers(cx, cz).size();
            }

            @Override
            public long minSquaredChunkDistance(int cx, int cz) {
                long best = Long.MAX_VALUE;
                for (ServerPlayerEntity player : watchers(cx, cz)) {
                    ChunkPos pc = player.getChunkPos();
                    long dx = (long) cx - pc.x;
                    long dz = (long) cz - pc.z;
                    long d2 = dx * dx + dz * dz;
                    if (d2 < best) {
                        best = d2;
                    }
                }
                return best;
            }
        };

        pacer.drainTick(tick, light, maxChunks, maxBytes, ClientUpdateBudget.DEFAULT_LIGHT_WAIT_TICKS,
            query, pending -> flushChunk(world, pending,
                watcherCache.get(ChunkPos.toLong(pending.cx(), pending.cz()))));
    }

    /**
     * Lowest chunks-per-tick rate a player in {@code world} reported to vanilla's chunk batching; NaN when no player has
     * acknowledged a batch yet (vanilla raises the unacknowledged-batch limit above 1 on the first acknowledgement).
     */
    public static float slowestClientRate(ServerWorld world) {
        float slowest = Float.NaN;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.networkHandler == null) continue;
            ChunkDataSenderAccessor sender = (ChunkDataSenderAccessor) player.networkHandler.chunkDataSender;
            if (sender.buildpali$getMaxUnacknowledgedBatches() <= 1) continue;
            float rate = sender.buildpali$getDesiredBatchSize();
            if (Float.isNaN(slowest) || rate < slowest) slowest = rate;
        }
        return slowest;
    }

    private static void flushChunk(ServerWorld world, ChunkUpdatePacer.PendingChunk pending,
                                   List<ServerPlayerEntity> watchers) {
        WorldChunk chunk = world.getChunkManager().getWorldChunk(pending.cx(), pending.cz());
        if (chunk == null) {
            return;
        }
        if (pending.shouldSendFullChunk()) {
            if (!watchers.isEmpty()) {
                ChunkDataS2CPacket packet = new ChunkDataS2CPacket(
                    chunk, world.getChunkManager().getLightingProvider(), null, null);
                for (ServerPlayerEntity player : watchers) {
                    player.networkHandler.sendPacket(packet);
                }
            }
            return;
        }
        ChunkHolder holder = ((ChunkHolderLookupInvoker) world.getChunkManager())
            .buildpali$getChunkHolder(ChunkPos.toLong(pending.cx(), pending.cz()));
        if (holder == null) {
            return;
        }

        int bottomY = world.getBottomY();
        int topY = world.getTopY();
        int baseX = pending.cx() << 4;
        int baseZ = pending.cz() << 4;
        BlockPos.Mutable bp = new BlockPos.Mutable();

        if (DIRECT_SECTION_UPDATES && holder instanceof ChunkHolderUpdatesAccessor acc) {
            ShortSet[] bySection = acc.buildpali$getBlockUpdatesBySection();
            if (bySection != null) {
                boolean any = false;
                for (Map.Entry<Integer, ChunkUpdatePacer.SectionDelta> entry : pending.sections().entrySet()) {
                    int si = entry.getKey();
                    if (si < 0 || si >= bySection.length) {
                        continue;
                    }
                    ChunkUpdatePacer.SectionDelta delta = entry.getValue();
                    if (delta.isFull()) {
                        bySection[si] = FullSectionShortSet.INSTANCE;
                    } else if (bySection[si] != FullSectionShortSet.INSTANCE) {
                        ShortSet set = bySection[si];
                        if (set == null) {
                            set = new ShortOpenHashSet();
                            bySection[si] = set;
                        }
                        final ShortSet target = set;
                        delta.forEachLocal(target::add);
                    }
                    any = true;
                }
                if (any) {
                    acc.buildpali$setPendingBlockUpdates(true);
                    holder.flushUpdates(chunk);
                }
                return;
            }
        }

        for (Map.Entry<Integer, ChunkUpdatePacer.SectionDelta> entry : pending.sections().entrySet()) {
            int si = entry.getKey();
            int baseY = chunk.sectionIndexToCoord(si) << 4;
            if (baseY + 15 < bottomY || baseY >= topY) {
                continue;
            }
            entry.getValue().forEachLocal(p -> {
                int lx = (p >>> 8) & 15;
                int lz = (p >>> 4) & 15;
                int ly = p & 15;
                bp.set(baseX + lx, baseY + ly, baseZ + lz);
                holder.markForBlockUpdate(bp);
            });
        }
        holder.flushUpdates(chunk);
    }
}
