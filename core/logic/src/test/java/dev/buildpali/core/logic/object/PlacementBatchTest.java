package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Objects moved together do not eat each other: a row steps along by one and the world holds the row, one further on. */
class PlacementBatchTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private final Map<BlockPos3i, Block> world = new HashMap<>();

    private static VoxelObject block(int x, String id) {
        BlockPos3i at = new BlockPos3i(x, 0, 0), zero = new BlockPos3i(0, 0, 0);
        return new VoxelObject(id, id, HalfBlockPos.centreOf(at, at),
            Collections.singletonMap(zero, new ClipboardBlockEntry(zero, SimpleBlock.of(id), null)), Transform3d.identity(),
            VoxelObjectMetadata.createDefault("Scan"), VoxelObjectType.UNKNOWN, null, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE);
    }

    private static VoxelObjectBaker.Bake bake(VoxelObject o) {
        return VoxelObjectBaker.bake(o, new VoxelObjectBaker.Options(ClipboardTransform.DEFAULT_STATES, VoxelObjectBaker.ENTITY_DATA));
    }

    private Block at(BlockPos3i p) { return world.getOrDefault(p, AIR); }

    private String row() {
        StringBuilder b = new StringBuilder();
        for (int x = 0; x < 5; x++) b.append(at(new BlockPos3i(x, 0, 0)).getId().replace("minecraft:", "").charAt(0));
        return b.toString();
    }

    @Test
    void aRowStepsAlongAndBackAndIsTakenAway() {
        VoxelObject stone = block(0, "minecraft:stone"), gold = block(1, "minecraft:gold_block");
        world.put(new BlockPos3i(0, 0, 0), SimpleBlock.of("minecraft:stone"));
        world.put(new BlockPos3i(1, 0, 0), SimpleBlock.of("minecraft:gold_block"));
        world.put(new BlockPos3i(2, 0, 0), SimpleBlock.of("minecraft:dirt"));
        assertEquals("sgdaa", row());
        PlacementBatch on = PlacementBatch.of(
            Arrays.asList(VoxelObjectPlacement.scanned(bake(stone)), VoxelObjectPlacement.scanned(bake(gold))),
            Arrays.asList(bake(VoxelObjectModifier.translate(stone, 1, 0, 0)), bake(VoxelObjectModifier.translate(gold, 1, 0, 0))), this::at);
        world.putAll(on.writes());
        assertEquals("asgaa", row(), "neither overwrote the other");
        PlacementBatch gone = PlacementBatch.removal(on.after(), this::at);
        world.putAll(gone.writes());
        assertEquals("aadaa", row(), "the dirt under the second comes back, and no copy of a neighbour with it");
    }

    @Test
    void whatStaysAsItIsIsNotWritten() {
        VoxelObject stone = block(0, "minecraft:stone");
        world.put(new BlockPos3i(0, 0, 0), SimpleBlock.of("minecraft:stone"));
        assertEquals(0, PlacementBatch.of(Collections.singletonList(VoxelObjectPlacement.scanned(bake(stone))),
            Collections.singletonList(bake(stone)), this::at).writes().size());
    }

    /** The ground it steps on holds its block already: still written, or another player's undo there would take it. */
    @Test
    void newGroundThatHoldsItsBlockAlreadyIsWritten() {
        VoxelObject stone = block(0, "minecraft:stone");
        world.put(new BlockPos3i(0, 0, 0), SimpleBlock.of("minecraft:stone"));
        world.put(new BlockPos3i(1, 0, 0), SimpleBlock.of("minecraft:stone"));
        PlacementBatch on = PlacementBatch.of(Collections.singletonList(VoxelObjectPlacement.scanned(bake(stone))),
            Collections.singletonList(bake(VoxelObjectModifier.translate(stone, 1, 0, 0))), this::at);
        assertEquals(new java.util.HashSet<>(Arrays.asList(new BlockPos3i(0, 0, 0), new BlockPos3i(1, 0, 0))), on.writes().keySet());
    }

    @Test
    void aBlockPutThereSinceStaysAndIsCountedAndAHoleIsNot() {
        VoxelObject stone = block(0, "minecraft:stone"), gold = block(1, "minecraft:gold_block"), brick = block(2, "minecraft:bricks");
        world.put(new BlockPos3i(0, 0, 0), SimpleBlock.of("minecraft:stone"));
        world.put(new BlockPos3i(1, 0, 0), SimpleBlock.of("minecraft:dirt"));   // was gold; the bricks at 2 were dug out
        PlacementBatch gone = PlacementBatch.removal(Arrays.asList(VoxelObjectPlacement.scanned(bake(stone)),
            VoxelObjectPlacement.scanned(bake(gold)), VoxelObjectPlacement.scanned(bake(brick))), this::at);
        world.putAll(gone.writes());
        assertEquals("adaaa", row());
        assertEquals(1, gone.left());
    }

    @Test
    void aStateTheGameChangedIsStillTheObject() {
        Block far = SimpleBlock.of("minecraft:oak_leaves").withProperty("distance", "7");
        VoxelObject leaves = block(0, "minecraft:oak_leaves");
        world.put(new BlockPos3i(0, 0, 0), far);
        PlacementBatch gone = PlacementBatch.removal(Collections.singletonList(VoxelObjectPlacement.scanned(bake(leaves))), this::at);
        world.putAll(gone.writes());
        assertEquals("aaaaa", row());
        assertEquals(0, gone.left());
    }

    @Test
    void objectsLyingOnEachOtherGoInWhicheverOrderTheyAreListed() {
        VoxelObject low = block(0, "minecraft:stone"), high = block(0, "minecraft:gold_block");
        world.put(new BlockPos3i(0, 0, 0), SimpleBlock.of("minecraft:dirt"));
        PlacementBatch first = PlacementBatch.of(Collections.emptyList(), Collections.singletonList(bake(low)), this::at);
        world.putAll(first.writes());
        PlacementBatch second = PlacementBatch.of(Collections.emptyList(), Collections.singletonList(bake(high)), this::at);
        world.putAll(second.writes());
        assertEquals("gaaaa", row());
        for (boolean upperFirst : new boolean[] {true, false}) {
            VoxelObjectPlacement a = first.after().get(0), b = second.after().get(0);
            PlacementBatch gone = PlacementBatch.removal(upperFirst ? Arrays.asList(b, a) : Arrays.asList(a, b), this::at);
            assertEquals("minecraft:dirt", gone.writes().get(new BlockPos3i(0, 0, 0)).getId());
            assertEquals(0, gone.left());
        }
    }

    @Test
    void aPlacementKeepsItsDimensionWhenItIsBakedAgain() {
        VoxelObjectBaker.Bake bake = bake(block(0, "minecraft:stone"));
        VoxelObjectPlacement there = VoxelObjectPlacement.scanned(bake).in("minecraft:the_nether");
        assertEquals("minecraft:the_nether", there.replan(bake, this::at).after().world());
        assertEquals(null, VoxelObjectPlacement.empty().world());
    }
}
