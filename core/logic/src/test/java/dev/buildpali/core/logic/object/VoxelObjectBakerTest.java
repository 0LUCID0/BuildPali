package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins the bake rule's guarantees: shear turns keep every block exactly once, undo exactly, centre even widths, and keep data.
 */
public class VoxelObjectBakerTest {

    private static final VoxelObjectBaker.Options OPTS = VoxelObjectBaker.Options.defaults();

    /** A box of stone from (0,0,0) to (w-1, h-1, l-1), source keys from the pivot's block. */
    private static Map<BlockPos3i, ClipboardBlockEntry> box(int w, int h, int l, HalfBlockPos pivot) {
        BlockPos3i a = pivot.floorBlock();
        Map<BlockPos3i, ClipboardBlockEntry> m = new HashMap<>();
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                for (int z = 0; z < l; z++) {
                    BlockPos3i k = new BlockPos3i(x - a.getX(), y - a.getY(), z - a.getZ());
                    m.put(k, new ClipboardBlockEntry(k, SimpleBlock.of("minecraft:stone")));
                }
            }
        }
        return m;
    }

    private static Transform3d turn(Transform3d.Axis axis, double deg) {
        return Transform3d.identity().rotated(axis, deg);
    }

    private static VoxelObjectBaker.Bake bake(Map<BlockPos3i, ClipboardBlockEntry> src, HalfBlockPos pivot, Transform3d t) {
        return VoxelObjectBaker.bake(src, pivot, t, RotationMode.SHEAR, OPTS);
    }

    @Test
    @DisplayName("Shear turns keep the block count at every whole angle, about every axis, for odd and even widths")
    public void shearKeepsBlockCount() {
        HalfBlockPos[] pivots = {
            HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(8, 2, 6)),
            HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(9, 3, 4))
        };
        int[][] sizes = {{9, 3, 7}, {10, 4, 5}};
        for (int i = 0; i < 2; i++) {
            Map<BlockPos3i, ClipboardBlockEntry> src = box(sizes[i][0], sizes[i][1], sizes[i][2], pivots[i]);
            for (Transform3d.Axis axis : Transform3d.Axis.values()) {
                for (int deg = -359; deg <= 359; deg += 1) {
                    VoxelObjectBaker.Bake b = bake(src, pivots[i], turn(axis, deg));
                    assertEquals(src.size(), b.blocks().size(), axis + " " + deg + " deg");
                    assertTrue(b.bijective() && b.ok(), axis + " " + deg + " deg");
                }
            }
        }
    }

    @Test
    @DisplayName("Under 45 degrees, re-baking a baked result by the opposite angle restores it exactly")
    public void shearUndoesExactly() {
        HalfBlockPos pivot = HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(11, 0, 6));
        Map<BlockPos3i, ClipboardBlockEntry> src = box(12, 1, 7, pivot);
        BlockPos3i a = pivot.floorBlock();
        for (int deg = -44; deg <= 44; deg++) {   // exactly 45 rounds to a quarter turn plus -45
            Map<BlockPos3i, ClipboardBlockEntry> world = bake(src, pivot, turn(Transform3d.Axis.Y, deg)).blocks();
            Map<BlockPos3i, ClipboardBlockEntry> asSource = new HashMap<>();
            for (BlockPos3i w : world.keySet()) {
                BlockPos3i k = new BlockPos3i(w.getX() - a.getX(), w.getY() - a.getY(), w.getZ() - a.getZ());
                asSource.put(k, new ClipboardBlockEntry(k, SimpleBlock.of("minecraft:stone")));
            }
            Set<BlockPos3i> back = bake(asSource, pivot, turn(Transform3d.Axis.Y, -deg)).blocks().keySet();
            assertEquals(bake(src, pivot, Transform3d.identity()).blocks().keySet(), back, deg + " deg");
        }
    }

    @Test
    @DisplayName("An even-width object turns about its corner centre: a half turn maps it onto itself")
    public void evenWidthTurnsAboutItsCentre() {
        HalfBlockPos pivot = HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(3, 0, 1));
        Map<BlockPos3i, ClipboardBlockEntry> src = box(4, 1, 2, pivot);
        Set<BlockPos3i> before = bake(src, pivot, Transform3d.identity()).blocks().keySet();
        assertEquals(before, bake(src, pivot, turn(Transform3d.Axis.Y, 180)).blocks().keySet());

        // 4 x 5: the axes sit on different grids; a quarter turn still places every block once
        HalfBlockPos mixed = HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(3, 0, 4));
        VoxelObjectBaker.Bake q = bake(box(4, 1, 5, mixed), mixed, turn(Transform3d.Axis.Y, 90));
        assertEquals(20, q.blocks().size());
        assertTrue(q.ok());
    }

    @Test
    @DisplayName("A solid box stays one 6-connected piece at every angle")
    public void shearKeepsBoxConnected() {
        HalfBlockPos pivot = HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(8, 1, 8));
        Map<BlockPos3i, ClipboardBlockEntry> src = box(9, 2, 9, pivot);
        for (int deg = 0; deg < 360; deg += 3) {
            assertEquals(1, components(bake(src, pivot, turn(Transform3d.Axis.Y, deg)).blocks().keySet()), deg + " deg");
        }
    }

    @Test
    @DisplayName("Data-carrying blocks are placed exactly once by shears; a scale that doubles them is reported")
    public void blockDataNeverDoubledSilently() {
        HalfBlockPos pivot = HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(4, 0, 4));
        Map<BlockPos3i, ClipboardBlockEntry> src = box(5, 1, 5, pivot);
        BlockPos3i chestKey = new BlockPos3i(1, 0, 0);
        src.put(chestKey, new ClipboardBlockEntry(chestKey, SimpleBlock.of("minecraft:chest")));
        VoxelObjectBaker.Options probe = new VoxelObjectBaker.Options(null, e -> "minecraft:chest".equals(e.block().getId()));
        for (int deg = 0; deg < 360; deg += 7) {
            VoxelObjectBaker.Bake b = VoxelObjectBaker.bake(src, pivot, turn(Transform3d.Axis.Y, deg), RotationMode.SHEAR, probe);
            long chests = b.blocks().values().stream().filter(e -> "minecraft:chest".equals(e.block().getId())).count();
            assertEquals(1, chests, deg + " deg");
            assertEquals(0, b.dataDuplicates() + b.dataLosses());
        }
        VoxelObjectBaker.Bake scaled = VoxelObjectBaker.bake(src, pivot, Transform3d.identity().withScale(2, 1, 2),
            RotationMode.SHEAR, probe);
        assertTrue(scaled.dataDuplicates() > 0);
        assertFalse(scaled.ok());
    }

    @Test
    @DisplayName("Facings take the nearest quarter turn of the total angle; 16-step rotations take 22.5-degree steps")
    public void blockStatesQuantisedPerBake() {
        Map<String, String> north = new HashMap<>();
        north.put("facing", "north");
        String stairs = "minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]";
        assertTrue(VoxelObjectBaker.worldState(stairs, turn(Transform3d.Axis.Y, 30), OPTS.states).contains("facing=north"));
        assertTrue(VoxelObjectBaker.worldState(stairs, turn(Transform3d.Axis.Y, 60), OPTS.states).contains("facing=east"));
        assertTrue(VoxelObjectBaker.worldState(stairs, turn(Transform3d.Axis.Y, 45), OPTS.states).contains("facing=east"));
        assertTrue(VoxelObjectBaker.worldState(stairs, turn(Transform3d.Axis.Y, -45), OPTS.states).contains("facing=west"));
        assertTrue(VoxelObjectBaker.worldState("minecraft:oak_sign[rotation=0,waterlogged=false]",
            turn(Transform3d.Axis.Y, 22.5), OPTS.states).contains("rotation=1"));
        Transform3d t = turn(Transform3d.Axis.Y, 120).mirrored(Transform3d.Axis.X);
        assertEquals(ClipboardTransformAdapters.parseBlockState(stairs).properties, ClipboardTransformAdapters.parseBlockState(
            VoxelObjectBaker.sourceState(VoxelObjectBaker.worldState(stairs, t, OPTS.states), t, OPTS.states)).properties);
    }

    @Test
    @DisplayName("Nearest-source turns are offered but report when they are not a bijection")
    public void nearestModeIsOptIn() {
        HalfBlockPos pivot = HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(6, 0, 6));
        Map<BlockPos3i, ClipboardBlockEntry> src = box(7, 1, 7, pivot);
        VoxelObjectBaker.Bake q = VoxelObjectBaker.bake(src, pivot, turn(Transform3d.Axis.Y, 90), RotationMode.NEAREST, OPTS);
        assertTrue(q.bijective());
        VoxelObjectBaker.Bake n = VoxelObjectBaker.bake(src, pivot, turn(Transform3d.Axis.Y, 30), RotationMode.NEAREST, OPTS);
        assertFalse(n.blocks().isEmpty());
        assertEquals(n.blocks().size() == src.size() && n.bijective(), n.bijective());
    }

    private static void put(Map<BlockPos3i, ClipboardBlockEntry> m, HalfBlockPos pivot, int x, int y, int z, String state) {
        BlockPos3i a = pivot.floorBlock();
        BlockPos3i k = new BlockPos3i(x - a.getX(), y - a.getY(), z - a.getZ());
        m.put(k, new ClipboardBlockEntry(k, SimpleBlock.of(state)));
    }

    /** A 9 x 4 x 9 stone box holding a bed, a double chest and a door, far enough apart not to meet. */
    private static Map<BlockPos3i, ClipboardBlockEntry> furnished(HalfBlockPos pivot) {
        Map<BlockPos3i, ClipboardBlockEntry> m = box(9, 4, 9, pivot);
        put(m, pivot, 1, 1, 1, "minecraft:red_bed[facing=east,occupied=false,part=foot]");
        put(m, pivot, 2, 1, 1, "minecraft:red_bed[facing=east,occupied=false,part=head]");
        put(m, pivot, 6, 1, 6, "minecraft:chest[facing=north,type=left,waterlogged=false]");
        put(m, pivot, 7, 1, 6, "minecraft:chest[facing=north,type=right,waterlogged=false]");
        put(m, pivot, 1, 1, 7, "minecraft:oak_door[facing=south,half=lower,hinge=left,open=false,powered=false]");
        put(m, pivot, 1, 2, 7, "minecraft:oak_door[facing=south,half=upper,hinge=left,open=false,powered=false]");
        return m;
    }

    private static String idOf(ClipboardBlockEntry e) {
        String s = ClipboardTransformAdapters.toBlockState(e.block());
        return s.indexOf('[') < 0 ? s : s.substring(0, s.indexOf('['));
    }

    /** Every pair reference in {@code b} whose partner does not sit where the reference's own state says. */
    private static int partedPairs(VoxelObjectBaker.Bake b) {
        int parted = 0;
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : b.blocks().entrySet()) {
            int[] d = VoxelObjectBaker.pairStep(e.getValue());
            if (d == null) continue;
            BlockPos3i p = e.getKey();
            ClipboardBlockEntry o = b.blocks().get(new BlockPos3i(p.getX() + d[0], p.getY() + d[1], p.getZ() + d[2]));
            if (o == null || !idOf(o).equals(idOf(e.getValue()))) parted++;
        }
        return parted;
    }

    @Test
    @DisplayName("A bed, a double chest and a door stay whole, as their states say, at any angle about Y and small angles about X")
    public void pairsStayTogether() {
        HalfBlockPos pivot = HalfBlockPos.centreOf(new BlockPos3i(0, 0, 0), new BlockPos3i(8, 3, 8));
        Map<BlockPos3i, ClipboardBlockEntry> src = furnished(pivot);
        int parted = 0;
        for (int deg = -175; deg <= 175; deg += 5) {
            VoxelObjectBaker.Bake b = bake(src, pivot, turn(Transform3d.Axis.Y, deg));
            assertTrue(b.ok(), "Y " + deg + ": " + b.pairConflicts() + " pair conflicts");
            assertEquals(src.size(), b.blocks().size(), "Y " + deg);
            assertTrue(b.bijective());
            parted += partedPairs(b);
        }
        assertEquals(0, parted);
        // about X a door's halves can land in different rows; the upper half still sits right above the lower
        for (int deg = -40; deg <= 40; deg += 4) {
            VoxelObjectBaker.Bake b = bake(src, pivot, turn(Transform3d.Axis.X, deg));
            assertTrue(b.ok(), "X " + deg);
            assertEquals(src.size(), b.blocks().size(), "X " + deg);
            assertEquals(0, partedPairs(b), "X " + deg);
        }
    }

    private static int components(Set<BlockPos3i> cells) {
        Set<BlockPos3i> seen = new HashSet<>();
        int count = 0;
        int[][] d = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (BlockPos3i start : cells) {
            if (!seen.add(start)) continue;
            count++;
            ArrayDeque<BlockPos3i> q = new ArrayDeque<>();
            q.add(start);
            while (!q.isEmpty()) {
                BlockPos3i p = q.poll();
                for (int[] o : d) {
                    BlockPos3i n = new BlockPos3i(p.getX() + o[0], p.getY() + o[1], p.getZ() + o[2]);
                    if (cells.contains(n) && seen.add(n)) q.add(n);
                }
            }
        }
        return count;
    }
}
