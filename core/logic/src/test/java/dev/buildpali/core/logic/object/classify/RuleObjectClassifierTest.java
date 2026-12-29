package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.ObjectOrigin;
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
            assertEquals(ObjectOrigin.NATURAL, t.origin());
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
        assertEquals(ObjectOrigin.BUILT, trees.get(0).origin());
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
        assertEquals(VoxelObjectType.DECORATION, scan.objects().get(1).type());
    }

    @Test
    void postsUnderARoofAreNoTrunksEvenWithLeavesAgainstThem() {
        ground();
        for (int x : new int[] {5, 10}) for (int z : new int[] {5, 10}) fill(x, 3, z, x, 6, z, LOG);
        fill(5, 7, 5, 10, 7, 10, "minecraft:oak_slab[type=bottom]");
        tree(13, 8, LEAVES);
        ObjectScan scan = scan();
        assertEquals(1, trees(scan).size());
        assertEquals(1, scan.objects().stream().filter(o -> o.type() != VoxelObjectType.TREE).count(), "the pavilion is one object");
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

    private static ClassifiedObject only(ObjectScan scan, VoxelObjectType type) {
        List<ClassifiedObject> of = scan.objects().stream().filter(o -> o.type() == type).collect(Collectors.toList());
        assertEquals(1, of.size(), () -> type + " in " + scan.objects().stream().map(o -> o.type() + " " + o.kind()).collect(Collectors.joining(", ")));
        return of.get(0);
    }

    @Test
    void aStoneHouseKeepsItsWallsAndTheGroundIsNoPartOfIt() {
        ground();
        fill(5, 3, 5, 13, 7, 13, "minecraft:stone");
        fill(6, 3, 6, 12, 6, 12, "minecraft:air");
        fill(5, 7, 5, 13, 7, 13, "minecraft:oak_planks");
        fill(9, 3, 5, 9, 3, 5, "minecraft:oak_door[facing=north,half=lower,hinge=left,open=false,powered=false]");
        fill(9, 4, 5, 9, 4, 5, "minecraft:oak_door[facing=north,half=upper,hinge=left,open=false,powered=false]");
        fill(5, 5, 8, 5, 5, 10, "minecraft:glass_pane[east=false,north=true,south=true,waterlogged=false,west=false]");
        put(7, 3, 7, "minecraft:crafting_table");
        put(8, 3, 7, "minecraft:chest[facing=north,type=single,waterlogged=false]");
        ClassifiedObject house = only(scan(), VoxelObjectType.BUILDING);
        assertEquals(ObjectOrigin.BUILT, house.origin());
        for (int c : house.cells()) assertTrue(scene.y(c) >= 3, "no ground in the house");
        assertTrue(house.cellCount() >= 9 * 9 * 5 - 7 * 7 * 4, "walls and roof are in it: " + house.cellCount());
    }

    @Test
    void aPathSunkInTheGroundIsAPathAndACircuitIsRedstone() {
        ground();
        fill(0, 2, 4, 23, 2, 5, "minecraft:dirt_path");
        fill(4, 3, 14, 12, 3, 14, "minecraft:redstone_wire[east=side,north=none,power=0,south=none,west=side]");
        put(13, 3, 14, "minecraft:repeater[delay=1,facing=west,locked=false,powered=false]");
        put(14, 3, 14, "minecraft:piston[extended=false,facing=east]");
        ObjectScan scan = scan();
        assertEquals(48, only(scan, VoxelObjectType.ROAD_PATH).cellCount());
        assertEquals(11, only(scan, VoxelObjectType.REDSTONE_CIRCUIT).cellCount());
    }

    @Test
    void aJungleBushKeepsItsOakLeavesBesideAnOak() {
        ground();
        tree(10, 10, LEAVES);
        put(13, 3, 10, "minecraft:jungle_log[axis=y]");
        fill(12, 4, 9, 14, 5, 11, LEAVES);
        List<ClassifiedObject> trees = trees(scan());
        assertEquals(2, trees.size());
        ClassifiedObject bush = trees.stream().filter(t -> t.cellCount() < 40).findFirst().get();
        assertTrue(bush.cellCount() >= 16, "its log and the leaves on it, less a few right under the oak: " + bush.cellCount());
    }

    @Test
    void aMushroomKeepsTheCapThatHangsRoundItsStemUnderAnOak() {
        ground();
        tree(13, 10, LEAVES);
        fill(8, 3, 10, 8, 6, 10, "minecraft:mushroom_stem");
        fill(7, 7, 9, 9, 7, 11, "minecraft:red_mushroom_block");
        for (int d = -1; d <= 1; d++) {
            fill(6, 5, 10 + d, 6, 6, 10 + d, "minecraft:red_mushroom_block");
            fill(10, 5, 10 + d, 10, 6, 10 + d, "minecraft:red_mushroom_block");
            fill(8 + d, 5, 8, 8 + d, 6, 8, "minecraft:red_mushroom_block");
            fill(8 + d, 5, 12, 8 + d, 6, 12, "minecraft:red_mushroom_block");
        }
        List<ClassifiedObject> trees = trees(scan());
        assertEquals(2, trees.size());
        assertEquals(4 + 9 + 24, trees.stream().filter(t -> t.kind().endsWith("mushroom")).findFirst().get().cellCount());
    }

    @Test
    void aBoulderAndVinesAreLandNotSomethingBuilt() {
        ground();
        fill(5, 3, 5, 7, 4, 7, "minecraft:mossy_cobblestone");
        fill(15, 6, 15, 17, 9, 15, "minecraft:cave_vines_plant[berries=false]");
        ObjectScan scan = scan();
        assertEquals(2, scan.objects().size());
        for (ClassifiedObject o : scan.objects()) assertEquals(VoxelObjectType.TERRAIN_FEATURE, o.type());
    }
}
