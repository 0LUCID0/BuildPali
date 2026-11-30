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

    /** Which neighbours of the seed's kind join: what the magic select compares. */
    public enum Compare {
        /** The same block, any state (oak stairs facing any way). */
        BLOCK,
        /** The same block in the same state (oak stairs facing north only). */
        STATE,
        /** Any block you cannot walk through (stone, glass panes; not flowers or water). */
        SOLID,
        /** Any block but air. */
        ANY
    }

    /** Up only (the seed's height and above), down only, or both ways. */
    public enum Direction { ALL, UP, DOWN }

    /**
     * The magic select's options. {@code id} gives a block's id, {@code state} its id with its properties (for
     * {@link Compare#STATE}), {@code solid} whether it stops you walking (for {@link Compare#SOLID}); the last two may
     * be null when that compare is not used.
     */
    public static final class Options {
        public Function<BlockPos3i, String> id;
        public Function<BlockPos3i, String> state;
        public java.util.function.Predicate<BlockPos3i> solid;
        public Compare compare = Compare.BLOCK;
        /** Joined at an edge or a corner too, not only at a face. */
        public boolean edges;
        /** How far a join reaches: 1 is touching; more jumps gaps that many blocks wide less one (air between leaves). */
        public int range = 1;
        /** Only blocks on the surface: one of their six faces touches air. */
        public boolean surfaceOnly;
        public Direction direction = Direction.ALL;
        public int maxBlocks = 50_000;
    }

    /**
     * The options as the editor sends them, {@code |}-separated words: {@code any}, {@code state}, {@code solid} (the
     * compare; else the same block), {@code edges}, {@code surface}, {@code up} / {@code down}, {@code range=N}. Other
     * words (the set mode) are left for the caller. One place for both ends, so the preview is the selection made.
     */
    public static Options parse(String words, Options into) {
        if (words == null) return into;
        for (String w : words.split("\\|")) {
            String t = w.trim();
            if (t.equals("any")) into.compare = Compare.ANY;
            else if (t.equals("state")) into.compare = Compare.STATE;
            else if (t.equals("solid")) into.compare = Compare.SOLID;
            else if (t.equals("edges")) into.edges = true;
            else if (t.equals("surface")) into.surfaceOnly = true;
            else if (t.equals("up")) into.direction = Direction.UP;
            else if (t.equals("down")) into.direction = Direction.DOWN;
            else if (t.startsWith("range=")) {
                try {
                    into.range = Math.max(1, Math.min(MAX_RANGE, Integer.parseInt(t.substring(6))));
                } catch (NumberFormatException ignored) {
                    // a bad number keeps the reach of 1
                }
            }
        }
        return into;
    }

    /** The words {@link #parse} reads, for these options (the compare, joins, reach, surface, direction). */
    public static String words(Compare compare, boolean edges, int range, boolean surfaceOnly, Direction direction) {
        StringBuilder sb = new StringBuilder();
        if (compare == Compare.ANY) sb.append("|any");
        else if (compare == Compare.STATE) sb.append("|state");
        else if (compare == Compare.SOLID) sb.append("|solid");
        if (edges) sb.append("|edges");
        if (range > 1) sb.append("|range=").append(Math.min(MAX_RANGE, range));
        if (surfaceOnly) sb.append("|surface");
        if (direction == Direction.UP) sb.append("|up");
        else if (direction == Direction.DOWN) sb.append("|down");
        return sb.toString();
    }

    /** The largest {@link Options#range}: a reach of 4 looks at 728 blocks round each one. */
    public static final int MAX_RANGE = 4;

    /** The magic select with all its options (the editor's tool). */
    public static Result select(BlockPos3i seed, Options o) {
        String targetId = o.id.apply(seed);
        if (targetId == null || isAir(targetId)) return new Result(Collections.<BlockPos3i>emptySet(), targetId, false);
        final String normTarget = stripNamespace(targetId);
        final String targetState = o.compare == Compare.STATE && o.state != null ? o.state.apply(seed) : null;
        int range = Math.max(1, Math.min(MAX_RANGE, o.range));
        int[][] dirs = range == 1 ? (o.edges ? ALL26 : FACES) : cube(range, o.edges);
        int max = Math.max(1, o.maxBlocks);
        Set<BlockPos3i> visited = new LinkedHashSet<BlockPos3i>();
        Set<BlockPos3i> rejected = new HashSet<BlockPos3i>();
        Deque<BlockPos3i> queue = new ArrayDeque<BlockPos3i>();
        queue.add(seed);
        visited.add(seed);
        BlockPos3i.Mutable q = new BlockPos3i.Mutable();
        while (!queue.isEmpty() && visited.size() < max) {
            BlockPos3i c = queue.poll();
            for (int[] d : dirs) {
                q.set(c.getX() + d[0], c.getY() + d[1], c.getZ() + d[2]);
                if (o.direction == Direction.UP && q.getY() < seed.getY()) continue;
                if (o.direction == Direction.DOWN && q.getY() > seed.getY()) continue;
                if (visited.contains(q) || rejected.contains(q)) continue;
                BlockPos3i n = new BlockPos3i(q.getX(), q.getY(), q.getZ());
                if (!joins(o, n, normTarget, targetState) || (o.surfaceOnly && !onSurface(o, n))) {
                    rejected.add(n);
                    continue;
                }
                visited.add(n);
                queue.add(n);
                if (visited.size() >= max) break;
            }
        }
        return new Result(visited, targetId, visited.size() >= max);
    }

    private static boolean joins(Options o, BlockPos3i p, String normTarget, String targetState) {
        String id = o.id.apply(p);
        switch (o.compare) {
            case ANY: return !isAir(id);
            case SOLID: return !isAir(id) && o.solid != null && o.solid.test(p);
            case STATE: return matchesTarget(id, normTarget) && (targetState == null || targetState.equals(o.state.apply(p)));
            default: return matchesTarget(id, normTarget);
        }
    }

    private static boolean onSurface(Options o, BlockPos3i p) {
        for (int[] d : FACES) {
            if (isAir(o.id.apply(BlockPos3i.of(p.getX() + d[0], p.getY() + d[1], p.getZ() + d[2])))) return true;
        }
        return false;
    }

    /** Every offset within {@code r} each way (a cube), or with {@code edges} off only those along one axis or a face's plane. */
    private static int[][] cube(int r, boolean edges) {
        List<int[]> out = new ArrayList<int[]>();
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    // without edges a jump goes straight out from a face: along one axis only
                    if (!edges && ((x != 0 ? 1 : 0) + (y != 0 ? 1 : 0) + (z != 0 ? 1 : 0)) > 1) continue;
                    out.add(new int[]{x, y, z});
                }
        return out.toArray(new int[0][]);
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

