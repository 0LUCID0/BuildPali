package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The recipe structures' shapes. */
class StructureRecipesTest {

    private static final BlockPos3i O = BlockPos3i.of(0, 64, 0);

    private static Set<String> places(List<StructureRecipes.Part> parts) {
        Set<String> out = new HashSet<String>();
        for (StructureRecipes.Part p : parts) out.add((p.pos.getX()) + "," + (p.pos.getY() - 64) + "," + p.pos.getZ());
        return out;
    }

    @Test
    void aPillarHasABaseACapitalAndAShaft() {
        List<StructureRecipes.Part> parts = StructureRecipes.pillar(O, 6);
        assertEquals(9 + 9 + 4, parts.size());
        Set<String> at = places(parts);
        assertTrue(at.contains("-1,0,-1") && at.contains("1,0,1"), "base 3x3");
        assertTrue(at.contains("-1,5,1") && at.contains("1,5,-1"), "capital 3x3");
        assertTrue(at.contains("0,3,0") && !at.contains("1,3,0"), "a one-block shaft");
    }

    @Test
    void anArchSpansAcrossTheViewOnTwoLegs() {
        Set<String> north = places(StructureRecipes.arch(O, 7, "north"));   // spans east-west
        assertTrue(north.contains("-3,0,0") && north.contains("3,0,0"), "legs 3 either side");
        assertTrue(north.contains("0,6,0"), "the keystone at radius + radius");
        assertFalse(north.contains("0,0,0"), "open underneath");
        for (String p : north) assertTrue(p.endsWith(",0"), "one block deep, across x: " + p);
        Set<String> east = places(StructureRecipes.arch(O, 7, "east"));   // spans north-south
        assertTrue(east.contains("0,0,-3") && east.contains("0,0,3"));
    }

    @Test
    void aSpiralTurnsItsStairsRoundTheColumn() {
        List<StructureRecipes.Part> parts = StructureRecipes.spiral(O, 3, 16);
        Set<String> facings = new HashSet<String>();
        int column = 0;
        for (StructureRecipes.Part p : parts) {
            if (p.role == StructureRecipes.Role.BLOCK) {
                assertEquals(0, p.pos.getX());
                assertEquals(0, p.pos.getZ());
                column++;
            } else {
                assertNotNull(p.facing);
                facings.add(p.facing);
            }
        }
        assertEquals(16, column, "a centre column the full height");
        assertEquals(4, facings.size(), "the stairs face all four ways as they go round: " + facings);
        // every level has its own stairs
        Set<Integer> levels = new HashSet<Integer>();
        for (StructureRecipes.Part p : parts) if (p.role == StructureRecipes.Role.STAIR) levels.add(p.pos.getY());
        assertEquals(16, levels.size());
    }

    @Test
    void aWallRunsForwardWithMerlonsOnEveryOtherBlock() {
        Set<String> wall = places(StructureRecipes.wall(O, 5, "south"));
        assertEquals(5 * 4 + 3, wall.size());
        assertTrue(wall.contains("0,3,4"), "five long toward the south");
        assertTrue(wall.contains("0,4,0") && !wall.contains("0,4,1") && wall.contains("0,4,2"), "merlons alternate");
    }
}
