package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * What a placed object last wrote, in which world, and what lay beneath it, so a re-bake writes only what changed and moving restores the ground.
 *
 * <p>The footprint is the world cells the last bake wrote; the underlay is what those cells held before the object
 * first covered them. A new bake writes the underlay back where the object left, snapshots the world where it arrives,
 * and skips cells that already hold the right block. Drift is a footprint cell the world changed since (a player edit,
 * an explosion, grass); when the last bake was a bijection it can be absorbed back into the source exactly.
 *
 * <p>Parts:
 * <ul>
 *   <li>making one: {@link #empty()}, {@link #scanned(VoxelObjectBaker.Bake)}, {@link #in(String)};</li>
 *   <li>re-baking: {@link #replan}, {@link #removal()};</li>
 *   <li>drift: {@link #drift}, {@link #absorb}.</li>
 * </ul>
 */
public final class VoxelObjectPlacement {

    private static final Block AIR = SimpleBlock.of("minecraft:air");

    private final VoxelObjectBaker.Bake lastBake;
    private final Map<BlockPos3i, Block> underlay;
    private final String world;

    private VoxelObjectPlacement(VoxelObjectBaker.Bake lastBake, Map<BlockPos3i, Block> underlay, String world) {
        this.lastBake = lastBake;
        this.underlay = underlay;
        this.world = world;
    }

    /** An object not in the world yet. */
    public static VoxelObjectPlacement empty() {
        return new VoxelObjectPlacement(null, Collections.<BlockPos3i, Block>emptyMap(), null);
    }

    /** An object found in the world where it stands: what lay beneath it is unknown, so it is air. */
    public static VoxelObjectPlacement scanned(VoxelObjectBaker.Bake bake) {
        Map<BlockPos3i, Block> under = new HashMap<>(bake.blocks().size() * 2);
        for (BlockPos3i p : bake.blocks().keySet()) under.put(p, AIR);
        return new VoxelObjectPlacement(bake, under, null);
    }

    /** The same placement, in the dimension {@code world}: the same coordinates elsewhere are not this object's. */
    public VoxelObjectPlacement in(String world) {
        return new VoxelObjectPlacement(lastBake, underlay, world);
    }

    /** The dimension it stands in, or null while it is not in a world. */
    public String world() {
        return world;
    }

    /** The bake currently in the world, or null. */
    public VoxelObjectBaker.Bake lastBake() {
        return lastBake;
    }

    /** What lies beneath the object, per footprint cell. */
    public Map<BlockPos3i, Block> underlay() {
        return Collections.unmodifiableMap(underlay);
    }

    /** The writes that take the world from this placement to {@code next}, and the placement after them. */
    public static final class Plan {
        private final Map<BlockPos3i, Block> writes;
        private final VoxelObjectPlacement after;

        Plan(Map<BlockPos3i, Block> writes, VoxelObjectPlacement after) {
            this.writes = writes;
            this.after = after;
        }

        public Map<BlockPos3i, Block> writes() { return writes; }
        public VoxelObjectPlacement after() { return after; }
    }

    /**
     * Plans the move to {@code next}: cells left behind get their underlay back, new cells are snapshotted from
     * {@code world} before they are covered, cells already right are not written.
     */
    public Plan replan(VoxelObjectBaker.Bake next, Function<BlockPos3i, Block> world) {
        Map<BlockPos3i, Block> writes = new LinkedHashMap<>();
        Map<BlockPos3i, Block> nextUnder = new HashMap<>(next.blocks().size() * 2);
        Map<BlockPos3i, ClipboardBlockEntry> old = lastBake != null ? lastBake.blocks() : Collections.<BlockPos3i, ClipboardBlockEntry>emptyMap();
        for (BlockPos3i p : old.keySet()) {
            if (!next.blocks().containsKey(p)) writes.put(p, underlay.getOrDefault(p, AIR));
        }
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : next.blocks().entrySet()) {
            BlockPos3i p = e.getKey();
            Block b = e.getValue().block();
            if (old.containsKey(p)) {
                nextUnder.put(p, underlay.getOrDefault(p, AIR));
                if (sameBlock(old.get(p).block(), b)) continue;
            } else {
                Block here = world.apply(p);
                nextUnder.put(p, here != null ? here : AIR);
            }
            writes.put(p, b);
        }
        return new Plan(writes, new VoxelObjectPlacement(next, nextUnder, this.world));
    }

    /** Writes that take the object out of the world (its underlay back). */
    public Map<BlockPos3i, Block> removal() {
        Map<BlockPos3i, Block> writes = new LinkedHashMap<>();
        if (lastBake == null) return writes;
        for (BlockPos3i p : lastBake.blocks().keySet()) writes.put(p, underlay.getOrDefault(p, AIR));
        return writes;
    }

    /** Footprint cells whose world block no longer matches the last bake (state compared; data is not). */
    public Map<BlockPos3i, Block> drift(Function<BlockPos3i, Block> world) {
        Map<BlockPos3i, Block> changed = new LinkedHashMap<>();
        if (lastBake == null) return changed;
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : lastBake.blocks().entrySet()) {
            Block here = world.apply(e.getKey());
            if (!sameState(e.getValue().block(), here)) changed.put(e.getKey(), here != null ? here : AIR);
        }
        return changed;
    }

    /**
     * {@code obj}'s source with the drifted cells taken back into it through the last bake's mapping, block states
     * turned back by the last transform; air removes the source block. Null when the last bake was not a bijection
     * (a cell then has no single source block to update).
     */
    public VoxelObject absorb(VoxelObject placedAs, Map<BlockPos3i, Block> drifted,
                              ClipboardTransform.StateTransformer states) {
        if (lastBake == null || !lastBake.bijective()) return null;
        Map<BlockPos3i, ClipboardBlockEntry> source = new HashMap<>(placedAs.blocks());
        for (Map.Entry<BlockPos3i, Block> e : drifted.entrySet()) {
            BlockPos3i key = lastBake.sourceOf().get(e.getKey());
            if (key == null) continue;
            Block b = e.getValue();
            if (b == null || Block.isAirId(b.getId())) {
                source.remove(key);
                continue;
            }
            String back = VoxelObjectBaker.sourceState(ClipboardTransformAdapters.toBlockState(b), placedAs.transform(),
                states != null ? states : ClipboardTransform.DEFAULT_STATES);
            source.put(key, new ClipboardBlockEntry(key, ClipboardTransformAdapters.withState(b, back)));
        }
        return placedAs.withBlocks(source);
    }

    private static boolean sameState(Block a, Block b) {
        if (a == null || b == null) return a == b;
        return ClipboardTransformAdapters.toBlockStateSorted(a).equals(ClipboardTransformAdapters.toBlockStateSorted(b));
    }

    /**
     * Whether {@code here} is still the block that was placed. The kind decides, not the state: the game itself keeps
     * changing the distance of leaves, connections, power and open doors.
     */
    static boolean sameKind(Block placed, Block here) {
        return here != null && placed.getId().equals(here.getId());
    }

    /** Whether two blocks are the same to a player: state and data. */
    public static boolean sameBlock(Block a, Block b) {
        return sameState(a, b) && java.util.Objects.equals(a.getDataKey(), b.getDataKey());
    }
}
