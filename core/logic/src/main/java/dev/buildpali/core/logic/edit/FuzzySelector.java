package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.function.Function;

/**
 * Flood-fill–based selection that expands from a seed position to all
 * 6-connected blocks sharing the same block type.
 *
 * <p>Equivalent to WorldEdit's {@code //sel fuzzy} / {@code //expand vert} flow.
 * The result is the set of blocks reachable from the seed that all have the
 * same block ID (ignoring block states / properties by default).</p>
 *
 * <h3>Usage</h3>
 * <pre>
 * Set&lt;BlockPos3i&gt; selected = FuzzySelector.select(
 *     seedPos,
 *     pos -&gt; world.getBlockId(pos),   // world accessor
 *     50_000                           // safety limit
 * );
 * // Build bounding box from selected set
 * </pre>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public final class FuzzySelector {

    // Cardinal neighbours: ±X, ±Y, ±Z
    private static final int[][] FACES = {
        { 1, 0, 0}, {-1, 0, 0},
        { 0, 1, 0}, { 0,-1, 0},
        { 0, 0, 1}, { 0, 0,-1}
    };

    /** Faces, edges and corners: the 26 round a block (blocks touching only at an edge count as joined). */
    private static final int[][] ALL26 = all26();

    private static int[][] all26() {
        int[][] out = new int[26][];
        int n = 0;
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                for (int z = -1; z <= 1; z++)
                    if (x != 0 || y != 0 || z != 0) out[n++] = new int[]{x, y, z};
        return out;
    }

    private FuzzySelector() {}

    /**
     * {@link #selectWithResult(BlockPos3i, Function, int)} with the editor's magic select options: {@code anyBlock}
     * joins any non-air block (a whole build, whatever it is made of) instead of the seed's kind only; {@code edges}
     * joins blocks touching at an edge or a corner too, not only at a face.
     */
    public static Result selectWithResult(BlockPos3i seed, Function<BlockPos3i, String> blockAccessor, int maxBlocks,
                                          boolean anyBlock, boolean edges) {
        String targetId = blockAccessor.apply(seed);
        if (targetId == null || isAir(targetId)) return new Result(Collections.<BlockPos3i>emptySet(), targetId, false);
        String normTarget = stripNamespace(targetId);
        int[][] dirs = edges ? ALL26 : FACES;
        Set<BlockPos3i> visited = new LinkedHashSet<BlockPos3i>();
        Deque<BlockPos3i> queue = new ArrayDeque<BlockPos3i>();
        queue.add(seed);
        visited.add(seed);
        BlockPos3i.Mutable q = new BlockPos3i.Mutable();
        while (!queue.isEmpty() && visited.size() < maxBlocks) {
            BlockPos3i c = queue.poll();
            for (int[] d : dirs) {
                q.set(c.getX() + d[0], c.getY() + d[1], c.getZ() + d[2]);
                if (visited.contains(q)) continue;
                String id = blockAccessor.apply(q);
                if (anyBlock ? !isAir(id) : matchesTarget(id, normTarget)) {
                    BlockPos3i n = new BlockPos3i(q.getX(), q.getY(), q.getZ());
                    visited.add(n);
                    queue.add(n);
                    if (visited.size() >= maxBlocks) break;
                }
            }
        }
        return new Result(visited, targetId, visited.size() >= maxBlocks);
    }

    /**
     * Performs a 6-connected flood-fill from {@code seed}, collecting all
     * positions whose block ID matches {@code targetBlockId}.
     *
     * @param seed          starting block position
     * @param blockAccessor world accessor: position → blockId string
     * @param maxBlocks     upper limit on positions collected (safety cap)
     * @return set of positions, or empty set if seed is air
     */
    public static Set<BlockPos3i> select(
            BlockPos3i seed,
            Function<BlockPos3i, String> blockAccessor,
            int maxBlocks) {

        String targetId = blockAccessor.apply(seed);
        if (targetId == null || isAir(targetId)) {
            return Collections.emptySet();
        }

        String normTarget = stripNamespace(targetId);
        Set<BlockPos3i> visited = new LinkedHashSet<>();
        Deque<BlockPos3i> queue = new ArrayDeque<>();
        queue.add(seed);
        visited.add(seed);

        BlockPos3i.Mutable queryPos = new BlockPos3i.Mutable();

        while (!queue.isEmpty() && visited.size() < maxBlocks) {
            BlockPos3i current = queue.poll();
            int cx = current.getX();
            int cy = current.getY();
            int cz = current.getZ();

            for (int[] d : FACES) {
                int nx = cx + d[0];
                int ny = cy + d[1];
                int nz = cz + d[2];

                queryPos.set(nx, ny, nz);
                if (visited.contains(queryPos)) continue;

                String id = blockAccessor.apply(queryPos);
                if (matchesTarget(id, normTarget)) {
                    BlockPos3i neighbour = new BlockPos3i(nx, ny, nz);
                    visited.add(neighbour);
                    queue.add(neighbour);
                    if (visited.size() >= maxBlocks) break;
                }
            }
        }

        return visited;
    }

    /**
     * Overload that uses the seed block's own ID automatically.
     * Also returns metadata about whether the limit was hit.
     */
    public static Result selectWithResult(
            BlockPos3i seed,
            Function<BlockPos3i, String> blockAccessor,
            int maxBlocks) {

        String targetId = blockAccessor.apply(seed);
        if (targetId == null || isAir(targetId)) {
            return new Result(Collections.emptySet(), targetId, false);
        }

        Set<BlockPos3i> positions = select(seed, blockAccessor, maxBlocks);
        boolean limitHit = positions.size() >= maxBlocks;
        return new Result(positions, targetId, limitHit);
    }

    /**
     * Computes the axis-aligned bounding box of a position set.
     * Returns {min, max} as a 2-element array, or null if positions is empty.
     */
    public static BlockPos3i[] boundingBox(Set<BlockPos3i> positions) {
        if (positions.isEmpty()) return null;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos3i p : positions) {
            if (p.getX() < minX) minX = p.getX();
            if (p.getY() < minY) minY = p.getY();
            if (p.getZ() < minZ) minZ = p.getZ();
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }
        return new BlockPos3i[]{ new BlockPos3i(minX, minY, minZ),
                                 new BlockPos3i(maxX, maxY, maxZ) };
    }

    // -------------------------------------------------------------------------

    private static boolean matchesTarget(String id, String normTarget) {
        if (id == null) return false;
        int colon = id.indexOf(':');
        int start = colon >= 0 ? colon + 1 : 0;
        int len = id.length() - start;
        return len == normTarget.length() && id.regionMatches(start, normTarget, 0, len);
    }

    private static String stripNamespace(String id) {
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }

    private static boolean isAir(String id) {
        return id == null
            || id.equals("air") || id.equals("minecraft:air")
            || id.equals("minecraft:cave_air") || id.equals("minecraft:void_air");
    }

    // -------------------------------------------------------------------------

    /** Result wrapper for fuzzy selection. */
    public static final class Result {
        /** The selected positions. */
        public final Set<BlockPos3i> positions;
        /** The block ID that was flood-filled. */
        public final String targetBlockId;
        /** {@code true} if the selection was capped at {@code maxBlocks}. */
        public final boolean limitHit;

        public Result(Set<BlockPos3i> positions, String targetBlockId, boolean limitHit) {
            this.positions     = Collections.unmodifiableSet(positions);
            this.targetBlockId = targetBlockId;
            this.limitHit      = limitHit;
        }
    }
}

