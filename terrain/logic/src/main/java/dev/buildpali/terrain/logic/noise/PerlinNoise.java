package dev.buildpali.terrain.logic.noise;
import java.util.Random;


/**
 * Perlin 노이즈 생성기.
 *
 * <p>Ken Perlin이 개발한 클래식 노이즈 알고리즘 구현.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class PerlinNoise implements NoiseGenerator {

    private static final int PERMUTATION_SIZE = 256;
    private final int[] perm = new int[PERMUTATION_SIZE * 2];
    private long seed;

    /**
     * 기본 시드로 생성한다.
     */
    public PerlinNoise() {
        this(System.nanoTime());
    }

    /**
     * 지정된 시드로 생성한다.
     *
     * @param seed 시드 값
     */
    public PerlinNoise(long seed) {
        setSeed(seed);
    }

    @Override
    public void setSeed(long seed) {
        this.seed = seed;
        initPermutation(seed);
    }

    @Override
    public long getSeed() {
        return seed;
    }

    private void initPermutation(long seed) {
        // Fisher-Yates shuffle with seed
        Random random = new Random(seed);

        for (int i = 0; i < PERMUTATION_SIZE; i++) {
            perm[i] = i;
        }

        for (int i = PERMUTATION_SIZE - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int temp = perm[i];
            perm[i] = perm[j];
            perm[j] = temp;
        }

        // Duplicate for overflow
        for (int i = 0; i < PERMUTATION_SIZE; i++) {
            perm[PERMUTATION_SIZE + i] = perm[i];
        }
    }

    @Override
    public double noise2D(double x, double y) {
        // Find unit grid cell
        int xi = fastFloor(x);
        int yi = fastFloor(y);
        int X = xi & 255;
        int Y = yi & 255;

        // Relative position in cell
        x -= xi;
        y -= yi;

        // Fade curves
        double u = fade(x);
        double v = fade(y);

        // Hash coordinates of the 4 corners
        int A = perm[X] + Y;
        int B = perm[X + 1] + Y;
        int aa = perm[A];
        int ab = perm[A + 1];
        int ba = perm[B];
        int bb = perm[B + 1];

        // Blend results from 4 corners

        return lerp(v,
            lerp(u, grad2D(aa, x, y), grad2D(ba, x - 1, y)),
            lerp(u, grad2D(ab, x, y - 1), grad2D(bb, x - 1, y - 1))
        );
    }

    @Override
    public double noise3D(double x, double y, double z) {
        // Find unit grid cell
        int xi = fastFloor(x);
        int yi = fastFloor(y);
        int zi = fastFloor(z);
        int X = xi & 255;
        int Y = yi & 255;
        int Z = zi & 255;

        // Relative position in cell
        x -= xi;
        y -= yi;
        z -= zi;

        // Fade curves
        double u = fade(x);
        double v = fade(y);
        double w = fade(z);

        // Hash coordinates of the 8 corners (Ken Perlin standard factored lookup)
        int A  = perm[X] + Y;
        int B  = perm[X + 1] + Y;
        int AA = perm[A] + Z;
        int AB = perm[A + 1] + Z;
        int BA = perm[B] + Z;
        int BB = perm[B + 1] + Z;

        int aaa = perm[AA];
        int aab = perm[AA + 1];
        int aba = perm[AB];
        int abb = perm[AB + 1];
        int baa = perm[BA];
        int bab = perm[BA + 1];
        int bba = perm[BB];
        int bbb = perm[BB + 1];

        // Blend results from 8 corners
        double res = lerp(w,
            lerp(v,
                lerp(u, grad3D(aaa, x, y, z), grad3D(baa, x - 1, y, z)),
                lerp(u, grad3D(aba, x, y - 1, z), grad3D(bba, x - 1, y - 1, z))
            ),
            lerp(v,
                lerp(u, grad3D(aab, x, y, z - 1), grad3D(bab, x - 1, y, z - 1)),
                lerp(u, grad3D(abb, x, y - 1, z - 1), grad3D(bbb, x - 1, y - 1, z - 1))
            )
        );

        return res;
    }

    private static int fastFloor(double x) {
        int xi = (int) x;
        return x < xi ? xi - 1 : xi;
    }

    private static double fade(double t) {
        // 6t^5 - 15t^4 + 10t^3
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    private static double grad2D(int hash, double x, double y) {
        int h = hash & 3;
        double u = h < 2 ? x : y;
        double v = h < 2 ? y : x;
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    private static double grad3D(int hash, double x, double y, double z) {
        int h = hash & 15;
        double u = h < 8 ? x : y;
        double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }
}

