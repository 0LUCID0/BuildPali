package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import net.minecraft.util.math.BlockPos;

/**
 * 선택 블록 집합을 하나의 편집 객체처럼 다루기 위한 뷰 모델.
 * 실제 월드 반영 전까지는 offset만 누적해 프리뷰 좌표를 계산한다.
 */
public record SelectionObject3D(BlockPos basePos1, BlockPos basePos2, int offsetX, int offsetY, int offsetZ) {

    public static SelectionObject3D from(BlockPos pos1, BlockPos pos2) {
        return new SelectionObject3D(pos1, pos2, 0, 0, 0);
    }

    public SelectionObject3D shift(int dx, int dy, int dz) {
        return new SelectionObject3D(basePos1, basePos2, offsetX + dx, offsetY + dy, offsetZ + dz);
    }

    public BlockPos previewPos1() {
        return basePos1.add(offsetX, offsetY, offsetZ);
    }

    public BlockPos previewPos2() {
        return basePos2.add(offsetX, offsetY, offsetZ);
    }

    public double centerX() {
        BlockPos p1 = previewPos1();
        BlockPos p2 = previewPos2();
        double minX = Math.min(p1.getX(), p2.getX());
        double maxX = Math.max(p1.getX(), p2.getX()) + 1.0;
        return (minX + maxX) / 2.0;
    }

    public double centerY() {
        BlockPos p1 = previewPos1();
        BlockPos p2 = previewPos2();
        double minY = Math.min(p1.getY(), p2.getY());
        double maxY = Math.max(p1.getY(), p2.getY()) + 1.0;
        return (minY + maxY) / 2.0;
    }

    public double centerZ() {
        BlockPos p1 = previewPos1();
        BlockPos p2 = previewPos2();
        double minZ = Math.min(p1.getZ(), p2.getZ());
        double maxZ = Math.max(p1.getZ(), p2.getZ()) + 1.0;
        return (minZ + maxZ) / 2.0;
    }

    public double halfX() {
        BlockPos p1 = previewPos1();
        BlockPos p2 = previewPos2();
        double minX = Math.min(p1.getX(), p2.getX());
        double maxX = Math.max(p1.getX(), p2.getX()) + 1.0;
        return (maxX - minX) / 2.0;
    }

    public double halfY() {
        BlockPos p1 = previewPos1();
        BlockPos p2 = previewPos2();
        double minY = Math.min(p1.getY(), p2.getY());
        double maxY = Math.max(p1.getY(), p2.getY()) + 1.0;
        return (maxY - minY) / 2.0;
    }

    public double halfZ() {
        BlockPos p1 = previewPos1();
        BlockPos p2 = previewPos2();
        double minZ = Math.min(p1.getZ(), p2.getZ());
        double maxZ = Math.max(p1.getZ(), p2.getZ()) + 1.0;
        return (maxZ - minZ) / 2.0;
    }
}
