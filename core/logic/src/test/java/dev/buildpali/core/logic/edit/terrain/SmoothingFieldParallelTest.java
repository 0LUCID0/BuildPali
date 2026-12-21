package dev.buildpali.core.logic.edit.terrain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Checks that the smoothing field's sweeps give bit-identical results on one core and on all cores, so spreading them
 * out never changes which blocks a smooth moves.
 */
class SmoothingFieldParallelTest {

    private static final int NX = 41, NY = 37, NZ = 43;

    @AfterEach
    void restore() {
        SmoothingField.parallelCells = 32_768;
    }

    private static boolean[] terrain() {
        Random r = new Random(7);
        boolean[] solid = new boolean[NX * NY * NZ];
        for (int x = 0; x < NX; x++) {
            for (int z = 0; z < NZ; z++) {
                int top = 12 + (int) (6 * Math.sin(x * 0.3) + 4 * Math.cos(z * 0.2)) + r.nextInt(3);
                for (int y = 0; y < NY; y++) {
                    boolean cave = y > 4 && y < 9 && (x + z) % 7 < 2;
                    solid[SmoothingField.index(x, y, z, NY, NZ)] = y <= top && !cave;
                }
            }
        }
        return solid;
    }

    private static float[][] fields() {
        boolean[] solid = terrain();
        float[] phi = SmoothingField.signedDistance(solid, NX, NY, NZ, 4f);
        float[] normals = SmoothingField.blurredNormals(phi, NX, NY, NZ, 2);
        float[] f = phi.clone();
        boolean[] active = new boolean[phi.length];
        float[] strength = new float[phi.length];
        for (int i = 0; i < phi.length; i++) {
            active[i] = Math.abs(phi[i]) <= 3f;
            strength[i] = 1f;
        }
        SmoothingField.taubin3d(f, active, strength, SmoothingField.blurredNormals(phi, NX, NY, NZ), NX, NY, NZ, 6);
        return new float[][] {phi, normals, f};
    }

    @Test
    void allCoresGiveTheSameFieldsAsOne() {
        SmoothingField.parallelCells = Integer.MAX_VALUE;
        float[][] one = fields();
        SmoothingField.parallelCells = 0;
        float[][] all = fields();
        assertArrayEquals(one[0], all[0], "signed distance");
        assertArrayEquals(one[1], all[1], "blurred normals");
        assertArrayEquals(one[2], all[2], "Taubin field");
    }
}
