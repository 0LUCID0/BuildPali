package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.ReadableContainer;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The loaded part of a world, read by one thread beside the server: chunks are copied a few at a time as they are asked
 * for, and one that is not loaded stays so and reads as air.
 */
public final class LoadedGround implements WorldAccess {

    /** Longest the server copies at a stretch; other commands run in between. */
    private static final long SLICE_NANOS = 2_000_000L;
    private static final BlockState AIR = Blocks.AIR.getDefaultState();
    /** What the world itself answers below and above it. */
    private static final BlockState OUTSIDE = Blocks.VOID_AIR.getDefaultState();

    /** A chunk's sections {@code from} to {@code to}, counted from its lowest; a null block container is all air. */
    private record Copy(int from, int to, PalettedContainer<BlockState>[] blocks, ReadableContainer<RegistryEntry<Biome>>[] biomes) {}

    private static final Copy NOT_LOADED = new Copy(0, -1, null, null);

    private final ServerWorld world;
    private final int minCx, minCz, maxCx, maxCz, from, to, sections, bottomSection;
    private final Long2ObjectOpenHashMap<Copy> copies = new Long2ObjectOpenHashMap<>();
    /** What a chunk that is not loaded reads as. */
    private final Copy air;
    private final BiomeAccess biomes;
    private long lastKey;
    private Copy last;

    /** To read mostly the box from {@code min} to {@code max}; what lies around it is copied when it is asked for. */
    public LoadedGround(ServerWorld world, BlockPos3i min, BlockPos3i max) {
        this.world = world;
        this.sections = world.countVerticalSections();
        this.bottomSection = world.getBottomSectionCoord();
        this.minCx = min.getX() >> 4;
        this.minCz = min.getZ() >> 4;
        this.maxCx = max.getX() >> 4;
        this.maxCz = max.getZ() >> 4;
        this.from = MathHelper.clamp((min.getY() >> 4) - 1 - bottomSection, 0, sections - 1);
        this.to = MathHelper.clamp((max.getY() >> 4) + 1 - bottomSection, 0, sections - 1);
        this.air = empty(0, sections - 1, sections);
        this.biomes = world.getBiomeAccess().withSource(this::storedBiome);
    }

    /** Whether the chunk was loaded when it was copied. */
    public boolean isLoaded(int cx, int cz) {
        return chunk(cx, cz) != NOT_LOADED;
    }

    public BlockState state(int x, int y, int z) {
        int i = (y >> 4) - bottomSection;
        if (i < 0 || i >= sections) return OUTSIDE;
        PalettedContainer<BlockState> section = withSection(x >> 4, z >> 4, i).blocks[i];
        return section == null ? AIR : section.get(x & 15, y & 15, z & 15);
    }

    private Copy withSection(int cx, int cz, int section) {
        Copy copy = chunk(cx, cz);
        if (copy == NOT_LOADED) return air;
        if (section >= copy.from && section <= copy.to) return copy;
        Copy whole = world.getServer().submit(() -> copyOf(cx, cz, 0, sections - 1)).join();
        if (whole == NOT_LOADED) return air;   // unloaded since
        copies.put(ChunkPos.toLong(cx, cz), whole);
        last = whole;
        return whole;
    }

    @SuppressWarnings("unchecked")
    private static Copy empty(int from, int to, int sections) {
        return new Copy(from, to, new PalettedContainer[sections], new ReadableContainer[sections]);
    }

    private Copy chunk(int cx, int cz) {
        long key = ChunkPos.toLong(cx, cz);
        if (last != null && lastKey == key) return last;
        Copy copy = copies.get(key);
        if (copy == null) {
            world.getServer().submit(() -> copyFrom(cx, cz)).join();
            copy = copies.get(key);
        }
        lastKey = key;
        last = copy;
        return copy;
    }

    /** Copies the chunk and, when it is in the box, those after it (along z, then x) until the slice is used up; server thread. */
    private void copyFrom(int cx, int cz) {
        boolean inBox = cx >= minCx && cx <= maxCx && cz >= minCz && cz <= maxCz;
        long end = System.nanoTime() + SLICE_NANOS;
        do {
            long key = ChunkPos.toLong(cx, cz);
            if (!copies.containsKey(key)) copies.put(key, copyOf(cx, cz, from, to));
            if (++cz > maxCz) {
                cz = minCz;
                cx++;
            }
        } while (inBox && cx <= maxCx && System.nanoTime() < end);
    }

    private Copy copyOf(int cx, int cz, int from, int to) {
        WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
        if (chunk == null) return NOT_LOADED;
        Copy copy = empty(from, to, sections);
        for (int i = from; i <= to; i++) {
            ChunkSection section = chunk.getSection(i);
            if (!section.isEmpty()) copy.blocks[i] = section.getBlockStateContainer().copy();
            copy.biomes[i] = section.getBiomeContainer() instanceof PalettedContainer<RegistryEntry<Biome>> own
                ? own.copy() : section.getBiomeContainer();
        }
        return copy;
    }

    /** As a chunk answers it, and the generator where none is loaded. */
    private RegistryEntry<Biome> storedBiome(int bx, int by, int bz) {
        int y = MathHelper.clamp(by, bottomSection << 2, ((bottomSection + sections) << 2) - 1);
        int i = (y >> 2) - bottomSection;
        ReadableContainer<RegistryEntry<Biome>> section = withSection(bx >> 2, bz >> 2, i).biomes[i];
        return section == null ? world.getGeneratorStoredBiome(bx, by, bz) : section.get(bx & 3, y & 3, bz & 3);
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        return FabricWorldAccess.blockOf(state(pos.getX(), pos.getY(), pos.getZ()), null);
    }

    @Override
    public String getBiome(BlockPos3i pos) {
        return biomes.getBiome(new BlockPos(pos.getX(), pos.getY(), pos.getZ())).getKey().map(k -> k.getValue().toString()).orElse(null);
    }

    @Override
    public int lowestY() {
        return world.getBottomY();
    }

    /** The light of now, not of the copy: the game answers it on any thread, and 0 where no chunk is loaded. */
    @Override
    public int getBlockLight(BlockPos3i pos) {
        return world.getLightLevel(LightType.BLOCK, new BlockPos(pos.getX(), pos.getY(), pos.getZ()));
    }

    @Override
    public int getSkyLight(BlockPos3i pos) {
        return world.getLightLevel(LightType.SKY, new BlockPos(pos.getX(), pos.getY(), pos.getZ()));
    }

    @Override
    public String getWorldName() {
        return world.getRegistryKey().getValue().toString();
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        throw new UnsupportedOperationException("a copy to read from");
    }

    @Override
    public void flush() {}
}
