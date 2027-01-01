package dev.buildpali.core.logic.shape;

import dev.buildpali.api.math.MathUtil;
import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.function.BiFunction;
import java.util.Locale;

/**
 * 3D volume sculpting algorithms for {@link MeshDeformEngine}.
 * Contains Axiom-style volume operations, rock generation, slope texturing, and cellular smoothing.
 */
final class MeshDeform3DAlgorithms {

    private MeshDeform3DAlgorithms() {}

    static boolean isAir(String id) {
        if (id == null || id.isEmpty()) return true;
        int len = id.length();
        if (id.charAt(len - 1) == 'r') {
            return id.equals("minecraft:air") || id.equals("air") || id.endsWith(":air");
        }
        return false;
    }

    static boolean hasAdjacentSolid(
            MeshDeformEngine.BlockAccessor3i worldAccess,
            int px, int py, int pz) {
        if (!isAir(worldAccess.getBlock(px, py - 1, pz))) return true;
        if (!isAir(worldAccess.getBlock(px + 1, py, pz))) return true;
        if (!isAir(worldAccess.getBlock(px - 1, py, pz))) return true;
        if (!isAir(worldAccess.getBlock(px, py, pz + 1))) return true;
        if (!isAir(worldAccess.getBlock(px, py, pz - 1))) return true;
        return !isAir(worldAccess.getBlock(px, py + 1, pz));
    }

    static void compute3D(
            MeshDeformEngine.BlockAccessor3i worldAccess,
            BlockPos3i center, int radius, double strength,
            MeshDeformEngine.Op op, MeshDeformEngine.Falloff falloff,
            MeshDeformEngine.BrushShape shape, MeshDeformEngine.MaskFilter mask,
            String material, List<MeshDeformEngine.BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double strengthNorm = MathUtil.clamp(strength / 3.0, 0.2, 5.0);

        double rSq = (double) radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                double horizSq = (double) dx * dx + (double) dz * dz;
                if (shape != MeshDeformEngine.BrushShape.CUBE && horizSq > rSq) continue;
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
                            if (curIsAir && hasAdjacentSolid(worldAccess, px, py, pz)) {
                                double threshold = 0.5 - (strengthNorm * weight * 0.45);
                                if (weight >= Math.max(0.05, threshold)) {
                                    changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, py, pz), material));
                                }
                            }
                            break;
                        }
                        case CARVE: {
                            if (!curIsAir && mask.allows(curId)) {
                                double threshold = 0.15 + (1.0 - strengthNorm * weight) * 0.35;
                                if (weight * strengthNorm >= Math.min(threshold, 0.4)) {
                                    changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, py, pz), "air"));
                                }
                            }
                            break;
                        }
                        case PINCH: {
                            if (!curIsAir && mask.allows(curId)) {
                                double pinchWeight = weight * weight;
                                if (pinchWeight * strengthNorm >= 0.25) {
                                    changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, py, pz), "air"));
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

    static void computeRock3D(
            MeshDeformEngine.BlockAccessor3i worldAccess,
            BlockPos3i center, int radius, double strength,
            MeshDeformEngine.Falloff falloff, MeshDeformEngine.BrushShape shape,
            MeshDeformEngine.MaskFilter mask, String material,
            List<MeshDeformEngine.BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double strengthNorm = MathUtil.clamp(strength / 4.0, 0.3, 4.0);
        String placeMat = (material == null || material.isEmpty()) ? "minecraft:stone" : material;

        double rSq = (double) radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                double horizSq = (double) dx * dx + (double) dz * dz;
                if (shape != MeshDeformEngine.BrushShape.CUBE && horizSq > rSq) continue;
                int pz = cz + dz;

                for (int dy = -radius; dy <= radius; dy++) {
                    double tSq = shape.computeDistanceSq(dx, dy, dz, radius);
                    if (tSq > 1.0) continue;

                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.01) continue;

                    int py = cy + dy;
                    String curId = worldAccess.getBlock(px, py, pz);
                    boolean curIsAir = isAir(curId);

                    double n1 = noise3D(px * 0.35, py * 0.35, pz * 0.35);
                    double n2 = noise3D(px * 0.7 + 13.5, py * 0.7 + 27.1, pz * 0.7 + 53.3) * 0.5;
                    double rockNoise = (n1 + n2) / 1.5;

                    double rockEff = weight * (0.6 + rockNoise * 0.9) * strengthNorm;

                    if (curIsAir) {
                        if (rockEff >= 0.18 && hasAdjacentSolid(worldAccess, px, py, pz)) {
                            changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, py, pz), placeMat));
                        }
                    } else {
                        if (rockEff <= -0.15 && mask.allows(curId)) {
                            changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, py, pz), "air"));
                        }
                    }
                }
            }
        }
    }

    static void computeFlatten3D(
            MeshDeformEngine.BlockAccessor3i worldAccess,
            BlockPos3i center, int radius, double strength,
            MeshDeformEngine.Falloff falloff, MeshDeformEngine.BrushShape shape,
            MeshDeformEngine.MaskFilter mask, String material, int targetY,
            List<MeshDeformEngine.BlockChange> changes) {

        int cx = center.getX(), cz = center.getZ();
        double rSq = (double) radius * radius;

        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                double horizSq = (double) dx * dx + (double) dz * dz;
                if (shape != MeshDeformEngine.BrushShape.CUBE && horizSq > rSq) continue;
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
                            changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, y, pz), "air"));
                        }
                    } else if (y <= targetY && curIsAir) {
                        if (hasAdjacentSolid(worldAccess, px, y, pz)) {
                            changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, y, pz), material));
                        }
                    }
                }
            }
        }
    }

    static void computeSmooth3D(
            MeshDeformEngine.BlockAccessor3i worldAccess,
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BlockPos3i center, int radius, double strength,
            MeshDeformEngine.Falloff falloff, MeshDeformEngine.BrushShape shape,
            MeshDeformEngine.MaskFilter mask, String material,
            List<MeshDeformEngine.BlockChange> changes) {

        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        double strengthNorm = MathUtil.clamp(strength / 3.0, 0.2, 5.0);

        double rSq = (double) radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            int px = cx + dx;
            for (int dz = -radius; dz <= radius; dz++) {
                double horizSq = (double) dx * dx + (double) dz * dz;
                if (shape != MeshDeformEngine.BrushShape.CUBE && horizSq > rSq) continue;
                int pz = cz + dz;

                for (int dy = -radius; dy <= radius; dy++) {
                    double tSq = shape.computeDistanceSq(dx, dy, dz, radius);
                    if (tSq > 1.0) continue;

                    double weight = falloff.weightFromSq(tSq);
                    if (weight < 0.02) continue;

                    int py = cy + dy;
                    String curId = worldAccess.getBlock(px, py, pz);
                    boolean curIsAir = isAir(curId);

                    if (curIsAir && !hasAdjacentSolid(worldAccess, px, py, pz)) {
                        continue;
                    }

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
                                    if (!curIsAir && solidNeighbours >= 10) {
                                        skip = true;
                                        break;
                                    }
                                } else {
                                    airCount++;
                                    if (curIsAir && airCount > 9) {
                                        skip = true;
                                        break;
                                    }
                                }
                            }
                        }
                    }

                    if (skip) continue;

                    if (!curIsAir && solidNeighbours <= 9 && mask.allows(curId)) {
                        if (weight * strengthNorm >= 0.2) {
                            changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, py, pz), "air"));
                        }
                    } else if (curIsAir && solidNeighbours >= 17) {
                        if (weight * strengthNorm >= 0.2) {
                            changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(px, py, pz), material));
                        }
                    }
                }
            }
        }
    }

    static void computeSlopePaint(
            MeshDeformEngine.BlockAccessor3i worldAccess,
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            BlockPos3i center, int radius, double strength,
            MeshDeformEngine.Falloff falloff, MeshDeformEngine.BrushShape shape,
            MeshDeformEngine.MaskFilter mask, String flatMaterial,
            List<MeshDeformEngine.BlockChange> changes) {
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
                Integer found = surfaceFinder.apply(bx, bz);
                if (found == null || found == MeshDeformEngine.NO_SURFACE) continue;
                int surfY = found;

                Integer hXpObj = surfaceFinder.apply(bx + 1, bz);
                Integer hXmObj = surfaceFinder.apply(bx - 1, bz);
                Integer hZpObj = surfaceFinder.apply(bx, bz + 1);
                Integer hZmObj = surfaceFinder.apply(bx, bz - 1);

                int hXp = (hXpObj == null || hXpObj == MeshDeformEngine.NO_SURFACE) ? surfY : hXpObj;
                int hXm = (hXmObj == null || hXmObj == MeshDeformEngine.NO_SURFACE) ? surfY : hXmObj;
                int hZp = (hZpObj == null || hZpObj == MeshDeformEngine.NO_SURFACE) ? surfY : hZpObj;
                int hZm = (hZmObj == null || hZmObj == MeshDeformEngine.NO_SURFACE) ? surfY : hZmObj;

                double dhX = (hXp - hXm) * 0.5;
                double dhZ = (hZp - hZm) * 0.5;
                double tanSq = dhX * dhX + dhZ * dhZ;

                String steepBlock = "minecraft:stone";
                String midBlock = "minecraft:dirt";
                String baseLower = baseMaterial.toLowerCase(Locale.ROOT);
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

                String surfaceBlock;
                String subSurfaceBlock;
                int subDepth;

                if (tanSq >= 1.0) {
                    surfaceBlock = steepBlock;
                    subSurfaceBlock = steepBlock;
                    subDepth = 3;
                } else if (tanSq >= 0.22) {
                    surfaceBlock = midBlock;
                    subSurfaceBlock = midBlock;
                    subDepth = 2;
                } else {
                    surfaceBlock = baseMaterial;
                    subSurfaceBlock = midBlock;
                    subDepth = 2;
                }

                String curSurf = worldAccess.getBlock(bx, surfY, bz);
                if (!isAir(curSurf) && mask.allows(curSurf) && !curSurf.equals(surfaceBlock)) {
                    changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(bx, surfY, bz), surfaceBlock));
                }

                for (int d = 1; d <= subDepth; d++) {
                    int subY = surfY - d;
                    String curSub = worldAccess.getBlock(bx, subY, bz);
                    if (!isAir(curSub) && mask.allows(curSub) && !curSub.equals(subSurfaceBlock)) {
                        changes.add(new MeshDeformEngine.BlockChange(new BlockPos3i(bx, subY, bz), subSurfaceBlock));
                    }
                }
            }
        }
    }

    static double noise3D(double x, double y, double z) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);

        double fx = x - ix;
        double fy = y - iy;
        double fz = z - iz;

        double u = fx * fx * (3.0 - 2.0 * fx);
        double v = fy * fy * (3.0 - 2.0 * fy);
        double w = fz * fz * (3.0 - 2.0 * fz);

        double c000 = gradHash(ix, iy, iz);
        double c100 = gradHash(ix + 1, iy, iz);
        double c010 = gradHash(ix, iy + 1, iz);
        double c110 = gradHash(ix + 1, iy + 1, iz);
        double c001 = gradHash(ix, iy, iz + 1);
        double c101 = gradHash(ix + 1, iy, iz + 1);
        double c011 = gradHash(ix, iy + 1, iz + 1);
        double c111 = gradHash(ix + 1, iy + 1, iz + 1);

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
        return ((h & 0x7fffffff) % 10000) / 5000.0 - 1.0;
    }
}
