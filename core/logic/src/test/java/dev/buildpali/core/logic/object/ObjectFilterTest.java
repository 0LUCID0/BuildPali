package dev.buildpali.core.logic.object;

import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.ObjectOrigin;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.object.ObjectFilter.Match;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which objects a type word means: trees somebody built and guesses are never taken unasked. */
class ObjectFilterTest {

    private static VoxelObject object(VoxelObjectType type, String kind, ObjectOrigin origin, double confidence) {
        BlockPos3i o = new BlockPos3i(0, 0, 0);
        return new VoxelObject("id", "name", HalfBlockPos.centreOf(o, o), Collections.emptyMap(), Transform3d.identity(),
            VoxelObjectMetadata.createDefault("Scan").withFinding(kind, origin, confidence), type, null, RotationMode.SHEAR,
            VoxelObject.CURRENT_BAKE_RULE);
    }

    private static final VoxelObject OAK = object(VoxelObjectType.TREE, "oak", ObjectOrigin.NATURAL, 0.9),
        BUILT_OAK = object(VoxelObjectType.TREE, "oak", ObjectOrigin.BUILT, 0.9),
        MAYBE_OAK = object(VoxelObjectType.TREE, "oak", ObjectOrigin.NATURAL, 0.3),
        HOUSE = object(VoxelObjectType.BUILDING, "spruce", ObjectOrigin.BUILT, 0.9),
        MAYBE_HOUSE = object(VoxelObjectType.BUILDING, "spruce", ObjectOrigin.BUILT, 0.3),
        LAND = object(VoxelObjectType.TERRAIN_FEATURE, "", ObjectOrigin.NATURAL, 1);

    private static ObjectFilter of(String type, String kind, String made, boolean unsure) {
        return new ObjectFilter(type, kind, made, unsure);
    }

    @Test
    void treesMeansThoseThatGrewUnlessTheBuiltOnesAreAskedFor() {
        ObjectFilter trees = of("tree", "", "", false);
        assertEquals(Match.YES, trees.match(OAK));
        assertEquals(Match.BUILT, trees.match(BUILT_OAK));
        assertEquals(Match.UNSURE, trees.match(MAYBE_OAK));
        assertEquals(Match.NO, trees.match(HOUSE));
        assertEquals(Match.NO, of("tree", "", "built", false).match(OAK));
        assertEquals(Match.YES, of("tree", "", "built", false).match(BUILT_OAK));
        assertEquals(Match.YES, of("tree", "", "all", false).match(BUILT_OAK));
        assertEquals(Match.YES, of("tree", "", "", true).match(MAYBE_OAK));
        assertEquals(Match.NO, of("tree", "birch", "", false).match(OAK));
        assertEquals(Match.YES, of("building", "Spruce", "", false).match(HOUSE));
    }

    @Test
    void keepingTreesKeepsEveryTreeTheLandAndTheGuesses() {
        ObjectFilter trees = of("tree", "", "", false);
        assertEquals(Match.YES, trees.keep(OAK));
        assertEquals(Match.YES, trees.keep(BUILT_OAK));
        assertEquals(Match.YES, trees.keep(MAYBE_OAK));
        assertEquals(Match.NO, trees.keep(HOUSE));
        assertEquals(Match.UNSURE, trees.keep(MAYBE_HOUSE));
        assertEquals(Match.UNSURE, trees.keep(LAND));
        assertEquals(Match.NO, of("tree", "", "", true).keep(MAYBE_HOUSE));
        assertEquals(Match.UNSURE, of("tree", "", "", true).keep(LAND));
        assertEquals(Match.NO, of("tree", "", "natural", false).keep(BUILT_OAK));
    }
}
