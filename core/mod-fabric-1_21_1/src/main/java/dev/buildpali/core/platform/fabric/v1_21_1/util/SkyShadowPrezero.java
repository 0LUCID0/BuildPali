package dev.buildpali.core.platform.fabric.v1_21_1.util;

import dev.buildpali.core.platform.fabric.v1_21_1.mixin.LightStorageAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.SkyLightProviderAccess;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.world.chunk.light.ChunkLightingView;
import net.minecraft.world.chunk.light.ChunkSkyLight;
import net.minecraft.world.chunk.light.ChunkSkyLightProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.function.LongConsumer;
import java.util.function.LongFunction;

/**
 * Zeroes the sky light below a new opaque roof in one array pass, so Vanilla relights the shadow with increases only
 * instead of first walking every lit cell down with its own decrease.
 *
 * <p>Exactness: every sky cell below its column's surface in the roofed chunks (the zone) is set to 0, and Vanilla's
 * own decrease is queued, with the old level, from each zone cell that had light and touches a cell outside the zone
 * (or the surface above it). That is the state Vanilla's checks reach when they zero the same cells one by one: light
 * that leaked out of the zone is removed by the queued decreases, and every brighter neighbour they meet queues the
 * increase that relights the zone. Interior zone cells only touch zone cells, which are already 0.
 *
 * <p>No decrease is queued where it could not change anything ({@link #seedDirections}): Vanilla passes over neighbours in
 * sections without stored light, and a neighbour in direct sky keeps its 15 and only sends light back, which an opaque
 * cell does not take.
 *
 * <p>Direct sky beside air of the zone is spread by {@link SkyShadowFill} instead of a seed.
 *
 * <p>Sections without stored light read as the bottom layer of the nearest stored section above (Vanilla's sky
 * storage rule), so their old level is tracked per column while walking down, and their edge cells get decreases too.
 */
final class SkyShadowPrezero {

    private static final long MAX_COLUMNS = 1L << 22;
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-light");

    private static final int UP = 1 << Direction.UP.ordinal(), NORTH = 1 << Direction.NORTH.ordinal(),
        SOUTH = 1 << Direction.SOUTH.ordinal(), WEST = 1 << Direction.WEST.ordinal(), EAST = 1 << Direction.EAST.ordinal();
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    /** Layout of Vanilla's queue entries: the level in bits 0-3, the directions from bit 4, bit 10 for a cell of air. */
    private static final int DIRECTION_SHIFT = 4;
    private static final long FROM_AIR = 1L << 10;

    private final ServerWorld world;
    private final LongSet roofed;
    /** Sections filled with one opaque block. */
    private final LongSet opaque;
    private final Long2ObjectOpenHashMap<WorldChunk> chunks;
    private final int minCx, minCz, width, depth;
    private int[] surface;
    private boolean[] zone;
    private boolean[] known;

    /** Receives Vanilla decrease seeds: a cell, its level before zeroing, and one bit per direction that matters. */
    @FunctionalInterface
    interface DecreaseSink {
        void queue(long blockPos, int oldLevel, int directions);
    }

    private SkyShadowPrezero(ServerWorld world, LongSet roofed, LongSet opaque,
                             Long2ObjectOpenHashMap<WorldChunk> chunks, int minCx, int minCz, int width, int depth) {
        this.world = world;
        this.roofed = roofed;
        this.opaque = opaque;
        this.chunks = chunks;
        this.minCx = minCx;
        this.minCz = minCz;
        this.width = width;
        this.depth = depth;
    }

    /**
     * Captures the chunks around the roofed sections and roof chunks on the server thread; null when there is nothing to zero.
     * The surfaces are read on the light thread, where the checks will read them too.
     */
    static SkyShadowPrezero prepare(ServerWorld world, LongSet opaqueSections, LongSet roofChunks) {
        LongOpenHashSet roofed = new LongOpenHashSet(roofChunks);
        LongIterator sections = opaqueSections.iterator();
        while (sections.hasNext()) {
            long sec = sections.nextLong();
            roofed.add(ChunkPos.toLong(ChunkSectionPos.unpackX(sec), ChunkSectionPos.unpackZ(sec)));
        }
        LongIterator it = roofed.iterator();
        int minCx = Integer.MAX_VALUE, minCz = Integer.MAX_VALUE, maxCx = Integer.MIN_VALUE, maxCz = Integer.MIN_VALUE;
        while (it.hasNext()) {
            long key = it.nextLong();
            int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
            minCx = Math.min(minCx, cx);
            minCz = Math.min(minCz, cz);
            maxCx = Math.max(maxCx, cx);
            maxCz = Math.max(maxCz, cz);
        }
        if (roofed.isEmpty()) return null;
        // One chunk of margin, so every zone cell's horizontal neighbours have a surface in the grid.
        minCx--;
        minCz--;
        maxCx++;
        maxCz++;
        long columns = (long) (maxCx - minCx + 1) * (maxCz - minCz + 1) * 256L;
        if (columns > MAX_COLUMNS) return null;
        ServerChunkManager cm = world.getChunkManager();
        Long2ObjectOpenHashMap<WorldChunk> chunks = new Long2ObjectOpenHashMap<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                WorldChunk chunk = cm.getWorldChunk(cx, cz);
                if (chunk != null) chunks.put(ChunkPos.toLong(cx, cz), chunk);
            }
        }
        return new SkyShadowPrezero(world, roofed, opaqueSections, chunks, minCx, minCz,
            (maxCx - minCx + 1) << 4, (maxCz - minCz + 1) << 4);
    }

    /**
     * Zeroes the zone of the roofed chunks on the light thread, before the queued checks run.
     * Returns the number of stored cells zeroed; any failure leaves the remaining work to Vanilla's checks.
     */
    int apply(ChunkLightingView skyView) {
        if (!(skyView instanceof ChunkSkyLightProvider sky)) return 0;
        try {
            int n = width * depth;
            int[] surface = new int[n];
            boolean[] zone = new boolean[n];
            boolean[] known = new boolean[n];
            readSurfaces(surface, zone, known);
            SkyLightProviderAccess provider = (SkyLightProviderAccess) (Object) sky;
            LightStorageAccess storage = (LightStorageAccess) (Object) provider.buildpali$lightStorage();
            LongFunction<ChunkNibbleArray> working = sec -> storage.buildpali$workingSection(sec, true);
            SkyShadowFill fill = new SkyShadowFill(minCx, minCz, width, depth, world.getBottomSectionCoord() - 1,
                world.getTopSectionCoord(), surface, zone, known, roofed, working, storage::buildpali$writableSection,
                this::readKinds, storage::buildpali$notifyAround);
            DecreaseSink sink = (pos, old, directions) -> {
                int left = directions;
                int gx = BlockPos.unpackLongX(pos) - (minCx << 4), gz = BlockPos.unpackLongZ(pos) - (minCz << 4);
                for (Direction d : SIDES) {
                    if ((left & 1 << d.ordinal()) != 0 && fill.takeSource(gx, BlockPos.unpackLongY(pos), gz, d)) {
                        left &= ~(1 << d.ordinal());
                    }
                }
                // Towards other zone cells a decrease would take back what the fill lights.
                if (left != 0) provider.buildpali$queueDecrease(pos, old | (long) left << DIRECTION_SHIFT);
            };
            int zeroed = 0;
            LongIterator it = roofed.iterator();
            while (it.hasNext()) {
                long key = it.nextLong();
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                if (!chunks.containsKey(key)) continue;
                zeroed += zeroChunk(cx, cz, (cx - minCx) << 4, (cz - minCz) << 4, width, surface, zone, known, opaque,
                    world.getBottomSectionCoord(), world.getTopSectionCoord(),
                    working, storage::buildpali$writableSection, storage::buildpali$notifyAround, sink);
            }
            try {
                fill.spread((pos, level, directions) ->
                    provider.buildpali$queueIncrease(pos, level | (long) directions << DIRECTION_SHIFT | FROM_AIR));
            } catch (Throwable t) {
                fill.giveBack(pos ->
                    provider.buildpali$queueDecrease(pos, ChunkLightProvider.class_8531.packWithAllDirectionsSet(15)));
                throw t;
            }
            this.surface = surface;
            this.zone = zone;
            this.known = known;
            return zeroed;
        } catch (Throwable t) {
            LOGGER.warn("Sky shadow pre-zero skipped; Vanilla checks relight the area", t);
            return 0;
        }
    }

    /**
     * Whether a boundary check at a cell can still change light after {@link #apply} finished: not for a zone cell
     * (zeroed, and its edge seeded) nor for a cell at or above its column's sky surface (15 whatever its neighbours
     * are). Only valid while the flush changes no surface outside the roofed chunks; true for unknown cells.
     */
    boolean needsCheck(int x, int y, int z) {
        if (surface == null) return true;
        int gx = x - (minCx << 4), gz = z - (minCz << 4);
        if (gx < 0 || gz < 0 || gx >= width || gz >= depth) return true;
        int i = gz * width + gx;
        return !known[i] || (!zone[i] && y < surface[i]);
    }

    /**
     * Whether a roof cell's own check can still change light after {@link #apply} finished: not for a cell below its
     * column's surface in the zone (zeroed, and its edge seeded); every other cell keeps its check.
     */
    boolean needsRoofCheck(int x, int y, int z) {
        if (surface == null) return true;
        int gx = x - (minCx << 4), gz = z - (minCz << 4);
        if (gx < 0 || gz < 0 || gx >= width || gz >= depth) return true;
        int i = gz * width + gx;
        return !known[i] || !zone[i] || y >= surface[i];
    }

    /** What each cell of a section does to light, in the order of its light array. */
    private byte[] readKinds(long sec) {
        byte[] kinds = new byte[4096];
        int cx = ChunkSectionPos.unpackX(sec), sy = ChunkSectionPos.unpackY(sec), cz = ChunkSectionPos.unpackZ(sec);
        WorldChunk chunk = chunks.get(ChunkPos.toLong(cx, cz));
        if (chunk == null || sy < world.getBottomSectionCoord() || sy >= world.getTopSectionCoord()) {
            Arrays.fill(kinds, SkyShadowFill.OTHER);
            return kinds;
        }
        ChunkSection section = chunk.getSection(sy - world.getBottomSectionCoord());
        if (section.isEmpty()) {
            Arrays.fill(kinds, SkyShadowFill.AIR);
            return kinds;
        }
        BlockPos.Mutable pos = new BlockPos.Mutable();
        BlockState last = null;
        for (int i = 0; i < 4096; i++) {
            BlockState state = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
            if (state == last) {
                kinds[i] = kinds[i - 1];
                continue;
            }
            // The opacity of some blocks depends on where they are.
            last = state.getBlock().hasDynamicBounds() ? null : state;
            kinds[i] = state.isAir() ? SkyShadowFill.AIR
                : state.getOpacity(world, pos.set((cx << 4) + (i & 15), (sy << 4) + (i >> 8), (cz << 4) + (i >> 4 & 15))) >= 15
                ? SkyShadowFill.OPAQUE : SkyShadowFill.OTHER;
        }
        return kinds;
    }

    private void readSurfaces(int[] surface, boolean[] zone, boolean[] known) {
        int bottom = world.getBottomY();
        for (int gcz = 0; gcz < depth >> 4; gcz++) {
            for (int gcx = 0; gcx < width >> 4; gcx++) {
                long key = ChunkPos.toLong(minCx + gcx, minCz + gcz);
                WorldChunk chunk = chunks.get(key);
                ChunkSkyLight skyLight = chunk != null ? chunk.getChunkSkyLight() : null;
                boolean inRoof = skyLight != null && roofed.contains(key);
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        int i = ((gcz << 4) + lz) * width + (gcx << 4) + lx;
                        zone[i] = inRoof;
                        known[i] = skyLight != null;
                        surface[i] = skyLight != null ? skyLight.get(lx, lz) : bottom;
                    }
                }
            }
        }
    }

    /** Whether zone cell {@code (i, y)} touches a cell outside the zone: the surface above or a non-zone neighbour. */
    static boolean isZoneEdge(int[] surface, boolean[] zone, int width, int i, int y) {
        if (y == surface[i] - 1) return true;
        return outside(surface, zone, i - 1, y) || outside(surface, zone, i + 1, y)
            || outside(surface, zone, i - width, y) || outside(surface, zone, i + width, y);
    }

    private static boolean outside(int[] surface, boolean[] zone, int j, int y) {
        return !zone[j] || y >= surface[j];
    }

    /**
     * The directions, one bit each, in which a decrease from zone cell {@code (i, y)} can change light: to neighbours
     * outside the zone, but not into a section without stored light ({@code stored}: directions with it), nor from an
     * opaque cell to direct sky.
     */
    static int seedDirections(int[] surface, boolean[] zone, boolean[] known, int width, int i, int y,
                               boolean opaqueCell, int stored) {
        // Above the surface is direct sky, so an opaque cell never needs the seed upwards.
        return (y == surface[i] - 1 && !opaqueCell ? stored & UP : 0)
            | (sideMatters(surface, zone, known, i - 1, y, opaqueCell) ? stored & WEST : 0)
            | (sideMatters(surface, zone, known, i + 1, y, opaqueCell) ? stored & EAST : 0)
            | (sideMatters(surface, zone, known, i - width, y, opaqueCell) ? stored & NORTH : 0)
            | (sideMatters(surface, zone, known, i + width, y, opaqueCell) ? stored & SOUTH : 0);
    }

    private static boolean sideMatters(int[] surface, boolean[] zone, boolean[] known, int j, int y,
                                       boolean opaqueCell) {
        return outside(surface, zone, j, y) && !(opaqueCell && known[j] && y >= surface[j]);
    }

    /**
     * Zeroes one roofed chunk's zone cells and seeds the edge decreases. {@code opaque} holds the sections filled with one
     * opaque block. {@code working} returns a section's current
     * array or null when the section has no stored light; {@code writable} returns the array to write.
     */
    static int zeroChunk(int cx, int cz, int gx0, int gz0, int width, int[] surface, boolean[] zone,
                         boolean[] known, LongSet opaque, int bottomSection, int topSection, LongFunction<ChunkNibbleArray> working,
                         LongFunction<ChunkNibbleArray> writable, LongConsumer notify, DecreaseSink sink) {
        int maxSurface = Integer.MIN_VALUE;
        // Lowest surface when every column is in the zone: sections wholly below it are zeroed in one go.
        int minSurface = Integer.MAX_VALUE;
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int i = (gz0 + lz) * width + gx0 + lx;
                if (zone[i]) maxSurface = Math.max(maxSurface, surface[i]);
                minSurface = Math.min(minSurface, zone[i] ? surface[i] : Integer.MIN_VALUE);
            }
        }
        if (maxSurface == Integer.MIN_VALUE) return 0;
        int highest = Math.min(topSection - 1, (maxSurface - 1) >> 4);
        // Old level a section without stored light shows per column: the bottom layer of the stored section above,
        // or 15 when there is none up to the top.
        int[] implied = new int[256];
        Arrays.fill(implied, 15);
        for (int sy = topSection - 1; sy > highest; sy--) {
            ChunkNibbleArray above = working.apply(ChunkSectionPos.asLong(cx, sy, cz));
            if (above != null) readBottomLayer(above, implied);
        }
        int zeroed = 0;
        for (int sy = highest; sy >= bottomSection; sy--) {
            long sec = ChunkSectionPos.asLong(cx, sy, cz);
            ChunkNibbleArray stored = working.apply(sec);
            if (stored != null && stored.isUninitialized()) {
                Arrays.fill(implied, 0);
                continue;
            }
            boolean opaqueSection = opaque.contains(sec);
            boolean storedWest = working.apply(ChunkSectionPos.asLong(cx - 1, sy, cz)) != null;
            boolean storedEast = working.apply(ChunkSectionPos.asLong(cx + 1, sy, cz)) != null;
            boolean storedNorth = working.apply(ChunkSectionPos.asLong(cx, sy, cz - 1)) != null;
            boolean storedSouth = working.apply(ChunkSectionPos.asLong(cx, sy, cz + 1)) != null;
            boolean storedAbove = working.apply(ChunkSectionPos.asLong(cx, sy + 1, cz)) != null;
            boolean storedHere = stored != null;
            ChunkNibbleArray write = null;
            int by = sy << 4;
            // Below every surface only the chunk's outermost columns touch cells outside the zone.
            boolean whole = by + 16 < minSurface;
            byte[] wholeBytes = null;
            if (whole && stored != null) {
                int lit = countLit(stored);
                if (lit == 0) {
                    Arrays.fill(implied, 0);
                    continue;
                }
                write = writable.apply(sec);
                wholeBytes = write.asByteArray();
                zeroed += lit;
            }
            for (int lz = 0; lz < 16; lz++) {
                int z = (cz << 4) + lz;
                int row = (gz0 + lz) * width + gx0;
                for (int lx = 0; lx < 16; lx++) {
                    int i = row + lx;
                    int column = (lz << 4) | lx;
                    int keepImplied = stored != null ? (wholeBytes != null ? write : stored).get(lx, 0, lz)
                        : implied[column];
                    if (whole && (lx > 0 && lx < 15 && lz > 0 && lz < 15
                            || opaqueSection && quietSide(surface, zone, known, i - 1, by)
                                && quietSide(surface, zone, known, i + 1, by)
                                && quietSide(surface, zone, known, i - width, by)
                                && quietSide(surface, zone, known, i + width, by))) {
                        implied[column] = keepImplied;
                        continue;
                    }
                    if (zone[i]) {
                        int surf = surface[i];
                        int top = Math.min(15, surf - 1 - by);
                        // Hoist column-invariant neighbor checks outside the vertical loop.
                        boolean edgeCol = !zone[i - 1] || !zone[i + 1] || !zone[i - width] || !zone[i + width];
                        int nMinSurf = edgeCol ? Integer.MIN_VALUE
                            : Math.min(Math.min(surface[i - 1], surface[i + 1]),
                                Math.min(surface[i - width], surface[i + width]));
                        int x = (cx << 4) + lx;
                        int storedSides = ((lx > 0 ? storedHere : storedWest) ? WEST : 0)
                            | ((lx < 15 ? storedHere : storedEast) ? EAST : 0)
                            | ((lz > 0 ? storedHere : storedNorth) ? NORTH : 0)
                            | ((lz < 15 ? storedHere : storedSouth) ? SOUTH : 0);
                        ChunkNibbleArray read = write != null ? write : stored;
                        for (int ly = top; ly >= 0; ly--) {
                            int old = stored != null ? read.get(lx, ly, lz) : implied[column];
                            if (old == 0) continue;
                            if (stored != null && wholeBytes == null) {
                                if (write == null) {
                                    write = writable.apply(sec);
                                    read = write;
                                }
                                write.set(lx, ly, lz, 0);
                                zeroed++;
                            }
                            int y = by + ly;
                            if (edgeCol || y == surf - 1 || y >= nMinSurf) {
                                int directions = seedDirections(surface, zone, known, width, i, y, opaqueSection,
                                    storedSides | ((ly < 15 ? storedHere : storedAbove) ? UP : 0));
                                if (directions != 0) sink.queue(BlockPos.asLong(x, y, z), old, directions);
                            }
                        }
                    }
                    implied[column] = keepImplied;
                }
            }
            if (wholeBytes != null) Arrays.fill(wholeBytes, (byte) 0);
            if (write != null) notify.accept(sec);
        }
        return zeroed;
    }

    /** Whether opaque cells of the section from {@code by} up need no seed towards column {@code j}. */
    private static boolean quietSide(int[] surface, boolean[] zone, boolean[] known, int j, int by) {
        return zone[j] && surface[j] > by + 15 || known[j] && surface[j] <= by;
    }

    private static int countLit(ChunkNibbleArray section) {
        // No array yet: every cell has the same level, not 0 here. Asking for the array would build it in place while
        // other threads read this section.
        if (section.isArrayUninitialized()) return section.isUninitialized() ? 0 : 4096;
        int lit = 0;
        for (byte b : section.asByteArray()) lit += ((b & 15) != 0 ? 1 : 0) + ((b & 0xF0) != 0 ? 1 : 0);
        return lit;
    }

    private static void readBottomLayer(ChunkNibbleArray section, int[] implied) {
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) implied[(lz << 4) | lx] = section.get(lx, 0, lz);
        }
    }
}
