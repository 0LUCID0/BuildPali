package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The magic select's options: what it compares, how far a join reaches, surface only, up or down only. */
class FuzzySelectorOptionsTest {

    /** A small world: block ids and states by position, air elsewhere. */
    private final Map<BlockPos3i, String> ids = new HashMap<BlockPos3i, String>();
    private final Map<BlockPos3i, String> states = new HashMap<BlockPos3i, String>();
    private final Set<BlockPos3i> passable = new HashSet<BlockPos3i>();

    private void put(int x, int y, int z, String id, String state) {
        BlockPos3i p = BlockPos3i.of(x, y, z);
        ids.put(p, id);
        states.put(p, id + state);
    }

    private FuzzySelector.Options opts() {
        FuzzySelector.Options o = new FuzzySelector.Options();
        o.id = p -> ids.getOrDefault(BlockPos3i.of(p.getX(), p.getY(), p.getZ()), "minecraft:air");
        o.state = p -> states.getOrDefault(BlockPos3i.of(p.getX(), p.getY(), p.getZ()), "minecraft:air");
        o.solid = p -> !passable.contains(BlockPos3i.of(p.getX(), p.getY(), p.getZ()));
        return o;
    }

    private int count(FuzzySelector.Options o) {
        return FuzzySelector.select(BlockPos3i.of(0, 0, 0), o).positions.size();
    }

    @Test
    void stateCompareKeepsOnlyTheSameState() {
        put(0, 0, 0, "minecraft:oak_stairs", "[facing=north]");
        put(1, 0, 0, "minecraft:oak_stairs", "[facing=north]");
        put(2, 0, 0, "minecraft:oak_stairs", "[facing=south]");
        FuzzySelector.Options o = opts();
        assertEquals(3, count(o), "block compare: any state joins");
        o.compare = FuzzySelector.Compare.STATE;
        assertEquals(2, count(o), "state compare: the south-facing stair stays out");
    }

    @Test
    void solidCompareJoinsSolidsOfAnyKindButNotPassables() {
        put(0, 0, 0, "minecraft:stone", "");
        put(1, 0, 0, "minecraft:glass_pane", "");
        put(2, 0, 0, "minecraft:poppy", "");
        passable.add(BlockPos3i.of(2, 0, 0));
        put(3, 0, 0, "minecraft:stone", "");
        FuzzySelector.Options o = opts();
        o.compare = FuzzySelector.Compare.SOLID;
        assertEquals(2, count(o), "stone and the pane join; the flower stops it, so the far stone does not");
        o.compare = FuzzySelector.Compare.ANY;
        assertEquals(4, count(o), "any: the flower joins too");
    }

    @Test
    void rangeJumpsAGap() {
        put(0, 0, 0, "minecraft:oak_leaves", "");
        put(2, 0, 0, "minecraft:oak_leaves", "");   // one air block between
        put(5, 0, 0, "minecraft:oak_leaves", "");   // two more beyond
        FuzzySelector.Options o = opts();
        assertEquals(1, count(o), "touching only: the gap stops it");
        o.range = 2;
        assertEquals(2, count(o), "a reach of 2 jumps a one-block gap");
        o.range = 3;
        assertEquals(3, count(o), "a reach of 3 jumps a two-block gap");
        o.range = 99;
        assertEquals(3, count(o), "capped at the largest reach");
    }

    @Test
    void rangeWithoutEdgesGoesStraightOut() {
        put(0, 0, 0, "minecraft:stone", "");
        put(2, 2, 0, "minecraft:stone", "");   // diagonal, two out
        FuzzySelector.Options o = opts();
        o.range = 2;
        assertEquals(1, count(o), "no edges: a jump goes along one axis");
        o.edges = true;
        assertEquals(2, count(o), "with edges: diagonal jumps too");
    }

    @Test
    void surfaceOnlyLeavesTheInsideOut() {
        for (int x = 0; x < 3; x++)
            for (int y = 0; y < 3; y++)
                for (int z = 0; z < 3; z++) put(x, y, z, "minecraft:stone", "");
        FuzzySelector.Options o = opts();
        assertEquals(27, count(o));
        o.surfaceOnly = true;
        FuzzySelector.Result r = FuzzySelector.select(BlockPos3i.of(0, 0, 0), o);
        assertEquals(26, r.positions.size(), "the middle block touches no air");
        assertFalse(r.positions.contains(BlockPos3i.of(1, 1, 1)));
    }

    @Test
    void upAndDownKeepToOneSideOfTheClick() {
        for (int y = -2; y <= 2; y++) put(0, y, 0, "minecraft:oak_log", "");
        FuzzySelector.Options o = opts();
        assertEquals(5, count(o));
        o.direction = FuzzySelector.Direction.UP;
        FuzzySelector.Result up = FuzzySelector.select(BlockPos3i.of(0, 0, 0), o);
        assertEquals(3, up.positions.size(), "the clicked block and the two above");
        for (BlockPos3i p : up.positions) assertTrue(p.getY() >= 0);
        o.direction = FuzzySelector.Direction.DOWN;
        assertEquals(3, count(o), "the clicked block and the two below");
    }

    @Test
    void wordsAndParseAgree() {
        String w = FuzzySelector.words(FuzzySelector.Compare.STATE, true, 3, true, FuzzySelector.Direction.DOWN);
        FuzzySelector.Options o = FuzzySelector.parse("m" + w + "|add", new FuzzySelector.Options());
        assertEquals(FuzzySelector.Compare.STATE, o.compare);
        assertTrue(o.edges);
        assertEquals(3, o.range);
        assertTrue(o.surfaceOnly);
        assertEquals(FuzzySelector.Direction.DOWN, o.direction);
        FuzzySelector.Options plain = FuzzySelector.parse("m|sub|range=x", new FuzzySelector.Options());
        assertEquals(FuzzySelector.Compare.BLOCK, plain.compare, "the set mode is not a compare");
        assertEquals(1, plain.range, "a bad number keeps the reach of 1");
    }

    @Test
    void limitStillHolds() {
        for (int x = 0; x < 100; x++) put(x, 0, 0, "minecraft:stone", "");
        FuzzySelector.Options o = opts();
        o.maxBlocks = 10;
        FuzzySelector.Result r = FuzzySelector.select(BlockPos3i.of(0, 0, 0), o);
        assertEquals(10, r.positions.size());
        assertTrue(r.limitHit);
    }
}
