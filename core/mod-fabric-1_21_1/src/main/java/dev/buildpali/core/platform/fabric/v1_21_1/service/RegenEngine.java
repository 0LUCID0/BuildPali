package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.HeldResult;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.EditJob;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ProtoChunk;
import net.minecraft.world.chunk.UpgradeData;
import net.minecraft.world.gen.HeightContext;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.HashMap;

/**
 * {@code /bp edit regenerate}: puts the selection back to what the world's generator makes
 * there — terrain shape, stone layers, aquifers and noise caves, biome surface (grass,
 * sand, snow). Each affected chunk is generated into a scratch {@link ProtoChunk}
 * (biomes, noise, surface) and the selection's cells are copied from it through the
 * normal session, so a regen is undoable like any edit.
 *
 * <p>Not regenerated: features and structures (trees, ores, flowers, villages) — they
 * are placed across neighbouring chunks in a later generation step.</p>
 */
public final class RegenEngine {

    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_TOO_LARGE = -2;
    /** The player's group forbids it; they are told. */
    public static final int REFUSED = -3;

    private static final int MAX_CHUNKS = 64;

    private RegenEngine() {}

    /** The cells to put back: a box, and when {@code shape} isn't null only those in it. */
    private record Area(BlockPos3i min, BlockPos3i max, Region shape) {
        boolean has(BlockPos3i pos) {
            return shape == null || shape.contains(pos);
        }
    }

    /**
     * Starts or queues the edit over {@code box} (the selection when null).
     *
     * @return 0, or a negative {@code ERR_*} code; the player reads the number of cells when it is done
     */
    public static int regenerate(ServerCommandSource source, ServerPlayerEntity player, BlockPos3i[] box) {
        ServerWorld world = player.getServerWorld();
        String playerId = player.getUuidAsString();
        Area area;
        if (box != null && box.length == 2) {
            area = area(world, box[0], box[1], null);
        } else {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
            if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
            area = area(world, sel.getMin(), sel.getMax(), sel.getActiveRegion());
        }
        BlockPos3i min = area.min, max = area.max;
        long chunks = ((max.getX() >> 4) - (min.getX() >> 4) + 1L) * ((max.getZ() >> 4) - (min.getZ() >> 4) + 1L);
        if (chunks > MAX_CHUNKS) return ERR_TOO_LARGE;
        long cells = (max.getX() - min.getX() + 1L) * (max.getZ() - min.getZ() + 1L) * Math.max(0, max.getY() - min.getY() + 1L);
        if (!SessionEditRunner.allows(player, area.shape == null ? (int) cells : 0)) return REFUSED;

        int limit = EditLimits.of(player).maxBlocksPerEdit();
        long seed = SessionEditRunner.seedFor(playerId);
        var selectionBefore = UnifiedHistoryService.snapshot(playerId);
        HeldResult held = HeldResult.startOf(source);
        PlayerWorkQueue jobs = PlayerWorkQueue.getOrCreate(playerId);
        JobFootprint footprint = JobFootprint.box(world.getRegistryKey().getValue().toString(), min.getX(), min.getY(), min.getZ(),
            max.getX(), max.getY(), max.getZ(), 0);
        jobs.startJob(footprint, "regenerate", cells, slot -> {
            UnifiedHistoryService.jobStarting(playerId, selectionBefore);
            CompletableFuture.runAsync(() -> {
                EditJob job;
                try {
                    job = EditJob.start(source, player, world, jobs, slot, EditJob.newId(player), held, "regenerate");
                } catch (Throwable e) {   // an Error too: a job that never frees its place stops the player's queue
                    slot.release();
                    throw e;
                }
                try {
                    run(job, SessionEditRunner.session(playerId, job.queue, job.world, seed), world, area, (int) cells, limit);
                } catch (CancellationException e) {
                    job.done(0, null);
                } catch (Throwable e) {
                    job.failed(e);
                }
            });
        });
        return 0;
    }

    private static Area area(ServerWorld world, BlockPos3i a, BlockPos3i b, Region shape) {
        return new Area(
            BlockPos3i.of(Math.min(a.getX(), b.getX()), Math.max(Math.min(a.getY(), b.getY()), world.getBottomY()), Math.min(a.getZ(), b.getZ())),
            BlockPos3i.of(Math.max(a.getX(), b.getX()), Math.min(Math.max(a.getY(), b.getY()), world.getTopY() - 1), Math.max(a.getZ(), b.getZ())),
            shape);
    }

    /** Makes the chunks one after the other and writes each one's cells; off the server thread. */
    private static void run(EditJob job, AsyncEditSession session, ServerWorld world, Area area, int cells, int limit) {
        BlockPos3i min = area.min, max = area.max;
        if (area.shape != null) {
            int count = 0;
            for (int x = min.getX(); x <= max.getX(); x++) {
                job.stopIfCancelled();
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    for (int y = min.getY(); y <= max.getY(); y++) if (area.has(BlockPos3i.of(x, y, z))) count++;
                }
            }
            cells = count;
            if (cells > limit) {
                job.refused(BuildPaliCoreFabricMod.msg("msg.limit.blocks", "blocks", String.valueOf(cells), "max", String.valueOf(limit)));
                return;
            }
        }
        job.expect(cells);
        Map<BlockState, Block> blocks = new HashMap<>();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                job.stopIfCancelled();
                ProtoChunk made = generate(world, new ChunkPos(cx, cz));
                BlockPos.Mutable at = new BlockPos.Mutable();
                for (int x = Math.max(min.getX(), cx << 4); x <= Math.min(max.getX(), (cx << 4) + 15); x++) {
                    for (int z = Math.max(min.getZ(), cz << 4); z <= Math.min(max.getZ(), (cz << 4) + 15); z++) {
                        for (int y = min.getY(); y <= max.getY(); y++) {
                            BlockPos3i pos = BlockPos3i.of(x, y, z);
                            if (!area.has(pos)) continue;
                            session.setBlock(pos, blocks.computeIfAbsent(made.getBlockState(at.set(x, y, z)), s -> new FabricBlockImpl(
                                    Registries.BLOCK.getId(s.getBlock()).toString(), FabricBlockStates.propertiesOf(s))));
                        }
                    }
                }
            }
        }
        int written = cells;
        session.commit().whenComplete((r, e) -> {
            if (e != null) job.failed(e);
            else job.done(written, BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(written)));
        });
    }

    /**
     * One chunk as the world's generator makes it. It waits, so never on the server thread: noise asks the world for the
     * structure starts around the chunk, and the surface for the biomes beside it; both are answered by the server
     * thread, which has to be free for that. The surface is made there, one chunk at a time between its other work, as
     * it reads the world block by block.
     */
    private static ProtoChunk generate(ServerWorld world, ChunkPos at) {
        ChunkGenerator generator = world.getChunkManager().getChunkGenerator();
        NoiseConfig noise = world.getChunkManager().getNoiseConfig();
        Registry<Biome> biomes = world.getRegistryManager().get(RegistryKeys.BIOME);
        StructureAccessor structures = world.getStructureAccessor();
        ProtoChunk chunk = new ProtoChunk(at, UpgradeData.NO_UPGRADE_DATA, world, biomes, null);
        generator.populateBiomes(noise, Blender.getNoBlending(), structures, chunk).join();
        generator.populateNoise(Blender.getNoBlending(), noise, structures, chunk).join();
        if (generator instanceof NoiseChunkGenerator noiseGen) {
            world.getServer().submit(() -> noiseGen.buildSurface(chunk, new HeightContext(noiseGen, world), noise, structures,
                world.getBiomeAccess(), biomes, Blender.getNoBlending())).join();
        }
        return chunk;
    }
}
