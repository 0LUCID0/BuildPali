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
 *
 * <h3>Supported operations</h3>
 * <ul>
 *   <li>{@link Op#RAISE}   — push the surface up, weighted by distance</li>
 *   <li>{@link Op#LOWER}   — push the surface down, weighted by distance</li>
 *   <li>{@link Op#SMOOTH}  — blend column heights toward the local average</li>
 *   <li>{@link Op#SPIKE}   — extreme raise at centre, falls off sharply</li>
 *   <li>{@link Op#FLATTEN} — push heights toward a target Y</li>
 * </ul>
 *
 * <h3>Falloff types</h3>
 * <ul>
 *   <li>{@link Falloff#COSINE}   — smooth S-curve (default)</li>
 *   <li>{@link Falloff#GAUSSIAN} — bell-curve, natural terrain feel</li>
 *   <li>{@link Falloff#LINEAR}   — linear fade</li>
 *   <li>{@link Falloff#SHARP}    — squared cosine, tighter centre</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.8.0
 */
public final class MeshDeformEngine {

    private MeshDeformEngine() {}

    // =========================================================================
    // Public types
    // =========================================================================

    public enum Op {
        /** Push the terrain surface upward. */
        RAISE,
        /** Push the terrain surface downward. */
        LOWER,
        /** Average neighbouring column heights for a smooth result. */
        SMOOTH,
        /** Very tall, pointed spike at the centre (decays fast). */
        SPIKE,
        /** Push all columns toward {@code targetY}. */
        FLATTEN
    }

    public enum Falloff {
        COSINE, GAUSSIAN, LINEAR, SHARP;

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
    // Main entry point
    // =========================================================================

    /**
     * Computes all block changes required for the given deformation.
     *
     * @param worldAccess  function that returns the block ID at a world position
     * @param surfaceFinder function that returns the Y of the topmost non-air
     *                       block in a given (x, z) column, or -1 if none
     * @param center       centre of the brush
     * @param radius       brush radius in blocks (≥1)
     * @param strength     maximum displacement in blocks (≥1)
     * @param op           operation type
     * @param falloff      falloff curve
     * @param material     block ID to place when adding blocks
     * @param targetY      used only for {@link Op#FLATTEN}
     * @return list of block changes to apply (may be empty)
     */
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

        List<BlockChange> changes = new ArrayList<>();

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();

        if (op == Op.SMOOTH) {
            computeSmooth(surfaceFinder, center, radius, (int) Math.round(strength),
                          falloff, material, changes);
            return changes;
        }

        // For all other ops: iterate XZ columns within the cylinder
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distXZ = Math.sqrt((double) dx * dx + (double) dz * dz);
                if (distXZ > radius) continue;

                double t      = distXZ / radius;
                double weight = falloff.weight(t);
                if (weight < 0.005) continue;

                int bx = cx + dx;
                int bz = cz + dz;
                int surfY = surfaceFinder.apply(bx, bz);
                if (surfY < 0) continue; // no surface found — skip

                switch (op) {
                    case RAISE: {
                        int delta = (int) Math.round(strength * weight);
                        for (int i = 1; i <= delta; i++) {
                            changes.add(new BlockChange(
                                new BlockPos3i(bx, surfY + i, bz), material));
                        }
                        break;
                    }
                    case LOWER: {
                        int delta = (int) Math.round(strength * weight);
                        for (int i = 0; i < delta; i++) {
                            String id = worldAccess.apply(
                                new BlockPos3i(bx, surfY - i, bz), null);
                            if (id != null && !isAir(id)) {
                                changes.add(new BlockChange(
                                    new BlockPos3i(bx, surfY - i, bz), "air"));
                            }
                        }
                        break;
                    }
                    case SPIKE: {
                        double spikeW = Math.exp(-6.0 * t * t);
                        int delta = (int) Math.round(strength * spikeW);
                        for (int i = 1; i <= delta; i++) {
                            changes.add(new BlockChange(
                                new BlockPos3i(bx, surfY + i, bz), material));
                        }
                        break;
                    }
                    case FLATTEN: {
                        int curY = surfY;
                        if (curY < targetY) {
                            int delta = (int) Math.round((targetY - curY) * weight);
                            for (int i = 1; i <= delta; i++) {
                                changes.add(new BlockChange(
                                    new BlockPos3i(bx, curY + i, bz), material));
                            }
                        } else if (curY > targetY) {
                            int delta = (int) Math.round((curY - targetY) * weight);
                            for (int i = 0; i < delta; i++) {
                                String id = worldAccess.apply(
                                    new BlockPos3i(bx, curY - i, bz), null);
                                if (id != null && !isAir(id)) {
                                    changes.add(new BlockChange(
                                        new BlockPos3i(bx, curY - i, bz), "air"));
                                }
                            }
                        }
                        break;
                    }
                    default: break;
                }
            }
        }
        return changes;
    }

    // =========================================================================
    // Smooth operation (needs neighbourhood knowledge)
    // =========================================================================

    private static void computeSmooth(
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BlockPos3i center, int radius, int strength,
            Falloff falloff, String material,
            List<BlockChange> changes) {

        int cx = center.getX(), cz = center.getZ();

        // Build a map of current surface heights
        int diameter = 2 * radius + 1;
        int[][] heights = new int[diameter][diameter];
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                heights[dx + radius][dz + radius] =
                    surfaceFinder.apply(cx + dx, cz + dz);
            }
        }

        // For each column, compute weighted average of neighbours within radius
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distXZ = Math.sqrt((double) dx * dx + (double) dz * dz);
                if (distXZ > radius) continue;

                double t  = distXZ / radius;
                double w  = falloff.weight(t);
                if (w < 0.005) continue;

                int currentY = heights[dx + radius][dz + radius];
                if (currentY < 0) continue;

                // Weighted average of a smaller neighbourhood (kernelR)
                int kernelR = Math.max(1, radius / 3);
                double sumH = 0; double sumW = 0;
                for (int kx = -kernelR; kx <= kernelR; kx++) {
                    for (int kz = -kernelR; kz <= kernelR; kz++) {
                        int nx = dx + kx, nz = dz + kz;
                        if (nx < -radius || nx > radius || nz < -radius || nz > radius) continue;
                        int nh = heights[nx + radius][nz + radius];
                        if (nh < 0) continue;
                        double kd = Math.sqrt((double) kx * kx + (double) kz * kz);
                        double kw = falloff.weight(kd / kernelR);
                        sumH += nh * kw; sumW += kw;
                    }
                }
                if (sumW < 0.001) continue;
                int avgY = (int) Math.round(sumH / sumW);
                int delta = (int) Math.round((avgY - currentY) * w * strength);
                if (delta == 0) continue;

                int bx = cx + dx, bz = cz + dz;
                if (delta > 0) {
                    for (int i = 1; i <= delta; i++)
                        changes.add(new BlockChange(new BlockPos3i(bx, currentY + i, bz), material));
                } else {
                    for (int i = 0; i > delta; i--)
                        changes.add(new BlockChange(new BlockPos3i(bx, currentY + i, bz), "air"));
                }
            }
        }
    }

    // =========================================================================

    private static boolean isAir(String id) {
        return id == null || id.equals("air") || id.equals("minecraft:air")
            || id.endsWith(":air");
    }
}



