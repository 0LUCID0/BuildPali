package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import java.util.Collection;
import java.util.HashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Biome painting that undoes. Biomes are stored per 4x4x4 cell; each painted cell's old
 * biome is kept in a {@link ChangeSet} recorded to the player's history, so undo puts it
 * back and redo paints it again. Runs on the server thread (chunk biome containers are not
 * safe to write from anywhere else) and sends the new biomes to the players watching, as
 * vanilla /fillbiome does.
 */
public final class BiomeEdits {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-editor-actions");

    private BiomeEdits() {}

    /** One cell: quart coordinates (block >> 2) and its biome before and after. */
    private record Cell(int qx, int qy, int qz, RegistryEntry<Biome> before, RegistryEntry<Biome> after) {}

    /**
     * Paints {@code biome} over the cells touching [min, max] (block coordinates, inclusive).
     *
     * @return the change (null when no cell changed); the caller records it
     */
    public static ChangeSet paint(ServerWorld world, String sourceId, BlockPos3i min, BlockPos3i max, RegistryEntry<Biome> biome) {
        int bottom = world.getBottomY() >> 2, top = (world.getTopY() - 1) >> 2;
        List<Cell> cells = new ArrayList<>();
        Map<Long, Chunk> touched = new LinkedHashMap<>();
        for (int qx = min.getX() >> 2; qx <= max.getX() >> 2; qx++) {
            for (int qz = min.getZ() >> 2; qz <= max.getZ() >> 2; qz++) {
                WorldChunk chunk = world.getChunk(qx >> 2, qz >> 2);
                for (int qy = Math.max(bottom, min.getY() >> 2); qy <= Math.min(top, max.getY() >> 2); qy++) {
                    RegistryEntry<Biome> before = set(chunk, qx, qy, qz, biome);
                    if (before != null && !before.equals(biome)) {
                        cells.add(new Cell(qx, qy, qz, before, biome));
                        touched.putIfAbsent(chunk.getPos().toLong(), chunk);
                    }
                }
            }
        }
        if (cells.isEmpty()) return null;
        resync(world, touched.values());
        return new BiomeChangeSet(world, sourceId, cells);
    }

    /**
     * Paints each position's biome (FAWE's $biome pattern: block coordinates → biome id), cell by
     * cell (a cell takes the last biome given in it). Unknown biome ids are skipped.
     *
     * @return the change (null when no cell changed); the caller records it
     */
    public static ChangeSet paintAt(ServerWorld world, String sourceId, Map<BlockPos3i, String> biomes) {
        var registry = world.getRegistryManager().get(RegistryKeys.BIOME);
        int bottom = world.getBottomY() >> 2, top = (world.getTopY() - 1) >> 2;
        Map<Long, RegistryEntry<Biome>> byCell = new LinkedHashMap<>();
        Map<String, RegistryEntry<Biome>> entries = new HashMap<>();
        for (Map.Entry<BlockPos3i, String> e : biomes.entrySet()) {
            RegistryEntry<Biome> biome = entries.computeIfAbsent(e.getValue(), id -> {
                Identifier ident = Identifier.tryParse(id);
                return ident == null ? null : registry.getEntry(ident).map(x -> (RegistryEntry<Biome>) x).orElse(null);
            });
            int qy = e.getKey().getY() >> 2;
            if (biome == null || qy < bottom || qy > top) continue;
            byCell.put(BlockPos.asLong(e.getKey().getX() >> 2, qy, e.getKey().getZ() >> 2), biome);
        }
        List<Cell> cells = new ArrayList<>();
        Map<Long, Chunk> touched = new LinkedHashMap<>();
        for (Map.Entry<Long, RegistryEntry<Biome>> c : byCell.entrySet()) {
            int qx = BlockPos.unpackLongX(c.getKey());
            int qy = BlockPos.unpackLongY(c.getKey());
            int qz = BlockPos.unpackLongZ(c.getKey());
            WorldChunk chunk = world.getChunk(qx >> 2, qz >> 2);
            RegistryEntry<Biome> before = set(chunk, qx, qy, qz, c.getValue());
            if (before != null && !before.equals(c.getValue())) {
                cells.add(new Cell(qx, qy, qz, before, c.getValue()));
                touched.putIfAbsent(chunk.getPos().toLong(), chunk);
            }
        }
        if (cells.isEmpty()) return null;
        resync(world, touched.values());
        return new BiomeChangeSet(world, sourceId, cells);
    }

    /** Sets one cell, returning what it held (null if the section can't be written). */
    @SuppressWarnings("unchecked")
    private static RegistryEntry<Biome> set(WorldChunk chunk, int qx, int qy, int qz, RegistryEntry<Biome> biome) {
        int section = chunk.getSectionIndex(qy << 2);
        if (section < 0 || section >= chunk.countVerticalSections()) return null;
        if (!(chunk.getSection(section).getBiomeContainer() instanceof PalettedContainer<?> pc)) return null;
        RegistryEntry<Biome> before = ((PalettedContainer<RegistryEntry<Biome>>) pc).swap(qx & 3, qy & 3, qz & 3, biome);
        chunk.setNeedsSaving(true);
        return before;
    }

    private static void resync(ServerWorld world, Collection<Chunk> chunks) {
        try {
            world.getChunkManager().chunkLoadingManager.sendChunkBiomePackets(new ArrayList<>(chunks));
        } catch (Throwable failure) {
            LOG.debug("Could not resend the biomes of edited chunks", failure);
        }
    }

    /** The recorded paint: revert writes each cell's old biome, apply its new one. */
    private static final class BiomeChangeSet implements ChangeSet {
        private final String id = EditIds.next();

        @Override public String getId() { return id; }

        private final ServerWorld world;
        private final String sourceId;
        private final List<Cell> cells;
        private final long time = System.currentTimeMillis();

        BiomeChangeSet(ServerWorld world, String sourceId, List<Cell> cells) {
            this.world = world;
            this.sourceId = sourceId;
            this.cells = cells;
        }

        @Override public int size() { return cells.size(); }
        @Override public void apply(WorldAccess ignored) { write(false); }
        @Override public void revert(WorldAccess ignored) { write(true); }
        @Override public long getTimestampMillis() { return time; }
        @Override public String getDescription() { return "Paint biome"; }
        @Override public String getSourceId() { return sourceId; }

        private void write(boolean undo) {
            Runnable run = () -> {
                Map<Long, Chunk> touched = new LinkedHashMap<>();
                for (Cell c : cells) {
                    WorldChunk chunk = world.getChunk(c.qx() >> 2, c.qz() >> 2);
                    set(chunk, c.qx(), c.qy(), c.qz(), undo ? c.before() : c.after());
                    touched.putIfAbsent(chunk.getPos().toLong(), chunk);
                }
                resync(world, touched.values());
            };
            var server = world.getServer();
            if (server.isOnThread()) run.run();
            else server.execute(run);
        }
    }
}
