package dev.buildpali.api.region;
import java.util.function.Predicate;


import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Composite region implementations for boolean operations on regions.
 *
 * <ul>
 *   <li>{@link UnionRegion} — positions in A <strong>or</strong> B</li>
 *   <li>{@link IntersectionRegion} — positions in A <strong>and</strong> B</li>
 *   <li>{@link DifferenceRegion} — positions in A but <strong>not</strong> B</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.6.0
 */
public final class CompositeRegions {

    private CompositeRegions() {}

    // =========================================================================
    // UNION
    // =========================================================================

    /**
     * Region that contains all positions present in <em>any</em> of its members.
     */
    public static class UnionRegion implements Region {

        private final List<Region> members;
        private final BlockPos3i min, max;

        /** Its members (read only; for describing it, as RegionCodec does). */
        public List<Region> members() {
            return java.util.Collections.unmodifiableList(members);
        }

        public UnionRegion(Region... regions) {
            this(Arrays.asList(regions));
        }

        public UnionRegion(List<Region> regions) {
            if (regions == null || regions.isEmpty())
                throw new IllegalArgumentException("UnionRegion requires at least one member");
            this.members = new ArrayList<>(regions);
            // Compute AABB as the union of all member AABBs
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (Region r : members) {
                BlockPos3i lo = r.getMinimumPoint(), hi = r.getMaximumPoint();
                if (lo.getX() < minX) minX = lo.getX();
                if (lo.getY() < minY) minY = lo.getY();
                if (lo.getZ() < minZ) minZ = lo.getZ();
                if (hi.getX() > maxX) maxX = hi.getX();
                if (hi.getY() > maxY) maxY = hi.getY();
                if (hi.getZ() > maxZ) maxZ = hi.getZ();
            }
            this.min = new BlockPos3i(minX, minY, minZ);
            this.max = new BlockPos3i(maxX, maxY, maxZ);
        }

        @Override public BlockPos3i getMinimumPoint() { return min; }
        @Override public BlockPos3i getMaximumPoint() { return max; }

        @Override
        public boolean contains(BlockPos3i pos) {
            for (Region r : members) if (r.contains(pos)) return true;
            return false;
        }

        @Override
        public Iterable<BlockPos3i> positions() {
            // Scan union AABB, filter by contains (avoids duplicates)
            return () -> new FilteringIterator(
                new CuboidRegion(min, max).positions().iterator(), this::contains);
        }

        @Override public String toString() { return "UnionRegion(" + members.size() + " members)"; }
    }

    // =========================================================================
    // INTERSECTION
    // =========================================================================

    /**
     * Region containing positions that appear in <em>all</em> members.
     */
    public static class IntersectionRegion implements Region {

        private final List<Region> members;
        private final BlockPos3i min, max;

        /** Its members (read only; for describing it, as RegionCodec does). */
        public List<Region> members() {
            return java.util.Collections.unmodifiableList(members);
        }

        public IntersectionRegion(Region... regions) {
            this(Arrays.asList(regions));
        }

        public IntersectionRegion(List<Region> regions) {
            if (regions == null || regions.size() < 2)
                throw new IllegalArgumentException("IntersectionRegion requires at least 2 members");
            this.members = new ArrayList<>(regions);
            // AABB: intersection of all member AABBs
            int minX = Integer.MIN_VALUE, minY = Integer.MIN_VALUE, minZ = Integer.MIN_VALUE;
            int maxX = Integer.MAX_VALUE, maxY = Integer.MAX_VALUE, maxZ = Integer.MAX_VALUE;
            for (Region r : members) {
                BlockPos3i lo = r.getMinimumPoint(), hi = r.getMaximumPoint();
                if (lo.getX() > minX) minX = lo.getX();
                if (lo.getY() > minY) minY = lo.getY();
                if (lo.getZ() > minZ) minZ = lo.getZ();
                if (hi.getX() < maxX) maxX = hi.getX();
                if (hi.getY() < maxY) maxY = hi.getY();
                if (hi.getZ() < maxZ) maxZ = hi.getZ();
            }
            // Clamp: if no overlap, produce degenerate region
            if (minX > maxX) maxX = minX;
            if (minY > maxY) maxY = minY;
            if (minZ > maxZ) maxZ = minZ;
            this.min = new BlockPos3i(minX, minY, minZ);
            this.max = new BlockPos3i(maxX, maxY, maxZ);
        }

        @Override public BlockPos3i getMinimumPoint() { return min; }
        @Override public BlockPos3i getMaximumPoint() { return max; }

        @Override
        public boolean contains(BlockPos3i pos) {
            for (Region r : members) if (!r.contains(pos)) return false;
            return true;
        }

        @Override
        public Iterable<BlockPos3i> positions() {
            return () -> new FilteringIterator(
                new CuboidRegion(min, max).positions().iterator(), this::contains);
        }

        @Override public String toString() { return "IntersectionRegion(" + members.size() + " members)"; }
    }

    // =========================================================================
    // DIFFERENCE
    // =========================================================================

    /**
     * Region containing positions in {@code base} that are <em>not</em> in
     * {@code subtract}.
     */
    public static class DifferenceRegion implements Region {

        private final Region base;
        private final Region subtract;

        public Region base() {
            return base;
        }

        public Region subtracted() {
            return subtract;
        }

        public DifferenceRegion(Region base, Region subtract) {
            this.base     = base;
            this.subtract = subtract;
        }

        @Override public BlockPos3i getMinimumPoint() { return base.getMinimumPoint(); }
        @Override public BlockPos3i getMaximumPoint() { return base.getMaximumPoint(); }

        @Override
        public boolean contains(BlockPos3i pos) {
            return base.contains(pos) && !subtract.contains(pos);
        }

        @Override
        public Iterable<BlockPos3i> positions() {
            return () -> new FilteringIterator(base.positions().iterator(), this::contains);
        }

        @Override public String toString() { return "DifferenceRegion(base=" + base + ")"; }
    }

    // =========================================================================
    // Lazy filtering iterator
    // =========================================================================

    private static class FilteringIterator implements Iterator<BlockPos3i> {
        private final Iterator<BlockPos3i> source;
        private final Predicate<BlockPos3i> test;
        private BlockPos3i next;

        FilteringIterator(Iterator<BlockPos3i> source,
                          Predicate<BlockPos3i> test) {
            this.source = source;
            this.test   = test;
            advance();
        }

        private void advance() {
            next = null;
            while (source.hasNext()) {
                BlockPos3i p = source.next();
                if (test.test(p)) { next = p; break; }
            }
        }

        @Override public boolean hasNext() { return next != null; }
        @Override public BlockPos3i next() {
            if (next == null) throw new NoSuchElementException();
            BlockPos3i r = next; advance(); return r;
        }
    }
}

