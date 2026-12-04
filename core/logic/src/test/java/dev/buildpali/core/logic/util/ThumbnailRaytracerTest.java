package dev.buildpali.core.logic.util;

import dev.buildpali.core.logic.util.ThumbnailRaytracer.BlockGeometry;
import dev.buildpali.core.logic.util.ThumbnailRaytracer.RenderOptions;
import dev.buildpali.core.logic.util.ThumbnailRaytracer.Shader;
import dev.buildpali.core.logic.util.ThumbnailRaytracer.Tri;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins the thumbnail raytracer's face shading, partial shapes, cutout and translucent layers, AO, and best-corner choice.
 */
class ThumbnailRaytracerTest {

    @Test
    void fullCubeAppliesTopSouthEastShading() {
        int[] grid = new int[]{1}; // 1x1x1 grid
        List<BlockGeometry> palette = Arrays.asList(BlockGeometry.fullCube(), BlockGeometry.fullCube());

        Shader shader = new Shader() {
            @Override
            public int sampleBoxFace(int palIdx, int face, double u, double v) {
                if (face == ThumbnailRaytracer.FACE_TOP) return 0xFFFFFFFF;
                if (face == ThumbnailRaytracer.FACE_SOUTH) return 0xFFCCCCCC;
                return 0xFF999999;
            }
        };

        int[] pixels = ThumbnailRaytracer.render(grid, 1, 1, 1, palette, shader, 32);

        boolean sawTop = false, sawSouth = false, sawEast = false;
        for (int p : pixels) {
            if (p == 0xFFFFFFFF) sawTop = true;
            else if (p == 0xFFCCCCCC) sawSouth = true;
            else if (p == 0xFF999999) sawEast = true;
        }
        assertTrue(sawTop && sawSouth && sawEast, "Expected all three shaded cube faces to render");
    }

    @Test
    void bottomSlabLetsRayPassThroughUpperHalfToBlockBehind() {
        int w = 2, h = 2, l = 2;
        int[] grid = new int[w * h * l];
        // palette 1 = red full cube, palette 2 = green bottom slab
        List<BlockGeometry> palette = Arrays.asList(
            BlockGeometry.fullCube(),
            BlockGeometry.fullCube(),
            BlockGeometry.ofBoxes(new double[]{0.0, 0.0, 0.0, 1.0, 0.5, 1.0}, false)
        );
        // Full red block at (0, 1, 1)
        grid[(1 * l + 1) * w + 0] = 1;
        // Bottom slab at (1, 1, 1)
        grid[(1 * l + 1) * w + 1] = 2;

        Shader shader = new Shader() {
            @Override
            public int sampleBoxFace(int palIdx, int face, double u, double v) {
                return palIdx == 1 ? 0xFF0000FF : 0xFF00FF00; // ABGR: 1=red, 2=green
            }
        };

        int[] pixels = ThumbnailRaytracer.render(grid, w, h, l, palette, shader, 48);
        boolean sawRed = false, sawGreen = false;
        for (int p : pixels) {
            int r = p & 0xFF, g = (p >> 8) & 0xFF;
            if (r > 200 && g < 30) sawRed = true;
            if (g > 200 && r < 30) sawGreen = true;
        }
        assertTrue(sawRed, "Ray passing over bottom half slab should hit red block behind it");
        assertTrue(sawGreen, "Bottom half of slab should still render green");
    }

    @Test
    void thinRodIsPreservedAndSmoothlyAntiAliasedWithPremultipliedAlpha() {
        int[] grid = new int[]{1}; // 1x1x1
        // 2px wide vertical rod at [7/16..9/16, 0..10/16, 7/16..9/16]
        double[] rodBox = {7.0 / 16.0, 0.0, 7.0 / 16.0, 9.0 / 16.0, 10.0 / 16.0, 9.0 / 16.0};
        List<BlockGeometry> palette = Arrays.asList(
            BlockGeometry.fullCube(),
            BlockGeometry.ofBoxes(rodBox, false)
        );
        Shader shader = new Shader() {
            @Override
            public int sampleBoxFace(int palIdx, int face, double u, double v) {
                return 0xFFFFFFFF;
            }
        };

        int[] pixels = ThumbnailRaytracer.render(grid, 1, 1, 1, palette, shader, 32);

        int litPixels = 0;
        boolean hasPartialAlpha = false;
        for (int p : pixels) {
            int a = (p >>> 24) & 0xFF;
            if (a > 0) {
                litPixels++;
                int r = p & 0xFF, g = (p >> 8) & 0xFF, b = (p >> 16) & 0xFF;
                // Premultiplied averaging of white over transparent must keep RGB pure white (no dark fringe)
                assertTrue(r >= 254 && g >= 254 && b >= 254, "Expected no dark fringe on AA edge, got " + Integer.toHexString(p));
                if (a < 255) hasPartialAlpha = true;
            }
        }
        assertTrue(litPixels > 0 && litPixels < 80, "Thin 2px rod should occupy only a small sliver, lit=" + litPixels);
        assertTrue(hasPartialAlpha, "Expected 2x2 adaptive supersampling to produce smooth partial alpha edges");
    }

    @Test
    void triangleCrossModelSupportsCutoutTransparencyOverlayOrderAndTranslucentBlend() {
        // Cross diagonal facing (+1, +1, +1): (0.1, y, 0.9) -> (0.9, y, 0.1)
        Tri diag1 = Tri.createFrontFacing(
            0.1f, 0.0f, 0.9f, 0.0f, 1.0f,
            0.9f, 0.0f, 0.1f, 1.0f, 1.0f,
            0.9f, 1.0f, 0.1f, 1.0f, 0.0f,
            1, 0
        );
        Tri diag2 = Tri.createFrontFacing(
            0.1f, 0.0f, 0.9f, 0.0f, 1.0f,
            0.9f, 1.0f, 0.1f, 1.0f, 0.0f,
            0.1f, 1.0f, 0.9f, 0.0f, 0.0f,
            1, 0
        );
        // True North (-Z) face with outward normal (0, 0, -1): back-facing against ray (-1,-1,-1)
        Tri backFacing = Tri.createFrontFacing(
            0f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 1f,
            1f, 1f, 0f, 1f, 1f,
            1, 0
        );
        assertNull(backFacing, "North (-Z) quad is back-facing against (-1,-1,-1) and should be culled");
        assertNotNull(diag1);
        assertNotNull(diag2);

        Tri baseTop = Tri.createFrontFacing(
            0f, 0.5f, 0f, 0f, 0f,
            0f, 0.5f, 1f, 0f, 1f,
            1f, 0.5f, 1f, 1f, 1f,
            2, 10
        );
        Tri overlayTop = Tri.createFrontFacing(
            0f, 0.5f, 0f, 0f, 0f,
            0f, 0.5f, 1f, 0f, 1f,
            1f, 0.5f, 1f, 1f, 1f,
            3, 20 // higher quadOrder -> tested BEFORE baseTop
        );
        Tri glassAbove = Tri.createFrontFacing(
            0f, 0.9f, 0f, 0f, 0f,
            0f, 0.9f, 1f, 0f, 1f,
            1f, 0.9f, 1f, 1f, 1f,
            4, 30
        );
        assertNotNull(baseTop);
        assertNotNull(overlayTop);
        assertNotNull(glassAbove);

        int[] grid = new int[]{1};
        List<BlockGeometry> palette = Arrays.asList(
            BlockGeometry.fullCube(),
            BlockGeometry.ofTris(new Tri[]{diag1, diag2, baseTop, overlayTop, glassAbove})
        );

        Shader shader = new Shader() {
            @Override
            public int sampleBoxFace(int paletteIdx, int face, double u, double v) {
                return 0;
            }

            @Override
            public int sampleTri(int paletteIdx, Tri tri, double u, double v) {
                if (tri.texId == 1) return (u >= 0.3 && u <= 0.7) ? 0xFF00FF00 : 0x00000000;
                if (tri.texId == 2) return 0xFFFF0000; // base: blue (ABGR)
                if (tri.texId == 3) return v < 0.5 ? 0xFF0000FF : 0x00000000; // overlay: red top half
                if (tri.texId == 4) return 0x80FFFFFF; // translucent white glass
                return 0;
            }
        };

        int[] pixels = ThumbnailRaytracer.render(grid, 1, 1, 1, palette, shader, 32);
        boolean sawBlendedRedOverlay = false;
        boolean sawBlendedBlueBase = false;
        for (int p : pixels) {
            int a = (p >>> 24) & 0xFF;
            if (a < 250) continue;
            int r = p & 0xFF, g = (p >> 8) & 0xFF, b = (p >> 16) & 0xFF;
            if (r > 180 && b < 200 && g > 80) sawBlendedRedOverlay = true;
            if (b > 180 && r > 80 && r < 200) sawBlendedBlueBase = true;
        }
        assertTrue(sawBlendedRedOverlay, "Overlay with higher quadOrder should win over base at coplanar depth");
        assertTrue(sawBlendedBlueBase, "Transparent region of overlay should reveal blue base underneath");
    }

    @Test
    void ambientOcclusionDarkensInnerCornerAgainstOpaqueWall() {
        // 3x2x3: floor at y=0 (solid), back walls at x=0 and z=0 rising to y=1 forming an inner corner
        int gw = 3, gh = 2, gl = 3;
        int[] grid = new int[gw * gh * gl];
        for (int z = 0; z < gl; z++) {
            for (int x = 0; x < gw; x++) {
                grid[(0 * gl + z) * gw + x] = 1;
                if (x == 0 || z == 0) {
                    grid[(1 * gl + z) * gw + x] = 1;
                }
            }
        }
        List<BlockGeometry> palette = Arrays.asList(BlockGeometry.fullCube(), BlockGeometry.fullCube());
        Shader white = new Shader() {
            @Override
            public int sampleBoxFace(int paletteIdx, int face, double u, double v) {
                return 0xFFFFFFFF;
            }
        };

        int[] classic = ThumbnailRaytracer.render(grid, gw, gh, gl, palette, white, 48, RenderOptions.classic());
        int[] ao = ThumbnailRaytracer.render(
            grid, gw, gh, gl, palette, white, 48, new RenderOptions(false, true, -1.0, -1.0, -1.0)
        );

        boolean sawBright = false;
        boolean sawOccluded = false;
        for (int i = 0; i < ao.length; i++) {
            if (((ao[i] >>> 24) & 0xFF) < 250) continue;
            assertEquals(0xFFFFFFFF, classic[i], "Classic mode must keep uniform flat shade without AO");
            int r = ao[i] & 0xFF;
            if (r >= 250) sawBright = true;
            if (r < 225) sawOccluded = true;
        }
        assertTrue(sawBright, "Exposed outer faces should stay un-occluded");
        assertTrue(sawOccluded, "Inner wall crease should be darkened by voxel AO");
    }

    @Test
    void pickBestCornerSelectsDetailedFrontFacadeOverBlankBackWall() {
        // 5x4x5 structure: +X/+Z (SE) side is a solid uniform wall (pal 1),
        // while -X/-Z (NW) faces show recessed interior, colorful accents (pal 2), and non-full trim (pal 3).
        int gw = 5, gh = 4, gl = 5;
        int[] grid = new int[gw * gh * gl];
        for (int y = 0; y < gh; y++) {
            for (int z = 0; z < gl; z++) {
                for (int x = 0; x < gw; x++) {
                    if (x == gw - 1 || z == gl - 1) {
                        grid[(y * gl + z) * gw + x] = 1; // solid SE back wall
                    } else if (x == 0 || z == 0) {
                        if (y == 1 && (x == 2 || z == 2)) {
                            grid[(y * gl + z) * gw + x] = 3; // recessed non-full window frame
                        } else if ((x + y + z) % 2 == 0) {
                            grid[(y * gl + z) * gw + x] = 2; // contrasting accent trim
                        }
                    }
                }
            }
        }
        boolean[] fullCube = new boolean[]{false, true, true, false};
        int corner = ThumbnailRaytracer.pickBestCorner(grid, gw, gh, gl, fullCube);
        assertEquals(2, corner, "Should prefer NW corner (2) facing the detailed facade over blank SE wall (0)");

        double[] ray = ThumbnailRaytracer.tiltedRayForCorner(corner);
        List<BlockGeometry> palette = Arrays.asList(
            BlockGeometry.fullCube(),
            BlockGeometry.fullCube(),
            BlockGeometry.fullCube(),
            BlockGeometry.ofBoxes(new double[]{0.25, 0.0, 0.25, 0.75, 0.5, 0.75}, false)
        );
        Shader shader = new Shader() {
            @Override
            public int sampleBoxFace(int paletteIdx, int face, double u, double v) {
                if (paletteIdx == 2) return 0xFF2080FF;
                if (paletteIdx == 3) return 0xFF40FF40;
                return 0xFF909090;
            }
        };
        int[] rendered = ThumbnailRaytracer.render(grid, gw, gh, gl, palette, shader, 64, RenderOptions.enhanced(ray[0], ray[1], ray[2]));
        boolean sawTrim = false;
        boolean sawNonFull = false;
        for (int p : rendered) {
            if (((p >>> 24) & 0xFF) < 200) continue;
            int r = p & 0xFF, g = (p >> 8) & 0xFF, b = (p >> 16) & 0xFF;
            if (r > 180 && b < 100) sawTrim = true;
            if (g > 180 && r < 100 && b < 100) sawNonFull = true;
        }
        assertTrue(sawTrim && sawNonFull, "Rendering from chosen NW corner should show both accent trim and non-full window");
    }

    @Test
    void adjacentIdenticalTranslucentBlocksCullInternalBoundaryFace() {
        // Two translucent water-like cubes stacked side-by-side at (0,0,0) and (1,0,0)
        int[] singleGrid = new int[]{1, 0};
        int[] pairGrid = new int[]{1, 1};
        List<BlockGeometry> palette = Arrays.asList(
            BlockGeometry.fullCube(),
            BlockGeometry.ofBoxes(new double[]{0.0, 0.0, 0.0, 1.0, 1.0, 1.0}, true)
        );
        Shader water = (palIdx, face, u, v) -> 0x80FF4020; // ~50% translucent blue-tint

        int[] singlePx = ThumbnailRaytracer.render(singleGrid, 2, 1, 1, palette, water, 32);
        int[] pairPx = ThumbnailRaytracer.render(pairGrid, 2, 1, 1, palette, water, 32);

        // Top-most alpha anywhere across the pair should match a single water layer (~0x80),
        // not double-blended (~0xC0) from the hidden seam between (0,0,0) and (1,0,0).
        int maxAlphaSingle = 0;
        for (int p : singlePx) maxAlphaSingle = Math.max(maxAlphaSingle, (p >>> 24) & 0xFF);
        int maxAlphaPair = 0;
        for (int p : pairPx) maxAlphaPair = Math.max(maxAlphaPair, (p >>> 24) & 0xFF);

        assertEquals(maxAlphaSingle, maxAlphaPair, 4,
            "Adjacent identical translucent blocks should not double-blend their shared interior face");
    }
}
