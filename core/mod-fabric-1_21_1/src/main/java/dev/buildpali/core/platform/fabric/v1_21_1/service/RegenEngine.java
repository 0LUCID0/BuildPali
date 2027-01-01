package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;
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

    /** Generation runs on the server thread; keep one command to a bounded amount of it. */
    private static final int MAX_CHUNKS = 64;

    private RegenEngine() {}

    /** @return cells written, or a negative {@code ERR_*} code */
    public static int regenerate(ServerPlayerEntity player) {
        return regenerate(player, null);
    }

    /** @return cells written over {@code boxOverride} (or selection when null), or a negative {@code ERR_*} code */
    public static int regenerate(ServerPlayerEntity player, BlockPos3i[] boxOverride) {
        BlockPos3i min, max;
        Region shape;
        if (boxOverride != null && boxOverride.length == 2) {
            min = BlockPos3i.of(
                Math.min(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.min(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.min(boxOverride[0].getZ(), boxOverride[1].getZ()));
            max = BlockPos3i.of(
                Math.max(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.max(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.max(boxOverride[0].getZ(), boxOverride[1].getZ()));
            shape = null;
        } else {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
            min = sel.getMin();
            max = sel.getMax();
            shape = sel.getActiveRegion();
        }
        int chunks = ((max.getX() >> 4) - (min.getX() >> 4) + 1) * ((max.getZ() >> 4) - (min.getZ() >> 4) + 1);
        if (chunks > MAX_CHUNKS) return ERR_TOO_LARGE;

        ServerWorld world = player.getServerWorld();
        ChunkGenerator generator = world.getChunkManager().getChunkGenerator();
        NoiseConfig noise = world.getChunkManager().getNoiseConfig();
        Registry<Biome> biomes = world.getRegistryManager().get(RegistryKeys.BIOME);
        StructureAccessor structures = world.getStructureAccessor();
        int minY = Math.max(min.getY(), world.getBottomY());
        int maxY = Math.min(max.getY(), world.getTopY() - 1);

        Map<BlockPos3i, Block> writes = new LinkedHashMap<>();
        Map<BlockState, Block> blocks = new HashMap<>();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                ProtoChunk proto = new ProtoChunk(new ChunkPos(cx, cz), UpgradeData.NO_UPGRADE_DATA, world, biomes, null);
                await(world, generator.populateBiomes(noise, Blender.getNoBlending(), structures, proto));
                await(world, generator.populateNoise(Blender.getNoBlending(), noise, structures, proto));
                if (generator instanceof NoiseChunkGenerator noiseGen) {
                    noiseGen.buildSurface(proto, new HeightContext(noiseGen, world), noise, structures,
                            world.getBiomeAccess(), biomes, Blender.getNoBlending());
                }
                int x0 = Math.max(min.getX(), cx << 4), x1 = Math.min(max.getX(), (cx << 4) + 15);
                int z0 = Math.max(min.getZ(), cz << 4), z1 = Math.min(max.getZ(), (cz << 4) + 15);
                BlockPos.Mutable at = new BlockPos.Mutable();
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        for (int y = minY; y <= maxY; y++) {
                            BlockPos3i pos = BlockPos3i.of(x, y, z);
                            if (shape != null && !shape.contains(pos)) continue;
                            BlockState state = proto.getBlockState(at.set(x, y, z));
                            writes.put(pos, blocks.computeIfAbsent(state, s -> new FabricBlockImpl(
                                    Registries.BLOCK.getId(s.getBlock()).toString(), FabricBlockStates.propertiesOf(s))));
                        }
                    }
                }
            }
        }

        if (!SessionEditRunner.allows(player, writes.size())) return REFUSED;
        SessionEditRunner.apply(player, session -> writes.forEach(session::setBlock));
        return writes.size();
    }

    /**
     * Waits for a generation step without blocking the server thread. The step runs on a worker, and noise asks the
     * world for the structure starts around the chunk (StructureWeightSampler -> World.getChunk); from a worker that
     * request is queued back to the server thread, so a plain join() here deadlocked the server whenever those chunks
     * weren't loaded yet (a regen out in fresh terrain). Runs the chunk manager's queued tasks meanwhile, the way
     * vanilla's own main-thread getChunk waits.
     */
    private static <T> T await(ServerWorld world, CompletableFuture<T> step) {
        if (world.getServer().isOnThread()) {
            while (!step.isDone()) {
                if (!world.getChunkManager().executeQueuedTasks()) LockSupport.parkNanos(100_000L);
            }
        }
        return step.join();
    }
}
