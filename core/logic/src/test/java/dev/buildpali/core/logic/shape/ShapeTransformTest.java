package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that dir= turns a shape's top to the named side without mirroring, and that scale= stretches it without gaps.
 */
class ShapeTransformTest {

    private static final BlockPos3i ANCHOR = BlockPos3i.of(100, 64, -20);

    private static Set<String> keys(List<BlockPos3i> ps) {
        return ps.stream().map(p -> p.getX() + "," + p.getY() + "," + p.getZ()).collect(Collectors.toSet());
    }

    @Test
    void cylinderPointsWhereDirSays() {
        List<BlockPos3i> up = new CylinderShape(2, 6, false, ANCHOR).generatePositions().collect(Collectors.toList());
        int topUp = up.stream().mapToInt(BlockPos3i::getY).max().getAsInt();
        assertTrue(topUp > ANCHOR.getY() + 3, "a plain cylinder grows up from its anchor");

        List<BlockPos3i> east = new ShapeTransform("east", 1, 1, 1).apply(up, ANCHOR);
        assertEquals(up.size(), east.size());
        assertEquals(topUp - ANCHOR.getY(), east.stream().mapToInt(BlockPos3i::getX).max().getAsInt() - ANCHOR.getX());
        assertTrue(east.stream().allMatch(p -> Math.abs(p.getY() - ANCHOR.getY()) <= 2), "now lies along x");

        List<BlockPos3i> down = new ShapeTransform("down", 1, 1, 1).apply(up, ANCHOR);
        assertEquals(ANCHOR.getY() - (topUp - ANCHOR.getY()), down.stream().mapToInt(BlockPos3i::getY).min().getAsInt());

        List<BlockPos3i> north = new ShapeTransform("north", 1, 1, 1).apply(up, ANCHOR);
        assertEquals(ANCHOR.getZ() - (topUp - ANCHOR.getY()), north.stream().mapToInt(BlockPos3i::getZ).min().getAsInt());
    }

    @Test
    void everyDirectionIsARotation() {
        for (dev.buildpali.core.logic.type.Direction dir : dev.buildpali.core.logic.type.Direction.values()) {
            if (dir == dev.buildpali.core.logic.type.Direction.ME) continue;
            String d = dir.word();
            ShapeTransform t = new ShapeTransform(d, 1, 1, 1);
            int[] ex = t.turn(1, 0, 0), ey = t.turn(0, 1, 0), ez = t.turn(0, 0, 1);
            int det = ex[0] * (ey[1] * ez[2] - ey[2] * ez[1]) - ex[1] * (ey[0] * ez[2] - ey[2] * ez[0])
                + ex[2] * (ey[0] * ez[1] - ey[1] * ez[0]);
            assertEquals(1, det, d + " must turn, not mirror");
        }
        assertArrayEquals(new int[]{0, 0, 1}, new ShapeTransform("south", 1, 1, 1).turn(0, 1, 0));
        assertArrayEquals(new int[]{-1, 0, 0}, new ShapeTransform("west", 1, 1, 1).turn(0, 1, 0));
    }

    @Test
    void scaleStretchesAlongTheShapesOwnAxes() {
        List<BlockPos3i> sphere = new SphereShape(4, false, ANCHOR).generatePositions().collect(Collectors.toList());
        List<BlockPos3i> tall = new ShapeTransform("up", 1, 2, 1).apply(sphere, ANCHOR);
        int h0 = span(sphere, 1), h1 = span(tall, 1);
        assertEquals(h0 * 2, h1);
        assertEquals(span(sphere, 0), span(tall, 0));
        double ratio = (double) tall.size() / sphere.size();
        assertTrue(ratio > 1.8 && ratio < 2.2, "twice as tall holds about twice the blocks: " + ratio);

        // stretched in its own frame, then turned: a tall cylinder pointing east is long in x
        List<BlockPos3i> cyl = new CylinderShape(2, 4, false, ANCHOR).generatePositions().collect(Collectors.toList());
        List<BlockPos3i> longEast = new ShapeTransform("east", 1, 3, 1).apply(cyl, ANCHOR);
        assertEquals(span(cyl, 1) * 3, span(longEast, 0));
    }

    @Test
    void stretchedShellHasNoHoles() {
        List<BlockPos3i> shell = new SphereShape(5, true, ANCHOR).generatePositions().collect(Collectors.toList());
        List<BlockPos3i> big = new ShapeTransform("up", 3, 3, 3).apply(shell, ANCHOR);
        Set<String> set = keys(big);
        // every column through the middle meets the stretched shell going up from the centre
        int cx = ANCHOR.getX(), cy = ANCHOR.getY(), cz = ANCHOR.getZ();
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                boolean hit = false;
                for (int y = cy; y <= cy + 20 && !hit; y++) hit = set.contains((cx + dx) + "," + y + "," + (cz + dz));
                assertTrue(hit, "a ray up at " + dx + "," + dz + " must hit the shell");
            }
        }
    }

    @Test
    void splitTakesTheWordsOffTheEnd() {
        ShapeTransform.Split s = ShapeTransform.split("shape cone stone 3 6 h dir=down scale=2");
        assertEquals("shape cone stone 3 6 h", s.line);
        assertNull(s.error);
        assertEquals("down", s.transform.dir);
        assertEquals(2.0, s.transform.sy);

        ShapeTransform.Split xyz = ShapeTransform.split("shape sphere stone 3 scale=1,2,0.5");
        assertEquals(0.5, xyz.transform.sz);

        assertEquals("dir=left", ShapeTransform.split("shape sphere stone 3 dir=left").error);
        assertNotNull(ShapeTransform.split("shape sphere stone 3 scale=20").error);
        assertNotNull(ShapeTransform.split("shape sphere stone 3 scale=1,2").error);
        assertTrue(ShapeTransform.split("ores stone").transform.isIdentity());
    }

    @Test
    void tooLargeAStretchIsRefused() {
        List<BlockPos3i> sphere = new SphereShape(60, false, ANCHOR).generatePositions().collect(Collectors.toList());
        assertThrows(IllegalStateException.class, () -> new ShapeTransform("up", 8, 8, 8).apply(sphere, ANCHOR));
    }

    private static int span(List<BlockPos3i> ps, int axis) {
        Set<Integer> vals = new HashSet<Integer>();
        for (BlockPos3i p : ps) vals.add(axis == 0 ? p.getX() : axis == 1 ? p.getY() : p.getZ());
        return vals.stream().mapToInt(Integer::intValue).max().getAsInt() - vals.stream().mapToInt(Integer::intValue).min().getAsInt() + 1;
    }
}
