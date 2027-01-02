package dev.buildpali.core.platform.fabric.v1_21_1.service;

import java.io.IOException;
import java.io.DataOutputStream;
import java.io.DataInputStream;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.KeptSteps;
import dev.buildpali.core.logic.history.PlatformChangeSet;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.protection.LandProtectionChecker;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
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
 *
 * <p>A cell changes whole, so one with any block the player may not change stays as it is, in a paint, its undo and its
 * redo alike; the player is told how many stayed.</p>
 */
public final class BiomeEdits {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-editor-actions");

    /** Its steps' name in the history files. */
    public static final String KIND = "biome";

    private BiomeEdits() {}

    /** A step read back from its file. */
    public static PlatformChangeSet read(String id, String description, String sourceId, long time, DataInputStream in) throws IOException {
        ServerWorld world = KeptSteps.world(in.readUTF());
        var registry = world.getRegistryManager().get(RegistryKeys.BIOME);
        List<RegistryEntry<Biome>> biomes = new ArrayList<>();
        for (int i = in.readInt(); i > 0; i--) {
            String name = in.readUTF();
            Identifier biome = Identifier.tryParse(name);
            biomes.add(biome == null ? null : registry.getEntry(biome).orElse(null));
            if (biomes.getLast() == null) throw new IOException("There is no biome " + name);
        }
        List<Cell> cells = new ArrayList<>();
        for (int i = in.readInt(); i > 0; i--) {
            cells.add(new Cell(in.readInt(), in.readInt(), in.readInt(), biomes.get(in.readInt()), biomes.get(in.readInt())));
        }
        return new BiomeChangeSet(id, time, true, world, sourceId, cells);
    }

    /** One cell: quart coordinates (block >> 2) and its biome before and after. */
    private record Cell(int qx, int qy, int qz, RegistryEntry<Biome> before, RegistryEntry<Biome> after) {}

    /** The land one paint, undo or redo may not change, and how many cells it left for that. */
    private static final class Land {
        private final LandProtectionChecker checker;
        private final ServerPlayerEntity player;
        private int left;

        /** @param player whose land it may be; null for the server's own edits, which nothing holds back */
        Land(ServerWorld world, ServerPlayerEntity player) {
            this.player = player;
            this.checker = player == null ? LandProtectionChecker.ALLOW_ALL : FabricLandProtectionService.checkerFor(world, player);
        }

        /** Whether every block of the cell may be changed; one that may not be is counted. */
        boolean open(int qx, int qy, int qz) {
            if (!checker.isActive()) return true;
            int x0 = qx << 2, y0 = qy << 2, z0 = qz << 2;
            if (!checker.mayProtectBox(x0, y0, z0, x0 + 3, y0 + 3, z0 + 3)) return true;
            for (int i = 0; i < 64; i++) {
                if (!checker.canModify(x0 + (i & 3), y0 + (i >> 4), z0 + (i >> 2 & 3))) {
                    left++;
                    return false;
                }
            }
            return true;
        }

        void tell() {
            if (left > 0) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.biome.protected", "count", left), false);
        }
    }

    /**
     * Paints {@code biome} over the cells touching [min, max] (block coordinates, inclusive).
     *
     * @param player whose protected land counts; null for the server itself
     * @return the change (null when no cell changed); the caller records it
     */
    public static ChangeSet paint(ServerWorld world, ServerPlayerEntity player, String sourceId, BlockPos3i min, BlockPos3i max,
                                  RegistryEntry<Biome> biome) {
        Land land = new Land(world, player);
        int bottom = world.getBottomY() >> 2, top = (world.getTopY() - 1) >> 2;
        List<Cell> cells = new ArrayList<>();
        Map<Long, Chunk> touched = new LinkedHashMap<>();
        for (int qx = min.getX() >> 2; qx <= max.getX() >> 2; qx++) {
            for (int qz = min.getZ() >> 2; qz <= max.getZ() >> 2; qz++) {
                WorldChunk chunk = world.getChunk(qx >> 2, qz >> 2);
                for (int qy = Math.max(bottom, min.getY() >> 2); qy <= Math.min(top, max.getY() >> 2); qy++) {
                    if (!land.open(qx, qy, qz)) continue;
                    RegistryEntry<Biome> before = set(chunk, qx, qy, qz, biome);
                    if (before != null && !before.equals(biome)) {
                        cells.add(new Cell(qx, qy, qz, before, biome));
                        touched.putIfAbsent(chunk.getPos().toLong(), chunk);
                    }
                }
            }
        }
        land.tell();
        if (cells.isEmpty()) return null;
        resync(world, touched.values());
        return new BiomeChangeSet(world, sourceId, cells);
    }

    /**
     * Paints each position's biome (FAWE's $biome pattern: block coordinates → biome id), cell by
     * cell (a cell takes the last biome given in it). Unknown biome ids are skipped.
     *
     * @param player whose protected land counts; null for the server itself
     * @return the change (null when no cell changed); the caller records it
     */
    public static ChangeSet paintAt(ServerWorld world, ServerPlayerEntity player, String sourceId, Map<BlockPos3i, String> biomes) {
        Land land = new Land(world, player);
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
            if (!land.open(qx, qy, qz)) continue;
            WorldChunk chunk = world.getChunk(qx >> 2, qz >> 2);
            RegistryEntry<Biome> before = set(chunk, qx, qy, qz, c.getValue());
            if (before != null && !before.equals(c.getValue())) {
                cells.add(new Cell(qx, qy, qz, before, c.getValue()));
                touched.putIfAbsent(chunk.getPos().toLong(), chunk);
            }
        }
        land.tell();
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
    private static final class BiomeChangeSet implements PlatformChangeSet {
        private final String id;

        @Override public String getId() { return id; }

        private final ServerWorld world;
        private final String sourceId;
        private final List<Cell> cells;
        private final long time;
        /** Read back after a restart: a cell painted over since is left. */
        private final boolean fromBefore;

        BiomeChangeSet(ServerWorld world, String sourceId, List<Cell> cells) {
            this(EditIds.next(), System.currentTimeMillis(), false, world, sourceId, cells);
        }

        BiomeChangeSet(String id, long time, boolean fromBefore, ServerWorld world, String sourceId, List<Cell> cells) {
            this.id = id;
            this.time = time;
            this.fromBefore = fromBefore;
            this.world = world;
            this.sourceId = sourceId;
            this.cells = cells;
        }

        @Override public int size() { return cells.size(); }
        @Override public void apply(WorldAccess access) { write(access, false); }
        @Override public void revert(WorldAccess access) { write(access, true); }
        @Override public long getTimestampMillis() { return time; }
        @Override public String getDescription() { return "Paint biome"; }
        @Override public String getSourceId() { return sourceId; }

        @Override public String kind() { return KIND; }

        @Override
        public void write(DataOutputStream out) throws IOException {
            out.writeUTF(world.getRegistryKey().getValue().toString());
            Map<RegistryEntry<Biome>, Integer> biomes = new LinkedHashMap<>();
            for (Cell c : cells) {
                biomes.putIfAbsent(c.before(), biomes.size());
                biomes.putIfAbsent(c.after(), biomes.size());
            }
            out.writeInt(biomes.size());
            for (RegistryEntry<Biome> biome : biomes.keySet()) out.writeUTF(biome.getIdAsString());
            out.writeInt(cells.size());
            for (Cell c : cells) {
                out.writeInt(c.qx());
                out.writeInt(c.qy());
                out.writeInt(c.qz());
                out.writeInt(biomes.get(c.before()));
                out.writeInt(biomes.get(c.after()));
            }
        }

        /** As an undo of blocks: land somebody else has claimed since stays, unless {@code access} guards nobody's (a rollback). */
        private void write(WorldAccess access, boolean undo) {
            Runnable run = () -> {
                Land land = new Land(world, access instanceof FabricWorldAccess by && by.isProtectionActive() ? by.actor() : null);
                Map<Long, Chunk> touched = new LinkedHashMap<>();
                for (Cell c : cells) {
                    WorldChunk chunk = world.getChunk(c.qx() >> 2, c.qz() >> 2);
                    if (fromBefore && !chunk.getBiomeForNoiseGen(c.qx(), c.qy(), c.qz()).equals(undo ? c.after() : c.before())) continue;
                    if (!land.open(c.qx(), c.qy(), c.qz())) continue;
                    set(chunk, c.qx(), c.qy(), c.qz(), undo ? c.before() : c.after());
                    touched.putIfAbsent(chunk.getPos().toLong(), chunk);
                }
                resync(world, touched.values());
                land.tell();
            };
            var server = world.getServer();
            if (server.isOnThread()) run.run();
            else server.execute(run);
        }
    }
}
