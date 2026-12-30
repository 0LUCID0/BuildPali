package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.spi.SelectionAccess;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.function.Consumer;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.region.CylinderRegion;
import dev.buildpali.api.region.SphereRegion;

/**
 * 플레이어 선택 영역 관리
 */
public class SelectionService implements SelectionAccess {

    private BlockPos3i pos1;
    private BlockPos3i pos2;
    private BlockPos3i hPos1;
    private BlockPos3i hPos2;
    /** The dimension its corners were last set in; null when not known. */
    private String world;
    /** Global mask expression applied across operations for this player. */
    private String globalMaskExpression = null;
    /** Named/extra stored regions for multi-region editing. */
    private final List<StoredRegion> storedRegions = new ArrayList<>();
    /** Polygon XZ lasso points. */
    private final List<int[]> lassoPoints = new ArrayList<>(); // each int[] = {x, z}
    private int lassoMinY = Integer.MIN_VALUE, lassoMaxY = Integer.MAX_VALUE;
    /** Full 3D lasso points for convex-hull selection. */
    private final List<int[]> lasso3dPoints = new ArrayList<>(); // each int[] = {x, y, z}
    /**
     * Optional non-cuboid active region (e.g. SphereRegion, CylinderRegion).
     * When set, operations that respect region shapes use this for containment checks
     * instead of the plain pos1/pos2 bounding box.
     * Cleared automatically when pos1 or pos2 is changed manually.
     */
    private Region activeRegion = null;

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
        // a corner set by hand makes the selection a box again, even on the corner it already had: a sphere picked
        // first and then boxed by its own corners kept editing as the sphere
        if (posEquals(this.pos1, pos) && this.activeRegion == null) return;
        this.pos1 = pos;
        this.activeRegion = null;
        notifyListeners();
    }

    /**
     * 두 번째 위치 설정
     */
    public void setPos2(BlockPos3i pos) {
        // a corner set by hand makes the selection a box again, even on the corner it already had: a sphere picked
        // first and then boxed by its own corners kept editing as the sphere
        if (posEquals(this.pos2, pos) && this.activeRegion == null) return;
        this.pos2 = pos;
        this.activeRegion = null;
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

    /** Whether this is a finished selection of {@code dimension}, or one whose dimension is not known. */
    public boolean isCompleteIn(String dimension) {
        return isComplete() && (world == null || world.equals(dimension));
    }

    public String getWorld() {
        return world;
    }

    public void setWorld(String dimension) {
        this.world = dimension;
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
    // ── Polygon (Lasso) selection ──
    public void addLassoPoint(int x, int z) { lassoPoints.add(new int[]{x, z}); }
    public void setLassoYRange(int minY, int maxY) { lassoMinY = minY; lassoMaxY = maxY; }
    public List<int[]> getLassoPoints() { return Collections.unmodifiableList(lassoPoints); }
    public void clearLasso() { lassoPoints.clear(); lassoMinY = Integer.MIN_VALUE; lassoMaxY = Integer.MAX_VALUE; }
    public boolean hasLasso() { return lassoPoints.size() >= 3; }
    // ── 3D Convex-Hull Lasso ──────────────────────────────
    public void addLasso3dPoint(int x, int y, int z) { lasso3dPoints.add(new int[]{x, y, z}); }
    public List<int[]> getLasso3dPoints() { return Collections.unmodifiableList(lasso3dPoints); }
    public void clearLasso3d() { lasso3dPoints.clear(); }
    public boolean hasLasso3d() { return lasso3dPoints.size() >= 4; }

    /**
     * Tests if a point is inside the convex hull of the stored 3D lasso points.
     * Uses the "dual projection" method: checks XZ polygon + XY polygon intersection.
     * A point must be inside BOTH projections to be considered inside the hull.
     */
    public boolean isInLasso3d(BlockPos3i pos) {
        if (!hasLasso3d()) return false;
        return isInXZProjection3d(pos.getX(), pos.getZ()) &&
               isInXYProjection3d(pos.getX(), pos.getY()) &&
               isInYZProjection3d(pos.getY(), pos.getZ());
    }

    private boolean isInXZProjection3d(int px, int pz) {
        return isInConvexHull2d(lasso3dPoints, 0, 2, px, pz);
    }

    private boolean isInXYProjection3d(int px, int py) {
        return isInConvexHull2d(lasso3dPoints, 0, 1, px, py);
    }

    private boolean isInYZProjection3d(int py, int pz) {
        return isInConvexHull2d(lasso3dPoints, 1, 2, py, pz);
    }

    /**
     * Point-in-polygon test on a 2D projection of the 3D point cloud.
     * Computes the convex hull of the projection and tests containment.
     * axisA/axisB: indices 0=X, 1=Y, 2=Z.
     */
    private static boolean isInConvexHull2d(List<int[]> points, int axisA, int axisB, int pa, int pb) {
        if (points.size() < 3) return false;
        // Extract 2D projected coordinates
        int n = points.size();
        int[] as = new int[n], bs = new int[n];
        for (int i = 0; i < n; i++) { as[i] = points.get(i)[axisA]; bs[i] = points.get(i)[axisB]; }
        // Compute convex hull (Graham scan on 2D points)
        int[] hull = convexHull2d(as, bs, n);
        if (hull == null || hull.length < 3) return false;
        // Ray casting test
        boolean inside = false;
        for (int i = 0, j = hull.length - 1; i < hull.length; j = i++) {
            int xi = as[hull[i]], yi = bs[hull[i]];
            int xj = as[hull[j]], yj = bs[hull[j]];
            if (((yi > pb) != (yj > pb)) &&
                (pa < (long)(xj - xi) * (pb - yi) / (yj - yi) + xi)) {
                inside = !inside;
            }
        }
        return inside;
    }

    /** Jarvis march (gift wrapping) convex hull. Returns indices into the input arrays. */
    private static int[] convexHull2d(int[] xs, int[] ys, int n) {
        if (n < 3) return null;
        List<Integer> hull = new ArrayList<>();
        // Find leftmost point
        int l = 0;
        for (int i = 1; i < n; i++) if (xs[i] < xs[l]) l = i;
        int p = l;
        do {
            hull.add(p);
            int q = (p + 1) % n;
            for (int i = 0; i < n; i++) {
                long cross = (long)(xs[q]-xs[p])*(ys[i]-ys[p]) - (long)(ys[q]-ys[p])*(xs[i]-xs[p]);
                if (cross < 0) q = i;
            }
            p = q;
        } while (p != l && hull.size() <= n);
        int[] result = new int[hull.size()];
        for (int i = 0; i < result.length; i++) result[i] = hull.get(i);
        return result;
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

    // ========== Active Region (Sphere / Cylinder / etc.) ==========

    /**
     * Sets the active non-cuboid region for shape-aware operations.
     * This is set automatically by {@code /bp selection sphere} and {@code /bp selection cyl}.
     *
     * @param region the region, or {@code null} to reset to plain cuboid
     */
    public void setActiveRegion(Region region) {
        this.activeRegion = region;
        notifyListeners();   // clients show the shape, not just its box
    }

    /**
     * Returns the current active region, or {@code null} if using the default cuboid selection.
     *
     * <p>Consumers should fall back to pos1/pos2 when this is {@code null}.</p>
     */
    public Region getActiveRegion() {
        return activeRegion;
    }

    /**
     * Checks whether a position is inside the active selection.
     * Uses {@link #getActiveRegion()} when present; otherwise tests the plain cuboid.
     *
     * @param pos the block position to test
     * @return {@code true} if inside the selection
     */
    public boolean containsPos(BlockPos3i pos) {
        if (activeRegion != null) {
            return activeRegion.contains(pos);
        }
        // Default cuboid test
        if (pos1 == null || pos2 == null) return false;
        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());
        return pos.getX() >= minX && pos.getX() <= maxX
            && pos.getY() >= minY && pos.getY() <= maxY
            && pos.getZ() >= minZ && pos.getZ() <= maxZ;
    }
}


