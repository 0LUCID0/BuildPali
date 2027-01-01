package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.function.BiFunction;

/**
 * Heightmap column-based deformation algorithms (RAISE, LOWER, SPIKE, FLATTEN).
 */
final class MeshDeformHeightmapAlgorithms {

    private MeshDeformHeightmapAlgorithms() {}

    static void computeHeightmapDeform(
            BiFunction<Integer, Integer, Integer> surfaceFinder,
            MeshDeformEngine.BlockAccessor3i worldAccess,
            BlockPos3i center,
            int radius,
            double strength,
            MeshDeformEngine.Op op,
            MeshDeformEngine.Falloff falloff,
            MeshDeformEngine.BrushShape activeShape,
            MeshDeformMaskFilter maskFilter,
            String material,
            int targetY,
            List<MeshDeformEngine.BlockChange> changes) {

        int cx = center.getX(), cz = center.getZ();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double tSq = activeShape.computeDistanceSq(dx, 0, dz, radius);
                if (tSq > 1.0) continue;

                double weight = falloff.weightFromSq(tSq);
                if (weight < 0.005) continue;

                int bx = cx + dx;
                int bz = cz + dz;
                Integer found = surfaceFinder != null ? surfaceFinder.apply(bx, bz) : null;
                if (found == null || found == MeshDeformEngine.NO_SURFACE) continue; // no surface found — skip
                int surfY = found;

                String surfBlock = worldAccess.getBlock(bx, surfY, bz);

                switch (op) {
                    case RAISE: {
                        if (!maskFilter.allows(surfBlock)) break;
                        int delta = (int) Math.round(strength * weight);
                        for (int i = 1; i <= delta; i++) {
                            changes.add(new MeshDeformEngine.BlockChange(
                                new BlockPos3i(bx, surfY + i, bz), material));
                        }
                        break;
                    }
                    case LOWER: {
                        int delta = (int) Math.round(strength * weight);
                        for (int i = 0; i < delta; i++) {
                            String id = worldAccess.getBlock(bx, surfY - i, bz);
                            if (id != null && !isAir(id) && maskFilter.allows(id)) {
                                changes.add(new MeshDeformEngine.BlockChange(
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
                            changes.add(new MeshDeformEngine.BlockChange(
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
                                changes.add(new MeshDeformEngine.BlockChange(
                                    new BlockPos3i(bx, curY + i, bz), material));
                            }
                        } else if (curY > targetY) {
                            int delta = (int) Math.round((curY - targetY) * weight);
                            for (int i = 0; i < delta; i++) {
                                String id = worldAccess.getBlock(bx, curY - i, bz);
                                if (id != null && !isAir(id) && maskFilter.allows(id)) {
                                    changes.add(new MeshDeformEngine.BlockChange(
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
    }

    private static boolean isAir(String id) {
        if (id == null || id.isEmpty()) return true;
        int len = id.length();
        if (id.charAt(len - 1) == 'r') {
            return id.equals("minecraft:air") || id.equals("air") || id.endsWith(":air");
        }
        return false;
    }
}
