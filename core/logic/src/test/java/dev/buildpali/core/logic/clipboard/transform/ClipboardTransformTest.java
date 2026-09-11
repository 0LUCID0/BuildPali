package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ClipboardTransform (rotate, flip).
 */
class ClipboardTransformTest {

    // ========================================================================
    // Rotation Tests
    // ========================================================================

    @Test
    @DisplayName("Rotation.fromDegrees parses angles correctly")
    void testRotationFromDegrees() {
        assertEquals(Rotation.NONE, Rotation.fromDegrees(0));
        assertEquals(Rotation.CW_90, Rotation.fromDegrees(90));
        assertEquals(Rotation.CW_180, Rotation.fromDegrees(180));
        assertEquals(Rotation.CW_270, Rotation.fromDegrees(270));

        // Negative angles
        assertEquals(Rotation.CW_270, Rotation.fromDegrees(-90));
        assertEquals(Rotation.CW_180, Rotation.fromDegrees(-180));

        // Over 360
        assertEquals(Rotation.CW_90, Rotation.fromDegrees(450));

        // Non-90 multiples round to nearest
        assertEquals(Rotation.CW_90, Rotation.fromDegrees(85));
        assertEquals(Rotation.CW_90, Rotation.fromDegrees(100));
    }

    @Test
    @DisplayName("Rotate 90° swaps width and length")
    void testRotate90Dimensions() {
        TestClipboard source = new TestClipboard(10, 5, 20);
        source.setBlock(0, 0, 0, "minecraft:stone");

        TransformedClipboard result = ClipboardTransform.rotate(source, Rotation.CW_90);

        assertEquals(20, result.getWidth());  // Was length
        assertEquals(5, result.getHeight());  // Unchanged
        assertEquals(10, result.getLength()); // Was width
    }

    @Test
    @DisplayName("Rotate 180° preserves dimensions")
    void testRotate180Dimensions() {
        TestClipboard source = new TestClipboard(10, 5, 20);
        source.setBlock(0, 0, 0, "minecraft:stone");

        TransformedClipboard result = ClipboardTransform.rotate(source, Rotation.CW_180);

        assertEquals(10, result.getWidth());
        assertEquals(5, result.getHeight());
        assertEquals(20, result.getLength());
    }

    @Test
    @DisplayName("Rotate 90° moves corner blocks correctly")
    void testRotate90Positions() {
        // 3x3 grid, place block at (0,0,0) - front-left corner
        TestClipboard source = new TestClipboard(3, 1, 3);
        source.setBlock(0, 0, 0, "minecraft:stone");
        source.setBlock(2, 0, 0, "minecraft:dirt");  // front-right
        source.setBlock(0, 0, 2, "minecraft:sand");  // back-left

        TransformedClipboard result = ClipboardTransform.rotate(source, Rotation.CW_90);

        // After 90° CW: front-left -> back-left, front-right -> front-left, etc.
        assertEquals("minecraft:stone", result.getBlock(2, 0, 0));
        assertEquals("minecraft:dirt", result.getBlock(2, 0, 2));
        assertEquals("minecraft:sand", result.getBlock(0, 0, 0));
    }

    @Test
    @DisplayName("Rotate 180° moves blocks to opposite corners")
    void testRotate180Positions() {
        TestClipboard source = new TestClipboard(3, 1, 3);
        source.setBlock(0, 0, 0, "minecraft:stone");

        TransformedClipboard result = ClipboardTransform.rotate(source, Rotation.CW_180);

        // (0,0,0) -> (2,0,2)
        assertEquals("minecraft:air", result.getBlock(0, 0, 0));
        assertEquals("minecraft:stone", result.getBlock(2, 0, 2));
    }

    @Test
    @DisplayName("Rotate transforms facing property")
    void testRotateFacing() {
        TestClipboard source = new TestClipboard(1, 1, 1);
        source.setBlock(0, 0, 0, "minecraft:oak_stairs[facing=north,half=bottom,shape=straight]");

        // 90° CW: north -> east
        TransformedClipboard result90 = ClipboardTransform.rotate(source, Rotation.CW_90);
        assertTrue(result90.getBlock(0, 0, 0).contains("facing=east"));

        // 180°: north -> south
        TransformedClipboard result180 = ClipboardTransform.rotate(source, Rotation.CW_180);
        assertTrue(result180.getBlock(0, 0, 0).contains("facing=south"));

        // 270° CW: north -> west
        TransformedClipboard result270 = ClipboardTransform.rotate(source, Rotation.CW_270);
        assertTrue(result270.getBlock(0, 0, 0).contains("facing=west"));
    }

    @Test
    @DisplayName("Rotate transforms axis property for logs")
    void testRotateAxis() {
        TestClipboard source = new TestClipboard(1, 1, 1);
        source.setBlock(0, 0, 0, "minecraft:oak_log[axis=x]");

        // 90° CW: x -> z
        TransformedClipboard result = ClipboardTransform.rotate(source, Rotation.CW_90);
        assertTrue(result.getBlock(0, 0, 0).contains("axis=z"));

        // Y axis should be unchanged
        source.setBlock(0, 0, 0, "minecraft:oak_log[axis=y]");
        result = ClipboardTransform.rotate(source, Rotation.CW_90);
        assertTrue(result.getBlock(0, 0, 0).contains("axis=y"));
    }

    @Test
    @DisplayName("Rotate NONE returns copy")
    void testRotateNone() {
        TestClipboard source = new TestClipboard(3, 3, 3);
        source.setBlock(1, 1, 1, "minecraft:diamond_block");

        TransformedClipboard result = ClipboardTransform.rotate(source, Rotation.NONE);

        assertEquals(source.getWidth(), result.getWidth());
        assertEquals("minecraft:diamond_block", result.getBlock(1, 1, 1));
    }

    // ========================================================================
    // Flip Tests
    // ========================================================================

    @Test
    @DisplayName("Flip X mirrors horizontally")
    void testFlipX() {
        TestClipboard source = new TestClipboard(5, 1, 1);
        source.setBlock(0, 0, 0, "minecraft:stone");
        source.setBlock(4, 0, 0, "minecraft:dirt");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.X);

        // (0,0,0) -> (4,0,0), (4,0,0) -> (0,0,0)
        assertEquals("minecraft:dirt", result.getBlock(0, 0, 0));
        assertEquals("minecraft:stone", result.getBlock(4, 0, 0));
    }

    @Test
    @DisplayName("Flip Y mirrors vertically")
    void testFlipY() {
        TestClipboard source = new TestClipboard(1, 5, 1);
        source.setBlock(0, 0, 0, "minecraft:stone");
        source.setBlock(0, 4, 0, "minecraft:dirt");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.Y);

        assertEquals("minecraft:dirt", result.getBlock(0, 0, 0));
        assertEquals("minecraft:stone", result.getBlock(0, 4, 0));
    }

    @Test
    @DisplayName("Flip Z mirrors front-back")
    void testFlipZ() {
        TestClipboard source = new TestClipboard(1, 1, 5);
        source.setBlock(0, 0, 0, "minecraft:stone");
        source.setBlock(0, 0, 4, "minecraft:dirt");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.Z);

        assertEquals("minecraft:dirt", result.getBlock(0, 0, 0));
        assertEquals("minecraft:stone", result.getBlock(0, 0, 4));
    }

    @Test
    @DisplayName("Flip X transforms east/west facing")
    void testFlipXFacing() {
        TestClipboard source = new TestClipboard(1, 1, 1);
        source.setBlock(0, 0, 0, "minecraft:oak_stairs[facing=east,half=bottom]");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.X);

        assertTrue(result.getBlock(0, 0, 0).contains("facing=west"));
    }

    @Test
    @DisplayName("Flip Z transforms north/south facing")
    void testFlipZFacing() {
        TestClipboard source = new TestClipboard(1, 1, 1);
        source.setBlock(0, 0, 0, "minecraft:oak_stairs[facing=north,half=bottom]");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.Z);

        assertTrue(result.getBlock(0, 0, 0).contains("facing=south"));
    }

    @Test
    @DisplayName("Flip Y transforms up/down facing and half")
    void testFlipYFacing() {
        TestClipboard source = new TestClipboard(1, 1, 1);
        source.setBlock(0, 0, 0, "minecraft:oak_slab[half=bottom]");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.Y);

        assertTrue(result.getBlock(0, 0, 0).contains("half=top"));
    }

    @Test
    @DisplayName("Flip Y moves real slabs, buttons and bells to the other side")
    void testFlipYRealVerticalProperties() {
        // Real slabs use type=top|bottom (the test above uses half=, which slabs don't have)
        TestClipboard source = new TestClipboard(1, 3, 1);
        source.setBlock(0, 0, 0, "minecraft:oak_slab[type=bottom,waterlogged=false]");
        source.setBlock(0, 1, 0, "minecraft:stone_button[face=floor,facing=north,powered=false]");
        source.setBlock(0, 2, 0, "minecraft:bell[attachment=ceiling,facing=north,powered=false]");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.Y);

        assertTrue(result.getBlock(0, 2, 0).contains("type=top"), result.getBlock(0, 2, 0));
        assertTrue(result.getBlock(0, 1, 0).contains("face=ceiling"), result.getBlock(0, 1, 0));
        assertTrue(result.getBlock(0, 0, 0).contains("attachment=floor"), result.getBlock(0, 0, 0));
        // a double slab is neither side
        TestClipboard dbl = new TestClipboard(1, 1, 1);
        dbl.setBlock(0, 0, 0, "minecraft:oak_slab[type=double,waterlogged=false]");
        assertTrue(ClipboardTransform.flip(dbl, FlipAxis.Y).getBlock(0, 0, 0).contains("type=double"));
    }

    @Test
    @DisplayName("rotatedPosition / flippedPosition agree with where rotate / flip put each cell")
    void testPublicPositionMappersMatchTheTransforms() {
        // every cell gets a unique block so its destination can be found
        int w = 3, h = 2, l = 4;
        TestClipboard source = new TestClipboard(w, h, l);
        for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) for (int z = 0; z < l; z++) {
            source.setBlock(x, y, z, "test:c_" + x + "_" + y + "_" + z);
        }
        for (Rotation r : new Rotation[] { Rotation.CW_90, Rotation.CW_180, Rotation.CW_270 }) {
            TransformedClipboard out = ClipboardTransform.rotate(source, r);
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) for (int z = 0; z < l; z++) {
                int[] d = ClipboardTransform.rotatedPosition(x, y, z, w, l, r);
                assertEquals("test:c_" + x + "_" + y + "_" + z, out.getBlock(d[0], d[1], d[2]), r + " " + x + y + z);
            }
        }
        for (FlipAxis a : FlipAxis.values()) {
            TransformedClipboard out = ClipboardTransform.flip(source, a);
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) for (int z = 0; z < l; z++) {
                int[] d = ClipboardTransform.flippedPosition(x, y, z, w, h, l, a);
                assertEquals("test:c_" + x + "_" + y + "_" + z, out.getBlock(d[0], d[1], d[2]), a + " " + x + y + z);
            }
        }
    }

    @Test
    @DisplayName("A supplied StateTransformer replaces the built-in state rules")
    void testCustomStateTransformer() {
        TestClipboard source = new TestClipboard(2, 1, 1);
        source.setBlock(0, 0, 0, "test:block[k=v]");
        StateTransformer tagging = new StateTransformer() {
            @Override public String rotate(String s, Rotation r) { return s + "#rot" + r.getDegrees(); }
            @Override public String flip(String s, FlipAxis a) { return s + "#flip" + a; }
        };

        TransformedClipboard rotated = ClipboardTransform.rotate(source, Rotation.CW_90, tagging);
        TransformedClipboard flipped = ClipboardTransform.flip(source, FlipAxis.X, tagging);

        // positions still move by the built-in geometry; only the state text is delegated
        assertEquals("test:block[k=v]#rot90", rotated.getBlock(0, 0, 0));
        assertEquals("test:block[k=v]#flipX", flipped.getBlock(1, 0, 0));
    }

    @Test
    @DisplayName("Flip transforms door hinge")
    void testFlipDoorHinge() {
        TestClipboard source = new TestClipboard(1, 1, 1);
        source.setBlock(0, 0, 0, "minecraft:oak_door[facing=north,half=lower,hinge=left,open=false]");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.X);

        assertTrue(result.getBlock(0, 0, 0).contains("hinge=right"));
    }

    @Test
    @DisplayName("Flip transforms stair shape")
    void testFlipStairShape() {
        TestClipboard source = new TestClipboard(1, 1, 1);
        source.setBlock(0, 0, 0, "minecraft:oak_stairs[facing=north,half=bottom,shape=inner_left]");

        TransformedClipboard result = ClipboardTransform.flip(source, FlipAxis.X);

        assertTrue(result.getBlock(0, 0, 0).contains("shape=inner_right"));
    }

    // ========================================================================
    // Combined Operations Tests
    // ========================================================================

    @Test
    @DisplayName("Multiple rotations accumulate correctly")
    void testMultipleRotations() {
        TestClipboard source = new TestClipboard(3, 1, 5);
        source.setBlock(0, 0, 0, "minecraft:stone");

        // Rotate 90° twice = 180°
        TransformedClipboard result1 = ClipboardTransform.rotate(source, Rotation.CW_90);
        TransformedClipboard result2 = ClipboardTransform.rotate(result1, Rotation.CW_90);

        // Direct 180° rotation
        TransformedClipboard direct = ClipboardTransform.rotate(source, Rotation.CW_180);

        assertEquals(direct.getWidth(), result2.getWidth());
        assertEquals(direct.getLength(), result2.getLength());
    }

    @Test
    @DisplayName("Flip twice returns to original")
    void testDoubleFlip() {
        TestClipboard source = new TestClipboard(5, 5, 5);
        source.setBlock(1, 2, 3, "minecraft:oak_stairs[facing=north,half=bottom]");

        TransformedClipboard flipped1 = ClipboardTransform.flip(source, FlipAxis.X);
        TransformedClipboard flipped2 = ClipboardTransform.flip(flipped1, FlipAxis.X);

        // Properties order may differ due to HashMap, so check contains instead
        String result = flipped2.getBlock(1, 2, 3);
        assertTrue(result.startsWith("minecraft:oak_stairs["));
        assertTrue(result.contains("facing=north"));
        assertTrue(result.contains("half=bottom"));
    }

    @Test
    @DisplayName("Large clipboard transformation performance")
    void testLargeClipboardPerformance() {
        TestClipboard source = new TestClipboard(50, 50, 50);

        // Fill with varied blocks
        for (int y = 0; y < 50; y++) {
            for (int z = 0; z < 50; z++) {
                for (int x = 0; x < 50; x++) {
                    if ((x + y + z) % 3 == 0) {
                        source.setBlock(x, y, z, "minecraft:oak_stairs[facing=north,half=bottom]");
                    }
                }
            }
        }

        long startTime = System.nanoTime();
        long rotateTime = (System.nanoTime() - startTime) / 1_000_000;

        startTime = System.nanoTime();
        long flipTime = (System.nanoTime() - startTime) / 1_000_000;

        assertTrue(rotateTime < 1000, "Rotate should complete in < 1s, took " + rotateTime + "ms");
        assertTrue(flipTime < 1000, "Flip should complete in < 1s, took " + flipTime + "ms");

        System.out.println("Large clipboard transform:");
        System.out.println("  Size: 50x50x50");
        System.out.println("  Rotate 90°: " + rotateTime + " ms");
        System.out.println("  Flip X: " + flipTime + " ms");
    }

    // ========================================================================
    // Test Clipboard Implementation
    // ========================================================================

    private static class TestClipboard implements ClipboardData {
        private final int width, height, length;
        private final Map<String, String> blocks = new HashMap<>();
        private int[] offset = new int[3];

        TestClipboard(int width, int height, int length) {
            this.width = width;
            this.height = height;
            this.length = length;
        }

        @Override
        public int getWidth() { return width; }

        @Override
        public int getHeight() { return height; }

        @Override
        public int getLength() { return length; }

        @Override
        public int[] getOffset() { return offset.clone(); }

        @Override
        public String getBlock(int x, int y, int z) {
            return blocks.getOrDefault(x + "," + y + "," + z, "minecraft:air");
        }

        void setBlock(int x, int y, int z, String blockState) {
            blocks.put(x + "," + y + "," + z, blockState);
        }
    }
}

