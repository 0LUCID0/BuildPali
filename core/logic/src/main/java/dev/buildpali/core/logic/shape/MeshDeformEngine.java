package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Mesh-deformation engine for smooth terrain sculpting.
 *
 * <p>Unlike hard-edged sphere brushes, mesh deformation applies a continuous
 * <em>falloff function</em> so blocks near the brush centre are fully affected
 * while blocks toward the edge receive progressively weaker modifications —
 * producing organic, mesh-like results similar to Axiom's sculpt deformation.</p>
 */
public final class MeshDeformEngine {

    /** Sentinel returned by {@code surfaceFinder} when a column has no solid surface (distinct from negative Y). */
    public static final int NO_SURFACE = Integer.MIN_VALUE;

    private MeshDeformEngine() {}

    // =========================================================================
    // Public types
    // =========================================================================

    public enum Op {
        /** Push the terrain surface upward (heightmap column). */
        RAISE,
        /** Push the terrain surface downward (heightmap column). */
        LOWER,
        /** Average neighbouring heights/densities for a smooth organic result. */
        SMOOTH,
        /** Very tall, pointed spike at the centre (decays fast). */
        SPIKE,
        /** Push all blocks/columns toward target plane. */
        FLATTEN,
        /** 3D Volume Inflate: swell/grow outward along surface, adding organic volume. */
        INFLATE,
        /** 3D Volume Pinch: shrink/pull inward toward brush centre creating creases. */
        PINCH,
        /** 3D Volume Carve: smoothly hollow out or carve away matter with falloff. */
        CARVE,
        /** Slope-aware auto terrain texturing: paints steep slopes with stone and flat areas with grass/material. */
        SLOPE_PAINT,
        /** 3D Fractal Rock/Noise sculpting: synthesizes organic craggy rock crevices and natural boulders. */
        ROCK
    }

    public enum BrushShape {
        SPHERE,
        CUBE,
        CYLINDER;

        /**
         * Calculates normalized squared distance tSq ∈ [0, 1] or >1.0 if outside brush boundary.
         */
        public double computeDistanceSq(double dx, double dy, double dz, double radius) {
            double r = Math.max(1.0, radius);
            switch (this) {
                case CUBE: {
                    double maxD = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
                    double norm = maxD / r;
                    return norm * norm;
                }
                case CYLINDER: {
                    double horizSq = (dx * dx + dz * dz) / (r * r);
                    double vertNorm = Math.abs(dy) / r;
                    if (vertNorm > 1.0) return 2.0;
                    return horizSq;
                }
                case SPHERE:
                default: {
                    return (dx * dx + dy * dy + dz * dz) / (r * r);
                }
            }
        }
    }

    /**
     * Block mask and protection filter for sculpt operations.
     */
    public static final class MaskFilter extends MeshDeformMaskFilter {
        public MaskFilter(String mask) {
            super(mask);
        }
    }

    public enum Falloff {
        COSINE, GAUSSIAN, LINEAR, SHARP;

        private static final int LUT_SIZE = 1024;
        private final double[] lut = new double[LUT_SIZE + 1];

        static {
            for (Falloff f : values()) {
                f.initLut();
            }
        }

        private void initLut() {
            for (int i = 0; i <= LUT_SIZE; i++) {
                double t = Math.sqrt((double) i / LUT_SIZE);
                lut[i] = weight(t);
            }
        }

        /**
         * Evaluates the falloff weight at normalised distance {@code t} ∈ [0, 1].
         * Returns 1.0 at the centre ({@code t=0}) and 0.0 at the edge ({@code t=1}).
         */
        public double weight(double t) {
            t = MathUtil.clamp(t, 0.0, 1.0);
            if (this == COSINE)   return (1.0 + Math.cos(Math.PI * t)) * 0.5;
            if (this == GAUSSIAN) return Math.exp(-4.0 * t * t);
            if (this == LINEAR)   return 1.0 - t;
            // SHARP
            double c = (1.0 + Math.cos(Math.PI * t)) * 0.5;
            return c * c;
        }

        /**
         * Fast O(1) LUT lookup for normalized squared distance tSq = (distSq / rSq) ∈ [0, 1].
         */
        public double weightFromSq(double tSq) {
            if (tSq <= 0.0) return 1.0;
            if (tSq >= 1.0) return 0.0;
            int idx = (int) (tSq * LUT_SIZE);
            return lut[idx];
        }
    }

    /**
     * Primitive int-based world accessor to achieve Zero-Allocation during voxel scanning.
     */
    @FunctionalInterface
    public interface BlockAccessor3i {
        String getBlock(int x, int y, int z);
    }

    /**
     * A single block placement/removal directive produced by the deform engine.
     */
    public static final class BlockChange {
        private final BlockPos3i pos;
        private final String blockId;

        public BlockChange(BlockPos3i pos, String blockId) {
            this.pos     = pos;
            this.blockId = blockId;
        }

        public BlockPos3i pos()     { return pos; }
        public String     blockId() { return blockId; }

        /** {@code true} when this is an "air" (removal) change. */
        public boolean isRemoval() {
            return "air".equals(blockId) || "minecraft:air".equals(blockId);
        }
    }

    // =========================================================================
    // Main entry points
    // =========================================================================

    public static List<BlockChange> compute(
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BiFunction<BlockPos3i, String, String> worldAccess,
            BlockPos3i center,
            int radius,
            double strength,
            Op op,
            Falloff falloff,
            String material,
            int targetY) {
        return compute(surfaceFinder, worldAccess, center, radius, strength, op, falloff, material, targetY, BrushShape.SPHERE, "");
    }

    public static List<BlockChange> compute(
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BiFunction<BlockPos3i, String, String> worldAccess,
            BlockPos3i center,
            int radius,
            double strength,
            Op op,
            Falloff falloff,
            String material,
            int targetY,
            BrushShape shape,
            String mask) {
        BlockPos3i.Mutable queryPos = new BlockPos3i.Mutable();
        BlockAccessor3i accessor = worldAccess != null
            ? (x, y, z) -> worldAccess.apply(queryPos.set(x, y, z), null)
            : (x, y, z) -> "minecraft:air";
        return compute(surfaceFinder, accessor, center, radius, strength, op, falloff, material, targetY, shape, mask);
    }

    public static List<BlockChange> compute(
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BlockAccessor3i worldAccess,
            BlockPos3i center,
            int radius,
            double strength,
            Op op,
            Falloff falloff,
            String material,
            int targetY) {
        return compute(surfaceFinder, worldAccess, center, radius, strength, op, falloff, material, targetY, BrushShape.SPHERE, "");
    }

    public static List<BlockChange> compute(
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BlockAccessor3i worldAccess,
            BlockPos3i center,
            int radius,
            double strength,
            Op op,
            Falloff falloff,
            String material,
            int targetY,
            BrushShape shape,
            String mask) {

        List<BlockChange> changes = new ArrayList<BlockChange>();
        BrushShape activeShape = shape != null ? shape : BrushShape.SPHERE;
        MaskFilter maskFilter = new MaskFilter(mask);

        // 3D Fractal rock sculpting
        if (op == Op.ROCK) {
            MeshDeform3DAlgorithms.computeRock3D(worldAccess, center, radius, strength, falloff, activeShape, maskFilter, material, changes);
            return changes;
        }

        // 3D Volume sculpting operations
        if (op == Op.INFLATE || op == Op.CARVE || op == Op.PINCH) {
            MeshDeform3DAlgorithms.compute3D(worldAccess, center, radius, strength, op, falloff, activeShape, maskFilter, material, changes);
            return changes;
        }

        if (op == Op.SMOOTH) {
            MeshDeform3DAlgorithms.computeSmooth3D(worldAccess, surfaceFinder, center, radius, strength,
                          falloff, activeShape, maskFilter, material, changes);
            return changes;
        }

        if (op == Op.SLOPE_PAINT) {
            MeshDeform3DAlgorithms.computeSlopePaint(worldAccess, surfaceFinder, center, radius, strength, falloff, activeShape, maskFilter, material, changes);
            return changes;
        }

        // For FLATTEN in 3D volume
        if (op == Op.FLATTEN && surfaceFinder == null) {
            MeshDeform3DAlgorithms.computeFlatten3D(worldAccess, center, radius, strength, falloff, activeShape, maskFilter, material, targetY, changes);
            return changes;
        }

        // Heightmap column-based operations (RAISE, LOWER, SPIKE, FLATTEN with surfaceFinder)
        MeshDeformHeightmapAlgorithms.computeHeightmapDeform(
            surfaceFinder, worldAccess, center, radius, strength, op, falloff, activeShape, maskFilter, material, targetY, changes
        );
        return changes;
    }
}
