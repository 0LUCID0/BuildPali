package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.core.platform.fabric.v1_21_1.world.OverlayStructureWorld;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.OreFeature;
import net.minecraft.world.gen.structure.Structure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import dev.buildpali.api.world.Block;

/**
 * {@code /bp gen feature} and {@code /bp gen structure} — WorldEdit's /feature and
 * /structure: any vanilla configured feature (the trees, huge mushrooms, flower patches,
 * geodes, fossils the world generator uses) or structure (villages, igloos, ruined portals,
 * shipwrecks ...) placed at a position. Generation runs into an {@link OverlayStructureWorld}
 * and the result is written through the player's session, so it is undone like any edit.
 */
public final class VanillaGeneration {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-vanilla-gen");

    /** Generation runs on the server thread; a village is about 10×10 chunks. */
    public static final int MAX_STRUCTURE_CHUNKS = 256;

    private VanillaGeneration() {}

    /** The configured feature called {@code id}, or null. */
    public static ConfiguredFeature<?, ?> feature(ServerWorld world, Identifier id) {
        return world.getRegistryManager().get(RegistryKeys.CONFIGURED_FEATURE).get(id);
    }

    /** Ores write chunk sections directly, past any world view: nothing could undo them. */
    public static boolean writesChunksDirectly(ConfiguredFeature<?, ?> feature) {
        return feature.getDecoratedFeatures().anyMatch(f -> f.feature() instanceof OreFeature);
    }

    public static int placeFeature(ServerPlayerEntity player, Identifier id, BlockPos at) {
        ServerWorld world = player.getServerWorld();
        ConfiguredFeature<?, ?> feature = feature(world, id);
        if (feature == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.feature.unknown", "id", String.valueOf(id)), false);
            return 0;
        }
        if (writesChunksDirectly(feature)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.feature.ore", "id", id.toString()), false);
            return 0;
        }
        BlockPos origin = at.toImmutable();
        SessionEditRunner.apply(player, session -> {
            OverlayStructureWorld overlay = new OverlayStructureWorld(world);
            boolean placed;
            try {
                placed = feature.generate(overlay, world.getChunkManager().getChunkGenerator(), world.getRandom(), origin);
            } catch (RuntimeException e) {
                LOGGER.warn("feature {} failed at {}", id, origin, e);
                placed = false;
            }
            int written = placed ? copyInto(session, overlay, world) : 0;
            player.sendMessage(written > 0
                ? BuildPaliCoreFabricMod.msg("msg.gen.feature.done", "id", id.toString(), "count", String.valueOf(written))
                : BuildPaliCoreFabricMod.msg("msg.gen.feature.failed", "id", id.toString()), false);
        });
        return 1;
    }

    public static int placeStructure(ServerPlayerEntity player, Identifier id, BlockPos at) {
        ServerWorld world = player.getServerWorld();
        Structure structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(id);
        if (structure == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.structure.unknown", "id", String.valueOf(id)), false);
            return 0;
        }
        BlockPos origin = at.toImmutable();
        SessionEditRunner.apply(player, session -> {
            StructureRun run = generateStructure(world, id, structure, origin);
            if (run.failure() != null) {
                player.sendMessage(run.failure().equals("too_big")
                    ? BuildPaliCoreFabricMod.msg("msg.gen.structure.too_big", "id", id.toString(),
                        "chunks", String.valueOf(run.chunks()), "max", String.valueOf(MAX_STRUCTURE_CHUNKS))
                    : BuildPaliCoreFabricMod.msg("msg.gen.structure.failed", "id", id.toString()), false);
                return;
            }
            BlockBox box = run.box();
            int written = copyInto(session, run.overlay(), world);
            player.sendMessage(written > 0
                ? BuildPaliCoreFabricMod.msg("msg.gen.structure.done", "id", id.toString(), "count", String.valueOf(written),
                    "min", box.getMinX() + " " + box.getMinY() + " " + box.getMinZ(),
                    "max", box.getMaxX() + " " + box.getMaxY() + " " + box.getMaxZ())
                : BuildPaliCoreFabricMod.msg("msg.gen.structure.failed", "id", id.toString()), false);
        });
        return 1;
    }

    /** A structure generated into an overlay; {@code failure} is null, "failed" or "too_big". */
    public record StructureRun(OverlayStructureWorld overlay, BlockBox box, int chunks, String failure) {}

    /**
     * {@code structure} as it would start in {@code origin}'s chunk — what /place structure does,
     * in any biome — generated into a fresh {@link OverlayStructureWorld}.
     */
    public static StructureRun generateStructure(ServerWorld world, Identifier id, Structure structure, BlockPos origin) {
        ChunkGenerator generator = world.getChunkManager().getChunkGenerator();
        StructureStart start;
        try {
            start = structure.createStructureStart(world.getRegistryManager(), generator, generator.getBiomeSource(),
                world.getChunkManager().getNoiseConfig(), world.getStructureTemplateManager(), world.getSeed(),
                new ChunkPos(origin), 0, world, biome -> true);
        } catch (RuntimeException e) {
            LOGGER.warn("structure {} failed at {}", id, origin, e);
            start = null;
        }
        if (start == null || !start.hasChildren()) return new StructureRun(null, null, 0, "failed");
        BlockBox box = start.getBoundingBox();
        int cx0 = box.getMinX() >> 4, cz0 = box.getMinZ() >> 4, cx1 = box.getMaxX() >> 4, cz1 = box.getMaxZ() >> 4;
        int chunks = (cx1 - cx0 + 1) * (cz1 - cz0 + 1);
        if (chunks > MAX_STRUCTURE_CHUNKS) return new StructureRun(null, box, chunks, "too_big");
        OverlayStructureWorld overlay = new OverlayStructureWorld(world);
        try {
            for (int cx = cx0; cx <= cx1; cx++) {
                for (int cz = cz0; cz <= cz1; cz++) {
                    ChunkPos chunk = new ChunkPos(cx, cz);
                    start.place(overlay, world.getStructureAccessor(), generator, world.getRandom(),
                        new BlockBox(chunk.getStartX(), world.getBottomY(), chunk.getStartZ(),
                            chunk.getEndX(), world.getTopY(), chunk.getEndZ()), chunk);
                }
            }
        } catch (RuntimeException e) {
            LOGGER.warn("structure {} failed while placing at {}", id, origin, e);
            return new StructureRun(null, box, chunks, "failed");
        }
        return new StructureRun(overlay, box, chunks, null);
    }

    /** The structure called {@code id}, or null. */
    public static Structure structure(ServerWorld world, Identifier id) {
        return world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(id);
    }

    private static int copyInto(AsyncEditSession session, OverlayStructureWorld overlay, ServerWorld world) {
        return writeChanges(overlay, world, session::setBlock);
    }

    /** Hands {@code sink} the overlay's cells that differ from the world; returns how many. */
    public static int writeChanges(OverlayStructureWorld overlay, ServerWorld world,
                                   java.util.function.BiConsumer<BlockPos3i, Block> sink) {
        Map<BlockState, Map<String, String>> props = new java.util.HashMap<>();
        int written = 0;
        for (Map.Entry<BlockPos, BlockState> e : overlay.states().entrySet()) {
            BlockPos pos = e.getKey();
            BlockState state = e.getValue();
            NbtCompound nbt = overlay.blockEntityNbt(pos);
            if (nbt == null && world.getBlockState(pos) == state) continue;   // written back unchanged
            sink.accept(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()),
                new PlatformBlock(Registries.BLOCK.getId(state.getBlock()).toString(),
                    props.computeIfAbsent(state, FabricBlockStates::propertiesOf), nbt));
            written++;
        }
        return written;
    }
}
