package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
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
    /** Named/extra stored regions for multi-region editing. */
    private final List<StoredRegion> storedRegions = new ArrayList<>();
    /** Polygon XZ lasso points. */
    private final List<int[]> lassoPoints = new ArrayList<>(); // each int[] = {x, z}
    private int lassoMinY = Integer.MIN_VALUE, lassoMaxY = Integer.MAX_VALUE;

    /** Lightweight region record. */
    public static final class StoredRegion {
        public final String name;
        public final BlockPos3i p1, p2;
        public StoredRegion(String name, BlockPos3i p1, BlockPos3i p2) {
            this.name = name; this.p1 = p1; this.p2 = p2;
        }
        @Override public String toString() {
            return name + ": " + p1 + " → " + p2;
        }
    }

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

    // ── Multi-region storage ──
    /** Store current main selection under the given name. */
    public boolean storeRegion(String name) {
        if (pos1 == null || pos2 == null) return false;
        storedRegions.removeIf(r -> r.name.equals(name)); // replace if same name
        storedRegions.add(new StoredRegion(name, pos1, pos2));
        return true;
    }
    /** Remove stored region by name or 1-based index string. */
    public boolean removeRegion(String nameOrIndex) {
        try {
            int idx = Integer.parseInt(nameOrIndex) - 1;
            if (idx >= 0 && idx < storedRegions.size()) { storedRegions.remove(idx); return true; }
        } catch (NumberFormatException ignored) {}
        return storedRegions.removeIf(r -> r.name.equals(nameOrIndex));
    }
    public List<StoredRegion> getStoredRegions() { return Collections.unmodifiableList(storedRegions); }
    public void clearStoredRegions() { storedRegions.clear(); }
    /** Returns true if the given point is inside the main selection OR any stored region. */
    public boolean isInAnyRegion(BlockPos3i pos) {
        if (isInMain(pos)) return true;
        for (StoredRegion r : storedRegions) {
            if (isInRegion(pos, r.p1, r.p2)) return true;
        }
        return false;
    }
    private boolean isInMain(BlockPos3i pos) {
        if (pos1 == null || pos2 == null) return false;
        return isInRegion(pos, pos1, pos2);
    }
    private static boolean isInRegion(BlockPos3i pos, BlockPos3i a, BlockPos3i b) {
        int minX = Math.min(a.getX(), b.getX()), maxX = Math.max(a.getX(), b.getX());
        int minY = Math.min(a.getY(), b.getY()), maxY = Math.max(a.getY(), b.getY());
        int minZ = Math.min(a.getZ(), b.getZ()), maxZ = Math.max(a.getZ(), b.getZ());
        return pos.getX() >= minX && pos.getX() <= maxX
            && pos.getY() >= minY && pos.getY() <= maxY
            && pos.getZ() >= minZ && pos.getZ() <= maxZ;
    }

    // ── Polygon (Lasso) selection ──
    public void addLassoPoint(int x, int z) { lassoPoints.add(new int[]{x, z}); }
    public void setLassoYRange(int minY, int maxY) { lassoMinY = minY; lassoMaxY = maxY; }
    public List<int[]> getLassoPoints() { return Collections.unmodifiableList(lassoPoints); }
    public void clearLasso() { lassoPoints.clear(); lassoMinY = Integer.MIN_VALUE; lassoMaxY = Integer.MAX_VALUE; }
    public boolean hasLasso() { return lassoPoints.size() >= 3; }
    /** Point-in-polygon test (ray casting, XZ plane). */
    public boolean isInLasso(BlockPos3i pos) {
        if (!hasLasso()) return false;
        if (pos.getY() < lassoMinY || pos.getY() > lassoMaxY) return false;
        return isXZInsidePolygon(pos.getX(), pos.getZ());
    }
    private boolean isXZInsidePolygon(int px, int pz) {
        boolean inside = false;
        int n = lassoPoints.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            int xi = lassoPoints.get(i)[0], zi = lassoPoints.get(i)[1];
            int xj = lassoPoints.get(j)[0], zj = lassoPoints.get(j)[1];
            if (((zi > pz) != (zj > pz)) &&
                (px < (xj - xi) * (pz - zi) / (double)(zj - zi) + xi)) {
                inside = !inside;
            }
        }
        return inside;
    }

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
