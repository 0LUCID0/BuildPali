package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Rechecks light in a snapshot of a dimension's loaded chunks without loading chunks or blocking the server tick. */
public final class WorldRelight {
    private static final int CHECKS_PER_BATCH = 2048;
    /** Chunks handed to a Starlight engine (ScalableLux, Moonrise) at a time; the next batch waits for these. */
    private static final int STARLIGHT_CHUNKS_PER_BATCH = 64;
    private static final Map<ServerWorld, Set<ChunkPos>> LOADED = new HashMap<>();
    private static final Map<ServerWorld, WorldRelight> JOBS = new HashMap<>();

    private final ServerCommandSource source;
    private final LinkedHashSet<ChunkPos> remaining;
    private final int total;
    private int nextBlock;
    private int completed;
    private CompletableFuture<?> lastBatch = CompletableFuture.completedFuture(null);

    private WorldRelight(ServerCommandSource source, Set<ChunkPos> loaded) {
        this.source = source;
        this.remaining = new LinkedHashSet<>(loaded);
        this.total = remaining.size();
    }

    public static void register() {
        ServerChunkEvents.CHUNK_LOAD.register((world, chunk) ->
            LOADED.computeIfAbsent(world, ignored -> new LinkedHashSet<>()).add(chunk.getPos()));
        ServerChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
            ChunkPos pos = chunk.getPos();
            Set<ChunkPos> loaded = LOADED.get(world);
            if (loaded != null) loaded.remove(pos);
            WorldRelight job = JOBS.get(world);
            if (job != null && !job.remaining.isEmpty()) {
                if (pos.equals(job.remaining.getFirst())) job.nextBlock = 0;
                job.remaining.remove(pos);
            }
        });
        ServerWorldEvents.UNLOAD.register((server, world) -> {
            LOADED.remove(world);
            JOBS.remove(world);
        });
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            WorldRelight job = JOBS.get(world);
            if (job != null && job.tick(world)) JOBS.remove(world);
        });
    }

    public static int start(ServerCommandSource source) {
        ServerWorld world = source.getWorld();
        if (JOBS.containsKey(world)) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.world.relight.busy"));
            return 0;
        }
        WorldRelight job = new WorldRelight(source, LOADED.getOrDefault(world, Set.of()));
        JOBS.put(world, job);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.world.relight.start", "count", job.total), false);
        return 1;
    }

    private boolean tick(ServerWorld world) {
        boolean bulk = StarlightChunkRelighter.isAvailable(world);
        if (!lastBatch.isDone() || bulk && StarlightChunkRelighter.hasPending(world)) return false;
        if (lastBatch.isCompletedExceptionally()) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.world.relight.failed"));
            return true;
        }
        if (remaining.isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.world.relight.done",
                "done", completed, "skipped", total - completed), false);
            return true;
        }
        if (bulk) {
            for (int i = 0; i < STARLIGHT_CHUNKS_PER_BATCH && !remaining.isEmpty(); i++) {
                ChunkPos chunk = remaining.removeFirst();
                StarlightChunkRelighter.markChunkDirty(world, chunk.x, chunk.z, 0, 0, 15, 15);
                completed++;
            }
            return false;
        }
        ChunkPos chunk = remaining.getFirst();
        int volume = world.getHeight() * 256;
        int end = Math.min(nextBlock + CHECKS_PER_BATCH, volume);
        var lighting = world.getChunkManager().getLightingProvider();
        for (; nextBlock < end; nextBlock++) {
            int x = chunk.getStartX() + (nextBlock & 15);
            int z = chunk.getStartZ() + ((nextBlock >> 4) & 15);
            lighting.checkBlock(new BlockPos(x, world.getBottomY() + (nextBlock >> 8), z));
        }
        // Wait for the lighting worker to drain this chunk's checks before submitting another batch. Starlight engines
        // throw on enqueue: one without the bulk methods BuildPali knows gets a batch of checks each tick instead.
        if (!StarlightChunkRelighter.isStarlightEngine(world)) lastBatch = lighting.enqueue(chunk.x, chunk.z);
        if (nextBlock == volume) {
            remaining.removeFirst();
            nextBlock = 0;
            completed++;
        }
        return false;
    }
}
