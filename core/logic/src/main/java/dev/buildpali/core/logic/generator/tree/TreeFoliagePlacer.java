package dev.buildpali.core.logic.generator.tree;

import java.util.List;
import java.util.Random;

/**
 * FoliagePlacer implementations matching vanilla Minecraft tree algorithms.
 */
abstract class TreeFoliagePlacer {
    final int baseRadius;
    final int offset;

    TreeFoliagePlacer(int radius, int offset) {
        this.baseRadius = radius;
        this.offset = offset;
    }

    abstract void place(int ax, int ay, int az, boolean giantTrunk,
                        List<int[]> leaves, Random rng);

    void generateSquare(int cx, int cy, int cz, int radius, boolean giantTrunk,
                        List<int[]> leaves, Random rng) {
        int ext = giantTrunk ? 1 : 0;
        int maxCoord = radius + ext;
        for (int dx = -radius; dx <= maxCoord; dx++) {
            int px = cx + dx;
            int ax = giantTrunk ? Math.min(Math.abs(dx), Math.abs(dx - 1)) : Math.abs(dx);
            boolean isCornerX = (ax == radius && radius > 0);

            for (int dz = -radius; dz <= maxCoord; dz++) {
                if (isCornerX) {
                    int az = giantTrunk ? Math.min(Math.abs(dz), Math.abs(dz - 1)) : Math.abs(dz);
                    if (az == radius && rng.nextInt(2) == 0) continue;
                }
                leaves.add(new int[]{px, cy, cz + dz});
            }
        }
    }

    boolean isPositionInvalid(Random rng, int dx, int dz, int radius, boolean giantTrunk) {
        int ax = giantTrunk ? Math.min(Math.abs(dx), Math.abs(dx - 1)) : Math.abs(dx);
        int az = giantTrunk ? Math.min(Math.abs(dz), Math.abs(dz - 1)) : Math.abs(dz);
        return ax == radius && az == radius && (radius > 0 && rng.nextInt(2) == 0);
    }

    /** vanilla {@code BlobFoliagePlacer} — oak/birch 4층 둥근 캐노피. */
    static final class BlobFoliage extends TreeFoliagePlacer {
        final int height;
        BlobFoliage(int radius, int offset, int height) {
            super(radius, offset);
            this.height = height;
        }
        @Override
        void place(int ax, int ay, int az, boolean giantTrunk, List<int[]> leaves, Random rng) {
            for (int i = offset; i >= offset - height; i--) {
                int r = baseRadius - (i == offset ? 1 : 0);
                if (r < 0) continue;
                generateSquare(ax, ay + i, az, r, giantTrunk, leaves, rng);
            }
        }
    }

    /** vanilla {@code SpruceFoliagePlacer} — 원뿔형. */
    static final class SpruceFoliage extends TreeFoliagePlacer {
        final int trunkHeight;
        SpruceFoliage(int radius, int offset, int trunkHeight) {
            super(radius, offset);
            this.trunkHeight = trunkHeight;
        }
        @Override
        void place(int ax, int ay, int az, boolean giantTrunk, List<int[]> leaves, Random rng) {
            int currentRadius = 0;
            int maxRadius = baseRadius + rng.nextInt(2);
            int minRadius = 1;
            int foliageHeight = trunkHeight + baseRadius + 4;
            for (int y = offset; y >= offset - foliageHeight; y--) {
                generateSquare(ax, ay + y, az, currentRadius, giantTrunk, leaves, rng);
                if (currentRadius >= maxRadius) currentRadius = minRadius;
                else currentRadius++;
            }
        }
    }

    /** vanilla {@code AcaciaFoliagePlacer} — 각 branch attachment 위 평평한 우산 (2층). */
    static final class AcaciaFoliage extends TreeFoliagePlacer {
        AcaciaFoliage(int radius, int offset) {
            super(radius, offset);
        }
        @Override
        void place(int ax, int ay, int az, boolean giantTrunk, List<int[]> leaves, Random rng) {
            int r = baseRadius + 1;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= r) {
                        leaves.add(new int[]{ax + dx, ay + offset, az + dz});
                    }
                }
            }
            int rTop = Math.max(0, baseRadius - 1);
            generateSquare(ax, ay + offset + 1, az, rTop, giantTrunk, leaves, rng);
        }
    }

    /** vanilla {@code DarkOakFoliagePlacer} — 넓은 두 층 diamond-square 하이브리드. */
    static final class DarkOakFoliage extends TreeFoliagePlacer {
        DarkOakFoliage(int radius, int offset) {
            super(radius, offset);
        }
        @Override
        void place(int ax, int ay, int az, boolean giantTrunk, List<int[]> leaves, Random rng) {
            for (int y = -1; y <= 0; y++) {
                int r = baseRadius + 2;
                int ext = giantTrunk ? 1 : 0;
                for (int dx = -r; dx <= r + ext; dx++) {
                    for (int dz = -r; dz <= r + ext; dz++) {
                        int ex = giantTrunk ? Math.min(Math.abs(dx), Math.abs(dx - 1)) : Math.abs(dx);
                        int ez = giantTrunk ? Math.min(Math.abs(dz), Math.abs(dz - 1)) : Math.abs(dz);
                        if (ex + ez > r + 1) continue;
                        if (ex == r && ez == r && rng.nextInt(2) == 0) continue;
                        leaves.add(new int[]{ax + dx, ay + offset + y, az + dz});
                    }
                }
            }
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    leaves.add(new int[]{ax + dx, ay + offset + 1, az + dz});
                }
            }
        }
    }

    /** vanilla {@code CherryFoliagePlacer} — 3층 배치 + hanging leaves + wide bottom hole. */
    static final class CherryFoliage extends TreeFoliagePlacer {
        final int height;
        final double wideBottomHoleChance;
        final double cornerHoleChance;
        CherryFoliage(int radius, int offset, int height, double wideBottom, double corner) {
            super(radius, offset);
            this.height = height;
            this.wideBottomHoleChance = wideBottom;
            this.cornerHoleChance = corner;
        }
        @Override
        void place(int ax, int ay, int az, boolean giantTrunk, List<int[]> leaves, Random rng) {
            for (int layer = 0; layer < 3; layer++) {
                int r = baseRadius + (layer == 0 ? 1 : (layer == 2 ? -1 : 0));
                if (r < 0) continue;
                int y = offset + layer;
                double holeChance = (layer == 0) ? wideBottomHoleChance : 0.0;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) == r && Math.abs(dz) == r) {
                            if (rng.nextDouble() < cornerHoleChance) continue;
                        }
                        if (holeChance > 0 && rng.nextDouble() < holeChance) continue;
                        leaves.add(new int[]{ax + dx, ay + y, az + dz});
                    }
                }
            }
            // hanging leaves
            int hangs = 2 + rng.nextInt(4);
            for (int i = 0; i < hangs; i++) {
                int dx = -baseRadius + rng.nextInt(2 * baseRadius + 1);
                int dz = -baseRadius + rng.nextInt(2 * baseRadius + 1);
                leaves.add(new int[]{ax + dx, ay + offset - 1, az + dz});
            }
        }
    }

    /** vanilla {@code MegaJungleFoliagePlacer} — giantTrunk 위 큰 blob. */
    static final class JungleFoliage extends TreeFoliagePlacer {
        final int height;
        JungleFoliage(int radius, int offset, int height) {
            super(radius, offset);
            this.height = height;
        }
        @Override
        void place(int ax, int ay, int az, boolean giantTrunk, List<int[]> leaves, Random rng) {
            for (int i = offset; i >= offset - height; i--) {
                generateSquare(ax, ay + i, az, baseRadius, giantTrunk, leaves, rng);
            }
        }
    }
}
