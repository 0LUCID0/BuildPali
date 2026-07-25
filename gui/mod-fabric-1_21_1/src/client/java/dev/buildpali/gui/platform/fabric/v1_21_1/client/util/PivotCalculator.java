package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.block.Blocks;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

/**
 * Voxel 기반 3D 피봇(Pivot Point) 정밀 계산기
 * 선택 영역(AABB), 조준 블록, 연결된 블록 뭉치(Cluster)의 3D 공간 중심축을 산출한다.
 */
public final class PivotCalculator {

    private PivotCalculator() {}

    /**
     * 1. 선택 영역 (Pos1 ~ Pos2) 바운딩 박스 정중앙 피봇 계산
     */
    public static Vec3d calculateSelectionPivot(BlockPos pos1, BlockPos pos2) {
        if (pos1 == null || pos2 == null) return null;

        double minX = Math.min(pos1.getX(), pos2.getX());
        double maxX = Math.max(pos1.getX(), pos2.getX());
        double minY = Math.min(pos1.getY(), pos2.getY());
        double maxY = Math.max(pos1.getY(), pos2.getY());
        double minZ = Math.min(pos1.getZ(), pos2.getZ());
        double maxZ = Math.max(pos1.getZ(), pos2.getZ());

        return new Vec3d(
                (minX + maxX + 1.0) / 2.0,
                (minY + maxY + 1.0) / 2.0,
                (minZ + maxZ + 1.0) / 2.0
        );
    }

    /**
     * 2. 조준선(Raycast) 타겟 블록 피봇 계산
     */
    public static Vec3d calculateRaycastPivot(HitResult hitResult) {
        if (hitResult != null && hitResult.getType() == HitResult.Type.BLOCK && hitResult instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            return new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        }
        return null;
    }

    /**
     * 3. 연결된 연속 블록 뭉치(Cluster) AABB 중심 피봇 계산 (Flood-Fill)
     */
    public static Vec3d calculateClusterPivot(World world, BlockPos startPos, int maxSearchRadius) {
        if (world == null || startPos == null || world.getBlockState(startPos).isAir()) return null;

        int minX = startPos.getX(), maxX = startPos.getX();
        int minY = startPos.getY(), maxY = startPos.getY();
        int minZ = startPos.getZ(), maxZ = startPos.getZ();

        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();

        queue.add(startPos);
        visited.add(startPos);

        int count = 0;
        int maxBlocks = 500; // 성능 보호 한계선

        while (!queue.isEmpty() && count < maxBlocks) {
            BlockPos current = queue.poll();
            count++;

            minX = Math.min(minX, current.getX());
            maxX = Math.max(maxX, current.getX());
            minY = Math.min(minY, current.getY());
            maxY = Math.max(maxY, current.getY());
            minZ = Math.min(minZ, current.getZ());
            maxZ = Math.max(maxZ, current.getZ());

            for (BlockPos neighbor : new BlockPos[]{
                    current.north(), current.south(), current.east(), current.west(), current.up(), current.down()
            }) {
                if (!visited.contains(neighbor)
                        && startPos.getManhattanDistance(neighbor) <= maxSearchRadius
                        && !world.getBlockState(neighbor).isAir()) {
                    visited.add(neighbor);
                    queue.add(neighbor);
                }
            }
        }

        return new Vec3d(
                (minX + maxX + 1.0) / 2.0,
                (minY + maxY + 1.0) / 2.0,
                (minZ + maxZ + 1.0) / 2.0
        );
    }
}
