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
        CARVE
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

        // 3D Volume sculpting operations
        if (op == Op.INFLATE || op == Op.CARVE || op == Op.PINCH) {
            compute3D(worldAccess, center, radius, strength, op, falloff, material, changes);
            return changes;
        }

        if (op == Op.SMOOTH) {
            computeSmooth3D(worldAccess, surfaceFinder, center, radius, strength,
                          falloff, material, changes);
            return changes;
        }

        // For FLATTEN in 3D volume or 2D column
        if (op == Op.FLATTEN && surfaceFinder == null) {
            computeFlatten3D(worldAccess, center, radius, strength, falloff, material, targetY, changes);
            return changes;
        }

        // For heightmap-oriented ops (RAISE, LOWER, SPIKE, FLATTEN with surfaceFinder)
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distXZ = Math.sqrt((double) dx * dx + (double) dz * dz);
                if (distXZ > radius) continue;

                double t      = distXZ / radius;
                double weight = falloff.weight(t);
                if (weight < 0.005) continue;

                int bx = cx + dx;
                int bz = cz + dz;
                int surfY = surfaceFinder != null ? surfaceFinder.apply(bx, bz) : -1;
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
    // True 3D Volume Sculpt Operations (Axiom style)
    // =========================================================================

    private static void compute3D(
            BiFunction<BlockPos3i, String, String> worldAccess,
            BlockPos3i center, int radius, double strength,
            Op op, Falloff falloff, String material,
            List<BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double rSq = (double) radius * radius;
        double strengthNorm = MathUtil.clamp(strength / 3.0, 0.2, 5.0);

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double distSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                    if (distSq > rSq) continue;

                    double dist = Math.sqrt(distSq);
                    double t = dist / radius;
                    double weight = falloff.weight(t);
                    if (weight < 0.01) continue;

                    BlockPos3i pos = new BlockPos3i(cx + dx, cy + dy, cz + dz);
                    String curId = worldAccess.apply(pos, null);
                    boolean curIsAir = isAir(curId);

                    switch (op) {
                        case INFLATE: {
                            // Swell outward: add block if current is air and adjacent to solid
                            if (curIsAir) {
                                boolean hasSolidNeighbour = hasAdjacentSolid(worldAccess, pos);
                                if (hasSolidNeighbour) {
                                    double threshold = 0.5 - (strengthNorm * weight * 0.45);
                                    if (weight >= Math.max(0.05, threshold)) {
                                        changes.add(new BlockChange(pos, material));
                                    }
                                }
                            }
                            break;
                        }
                        case CARVE: {
                            // Hollow out: remove solid blocks within the falloff envelope
                            if (!curIsAir) {
                                double threshold = 0.15 + (1.0 - strengthNorm * weight) * 0.35;
                                if (weight * strengthNorm >= Math.min(threshold, 0.4)) {
                                    changes.add(new BlockChange(pos, "air"));
                                }
                            }
                            break;
                        }
                        case PINCH: {
                            // Crease / pinch: sharper falloff carving toward centre
                            if (!curIsAir) {
                                double pinchWeight = weight * weight;
                                if (pinchWeight * strengthNorm >= 0.25) {
                                    changes.add(new BlockChange(pos, "air"));
                                }
                            }
                            break;
                        }
                        default:
                            break;
                    }
                }
            }
        }
    }

    private static void computeFlatten3D(
            BiFunction<BlockPos3i, String, String> worldAccess,
            BlockPos3i center, int radius, double strength,
            Falloff falloff, String material, int targetY,
            List<BlockChange> changes) {

        int cx = center.getX(), cz = center.getZ();
        double rSq = (double) radius * radius;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    int y = center.getY() + dy;
                    double distSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                    if (distSq > rSq) continue;

                    double t = Math.sqrt(distSq) / radius;
                    double weight = falloff.weight(t);
                    if (weight < 0.05) continue;

                    BlockPos3i pos = new BlockPos3i(cx + dx, y, cz + dz);
                    String curId = worldAccess.apply(pos, null);
                    boolean curIsAir = isAir(curId);

                    if (y > targetY && !curIsAir) {
                        changes.add(new BlockChange(pos, "air"));
                    } else if (y <= targetY && curIsAir) {
                        if (hasAdjacentSolid(worldAccess, pos)) {
                            changes.add(new BlockChange(pos, material));
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // 3D Smooth operation (Cellular / Density Averaging)
    // =========================================================================

    private static void computeSmooth3D(
            BiFunction<BlockPos3i, String, String> worldAccess,
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BlockPos3i center, int radius, double strength,
            Falloff falloff, String material,
            List<BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double rSq = (double) radius * radius;
        double strengthNorm = MathUtil.clamp(strength / 3.0, 0.2, 5.0);

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double distSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                    if (distSq > rSq) continue;

                    double dist = Math.sqrt(distSq);
                    double t = dist / radius;
                    double weight = falloff.weight(t);
                    if (weight < 0.02) continue;

                    BlockPos3i pos = new BlockPos3i(cx + dx, cy + dy, cz + dz);
                    String curId = worldAccess.apply(pos, null);
                    boolean curIsAir = isAir(curId);

                    // Count 3x3x3 solid neighbours (26 surrounding voxels)
                    int solidNeighbours = 0;
                    for (int nx = -1; nx <= 1; nx++) {
                        for (int ny = -1; ny <= 1; ny++) {
                            for (int nz = -1; nz <= 1; nz++) {
                                if (nx == 0 && ny == 0 && nz == 0) continue;
                                String nid = worldAccess.apply(
                                    new BlockPos3i(pos.getX() + nx, pos.getY() + ny, pos.getZ() + nz), null);
                                if (!isAir(nid)) solidNeighbours++;
                            }
                        }
                    }

                    // Erode sharp protruding corners / floating voxels
                    if (!curIsAir && solidNeighbours <= 9) {
                        if (weight * strengthNorm >= 0.2) {
                            changes.add(new BlockChange(pos, "air"));
                        }
                    }
                    // Fill deep crevices / concave pockets
                    else if (curIsAir && solidNeighbours >= 17) {
                        if (weight * strengthNorm >= 0.2) {
                            changes.add(new BlockChange(pos, material));
                        }
                    }
                }
            }
        }
    }

    private static boolean hasAdjacentSolid(
            BiFunction<BlockPos3i, String, String> worldAccess,
            BlockPos3i pos) {
        int px = pos.getX(), py = pos.getY(), pz = pos.getZ();
        return !isAir(worldAccess.apply(new BlockPos3i(px + 1, py, pz), null))
            || !isAir(worldAccess.apply(new BlockPos3i(px - 1, py, pz), null))
            || !isAir(worldAccess.apply(new BlockPos3i(px, py + 1, pz), null))
            || !isAir(worldAccess.apply(new BlockPos3i(px, py - 1, pz), null))
            || !isAir(worldAccess.apply(new BlockPos3i(px, py, pz + 1), null))
            || !isAir(worldAccess.apply(new BlockPos3i(px, py, pz - 1), null));
    }

    // =========================================================================

    private static boolean isAir(String id) {
        return id == null || id.equals("air") || id.equals("minecraft:air")
            || id.endsWith(":air");
    }
}



