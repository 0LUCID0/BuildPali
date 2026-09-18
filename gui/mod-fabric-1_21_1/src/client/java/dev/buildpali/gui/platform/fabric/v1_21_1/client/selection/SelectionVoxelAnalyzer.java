package dev.buildpali.gui.platform.fabric.v1_21_1.client.selection;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;

import java.util.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * 선택 영역 복셀 분석기 (SelectionVoxelAnalyzer)
 * 1. 공기 자동 트림 (Auto-Crop Air): 실제 블록 경계로 선택 박스 축소
 * 2. 재료 소모량 집계 (Material Bill): 블록 종류별 개수 통계
 */
public final class SelectionVoxelAnalyzer {

    private SelectionVoxelAnalyzer() {}

    /**
     * 선택 영역 내의 외곽 공기 블록을 잘라내어 실제 블록에 밀착되도록 선택 영역을 자동 축소한다.
     */
    public static boolean autoCropAir() {
        EditorState state = EditorState.get();
        if (!state.hasSelection || state.selectionPos1 == null || state.selectionPos2 == null) {
            state.showToast(Text.translatable("gui.selection.no_region").getString(), true);
            return false;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client != null ? client.world : null;
        if (world == null) return false;

        BlockPos p1 = state.selectionPos1;
        BlockPos p2 = state.selectionPos2;

        int minX = Math.min(p1.getX(), p2.getX()), maxX = Math.max(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY()), maxY = Math.max(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ()), maxZ = Math.max(p1.getZ(), p2.getZ());

        int cropMinX = Integer.MAX_VALUE, cropMaxX = Integer.MIN_VALUE;
        int cropMinY = Integer.MAX_VALUE, cropMaxY = Integer.MIN_VALUE;
        int cropMinZ = Integer.MAX_VALUE, cropMaxZ = Integer.MIN_VALUE;

        BlockPos.Mutable mutable = new BlockPos.Mutable();
        int solidCount = 0;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mutable.set(x, y, z);
                    BlockState bs = world.getBlockState(mutable);
                    if (!bs.isAir()) {
                        solidCount++;
                        if (x < cropMinX) cropMinX = x;
                        if (x > cropMaxX) cropMaxX = x;
                        if (y < cropMinY) cropMinY = y;
                        if (y > cropMaxY) cropMaxY = y;
                        if (z < cropMinZ) cropMinZ = z;
                        if (z > cropMaxZ) cropMaxZ = z;
                    }
                }
            }
        }

        if (solidCount == 0) {
            state.showToast(Text.translatable("gui.selection.no_blocks_all_air").getString(), true);
            return false;
        }

        state.selectionPos1 = new BlockPos(cropMinX, cropMinY, cropMinZ);
        state.selectionPos2 = new BlockPos(cropMaxX, cropMaxY, cropMaxZ);

        int originalVol = (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        int croppedVol = (cropMaxX - cropMinX + 1) * (cropMaxY - cropMinY + 1) * (cropMaxZ - cropMinZ + 1);

        state.showToast(GuiText.tr("gui.selection.crop_success", originalVol, croppedVol, solidCount).getString(), false);
        return true;
    }

    /**
     * 선택 영역 내 블록 수량을 집계하여 내림차순 정렬된 맵을 반환한다.
     */
    public static Map<String, Integer> getMaterialCounts() {
        EditorState state = EditorState.get();
        if (!state.hasSelection || state.selectionPos1 == null || state.selectionPos2 == null) {
            return Collections.emptyMap();
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client != null ? client.world : null;
        if (world == null) return Collections.emptyMap();

        BlockPos p1 = state.selectionPos1;
        BlockPos p2 = state.selectionPos2;

        int minX = Math.min(p1.getX(), p2.getX()), maxX = Math.max(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY()), maxY = Math.max(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ()), maxZ = Math.max(p1.getZ(), p2.getZ());

        Map<String, Integer> counts = new HashMap<>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mutable.set(x, y, z);
                    BlockState bs = world.getBlockState(mutable);
                    if (!bs.isAir()) {
                        String id = Registries.BLOCK.getId(bs.getBlock()).getPath();
                        counts.put(id, counts.getOrDefault(id, 0) + 1);
                    }
                }
            }
        }

        // 내림차순 정렬
        List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        Map<String, Integer> sorted = new LinkedHashMap<>();
        for (var entry : list) sorted.put(entry.getKey(), entry.getValue());
        return sorted;
    }
}
