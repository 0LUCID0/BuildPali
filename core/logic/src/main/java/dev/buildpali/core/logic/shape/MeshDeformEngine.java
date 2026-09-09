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
        CARVE,
        /** Slope-aware auto terrain texturing: paints steep slopes with stone and flat areas with grass/material. */
        SLOPE_PAINT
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
         * Completely eliminates Math.sqrt and trigonometric/exponential calculations in the hot loop.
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
        BlockAccessor3i accessor = worldAccess != null
            ? (x, y, z) -> worldAccess.apply(new BlockPos3i(x, y, z), null)
            : (x, y, z) -> "minecraft:air";
        return compute(surfaceFinder, accessor, center, radius, strength, op, falloff, material, targetY);
    }

    /**
     * High-performance primitive-based compute entry point with Zero-Allocation during scanning.
     */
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

        if (op == Op.SLOPE_PAINT) {
            computeSlopePaint(worldAccess, surfaceFinder, center, radius, strength, falloff, material, changes);
            return changes;
        }

        // For FLATTEN in 3D volume or 2D column
        if (op == Op.FLATTEN && surfaceFinder == null) {
            computeFlatten3D(worldAccess, center, radius, strength, falloff, material, targetY, changes);
            return changes;
        }

        double rSq = (double) radius * radius;
        // For heightmap-oriented ops (RAISE, LOWER, SPIKE, FLATTEN with surfaceFinder)
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distXZSq = (double) dx * dx + (double) dz * dz;
                if (distXZSq > rSq) continue;

                double tSq = distXZSq / rSq;
                double weight = falloff.weightFromSq(tSq);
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
                            String id = worldAccess.getBlock(bx, surfY - i, bz);
                            if (id != null && !isAir(id)) {
                                changes.add(new BlockChange(
                                    new BlockPos3i(bx, surfY - i, bz), "air"));
                            }
                        }
                        break;
                    }
                    case SPIKE: {
                        double spikeW = Math.exp(-6.0 * tSq);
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
                                String id = worldAccess.getBlock(bx, curY - i, bz);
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
    // True 3D Volume Sculpt Operations (Axiom style) - Zero Allocation in hot loop
    // =========================================================================

    private static void compute3D(
            BlockAccessor3i worldAccess,
            BlockPos3i center, int radius, double strength,
            Op op, Falloff falloff, String material,
            List<BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double rSq = (double) radius * radius;
        double strengthNorm = MathUtil.clamp(strength / 3.0, 0.2, 5.0);

        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dy = -radius; dy <= radius; dy++) {
                int py = cy + dy;
                for (int dz = -radius; dz <= radius; dz++) {
                    double distSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                    if (distSq > rSq) continue;

                    double tSq = distSq / rSq;
                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.01) continue;

                    int pz = cz + dz;
                    String curId = worldAccess.getBlock(px, py, pz);
                    boolean curIsAir = isAir(curId);

                    switch (op) {
                        case INFLATE: {
                            // Swell outward: add block if current is air and adjacent to solid
                            if (curIsAir) {
                                if (hasAdjacentSolid(worldAccess, px, py, pz)) {
                                    double threshold = 0.5 - (strengthNorm * weight * 0.45);
                                    if (weight >= Math.max(0.05, threshold)) {
                                        changes.add(new BlockChange(new BlockPos3i(px, py, pz), material));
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
                                    changes.add(new BlockChange(new BlockPos3i(px, py, pz), "air"));
                                }
                            }
                            break;
                        }
                        case PINCH: {
                            // Crease / pinch: sharper falloff carving toward centre
                            if (!curIsAir) {
                                double pinchWeight = weight * weight;
                                if (pinchWeight * strengthNorm >= 0.25) {
                                    changes.add(new BlockChange(new BlockPos3i(px, py, pz), "air"));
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
            BlockAccessor3i worldAccess,
            BlockPos3i center, int radius, double strength,
            Falloff falloff, String material, int targetY,
            List<BlockChange> changes) {

        int cx = center.getX(), cz = center.getZ();
        double rSq = (double) radius * radius;

        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                int pz = cz + dz;
                for (int dy = -radius; dy <= radius; dy++) {
                    int y = center.getY() + dy;
                    double distSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                    if (distSq > rSq) continue;

                    double tSq = distSq / rSq;
                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.05) continue;

                    String curId = worldAccess.getBlock(px, y, pz);
                    boolean curIsAir = isAir(curId);

                    if (y > targetY && !curIsAir) {
                        changes.add(new BlockChange(new BlockPos3i(px, y, pz), "air"));
                    } else if (y <= targetY && curIsAir) {
                        if (hasAdjacentSolid(worldAccess, px, y, pz)) {
                            changes.add(new BlockChange(new BlockPos3i(px, y, pz), material));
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
            BlockAccessor3i worldAccess,
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BlockPos3i center, int radius, double strength,
            Falloff falloff, String material,
            List<BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double rSq = (double) radius * radius;
        double strengthNorm = MathUtil.clamp(strength / 3.0, 0.2, 5.0);

        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dy = -radius; dy <= radius; dy++) {
                int py = cy + dy;
                for (int dz = -radius; dz <= radius; dz++) {
                    double distSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                    if (distSq > rSq) continue;

                    double tSq = distSq / rSq;
                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.02) continue;

                    int pz = cz + dz;
                    String curId = worldAccess.getBlock(px, py, pz);
                    boolean curIsAir = isAir(curId);

                    // Quick skip: empty air with no adjacent solid cannot be a concave crevice
                    if (curIsAir && !hasAdjacentSolid(worldAccess, px, py, pz)) {
                        continue;
                    }

                    // Count 3x3x3 solid neighbours with early-exit pruning
                    int solidNeighbours = 0;
                    int airCount = 0;
                    boolean skip = false;

                    for (int nx = -1; nx <= 1 && !skip; nx++) {
                        for (int ny = -1; ny <= 1 && !skip; ny++) {
                            for (int nz = -1; nz <= 1; nz++) {
                                if (nx == 0 && ny == 0 && nz == 0) continue;
                                String nid = worldAccess.getBlock(px + nx, py + ny, pz + nz);
                                if (!isAir(nid)) {
                                    solidNeighbours++;
                                    // If current is solid, once neighbours reach 10, it's not a protrusion (threshold <= 9)
                                    if (!curIsAir && solidNeighbours >= 10) {
                                        skip = true;
                                        break;
                                    }
                                } else {
                                    airCount++;
                                    // If current is air, once air count > 9, solid cannot reach 17
                                    if (curIsAir && airCount > 9) {
                                        skip = true;
                                        break;
                                    }
                                }
                            }
                        }
                    }

                    if (skip) continue;

                    // Erode sharp protruding corners / floating voxels
                    if (!curIsAir && solidNeighbours <= 9) {
                        if (weight * strengthNorm >= 0.2) {
                            changes.add(new BlockChange(new BlockPos3i(px, py, pz), "air"));
                        }
                    }
                    // Fill deep crevices / concave pockets
                    else if (curIsAir && solidNeighbours >= 17) {
                        if (weight * strengthNorm >= 0.2) {
                            changes.add(new BlockChange(new BlockPos3i(px, py, pz), material));
                        }
                    }
                }
            }
        }
    }

    private static boolean hasAdjacentSolid(
            BlockAccessor3i worldAccess,
            int px, int py, int pz) {
        // Fast path 1: Ground/bottom block is solid in >80% of cases -> check py - 1 first
        if (!isAir(worldAccess.getBlock(px, py - 1, pz))) return true;
        // Fast path 2: Horizontal cardinal neighbors
        if (!isAir(worldAccess.getBlock(px + 1, py, pz))) return true;
        if (!isAir(worldAccess.getBlock(px - 1, py, pz))) return true;
        if (!isAir(worldAccess.getBlock(px, py, pz + 1))) return true;
        if (!isAir(worldAccess.getBlock(px, py, pz - 1))) return true;
        // Top block
        return !isAir(worldAccess.getBlock(px, py + 1, pz));
    }

    private static void computeSlopePaint(
            BlockAccessor3i worldAccess,
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BlockPos3i center,
            int radius,
            double strength,
            Falloff falloff,
            String flatMaterial,
            List<BlockChange> changes) {
        if (surfaceFinder == null) return;

        int cx = center.getX(), cz = center.getZ();
        double rSq = (double) radius * radius;
        String baseMaterial = (flatMaterial == null || flatMaterial.isEmpty()) ? "minecraft:grass_block" : flatMaterial;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distSq = (double) dx * dx + (double) dz * dz;
                if (distSq > rSq) continue;

                double weight = falloff.weightFromSq(distSq / rSq);
                if (weight < 0.01) continue;

                int bx = cx + dx;
                int bz = cz + dz;
                int surfY = surfaceFinder.apply(bx, bz);
                if (surfY < 0) continue;

                // Calculate surface normal and slope gradient from neighbouring surface heights
                int hXp = surfaceFinder.apply(bx + 1, bz);
                int hXm = surfaceFinder.apply(bx - 1, bz);
                int hZp = surfaceFinder.apply(bx, bz + 1);
                int hZm = surfaceFinder.apply(bx, bz - 1);

                if (hXp < 0) hXp = surfY;
                if (hXm < 0) hXm = surfY;
                if (hZp < 0) hZp = surfY;
                if (hZm < 0) hZm = surfY;

                double dhX = (hXp - hXm) * 0.5;
                double dhZ = (hZp - hZm) * 0.5;
                double tanSq = dhX * dhX + dhZ * dhZ;

                // Determine layered block based on slope angle (tan(45 deg) = 1.0, tan(25 deg) ~ 0.466)
                String surfaceBlock;
                String subSurfaceBlock;
                int subDepth;

                if (tanSq >= 1.0) {
                    // Steep cliff (>= 45 degrees) -> Stone cliff
                    surfaceBlock = "minecraft:stone";
                    subSurfaceBlock = "minecraft:stone";
                    subDepth = 3;
                } else if (tanSq >= 0.22) {
                    // Moderate slope (~ 25 to 45 degrees) -> Dirt transition
                    surfaceBlock = "minecraft:dirt";
                    subSurfaceBlock = "minecraft:dirt";
                    subDepth = 2;
                } else {
                    // Flat / Gentle slope (< 25 degrees) -> Grass / selected material
                    surfaceBlock = baseMaterial;
                    subSurfaceBlock = "minecraft:dirt";
                    subDepth = 2;
                }

                // Check surface block and replace if different
                String curSurf = worldAccess.getBlock(bx, surfY, bz);
                if (!isAir(curSurf) && !curSurf.equals(surfaceBlock)) {
                    changes.add(new BlockChange(new BlockPos3i(bx, surfY, bz), surfaceBlock));
                }

                // Sub-surface layer
                for (int d = 1; d <= subDepth; d++) {
                    int subY = surfY - d;
                    String curSub = worldAccess.getBlock(bx, subY, bz);
                    if (!isAir(curSub) && !curSub.equals(subSurfaceBlock)) {
                        changes.add(new BlockChange(new BlockPos3i(bx, subY, bz), subSurfaceBlock));
                    }
                }
            }
        }
    }

    // =========================================================================

    private static boolean isAir(String id) {
        if (id == null || id.isEmpty()) return true;
        int len = id.length();
        // Air block IDs always end with 'r' ("air", "minecraft:air", "cave_air", "void_air")
        if (id.charAt(len - 1) == 'r') {
            return id.equals("minecraft:air") || id.equals("air") || id.endsWith(":air");
        }
        return false;
    }
}



