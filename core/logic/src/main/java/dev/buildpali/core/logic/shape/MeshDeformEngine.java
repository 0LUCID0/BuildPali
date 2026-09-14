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
    public static final class MaskFilter {
        private final String rawMask;
        private final boolean onlyNatural;
        private final java.util.Set<String> targetIds;
        private final boolean invert;

        private static final java.util.Set<String> NATURAL_BLOCKS = new java.util.HashSet<>(java.util.Arrays.asList(
            "stone", "granite", "diorite", "andesite", "deepslate", "tuff", "dirt", "coarse_dirt",
            "rooted_dirt", "grass_block", "podzol", "mycelium", "sand", "red_sand", "gravel",
            "clay", "mud", "sandstone", "red_sandstone", "calcite", "dripstone_block", "ice",
            "packed_ice", "blue_ice", "snow_block", "moss_block", "netherrack", "blackstone",
            "basalt", "end_stone"
        ));
        private static final java.util.regex.Pattern COMMA_PATTERN = java.util.regex.Pattern.compile(",");

        public MaskFilter(String mask) {
            if (mask == null || mask.trim().isEmpty()) {
                this.rawMask = "";
                this.onlyNatural = false;
                this.targetIds = null;
                this.invert = false;
            } else {
                String m = mask.trim().toLowerCase(java.util.Locale.ROOT);
                if (m.startsWith("!")) {
                    this.invert = true;
                    m = m.substring(1).trim();
                } else {
                    this.invert = false;
                }
                this.rawMask = m;
                if (m.equals("#natural")) {
                    this.onlyNatural = true;
                    this.targetIds = null;
                } else {
                    this.onlyNatural = false;
                    this.targetIds = new java.util.HashSet<>();
                    for (String token : COMMA_PATTERN.split(m)) {
                        String id = token.trim();
                        if (id.startsWith("minecraft:")) id = id.substring(10);
                        if (!id.isEmpty()) this.targetIds.add(id);
                    }
                }
            }
        }

        public boolean allows(String blockId) {
            if (rawMask.isEmpty()) return true;
            if (blockId == null || blockId.isEmpty()) return true;

            String baseId = blockId.contains(":") ? blockId.substring(blockId.indexOf(':') + 1) : blockId;
            boolean match;
            if (onlyNatural) {
                match = NATURAL_BLOCKS.contains(baseId);
            } else if (targetIds != null) {
                match = targetIds.contains(baseId);
            } else {
                match = true;
            }
            return invert ? !match : match;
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
        return compute(surfaceFinder, worldAccess, center, radius, strength, op, falloff, material, targetY, BrushShape.SPHERE, "");
    }

    /**
     * High-performance compute entry point with BrushShape and Mask filtering.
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
            int targetY,
            BrushShape shape,
            String mask) {

        List<BlockChange> changes = new ArrayList<>();
        BrushShape activeShape = shape != null ? shape : BrushShape.SPHERE;
        MaskFilter maskFilter = new MaskFilter(mask);

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();

        // 3D Fractal rock sculpting
        if (op == Op.ROCK) {
            computeRock3D(worldAccess, center, radius, strength, falloff, activeShape, maskFilter, material, changes);
            return changes;
        }

        // 3D Volume sculpting operations
        if (op == Op.INFLATE || op == Op.CARVE || op == Op.PINCH) {
            compute3D(worldAccess, center, radius, strength, op, falloff, activeShape, maskFilter, material, changes);
            return changes;
        }

        if (op == Op.SMOOTH) {
            computeSmooth3D(worldAccess, surfaceFinder, center, radius, strength,
                          falloff, activeShape, maskFilter, material, changes);
            return changes;
        }

        if (op == Op.SLOPE_PAINT) {
            computeSlopePaint(worldAccess, surfaceFinder, center, radius, strength, falloff, activeShape, maskFilter, material, changes);
            return changes;
        }

        // For FLATTEN in 3D volume or 2D column
        if (op == Op.FLATTEN && surfaceFinder == null) {
            computeFlatten3D(worldAccess, center, radius, strength, falloff, activeShape, maskFilter, material, targetY, changes);
            return changes;
        }

        double rSq = (double) radius * radius;
        // For heightmap-oriented ops (RAISE, LOWER, SPIKE, FLATTEN with surfaceFinder)
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double tSq = activeShape.computeDistanceSq(dx, 0, dz, radius);
                if (tSq > 1.0) continue;

                double weight = falloff.weightFromSq(tSq);
                if (weight < 0.005) continue;

                int bx = cx + dx;
                int bz = cz + dz;
                int surfY = surfaceFinder != null ? surfaceFinder.apply(bx, bz) : -1;
                if (surfY < 0) continue; // no surface found — skip

                String surfBlock = worldAccess.getBlock(bx, surfY, bz);

                switch (op) {
                    case RAISE: {
                        // Protect buildings: do not raise on top of masked-out blocks (e.g. wooden roof)
                        if (!maskFilter.allows(surfBlock)) break;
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
                            if (id != null && !isAir(id) && maskFilter.allows(id)) {
                                changes.add(new BlockChange(
                                    new BlockPos3i(bx, surfY - i, bz), "air"));
                            }
                        }
                        break;
                    }
                    case SPIKE: {
                        if (!maskFilter.allows(surfBlock)) break;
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
                            if (!maskFilter.allows(surfBlock)) break;
                            int delta = (int) Math.round((targetY - curY) * weight);
                            for (int i = 1; i <= delta; i++) {
                                changes.add(new BlockChange(
                                    new BlockPos3i(bx, curY + i, bz), material));
                            }
                        } else if (curY > targetY) {
                            int delta = (int) Math.round((curY - targetY) * weight);
                            for (int i = 0; i < delta; i++) {
                                String id = worldAccess.getBlock(bx, curY - i, bz);
                                if (id != null && !isAir(id) && maskFilter.allows(id)) {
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
            Op op, Falloff falloff, BrushShape shape, MaskFilter mask, String material,
            List<BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double strengthNorm = MathUtil.clamp(strength / 3.0, 0.2, 5.0);

        double rSq = (double) radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                double horizSq = (double) dx * dx + (double) dz * dz;
                if (shape != BrushShape.CUBE && horizSq > rSq) continue; // Prune 21.5% of outer columns
                int pz = cz + dz;

                for (int dy = -radius; dy <= radius; dy++) {
                    double tSq = shape.computeDistanceSq(dx, dy, dz, radius);
                    if (tSq > 1.0) continue;

                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.01) continue;

                    int py = cy + dy;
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
                            // Hollow out: remove solid blocks within the falloff envelope if allowed by mask
                            if (!curIsAir && mask.allows(curId)) {
                                double threshold = 0.15 + (1.0 - strengthNorm * weight) * 0.35;
                                if (weight * strengthNorm >= Math.min(threshold, 0.4)) {
                                    changes.add(new BlockChange(new BlockPos3i(px, py, pz), "air"));
                                }
                            }
                            break;
                        }
                        case PINCH: {
                            // Crease / pinch: sharper falloff carving toward centre if allowed by mask
                            if (!curIsAir && mask.allows(curId)) {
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

    /**
     * 3D Fractal Rock sculpting: synthesizes organic craggy rock crevices and natural boulders.
     */
    private static void computeRock3D(
            BlockAccessor3i worldAccess,
            BlockPos3i center, int radius, double strength,
            Falloff falloff, BrushShape shape, MaskFilter mask, String material,
            List<BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double strengthNorm = MathUtil.clamp(strength / 4.0, 0.3, 4.0);
        String placeMat = (material == null || material.isEmpty()) ? "minecraft:stone" : material;

        double rSq = (double) radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                double horizSq = (double) dx * dx + (double) dz * dz;
                if (shape != BrushShape.CUBE && horizSq > rSq) continue; // Prune 21.5% of outer columns
                int pz = cz + dz;

                for (int dy = -radius; dy <= radius; dy++) {
                    double tSq = shape.computeDistanceSq(dx, dy, dz, radius);
                    if (tSq > 1.0) continue;

                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.01) continue;

                    int py = cy + dy;
                    String curId = worldAccess.getBlock(px, py, pz);
                    boolean curIsAir = isAir(curId);

                    // 3D Fractal noise sample (frequency ~ 0.35)
                    double n1 = noise3D(px * 0.35, py * 0.35, pz * 0.35);
                    double n2 = noise3D(px * 0.7 + 13.5, py * 0.7 + 27.1, pz * 0.7 + 53.3) * 0.5;
                    double rockNoise = (n1 + n2) / 1.5; // [-1.0, 1.0]

                    double rockEff = weight * (0.6 + rockNoise * 0.9) * strengthNorm;

                    if (curIsAir) {
                        // Place craggy boulder matter on solid boundary
                        if (rockEff >= 0.18 && hasAdjacentSolid(worldAccess, px, py, pz)) {
                            changes.add(new BlockChange(new BlockPos3i(px, py, pz), placeMat));
                        }
                    } else {
                        // Carve crevices/cracks into existing matter if allowed by mask
                        if (rockEff <= -0.15 && mask.allows(curId)) {
                            changes.add(new BlockChange(new BlockPos3i(px, py, pz), "air"));
                        }
                    }
                }
            }
        }
    }

    private static void computeFlatten3D(
            BlockAccessor3i worldAccess,
            BlockPos3i center, int radius, double strength,
            Falloff falloff, BrushShape shape, MaskFilter mask, String material, int targetY,
            List<BlockChange> changes) {

        int cx = center.getX(), cz = center.getZ();
        double rSq = (double) radius * radius;

        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                double horizSq = (double) dx * dx + (double) dz * dz;
                if (shape != BrushShape.CUBE && horizSq > rSq) continue;
                int pz = cz + dz;
                for (int dy = -radius; dy <= radius; dy++) {
                    int y = center.getY() + dy;
                    double tSq = shape.computeDistanceSq(dx, dy, dz, radius);
                    if (tSq > 1.0) continue;

                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.05) continue;

                    String curId = worldAccess.getBlock(px, y, pz);
                    boolean curIsAir = isAir(curId);

                    if (y > targetY && !curIsAir) {
                        if (mask.allows(curId)) {
                            changes.add(new BlockChange(new BlockPos3i(px, y, pz), "air"));
                        }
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
            Falloff falloff, BrushShape shape, MaskFilter mask, String material,
            List<BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double strengthNorm = MathUtil.clamp(strength / 3.0, 0.2, 5.0);

        double rSq = (double) radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                double horizSq = (double) dx * dx + (double) dz * dz;
                if (shape != BrushShape.CUBE && horizSq > rSq) continue; // Prune 21.5% of outer columns
                int pz = cz + dz;

                for (int dy = -radius; dy <= radius; dy++) {
                    double tSq = shape.computeDistanceSq(dx, dy, dz, radius);
                    if (tSq > 1.0) continue;

                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.02) continue;

                    int py = cy + dy;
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

                    // Erode sharp protruding corners / floating voxels if allowed by mask
                    if (!curIsAir && solidNeighbours <= 9 && mask.allows(curId)) {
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
            BrushShape shape,
            MaskFilter mask,
            String flatMaterial,
            List<BlockChange> changes) {
        if (surfaceFinder == null) return;

        int cx = center.getX(), cz = center.getZ();
        String baseMaterial = (flatMaterial == null || flatMaterial.isEmpty()) ? "minecraft:grass_block" : flatMaterial;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double tSq = shape.computeDistanceSq(dx, 0, dz, radius);
                if (tSq > 1.0) continue;

                double weight = falloff.weightFromSq(tSq);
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

                String steepBlock = "minecraft:stone";
                String midBlock = "minecraft:dirt";
                String baseLower = baseMaterial.toLowerCase(java.util.Locale.ROOT);
                if (baseLower.contains("sand") || baseLower.contains("desert")) {
                    steepBlock = baseLower.contains("red") ? "minecraft:red_sandstone" : "minecraft:sandstone";
                    midBlock = baseMaterial;
                } else if (baseLower.contains("nether") || baseLower.contains("nylium") || baseLower.contains("crimson") || baseLower.contains("warped")) {
                    steepBlock = "minecraft:blackstone";
                    midBlock = "minecraft:netherrack";
                } else if (baseLower.contains("end")) {
                    steepBlock = "minecraft:end_stone";
                    midBlock = "minecraft:end_stone";
                } else if (baseLower.contains("snow") || baseLower.contains("ice")) {
                    steepBlock = "minecraft:packed_ice";
                    midBlock = "minecraft:snow_block";
                } else if (baseLower.contains("terracotta") || baseLower.contains("badlands")) {
                    steepBlock = "minecraft:terracotta";
                    midBlock = baseMaterial;
                }

                // Determine layered block based on slope angle (tan(45 deg) = 1.0, tan(25 deg) ~ 0.466)
                String surfaceBlock;
                String subSurfaceBlock;
                int subDepth;

                if (tanSq >= 1.0) {
                    // Steep cliff (>= 45 degrees) -> cliff stone/rock
                    surfaceBlock = steepBlock;
                    subSurfaceBlock = steepBlock;
                    subDepth = 3;
                } else if (tanSq >= 0.22) {
                    // Moderate slope (~ 25 to 45 degrees) -> intermediate transition
                    surfaceBlock = midBlock;
                    subSurfaceBlock = midBlock;
                    subDepth = 2;
                } else {
                    // Flat / Gentle slope (< 25 degrees) -> selected surface material
                    surfaceBlock = baseMaterial;
                    subSurfaceBlock = midBlock;
                    subDepth = 2;
                }

                // Check surface block and replace if different and allowed by mask
                String curSurf = worldAccess.getBlock(bx, surfY, bz);
                if (!isAir(curSurf) && mask.allows(curSurf) && !curSurf.equals(surfaceBlock)) {
                    changes.add(new BlockChange(new BlockPos3i(bx, surfY, bz), surfaceBlock));
                }

                // Sub-surface layer
                for (int d = 1; d <= subDepth; d++) {
                    int subY = surfY - d;
                    String curSub = worldAccess.getBlock(bx, subY, bz);
                    if (!isAir(curSub) && mask.allows(curSub) && !curSub.equals(subSurfaceBlock)) {
                        changes.add(new BlockChange(new BlockPos3i(bx, subY, bz), subSurfaceBlock));
                    }
                }
            }
        }
    }

    // =========================================================================
    // Ultra-fast zero-allocation 3D hash-based gradient noise
    // =========================================================================

    private static double noise3D(double x, double y, double z) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);

        double fx = x - ix;
        double fy = y - iy;
        double fz = z - iz;

        // Smoothstep fade curve: 3t^2 - 2t^3
        double u = fx * fx * (3.0 - 2.0 * fx);
        double v = fy * fy * (3.0 - 2.0 * fy);
        double w = fz * fz * (3.0 - 2.0 * fz);

        // 8 cube corners hash
        double c000 = gradHash(ix, iy, iz);
        double c100 = gradHash(ix + 1, iy, iz);
        double c010 = gradHash(ix, iy + 1, iz);
        double c110 = gradHash(ix + 1, iy + 1, iz);
        double c001 = gradHash(ix, iy, iz + 1);
        double c101 = gradHash(ix + 1, iy, iz + 1);
        double c011 = gradHash(ix, iy + 1, iz + 1);
        double c111 = gradHash(ix + 1, iy + 1, iz + 1);

        // Trilinear interpolation
        double x00 = c000 + u * (c100 - c000);
        double x10 = c010 + u * (c110 - c010);
        double x01 = c001 + u * (c101 - c001);
        double x11 = c011 + u * (c111 - c011);

        double y0 = x00 + v * (x10 - x00);
        double y1 = x01 + v * (x11 - x01);

        return y0 + w * (y1 - y0);
    }

    private static double gradHash(int x, int y, int z) {
        int h = (x * 374761393 + y * 668265263 + z * 982451653);
        h = (h ^ (h >> 13)) * 1274126177;
        return ((h & 0x7fffffff) % 10000) / 5000.0 - 1.0; // [-1.0, 1.0]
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



