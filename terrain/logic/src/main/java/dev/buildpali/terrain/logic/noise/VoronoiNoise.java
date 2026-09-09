package dev.buildpali.terrain.logic.noise;
import java.util.Random;


/**
 * Voronoi (Worley) 노이즈 생성기.
 *
 * <p>셀 기반 노이즈로, 세포 구조나 돌 표면 같은 패턴을 생성한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class VoronoiNoise implements NoiseGenerator {

    private long seed;
    /** 거리 계산 방식 */
    public enum DistanceType {
        EUCLIDEAN,
        MANHATTAN,
        CHEBYSHEV
    }

    /** 반환 값 타입 */
    public enum ReturnType {
        /** 가장 가까운 점까지의 거리 */
        DISTANCE,
        /** 두 번째로 가까운 점까지의 거리 */
        DISTANCE2,
        /** 두 거리의 차이 */
        DISTANCE_DIFF,
        /** 가장 가까운 점의 ID (셀 색상용) */
        CELL_VALUE
    }

    private DistanceType distanceType = DistanceType.EUCLIDEAN;
    private ReturnType returnType = ReturnType.DISTANCE;

    /**
     * 기본 시드로 생성한다.
     */
    public VoronoiNoise() {
        this(System.nanoTime());
    }

    /**
     * 지정된 시드로 생성한다.
     *
     * @param seed 시드 값
     */
    public VoronoiNoise(long seed) {
        setSeed(seed);
    }

    @Override
    public void setSeed(long seed) {
        this.seed = seed;
        new Random(seed);
    }

    @Override
    public long getSeed() {
        return seed;
    }

    /**
     * 거리 계산 방식을 설정한다.
     */
    public VoronoiNoise withDistanceType(DistanceType type) {
        this.distanceType = type;
        return this;
    }

    /**
     * 반환 값 타입을 설정한다.
     */
    public VoronoiNoise withReturnType(ReturnType type) {
        this.returnType = type;
        return this;
    }

    @Override
    public double noise2D(double x, double y) {
        int xi = fastFloor(x);
        int yi = fastFloor(y);

        double dist1 = Double.MAX_VALUE;
        double dist2 = Double.MAX_VALUE;
        long cellValue = 0;

        boolean isEuclidean = (distanceType == DistanceType.EUCLIDEAN);

        // Check surrounding cells
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                int cx = xi + dx;
                int cy = yi + dy;

                // Generate point in cell using cell coordinates as seed (Zero-allocation PRNG)
                long cellSeed = hash2D(cx, cy, seed);

                double px = cx + nextDouble(cellSeed, 1);
                double py = cy + nextDouble(cellSeed, 2);

                double dist = isEuclidean ? distanceSq(x, y, px, py) : distance(x, y, px, py);

                if (dist < dist1) {
                    dist2 = dist1;
                    dist1 = dist;
                    cellValue = cellSeed;
                } else if (dist < dist2) {
                    dist2 = dist;
                }
            }
        }

        if (isEuclidean) {
            if (returnType == ReturnType.CELL_VALUE) {
                return (cellValue & 0xFFFFFFFFL) / (double) 0xFFFFFFFFL * 2.0 - 1.0;
            }
            dist1 = Math.sqrt(dist1);
            if (returnType != ReturnType.DISTANCE) {
                dist2 = Math.sqrt(dist2);
            }
        }

        switch (returnType) {
            case DISTANCE:
                return dist1 * 2.0 - 1.0; // Normalize to [-1, 1]
            case DISTANCE2:
                return dist2 * 2.0 - 1.0;
            case DISTANCE_DIFF:
                return (dist2 - dist1) * 2.0 - 1.0;
            case CELL_VALUE:
                return (cellValue & 0xFFFFFFFFL) / (double) 0xFFFFFFFFL * 2.0 - 1.0;
            default:
                return dist1 * 2.0 - 1.0;
        }
    }

    @Override
    public double noise3D(double x, double y, double z) {
        int xi = fastFloor(x);
        int yi = fastFloor(y);
        int zi = fastFloor(z);

        double dist1 = Double.MAX_VALUE;
        double dist2 = Double.MAX_VALUE;
        long cellValue = 0;
        boolean isEuclidean = (distanceType == DistanceType.EUCLIDEAN);

        // Check surrounding cells
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int cx = xi + dx;
                    int cy = yi + dy;
                    int cz = zi + dz;

                    long cellSeed = hash3D(cx, cy, cz, seed);

                    double px = cx + nextDouble(cellSeed, 1);
                    double py = cy + nextDouble(cellSeed, 2);
                    double pz = cz + nextDouble(cellSeed, 3);

                    double dist = isEuclidean ? distanceSq3D(x, y, z, px, py, pz) : distance3D(x, y, z, px, py, pz);

                    if (dist < dist1) {
                        dist2 = dist1;
                        dist1 = dist;
                        cellValue = cellSeed;
                    } else if (dist < dist2) {
                        dist2 = dist;
                    }
                }
            }
        }

        if (isEuclidean) {
            if (returnType == ReturnType.CELL_VALUE) {
                return (cellValue & 0xFFFFFFFFL) / (double) 0xFFFFFFFFL * 2.0 - 1.0;
            }
            dist1 = Math.sqrt(dist1);
            if (returnType != ReturnType.DISTANCE) {
                dist2 = Math.sqrt(dist2);
            }
        }

        switch (returnType) {
            case DISTANCE2:
                return dist2 * 2.0 - 1.0;
            case DISTANCE_DIFF:
                return (dist2 - dist1) * 2.0 - 1.0;
            case CELL_VALUE:
                return (cellValue & 0xFFFFFFFFL) / (double) 0xFFFFFFFFL * 2.0 - 1.0;
            case DISTANCE:
            default:
                return dist1 * 2.0 - 1.0;
        }
    }

    private static double distanceSq(double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        return dx * dx + dy * dy;
    }

    private static double distanceSq3D(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        return dx * dx + dy * dy + dz * dz;
    }

    private double distance(double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;

        switch (distanceType) {
            case MANHATTAN:
                return Math.abs(dx) + Math.abs(dy);
            case CHEBYSHEV:
                return Math.max(Math.abs(dx), Math.abs(dy));
            case EUCLIDEAN:
            default:
                return Math.sqrt(dx * dx + dy * dy);
        }
    }

    private double distance3D(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;

        switch (distanceType) {
            case MANHATTAN:
                return Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
            case CHEBYSHEV:
                return Math.max(Math.max(Math.abs(dx), Math.abs(dy)), Math.abs(dz));
            case EUCLIDEAN:
            default:
                return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private static int fastFloor(double x) {
        int xi = (int) x;
        return x < xi ? xi - 1 : xi;
    }

    private static long hash2D(int x, int y, long seed) {
        long h = seed;
        h ^= x * 0x3D2D2D2D2D2D2D2DL;
        h ^= y * 0x2D2D2D2D2D2D2D3DL;
        h = h * 0x27D4EB2F165667C5L + 0x9E3779B97F4A7C15L;
        return h;
    }

    private static long hash3D(int x, int y, int z, long seed) {
        long h = seed;
        h ^= x * 0x3D2D2D2D2D2D2D2DL;
        h ^= y * 0x2D2D2D2D2D2D2D3DL;
        h ^= z * 0x1D2D2D2D2D2D2D1DL;
        h = h * 0x27D4EB2F165667C5L + 0x9E3779B97F4A7C15L;
        return h;
    }

    private static double nextDouble(long seed, int stream) {
        long z = seed + stream * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return ((z ^ (z >>> 31)) & 0xFFFFFFFFFFFFFL) * (1.0 / (1L << 52));
    }
}

