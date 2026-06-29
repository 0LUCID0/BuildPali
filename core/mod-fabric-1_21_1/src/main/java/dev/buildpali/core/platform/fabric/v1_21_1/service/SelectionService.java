package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import java.util.List;
import java.util.ArrayList;
import java.util.function.Consumer;

/**
 * 플레이어 선택 영역 관리
 */
public class SelectionService {

    private BlockPos3i pos1;
    private BlockPos3i pos2;
    private BlockPos3i hPos1;
    private BlockPos3i hPos2;
    /** Per-player mask expression (e.g. "!air", "stone,dirt", "y>64"). */
    private String maskExpression = null;
    /** Global mask expression — stacked on top of maskExpression for all operations. */
    private String globalMaskExpression = null;

    // Listeners notified on any change
    private final List<Consumer<SelectionService>> listeners = new ArrayList<>();

    /**
     * 첫 번째 위치 설정
     */
    public void setPos1(BlockPos3i pos) {
        if (posEquals(this.pos1, pos)) return;
        this.pos1 = pos;
        notifyListeners();
    }

    /**
     * 두 번째 위치 설정
     */
    public void setPos2(BlockPos3i pos) {
        if (posEquals(this.pos2, pos)) return;
        this.pos2 = pos;
        notifyListeners();
    }

    public void setHPos1(BlockPos3i pos) {
        if (posEquals(this.hPos1, pos)) return;
        this.hPos1 = pos;
        notifyListeners();
    }

    public void setHPos2(BlockPos3i pos) {
        if (posEquals(this.hPos2, pos)) return;
        this.hPos2 = pos;
        notifyListeners();
    }

    public BlockPos3i getPos1() {
        return pos1;
    }

    public BlockPos3i getPos2() {
        return pos2;
    }

    public BlockPos3i getHPos1() {
        return hPos1;
    }

    public BlockPos3i getHPos2() {
        return hPos2;
    }

    /**
     * 선택 영역이 완성되었는지 확인
     */
    public boolean isComplete() {
        return pos1 != null && pos2 != null;
    }

    public boolean isEmpty() {
        return pos1 == null && pos2 == null && hPos1 == null && hPos2 == null;
    }

    /**
     * 최소 좌표 가져오기
     */
    public BlockPos3i getMin() {
        if (!isComplete()) return null;

        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());

        return new BlockPos3i(minX, minY, minZ);
    }

    /**
     * 최대 좌표 가져오기
     */
    public BlockPos3i getMax() {
        if (!isComplete()) return null;

        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        return new BlockPos3i(maxX, maxY, maxZ);
    }

    /**
     * 선택 영역 초기화
     */
    public void clear() {
        pos1 = null;
        pos2 = null;
        hPos1 = null;
        hPos2 = null;
        notifyListeners();
    }

    // ── Mask state ──
    public String getMaskExpression()       { return maskExpression; }
    public void   setMaskExpression(String e) { this.maskExpression = e; }
    public String getGlobalMaskExpression()       { return globalMaskExpression; }
    public void   setGlobalMaskExpression(String e) { this.globalMaskExpression = e; }

    /**
     * 선택 영역 정보 출력
     */
    public String getInfo() {
        StringBuilder builder = new StringBuilder();
        builder.append("pos1: ").append(pos1 == null ? "unset" : pos1)
               .append(", pos2: ").append(pos2 == null ? "unset" : pos2);

        if (isComplete()) {
            BlockPos3i min = getMin();
            BlockPos3i max = getMax();
            long volume = (long)(max.getX() - min.getX() + 1) *
                          (max.getY() - min.getY() + 1) *
                          (max.getZ() - min.getZ() + 1);
            builder.append(" | Selection: ").append(min).append(" to ").append(max)
                   .append(" (Volume: ").append(volume).append(")");
        }

        if (hPos1 != null || hPos2 != null) {
            builder.append(" | hPos1: ")
                   .append(hPos1 == null ? "unset" : hPos1)
                   .append(", hPos2: ")
                   .append(hPos2 == null ? "unset" : hPos2);
        }

        return builder.toString();
    }

    // Listener API
    public void addChangeListener(Consumer<SelectionService> listener) {
        if (listener == null) return;
        listeners.add(listener);
    }

    private void notifyListeners() {
        for (Consumer<SelectionService> c : listeners) {
            try {
                c.accept(this);
            } catch (Throwable ignored) {}
        }
    }

    // Helper to compare BlockPos3i safely (null-aware)
    private boolean posEquals(BlockPos3i a, BlockPos3i b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }
}
