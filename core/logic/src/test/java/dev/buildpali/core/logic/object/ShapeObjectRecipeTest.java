package dev.buildpali.core.logic.object;

import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveHeader;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ObjectEntry;
import dev.buildpali.core.logic.shape.ConeShape;
import dev.buildpali.core.logic.shape.CylinderShape;
import dev.buildpali.core.logic.shape.DomeShape;
import dev.buildpali.core.logic.shape.SphereShape;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins shape objects (CMD-OBJECT-19..21): a turned, scaled or mirrored shape object equals a freshly generated shape, and the recipe survives the archive.
 */
public class ShapeObjectRecipeTest {

    private static final BlockPos3i C = BlockPos3i.of(10, 64, -7);

    private static ShapeObjectRecipe recipe(String type, boolean hollow, String axis, Object... numbers) {
        Map<String, Double> m = new HashMap<>();
        for (int i = 0; i < numbers.length; i += 2) m.put((String) numbers[i], ((Number) numbers[i + 1]).doubleValue());
        return new ShapeObjectRecipe(type, m, hollow, axis, "minecraft:stone");
    }

    private static VoxelObject object(ShapeObjectRecipe r) {
        return ShapeObjectRecipe.object("obj", "shape", r, C);
    }

    private static Set<BlockPos3i> baked(VoxelObject o) {
        return VoxelObjectBaker.bake(o).blocks().keySet();
    }

    private static Set<BlockPos3i> generated(Shape s) {
        return s.generatePositions().collect(Collectors.toSet());
    }

    private static Transform3d turn(Transform3d.Axis axis, double deg) {
        return Transform3d.identity().rotated(axis, deg);
    }

    @Test
    @DisplayName("Kept as an object, every round shape first bakes to exactly what the shape command writes")
    void identityBakeIsTheGeneratedShape() {
        for (boolean hollow : new boolean[]{false, true}) {
            for (double r : new double[]{3, 3.5}) {
                assertEquals(generated(new SphereShape(r, hollow, C)), baked(object(recipe("sphere", hollow, null, "radius", r))));
                for (String axis : new String[]{"x", "y", "z"}) {
                    assertEquals(generated(new CylinderShape(r, 5, hollow, axis, C)),
                        baked(object(recipe("cylinder", hollow, axis, "radius", r, "height", 5))), "cylinder " + axis + " " + r);
                    assertEquals(generated(new ConeShape(r, 6, hollow, axis, C)),
                        baked(object(recipe("cone", hollow, axis, "radius", r, "height", 6))), "cone " + axis + " " + r);
                }
                for (String facing : new String[]{"up", "down", "north", "south", "east", "west"}) {
                    assertEquals(generated(new DomeShape(r, hollow, facing, C)),
                        baked(object(recipe("dome", hollow, facing, "radius", r))), "dome " + facing + " " + r);
                }
            }
        }
        // the source blocks are that shape too, keyed from the anchor
        VoxelObject o = object(recipe("torus", false, null, "major", 6, "minor", 2));
        assertEquals(baked(o).size(), o.blockCount());
    }

    @Test
    @DisplayName("A Y cylinder turned 90 degrees about X is the Z cylinder, solid and hollow, odd and even widths")
    void quarterTurnedCylinderIsTheOtherAxis() {
        for (boolean hollow : new boolean[]{false, true}) {
            for (double r : new double[]{3, 2.5}) {
                VoxelObject y = object(recipe("cylinder", hollow, "y", "radius", r, "height", 7));
                assertEquals(generated(new CylinderShape(r, 7, hollow, "z", C)),
                    baked(y.withTransform(turn(Transform3d.Axis.X, 90))), "hollow=" + hollow + " r=" + r);
            }
        }
    }

    @Test
    @DisplayName("A turn by any angle about a shape's own axis leaves it unchanged (blocks are re-sampled, not sheared)")
    void anyAngleAboutTheAxisChangesNothing() {
        Set<BlockPos3i> sphere = generated(new SphereShape(6, false, C));
        Set<BlockPos3i> cylinder = generated(new CylinderShape(5, 6, true, "y", C));
        for (double deg : new double[]{10, 37, 45, 133}) {
            assertEquals(sphere, baked(object(recipe("sphere", false, null, "radius", 6))
                .withTransform(turn(Transform3d.Axis.Y, deg))), "sphere " + deg);
            assertEquals(sphere, baked(object(recipe("sphere", false, null, "radius", 6))
                .withTransform(turn(Transform3d.Axis.Z, deg).rotated(Transform3d.Axis.X, deg))), "sphere xz " + deg);
            assertEquals(cylinder, baked(object(recipe("cylinder", true, "y", "radius", 5, "height", 6))
                .withTransform(turn(Transform3d.Axis.Y, deg))), "cylinder " + deg);
        }
    }

    @Test
    @DisplayName("Scaled by s, a shape is sampled as f(p / s) · min(s): a radius-1 sphere times 3 is the radius-4 sphere")
    void scaledShapeIsTheBiggerShape() {
        VoxelObject small = object(recipe("sphere", false, null, "radius", 1));
        assertEquals(generated(new SphereShape(4, false, C)), baked(small.withTransform(Transform3d.identity().withScale(3, 3, 3))));
        VoxelObject hollow = object(recipe("sphere", true, null, "radius", 1));
        assertEquals(generated(new SphereShape(4, true, C)), baked(hollow.withTransform(Transform3d.identity().withScale(3, 3, 3))));
    }

    @Test
    @DisplayName("Mirrored across its base, an upward dome is the downward dome; moved, it moves whole blocks")
    void mirrorAndOffset() {
        VoxelObject up = object(recipe("dome", false, "up", "radius", 4));
        assertEquals(generated(new DomeShape(4, false, "down", C)), baked(up.withTransform(Transform3d.identity().mirrored(Transform3d.Axis.Y))));
        assertEquals(generated(new DomeShape(4, false, "up", C.add(3, -2, 5))),
            baked(up.withTransform(Transform3d.identity().translated(3, -2, 5))));
    }

    @Test
    @DisplayName("A shape bake writes no data and is no bijection, so drift on it is refused rather than absorbed")
    void fieldBakeIsNotABijection() {
        VoxelObject o = object(recipe("sphere", false, null, "radius", 3));
        VoxelObjectBaker.Bake b = VoxelObjectBaker.bake(o);
        assertTrue(b.ok());
        assertFalse(b.bijective());
        VoxelObjectPlacement placed = VoxelObjectPlacement.scanned(b);
        BlockPos3i any = b.blocks().keySet().iterator().next();
        Map<BlockPos3i, dev.buildpali.api.world.Block> drift =
            Collections.singletonMap(any, dev.buildpali.api.world.impl.SimpleBlock.of("minecraft:dirt"));
        assertNull(placed.absorb(o, drift, null));
    }

    @Test
    @DisplayName("Swapping the shape's block keeps it a shape; baking it into blocks drops the recipe")
    void sourceEdits() {
        VoxelObject o = object(recipe("sphere", false, null, "radius", 3)).withTransform(turn(Transform3d.Axis.Y, 30));
        VoxelObject swapped = VoxelObjectModifier.replaceMaterial(o, "minecraft:stone", "minecraft:glass");
        assertEquals("minecraft:glass", ((ProceduralRecipe.ShapeFieldRecipe) swapped.recipe()).getBlockState());
        assertTrue(VoxelObjectBaker.bake(swapped).blocks().values().stream()
            .allMatch(e -> e.block().getId().equals("minecraft:glass")));
        VoxelObject fixed = VoxelObjectModifier.bake(o, null);
        assertNull(fixed.recipe());
        assertEquals(baked(o), baked(fixed));
    }

    @Test
    @DisplayName("The shape recipe survives a .bpobj round trip, and the loaded object bakes the same")
    void archiveRoundTrip() throws Exception {
        VoxelObject o = object(recipe("cone", true, "z", "radius", 4.5, "height", 9))
            .withTransform(turn(Transform3d.Axis.X, 25).withScale(1.5, 1.5, 2));
        VoxelObjectArchive archive = new VoxelObjectArchive(new ArchiveHeader(1, 3955, 1L, "s"),
            Collections.singletonList(new ObjectEntry(o, null, -1)), null, -1);
        VoxelObject back = VoxelObjectArchiveCodec.readArchive(VoxelObjectArchiveCodec.writeArchive(archive))
            .entries().get(0).object();
        assertEquals(o.recipe(), back.recipe());
        assertEquals(baked(o), baked(back));
        assertEquals(o.pivot(), back.pivot());
        assertEquals(HalfBlockPos.ofDoubled(2 * C.getX() + 1, 2 * C.getY() + 1, 2 * C.getZ()), back.pivot());
    }
}
