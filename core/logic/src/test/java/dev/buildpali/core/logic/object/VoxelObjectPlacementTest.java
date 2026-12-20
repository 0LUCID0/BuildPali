package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that a re-bake writes only changed cells, gives the ground back where the object leaves, and absorbs or refuses drift.
 */
public class VoxelObjectPlacementTest {

    private static final Block STONE = SimpleBlock.of("minecraft:stone");
    private static final Block GRASS = SimpleBlock.of("minecraft:grass_block");
    private static final Block AIR = SimpleBlock.of("minecraft:air");

    /** A tiny world: a map, air where unset. */
    private static final class World {
        final Map<BlockPos3i, Block> cells = new HashMap<>();

        Block get(BlockPos3i p) {
            return cells.getOrDefault(p, AIR);
        }

        void apply(Map<BlockPos3i, Block> writes) {
            cells.putAll(writes);
        }
    }

    /** A 3-block bar along X, centred on block (1, 0, 0). */
    private static VoxelObject bar() {
        Map<BlockPos3i, ClipboardBlockEntry> m = new HashMap<>();
        for (int x = -1; x <= 1; x++) {
            BlockPos3i k = new BlockPos3i(x, 0, 0);
            m.put(k, new ClipboardBlockEntry(k, STONE));
        }
        return new VoxelObject("bar", "Bar", HalfBlockPos.of(new BlockPos3i(1, 0, 0)), m, null, null);
    }

    @Test
    @DisplayName("Moving writes only the cells that change and gives the ground back where the object leaves")
    public void moveWritesFootprintDifferenceAndRestoresGround() {
        World w = new World();
        VoxelObject obj = bar();
        for (int x = 0; x <= 5; x++) w.cells.put(new BlockPos3i(x, 0, 1), GRASS);   // ground beside it
        VoxelObjectPlacement placed = VoxelObjectPlacement.empty()
            .replan(VoxelObjectBaker.bake(obj), w::get).after();
        w.apply(VoxelObjectBaker.bake(obj).blocks().entrySet().stream()
            .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, e -> e.getValue().block())));

        // move one block toward +Z: onto the grass
        VoxelObject moved = VoxelObjectModifier.translate(obj, 0, 0, 1);
        VoxelObjectPlacement.Plan plan = placed.replan(VoxelObjectBaker.bake(moved), w::get);
        assertEquals(6, plan.writes().size(), "3 cells left, 3 arrive");
        w.apply(plan.writes());
        for (int x = 0; x <= 2; x++) assertEquals("minecraft:air", w.get(new BlockPos3i(x, 0, 0)).getId());

        // and back: the grass it covered returns
        VoxelObjectPlacement.Plan back = plan.after().replan(VoxelObjectBaker.bake(obj), w::get);
        w.apply(back.writes());
        for (int x = 0; x <= 2; x++) assertEquals("minecraft:grass_block", w.get(new BlockPos3i(x, 0, 1)).getId());

        // a re-bake to the same place writes nothing
        assertTrue(back.after().replan(VoxelObjectBaker.bake(obj), w::get).writes().isEmpty());
        // removal gives the ground back
        w.apply(back.after().removal());
        assertEquals("minecraft:air", w.get(new BlockPos3i(1, 0, 0)).getId());
    }

    @Test
    @DisplayName("A world edit inside a turned object is absorbed into its source and survives the next turn")
    public void driftAbsorbedThroughBijection() {
        World w = new World();
        VoxelObject obj = VoxelObjectModifier.rotate(bar(), 90, Transform3d.Axis.Y);
        VoxelObjectBaker.Bake bake = VoxelObjectBaker.bake(obj);
        VoxelObjectPlacement placed = VoxelObjectPlacement.empty().replan(bake, w::get).after();
        bake.blocks().forEach((p, e) -> w.cells.put(p, e.block()));

        BlockPos3i end = bake.blocks().keySet().stream().filter(p -> p.getZ() == 1).findFirst().orElseThrow(IllegalStateException::new);
        w.cells.put(end, SimpleBlock.of("minecraft:gold_block"));   // a player edit
        Map<BlockPos3i, Block> drift = placed.drift(w::get);
        assertEquals(1, drift.size());
        VoxelObject taken = placed.absorb(obj, drift, null);
        assertNotNull(taken);
        assertEquals(1, taken.blocks().values().stream().filter(e -> e.block().getId().equals("minecraft:gold_block")).count());

        // turned back, the gold stays at the same end of the bar
        VoxelObject back = VoxelObjectModifier.rotate(taken, -90, Transform3d.Axis.Y);
        assertTrue(VoxelObjectBaker.bake(back).blocks().values().stream().anyMatch(e ->
            e.block().getId().equals("minecraft:gold_block") && e.position().equals(new BlockPos3i(2, 0, 0))));
    }

    @Test
    @DisplayName("Drift under a scaled placement cannot be mapped back and is refused")
    public void driftRefusedWithoutBijection() {
        World w = new World();
        VoxelObject obj = VoxelObjectModifier.scale(bar(), 2, 1, 1);
        VoxelObjectBaker.Bake bake = VoxelObjectBaker.bake(obj);
        assertFalse(bake.bijective());
        VoxelObjectPlacement placed = VoxelObjectPlacement.empty().replan(bake, w::get).after();
        bake.blocks().forEach((p, e) -> w.cells.put(p, e.block()));
        w.cells.put(bake.blocks().keySet().iterator().next(), AIR);
        assertNull(placed.absorb(obj, placed.drift(w::get), null));
    }
}
