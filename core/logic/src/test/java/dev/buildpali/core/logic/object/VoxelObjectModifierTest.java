package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that object placement edits only change the transform (source untouched, world re-baked) and source edits change blocks.
 */
public class VoxelObjectModifierTest {

    private static VoxelObject object(Map<BlockPos3i, ClipboardBlockEntry> blocks) {
        return new VoxelObject("obj", "Obj", HalfBlockPos.ZERO, blocks, null, null);
    }

    private static Map<BlockPos3i, ClipboardBlockEntry> one(int x, int y, int z, Block b) {
        Map<BlockPos3i, ClipboardBlockEntry> m = new HashMap<>();
        BlockPos3i p = new BlockPos3i(x, y, z);
        m.put(p, new ClipboardBlockEntry(p, b));
        return m;
    }

    private static Map<String, String> facing(String f) {
        Map<String, String> m = new HashMap<>();
        m.put("facing", f);
        return m;
    }

    @Test
    @DisplayName("Move changes only the offset; the source keys stay as scanned")
    public void translateKeepsSource() {
        VoxelObject obj = object(one(1, 2, 3, SimpleBlock.of("minecraft:stone")));
        VoxelObject moved = VoxelObjectModifier.translate(obj, 5, -10, 20);
        assertEquals(obj.blocks(), moved.blocks());
        assertTrue(VoxelObjectBaker.bake(moved).blocks().containsKey(new BlockPos3i(6, -8, 23)));
    }

    @Test
    @DisplayName("A quarter turn moves blocks clockwise from above and turns facing, without touching the source")
    public void rotateIsNonDestructive() {
        VoxelObject obj = object(one(2, 0, 0, SimpleBlock.of("minecraft:oak_stairs", facing("north"))));
        VoxelObject turned = VoxelObjectModifier.rotate(obj, 90, Transform3d.Axis.Y);
        assertEquals(obj.blocks(), turned.blocks(), "rotate rewrote the source");
        ClipboardBlockEntry e = VoxelObjectBaker.bake(turned).blocks().get(new BlockPos3i(0, 0, 2));
        assertNotNull(e);
        assertEquals("east", e.block().getProperties().get("facing"));

        VoxelObject pillar = object(one(0, 2, 0, SimpleBlock.of("minecraft:stone")));
        assertTrue(VoxelObjectBaker.bake(VoxelObjectModifier.rotate(pillar, 90, Transform3d.Axis.X)).blocks()
            .containsKey(new BlockPos3i(0, 0, 2)));
        assertTrue(VoxelObjectBaker.bake(VoxelObjectModifier.rotate(pillar, 90, Transform3d.Axis.Z)).blocks()
            .containsKey(new BlockPos3i(-2, 0, 0)));
    }

    @Test
    @DisplayName("Ten turns of 9 degrees equal one turn of 90 degrees, and turning back restores the original bake")
    public void repeatedTurnsDoNotAccumulate() {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        for (int x = -3; x <= 4; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos3i p = new BlockPos3i(x, 0, z);
                blocks.put(p, new ClipboardBlockEntry(p, SimpleBlock.of("minecraft:stone")));
            }
        }
        VoxelObject obj = object(blocks);
        VoxelObject stepped = obj;
        for (int i = 0; i < 10; i++) stepped = VoxelObjectModifier.rotate(stepped, 9, Transform3d.Axis.Y);
        VoxelObject once = VoxelObjectModifier.rotate(obj, 90, Transform3d.Axis.Y);
        assertEquals(once.transform(), stepped.transform());
        assertEquals(VoxelObjectBaker.bake(once).blocks().keySet(), VoxelObjectBaker.bake(stepped).blocks().keySet());

        for (double deg : new double[]{0.1, 17, 33.3, 123, -250}) {
            VoxelObject back = VoxelObjectModifier.rotate(VoxelObjectModifier.rotate(obj, deg, Transform3d.Axis.Y), -deg, Transform3d.Axis.Y);
            assertEquals(VoxelObjectBaker.bake(obj).blocks().keySet(), VoxelObjectBaker.bake(back).blocks().keySet(), "deg " + deg);
        }
    }

    @Test
    @DisplayName("Flip mirrors across the pivot, and flipping a turned object gives the mirror image of its placement")
    public void flipMirrorsPlacement() {
        VoxelObject obj = object(one(3, 1, 2, SimpleBlock.of("minecraft:stone")));
        assertTrue(VoxelObjectBaker.bake(VoxelObjectModifier.flip(obj, Transform3d.Axis.X)).blocks()
            .containsKey(new BlockPos3i(-3, 1, 2)));

        Map<BlockPos3i, ClipboardBlockEntry> l = new HashMap<>();
        int[][] cells = {{0, 0, 0}, {1, 0, 0}, {2, 0, 0}, {2, 0, 1}, {2, 1, 1}};
        for (int[] c : cells) {
            BlockPos3i p = new BlockPos3i(c[0], c[1], c[2]);
            l.put(p, new ClipboardBlockEntry(p, SimpleBlock.of("minecraft:stone")));
        }
        VoxelObject turned = VoxelObjectModifier.rotate(object(l), 90, Transform3d.Axis.Y);
        Set<BlockPos3i> mirrored = new HashSet<>();
        for (BlockPos3i p : VoxelObjectBaker.bake(turned).blocks().keySet()) mirrored.add(new BlockPos3i(-p.getX(), p.getY(), p.getZ()));
        assertEquals(mirrored, VoxelObjectBaker.bake(VoxelObjectModifier.flip(turned, Transform3d.Axis.X)).blocks().keySet());
    }

    @Test
    @DisplayName("Baked blocks keep what a block carries besides its state (block-entity data)")
    public void bakeKeepsBlockData() {
        CarryingBlock chest = new CarryingBlock("minecraft:chest", facing("north"), "diamonds");
        VoxelObject turned = VoxelObjectModifier.rotate(object(one(1, 0, 0, chest)), 90, Transform3d.Axis.Y);
        Block b = VoxelObjectBaker.bake(turned).blocks().values().iterator().next().block();
        assertTrue(b instanceof CarryingBlock, "the bake rebuilt the block and dropped its data");
        assertEquals("diamonds", ((CarryingBlock) b).data);
        assertEquals("east", b.getProperties().get("facing"));

        Block f = VoxelObjectBaker.bake(VoxelObjectModifier.flip(object(one(1, 0, 0, chest)), Transform3d.Axis.Z))
            .blocks().values().iterator().next().block();
        assertTrue(f instanceof CarryingBlock);
        assertEquals("south", f.getProperties().get("facing"));
    }

    @Test
    @DisplayName("An explicit bake writes the placement into the source and keeps the world the same")
    public void explicitBake() {
        VoxelObject obj = VoxelObjectModifier.translate(
            VoxelObjectModifier.rotate(object(one(2, 0, 0, SimpleBlock.of("minecraft:stone"))), 90, Transform3d.Axis.Y), 4, 0, 0);
        VoxelObject baked = VoxelObjectModifier.bake(obj, VoxelObjectBaker.Options.defaults());
        assertNotNull(baked);
        assertTrue(baked.transform().isIdentity());
        assertEquals(VoxelObjectBaker.bake(obj).blocks().keySet(), VoxelObjectBaker.bake(baked).blocks().keySet());
    }

    @Test
    @DisplayName("Replace material updates block ids in the source")
    public void testReplaceMaterial() {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = one(0, 0, 0, SimpleBlock.of("minecraft:stone"));
        blocks.putAll(one(0, 1, 0, SimpleBlock.of("minecraft:glass")));
        VoxelObject replaced = VoxelObjectModifier.replaceMaterial(object(blocks), "minecraft:stone", "minecraft:deepslate");
        assertEquals("minecraft:deepslate", replaced.blocks().get(new BlockPos3i(0, 0, 0)).block().getId());
        assertEquals("minecraft:glass", replaced.blocks().get(new BlockPos3i(0, 1, 0)).block().getId());
    }

    @Test
    @DisplayName("Extend Shape Grammar duplicates periodic unit module")
    public void testExtendShapeGrammar() {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        for (int x = 0; x < 4; x++) {
            blocks.put(new BlockPos3i(x, 0, 0), new ClipboardBlockEntry(new BlockPos3i(x, 0, 0), SimpleBlock.of("minecraft:stone_bricks")));
        }
        ProceduralRecipe.ShapeGrammarRecipe recipe = new ProceduralRecipe.ShapeGrammarRecipe() {
            @Override public int getPeriodX() { return 4; }
            @Override public int getPeriodZ() { return 0; }
            @Override public int getRepeatCountX() { return 1; }
            @Override public int getRepeatCountZ() { return 1; }
            @Override public ShapeGrammarRecipe withRepeatCount(int newRepeatX, int newRepeatZ) { return this; }
            @Override public String id() { return "sg-1"; }
            @Override public String ruleType() { return "PeriodicWall"; }
            @Override public double confidence() { return 0.9; }
            @Override public Map<String, String> parameters() { return Collections.emptyMap(); }
            @Override public String toSummaryString() { return "PeriodicWall"; }
        };
        VoxelObject extended = VoxelObjectModifier.extendShapeGrammar(object(blocks).withRecipe(recipe), 3);
        assertEquals(12, extended.blockCount());
        for (int x = 0; x < 12; x++) {
            assertTrue(extended.blocks().containsKey(new BlockPos3i(x, 0, 0)));
        }
    }

    /** A block with data besides its state, like a platform block with block-entity NBT. */
    static final class CarryingBlock implements Block {
        final String id;
        final Map<String, String> props;
        final String data;

        CarryingBlock(String id, Map<String, String> props, String data) {
            this.id = id;
            this.props = props;
            this.data = data;
        }

        @Override public String getId() { return id; }
        @Override public Map<String, String> getProperties() { return props; }
        @Override public Block withProperty(String name, String value) {
            Map<String, String> copy = new HashMap<>(props);
            copy.put(name, value);
            return new CarryingBlock(id, copy, data);
        }
    }
}
