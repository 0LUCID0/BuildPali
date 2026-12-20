package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that object modifiers move, rotate (turning facing too), mirror, swap materials and repeat a grammar module correctly.
 */
public class VoxelObjectModifierTest {

    @Test
    @DisplayName("Translate shifts world pivot while preserving relative block structure")
    public void testTranslate() {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        blocks.put(new BlockPos3i(0, 0, 0), new ClipboardBlockEntry(new BlockPos3i(0, 0, 0), SimpleBlock.of("minecraft:stone")));
        blocks.put(new BlockPos3i(1, 2, 3), new ClipboardBlockEntry(new BlockPos3i(1, 2, 3), SimpleBlock.of("minecraft:oak_planks")));

        VoxelObject obj = new VoxelObject(
                "obj-1",
                "House",
                new BlockPos3i(10, 64, 10),
                blocks,
                null,
                null,
                VoxelObjectType.BUILDING,
                null
        );

        VoxelObject moved = VoxelObjectModifier.translate(obj, 5, -10, 20);
        assertEquals(new BlockPos3i(15, 54, 30), moved.pivot());
        assertEquals(2, moved.blockCount());
        assertTrue(moved.blocks().containsKey(new BlockPos3i(0, 0, 0)));
        assertTrue(moved.blocks().containsKey(new BlockPos3i(1, 2, 3)));
    }

    @Test
    @DisplayName("Rotate 90 degrees rotates relative coordinates and block directional facing")
    public void testRotate() {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        Map<String, String> stairProps = new HashMap<>();
        stairProps.put("facing", "north");
        blocks.put(new BlockPos3i(2, 0, 0), new ClipboardBlockEntry(new BlockPos3i(2, 0, 0), SimpleBlock.of("minecraft:oak_stairs", stairProps)));

        VoxelObject obj = new VoxelObject(
                "obj-stairs",
                "Stairs",
                new BlockPos3i(0, 0, 0),
                blocks,
                null,
                null,
                VoxelObjectType.BUILDING,
                null
        );

        // Rotate CW 90°: (2, 0, 0) -> rx=2, rz=0 => newRx = -rz = 0, newRz = rx = 2 => (0, 0, 2)
        VoxelObject rotated = VoxelObjectModifier.rotate(obj, ClipboardTransform.Rotation.CW_90);
        assertEquals(1, rotated.blockCount());

        BlockPos3i expectedPos = new BlockPos3i(0, 0, 2);
        assertTrue(rotated.blocks().containsKey(expectedPos));

        ClipboardBlockEntry entry = rotated.blocks().get(expectedPos);
        assertNotNull(entry);
        assertEquals("minecraft:oak_stairs", entry.block().getId());
        assertEquals("east", entry.block().getProperties().get("facing")); // north rotated 90° CW is east!

        VoxelObject rotX = VoxelObjectModifier.rotate(obj, ClipboardTransform.Rotation.CW_90, ClipboardTransform.RotationAxis.X);
        assertTrue(rotX.blocks().containsKey(new BlockPos3i(2, 0, 0)));

        Map<BlockPos3i, ClipboardBlockEntry> upBlocks = new HashMap<>();
        upBlocks.put(new BlockPos3i(0, 2, 0), new ClipboardBlockEntry(new BlockPos3i(0, 2, 0), SimpleBlock.of("minecraft:stone")));
        VoxelObject pillar = new VoxelObject("obj-pillar", "Pillar", new BlockPos3i(0, 0, 0), upBlocks, null, null, VoxelObjectType.BUILDING, null);
        assertTrue(VoxelObjectModifier.rotate(pillar, ClipboardTransform.Rotation.CW_90, ClipboardTransform.RotationAxis.X)
            .blocks().containsKey(new BlockPos3i(0, 0, 2)));
        assertTrue(VoxelObjectModifier.rotate(pillar, ClipboardTransform.Rotation.CW_90, ClipboardTransform.RotationAxis.Z)
            .blocks().containsKey(new BlockPos3i(-2, 0, 0)));
    }

    @Test
    @DisplayName("Flip X mirrors relative coordinate along X axis")
    public void testFlip() {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        blocks.put(new BlockPos3i(3, 1, 2), new ClipboardBlockEntry(new BlockPos3i(3, 1, 2), SimpleBlock.of("minecraft:stone")));

        VoxelObject obj = new VoxelObject(
                "obj-flip",
                "Pillar",
                new BlockPos3i(0, 0, 0),
                blocks,
                null,
                null,
                VoxelObjectType.DECORATION,
                null
        );

        VoxelObject flipped = VoxelObjectModifier.flip(obj, ClipboardTransform.FlipAxis.X);
        assertTrue(flipped.blocks().containsKey(new BlockPos3i(-3, 1, 2)));
    }

    @Test
    @DisplayName("Replace material updates block ids")
    public void testReplaceMaterial() {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        blocks.put(new BlockPos3i(0, 0, 0), new ClipboardBlockEntry(new BlockPos3i(0, 0, 0), SimpleBlock.of("minecraft:stone")));
        blocks.put(new BlockPos3i(0, 1, 0), new ClipboardBlockEntry(new BlockPos3i(0, 1, 0), SimpleBlock.of("minecraft:glass")));

        VoxelObject obj = new VoxelObject("obj-rep", "Wall", new BlockPos3i(0, 0, 0), blocks, null, null, VoxelObjectType.BUILDING, null);

        VoxelObject replaced = VoxelObjectModifier.replaceMaterial(obj, "minecraft:stone", "minecraft:deepslate");
        assertEquals("minecraft:deepslate", replaced.blocks().get(new BlockPos3i(0, 0, 0)).block().getId());
        assertEquals("minecraft:glass", replaced.blocks().get(new BlockPos3i(0, 1, 0)).block().getId());
    }

    @Test
    @DisplayName("Extend Shape Grammar duplicates periodic unit module")
    public void testExtendShapeGrammar() {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        // 4 blocks wide module along X [0, 4)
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

        VoxelObject obj = new VoxelObject("obj-sg", "WallModule", new BlockPos3i(0, 0, 0), blocks, null, null, VoxelObjectType.BUILDING, recipe);

        // Extend repeat count to 3 -> should produce 4 * 3 = 12 blocks from X=0 to X=11!
        VoxelObject extended = VoxelObjectModifier.extendShapeGrammar(obj, 3);
        assertEquals(12, extended.blockCount());
        for (int x = 0; x < 12; x++) {
            assertTrue(extended.blocks().containsKey(new BlockPos3i(x, 0, 0)));
        }
    }

    @Test
    @DisplayName("Rotate and flip keep what a block carries besides its state (block-entity data)")
    public void testRotateAndFlipKeepBlockData() {
        Map<String, String> props = new HashMap<>();
        props.put("facing", "north");
        CarryingBlock chest = new CarryingBlock("minecraft:chest", props, "diamonds");
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();
        blocks.put(new BlockPos3i(1, 0, 0), new ClipboardBlockEntry(new BlockPos3i(1, 0, 0), chest));
        VoxelObject obj = new VoxelObject("obj-chest", "Chest", new BlockPos3i(0, 0, 0), blocks, null, null);

        VoxelObject turned = VoxelObjectModifier.rotate(obj, ClipboardTransform.Rotation.CW_90);
        dev.buildpali.api.world.Block b = turned.blocks().values().iterator().next().block();
        assertTrue(b instanceof CarryingBlock, "rotate rebuilt the block and dropped its data");
        assertEquals("diamonds", ((CarryingBlock) b).data);
        assertEquals("east", b.getProperties().get("facing"));

        VoxelObject flipped = VoxelObjectModifier.flip(obj, ClipboardTransform.FlipAxis.Z);
        dev.buildpali.api.world.Block f = flipped.blocks().values().iterator().next().block();
        assertTrue(f instanceof CarryingBlock, "flip rebuilt the block and dropped its data");
        assertEquals("south", f.getProperties().get("facing"));
    }

    /** A block with data besides its state, like a platform block with block-entity NBT. */
    private static final class CarryingBlock implements dev.buildpali.api.world.Block {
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
        @Override public dev.buildpali.api.world.Block withProperty(String name, String value) {
            Map<String, String> copy = new HashMap<>(props);
            copy.put(name, value);
            return new CarryingBlock(id, copy, data);
        }
    }
}
