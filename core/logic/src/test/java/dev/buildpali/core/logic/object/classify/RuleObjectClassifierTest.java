package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.classify.ClassifiedObject.Origin;
import dev.buildpali.api.object.classify.ObjectScan;
import dev.buildpali.api.object.classify.ObjectScene;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the rules make of single cases: ground, touching trees, hand-built trees, hedges, posts, floating land, mod blocks. */
class RuleObjectClassifierTest {

    private static final String LOG = "minecraft:oak_log[axis=y]", LEAVES = "minecraft:oak_leaves[distance=1,persistent=false]",
        PLACED = "minecraft:oak_leaves[distance=1,persistent=true]";

    private final ObjectScene scene = new ObjectScene(0, 0, 0, 24, 16, 24);
    private final Map<String, Integer> numbers = new HashMap<>();

    private void put(int x, int y, int z, String state) {
        scene.set(scene.cellAt(x, y, z), numbers.computeIfAbsent(state, t -> {
            Scenes.State s = new Scenes.State(t);
            return scene.addState(s, Scenes.tagsOf(s.id));
        }));
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) put(x, y, z, state);
    }

    private void ground() {
        fill(0, 0, 0, 23, 1, 23, "minecraft:dirt");
        fill(0, 2, 0, 23, 2, 23, "minecraft:grass_block[snowy=false]");
    }

    private void tree(int x, int z, String leaves) {
        fill(x - 2, 6, z - 2, x + 2, 8, z + 2, leaves);
        fill(x, 3, z, x, 7, z, LOG);
        put(x, 2, z, "minecraft:dirt");
    }

    private ObjectScan scan() { return new RuleObjectClassifier().classify(scene); }

    private static List<ClassifiedObject> trees(ObjectScan scan) {
        return scan.objects().stream().filter(o -> o.type() == VoxelObjectType.TREE).collect(Collectors.toList());
    }

    @Test
    void touchingTreesAreTwoAndTheGroundIsNoPartOfThem() {
        ground();
        tree(6, 10, LEAVES);
        tree(11, 10, LEAVES);
        ObjectScan scan = scan();
        assertEquals(2, scan.objects().size());
        for (ClassifiedObject t : trees(scan)) {
            assertEquals(5 * 5 * 3 + 3, t.cellCount(), "its crown and trunk, nothing of the other or the ground");
            assertEquals(Origin.NATURAL, t.origin());
            assertEquals("oak", t.kind());
            assertTrue(t.confidence() > 0.9);
        }
        assertEquals(24 * 24 * 3, scan.groundCells());
    }

    @Test
    void aTreeOfPlacedLeavesIsATreeSomebodyBuilt() {
        ground();
        tree(10, 10, PLACED);
        List<ClassifiedObject> trees = trees(scan());
        assertEquals(1, trees.size());
        assertEquals(Origin.BUILT, trees.get(0).origin());
        assertTrue(trees.get(0).confidence() >= 0.5);
    }

    @Test
    void aHedgeBesideATreeIsNotTakenByIt() {
        ground();
        tree(10, 10, LEAVES);
        fill(13, 3, 4, 13, 7, 16, PLACED);
        ObjectScan scan = scan();
        assertEquals(1, trees(scan).size());
        assertEquals(78, trees(scan).get(0).cellCount());
        assertEquals(2, scan.objects().size());
        assertEquals(VoxelObjectType.UNKNOWN, scan.objects().get(1).type());
    }

    @Test
    void postsUnderARoofAreNoTrunksEvenWithLeavesAgainstThem() {
        ground();
        for (int x : new int[] {5, 10}) for (int z : new int[] {5, 10}) fill(x, 3, z, x, 6, z, LOG);
        fill(5, 7, 5, 10, 7, 10, "minecraft:oak_slab[type=bottom]");
        tree(13, 8, LEAVES);
        ObjectScan scan = scan();
        assertEquals(1, trees(scan).size());
        assertEquals(1, scan.objects().stream().filter(o -> o.type() == VoxelObjectType.UNKNOWN).count(), "the pavilion is one object");
    }

    @Test
    void aLogWallIsNotATree() {
        ground();
        fill(3, 3, 5, 14, 5, 5, "minecraft:oak_log[axis=x]");
        fill(3, 6, 5, 14, 6, 5, LEAVES);
        assertEquals(0, trees(scan()).size());
    }

    @Test
    void landInTheAirIsAnObjectAndLandBelowIsNot() {
        ground();
        fill(8, 8, 8, 11, 11, 11, "minecraft:stone");
        ObjectScan scan = scan();
        assertEquals(1, scan.objects().size());
        assertEquals(VoxelObjectType.TERRAIN_FEATURE, scan.objects().get(0).type());
        assertEquals(64, scan.objects().get(0).cellCount());
    }

    @Test
    void aBlockWhoseNameEndsInAirIsNotAir() {
        ground();
        fill(8, 3, 8, 10, 3, 10, "furniture:oak_chair[facing=east]");
        ObjectScan scan = scan();
        assertEquals(1, scan.objects().size(), "chairs were taken for air by their name");
        assertEquals(9, scan.objects().get(0).cellCount());
    }

    @Test
    void aTreeWithItsTrunkOutsideIsStillOneButLessSure() {
        fill(8, 10, 8, 12, 12, 12, LEAVES);
        fill(10, 9, 10, 10, 11, 10, LOG);
        List<ClassifiedObject> trees = trees(scan());
        assertEquals(1, trees.size());
        assertTrue(trees.get(0).confidence() < 0.7);
    }
}
