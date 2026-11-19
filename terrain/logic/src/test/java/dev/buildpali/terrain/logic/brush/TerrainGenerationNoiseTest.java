package dev.buildpali.terrain.logic.brush;

import dev.buildpali.api.terrain.noise.PerlinNoise;
import dev.buildpali.api.terrain.noise.SimplexNoise;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.terrain.logic.analysis.InverseNoiseEstimator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for procedural terrain noise generators and terrain profile estimation (TER-02).
 */
class TerrainGenerationNoiseTest {

    @Test
    void perlinNoiseIsDeterministicForSameSeedAndVariesAcrossSeeds() {
        PerlinNoise p1 = new PerlinNoise(42L);
        PerlinNoise p2 = new PerlinNoise(42L);
        PerlinNoise pOther = new PerlinNoise(99L);

        boolean anyDiff = false;
        for (int x = -8; x <= 8; x += 2) {
            for (int z = -8; z <= 8; z += 2) {
                double sx = x * 0.08;
                double sz = z * 0.08;
                double v1 = p1.noise2D(sx, sz);
                double v2 = p2.noise2D(sx, sz);
                assertEquals(v1, v2, 1e-12);
                assertTrue(Double.isFinite(v1));
                assertTrue(v1 >= -1.5 && v1 <= 1.5, "Perlin 2D sample out of bounds: " + v1);
                if (Math.abs(v1 - pOther.noise2D(sx, sz)) > 1e-6) {
                    anyDiff = true;
                }
            }
        }
        assertTrue(anyDiff, "Different seeds should produce distinct Perlin terrain samples");
    }

    @Test
    void simplexNoiseIsDeterministicAndProducesBounded2DAnd3DSamples() {
        SimplexNoise s1 = new SimplexNoise(12345L);
        SimplexNoise s2 = new SimplexNoise(12345L);
        SimplexNoise sOther = new SimplexNoise(54321L);

        double min2d = Double.POSITIVE_INFINITY;
        double max2d = Double.NEGATIVE_INFINITY;
        boolean seedDiffers = false;

        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                double sx = x * 0.11;
                double sz = z * 0.11;
                double a = s1.noise2D(sx, sz);
                double b = s2.noise2D(sx, sz);
                assertEquals(a, b, 1e-12);
                assertTrue(Double.isFinite(a));
                assertTrue(a >= -1.0 && a <= 1.0, "Simplex 2D sample out of [-1,1]: " + a);
                min2d = Math.min(min2d, a);
                max2d = Math.max(max2d, a);

                double v3 = s1.noise3D(sx, 0.25, sz);
                assertEquals(v3, s2.noise3D(sx, 0.25, sz), 1e-12);
                assertTrue(Double.isFinite(v3));

                if (Math.abs(a - sOther.noise2D(sx, sz)) > 1e-6) {
                    seedDiffers = true;
                }
            }
        }
        assertTrue(max2d > min2d, "Simplex terrain height field should vary across spatial samples");
        assertTrue(seedDiffers, "Different seeds should produce distinct Simplex samples");
    }

    @Test
    void inverseNoiseEstimatorProfilesFlatAndHillyTerrains() {
        List<BlockPos3i> flat = new ArrayList<>();
        List<BlockPos3i> hilly = new ArrayList<>();
        PerlinNoise perlin = new PerlinNoise(777L);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                flat.add(BlockPos3i.of(x, 64, z));
                int h = 64 + (int) Math.round(perlin.noise2D(x * 0.2, z * 0.2) * 12.0);
                hilly.add(BlockPos3i.of(x, h, z));
            }
        }

        InverseNoiseEstimator.NoiseProfile flatProfile = InverseNoiseEstimator.estimate(flat);
        InverseNoiseEstimator.NoiseProfile hillyProfile = InverseNoiseEstimator.estimate(hilly);

        assertNotNull(flatProfile);
        assertNotNull(hillyProfile);
        assertTrue(hillyProfile.getAmplitude() > flatProfile.getAmplitude(),
                "Hilly terrain should have higher estimated amplitude than flat terrain");
        assertNotEquals("", hillyProfile.toSummaryString());
    }
}
