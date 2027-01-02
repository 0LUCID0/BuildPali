package dev.buildpali.core.logic.history;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What taking a player's edits back, or making them again, writes: worked out one edit at a time, so that its memory
 * goes by the cells they touch and not by how many edits there are.
 *
 * <p>The edits are given oldest first ({@link #take}), then the ones others made since ({@link #theirs}). A cell
 * others changed after the last of them stays theirs; one changed between them gets that block back.</p>
 *
 * <p>Parts:
 * <ul>
 *   <li>Collecting: {@link #take}, {@link #theirs}, {@link #leaveChangedSince}</li>
 *   <li>Reading and writing: {@link #forEach}, {@link #write}</li>
 *   <li>{@link Tile}: 256 cells of one height in a chunk</li>
 * </ul>
 */
public final class RollbackPlan {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    /** A tile's cells at most, in bytes: five numbers each. */
    private static final int TILE_BYTES = 256 * 5 * 4;
    /** The plan may take an eighth of the server's memory: its writes and the undo step they make take as much again. */
    static final int MAX_TILES = (int) Math.min(Integer.MAX_VALUE, Runtime.getRuntime().maxMemory() / 8 / TILE_BYTES);
    private static final long IN_TILE = (0xFL << 38) | (0xFL << 12);

    /** Cells of one height in one chunk. Numbers are one more than an index, so 0 is "none". */
    private static final class Tile {
        final int[] first = new int[256];
        final int[] last = new int[256];
        final int[] write = new int[256];
        /** What an edit that has to be compared with the world left there; made when one comes. */
        int[] left;
        /** What another player put there between the edits; made when one comes. */
        int[] between;
    }

    private final String worldName;
    private final Predicate<BlockPos3i> where;
    private final boolean again;
    private final int maxTiles;
    private final BooleanSupplier stop;
    private final Map<Long, Tile> tiles = new HashMap<>();
    private final List<Block> blocks = new ArrayList<>();
    private final Map<Block, Integer> indices = new IdentityHashMap<>();
    private final List<Long> orders = new ArrayList<>();
    private int[] box;
    private long tileKey;
    private Tile tile;
    private Block lastBlock;
    private int lastIndex;
    private int entries;
    private int kept;
    private int cells;

    /**
     * @param worldName only what was made in this world counts; null: any
     * @param again     the blocks the edits left, instead of the ones they found
     * @param maxTiles  how many tiles it may hold before it refuses
     * @param stop      whether to give up; asked now and then
     */
    RollbackPlan(String worldName, Predicate<BlockPos3i> where, boolean again, int maxTiles, BooleanSupplier stop) {
        this.worldName = worldName;
        this.where = where;
        this.again = again;
        this.maxTiles = maxTiles;
        this.stop = stop;
    }

    /** How many edits it takes back. */
    public int entries() {
        return entries;
    }

    /** How many cells it leaves because someone changed them after the edits. */
    public int kept() {
        return kept;
    }

    /** How many cells it writes. */
    public int cells() {
        return cells;
    }

    /** One of the edits, younger than those before it. */
    void take(HistoryServiceImpl.Node n, List<ChangeSetImpl> leaves) {
        orders.add(n.order);
        int at = orders.size();
        boolean checked = again ? n.fromBefore() : n.isChecked();
        boolean[] touched = {false};
        for (ChangeSetImpl leaf : leaves) {
            if (!leaf.isIn(worldName)) continue;
            leaf.getBlockChangesInternal().forEach((p, change) -> {
                if (!where.test(p)) return;
                touched[0] = true;
                Tile t = tileAt(p, true);
                int c = cell(p);
                if (t.first[c] == 0) {
                    start(t, c, p, at, again ? change.getAfter() : found(n, p, change.getBefore()));
                    if (again && checked) left(t)[c] = index(change.getBefore());
                } else {
                    t.last[c] = at;
                    if (again) t.write[c] = index(change.getAfter());
                }
                if (!again && checked) left(t)[c] = index(change.getAfter());
                else if (!again && t.left != null) t.left[c] = 0;
            });
            // written with the block already there: its own like the others, but alone nothing to take back,
            // unless an older edit was undone under it
            leaf.kept().forEach((p, block) -> {
                Tile t = tileAt(p, false);
                int c = cell(p);
                if (t != null && t.first[c] != 0) {
                    t.last[c] = at;
                    if (again) t.write[c] = index(block);
                } else if (n.beforeAt != null && n.beforeAt.containsKey(p) && where.test(p)) {
                    touched[0] = true;
                    start(tileAt(p, true), c, p, at, again ? block : n.beforeAt.get(p));
                }
            });
        }
        if (touched[0]) entries++;
    }

    private static Block found(HistoryServiceImpl.Node n, BlockPos3i p, Block recorded) {
        return n.beforeAt != null && n.beforeAt.containsKey(p) ? n.beforeAt.get(p) : recorded;
    }

    private void start(Tile t, int c, BlockPos3i p, int at, Block write) {
        t.first[c] = at;
        t.last[c] = at;
        t.write[c] = index(write);
        cells++;
        if (box == null) box = new int[]{p.getX(), p.getY(), p.getZ(), p.getX(), p.getY(), p.getZ()};
        box[0] = Math.min(box[0], p.getX());
        box[1] = Math.min(box[1], p.getY());
        box[2] = Math.min(box[2], p.getZ());
        box[3] = Math.max(box[3], p.getX());
        box[4] = Math.max(box[4], p.getY());
        box[5] = Math.max(box[5], p.getZ());
    }

    /** Whether an edit whose bounds are {@code other} (null: not known) can share a cell with the ones taken. */
    boolean mayMeet(int[] other) {
        if (box == null) return false;
        return other == null || other[0] <= box[3] && other[3] >= box[0] && other[1] <= box[4] && other[4] >= box[1]
            && other[2] <= box[5] && other[5] >= box[2];
    }

    /** An edit someone else has in the world, younger than those before it. */
    void theirs(long order, List<ChangeSetImpl> leaves) {
        for (ChangeSetImpl leaf : leaves) {
            if (!leaf.isIn(worldName)) continue;
            BiConsumer<BlockPos3i, Block> cell = (p, block) -> {
                Tile t = tileAt(p, false);
                int c = cell(p);
                if (t == null || t.first[c] <= 0 || order < orders.get(t.first[c] - 1)) return;
                if (order > orders.get(t.last[c] - 1)) {
                    t.first[c] = -1;   // theirs, whatever else is found
                    kept++;
                    cells--;
                } else {
                    if (t.between == null) t.between = new int[256];
                    t.between[c] = index(block);
                }
            };
            leaf.kept().forEach(cell);
            leaf.getBlockChangesInternal().forEach((p, change) -> cell.accept(p, change.getAfter()));
        }
    }

    /**
     * Leaves the cells whose block is no longer the one an edit from before a restart left there; how many of them held
     * something else than what is to be written too.
     */
    public int leaveChangedSince(Function<BlockPos3i, Block> live) {
        int[] changed = {0};
        tiles.forEach((key, t) -> {
            if (t.left == null) return;
            if (stop.getAsBoolean()) throw new CancellationException();
            for (int c = 0; c < 256; c++) {
                if (t.first[c] <= 0 || t.left[c] == 0) continue;
                Block now = live.apply(pos(key, c));
                if (LiveBlocks.same(blocks.get(t.left[c] - 1), now)) continue;
                t.first[c] = -1;
                cells--;
                if (!LiveBlocks.same(blocks.get(written(t, c) - 1), now)) changed[0]++;
            }
        });
        return changed[0];
    }

    /** Every cell it writes, with its block. */
    public void forEach(BiConsumer<BlockPos3i, Block> out) {
        tiles.forEach((key, t) -> {
            for (int c = 0; c < 256; c++) {
                if (t.first[c] > 0) out.accept(pos(key, c), blocks.get(written(t, c) - 1));
            }
        });
    }

    /** Hands its writes to {@code session}, a chunk at a time; stops handing them over when told to give up. */
    public void write(AsyncEditSession session) {
        long[] keys = new long[tiles.size()];
        int n = 0;
        for (Long key : tiles.keySet()) keys[n++] = key;
        Arrays.sort(keys);   // by chunk, then by height
        int[] ids = new int[blocks.size()];
        for (int from = 0, to; from < n; from = to) {
            if (stop.getAsBoolean()) throw new CancellationException();
            long chunk = keys[from] & ~0xFFFL;
            to = from;
            while (to < n && (keys[to] & ~0xFFFL) == chunk) to++;
            long[] positions = new long[(to - from) * 256];
            int[] states = new int[positions.length];
            int count = 0;
            for (int k = from; k < to; k++) {
                Tile t = tiles.get(keys[k]);
                for (int c = 0; c < 256; c++) {
                    if (t.first[c] <= 0) continue;
                    int b = written(t, c) - 1;
                    if (ids[b] == 0) ids[b] = GlobalBlockPalette.getOrCreateId(blocks.get(b));
                    positions[count] = keys[k] | (long) (c & 15) << 38 | (long) (c >> 4) << 12;
                    states[count++] = ids[b];
                }
            }
            if (count == 0) continue;
            BatchOperation batch = session.createPackedBatch(PackedPos.unpackX(chunk) >> 4, PackedPos.unpackZ(chunk) >> 4,
                Arrays.copyOf(positions, count), Arrays.copyOf(states, count));
            session.submitPreDecidedBatches(Arrays.asList(batch));
        }
    }

    private static int written(Tile t, int c) {
        return t.between != null && t.between[c] != 0 ? t.between[c] : t.write[c];
    }

    private static int[] left(Tile t) {
        if (t.left == null) t.left = new int[256];
        return t.left;
    }

    private static int cell(BlockPos3i p) {
        return p.getX() & 15 | (p.getZ() & 15) << 4;
    }

    private static BlockPos3i pos(long key, int c) {
        return BlockPos3i.of(PackedPos.unpackX(key) + (c & 15), PackedPos.unpackY(key), PackedPos.unpackZ(key) + (c >> 4));
    }

    private Tile tileAt(BlockPos3i p, boolean make) {
        long key = PackedPos.pack(p.getX(), p.getY(), p.getZ()) & ~IN_TILE;
        if (tile != null && key == tileKey) return tile;
        if (stop.getAsBoolean()) throw new CancellationException();
        Tile t = tiles.get(key);
        if (t == null) {
            if (!make) return null;
            if (tiles.size() >= maxTiles) {
                throw new InputException("msg.history.rollback.too_large",
                    "Too many blocks to work out at once: give a radius or fewer minutes");
            }
            t = new Tile();
            tiles.put(key, t);
        }
        tileKey = key;
        tile = t;
        return t;
    }

    private int index(Block block) {
        Block b = block != null ? block : AIR;
        if (b == lastBlock) return lastIndex;
        Integer known = indices.get(b);
        if (known == null) {
            blocks.add(b);
            known = blocks.size();
            indices.put(b, known);
        }
        lastBlock = b;
        lastIndex = known;
        return known;
    }
}
