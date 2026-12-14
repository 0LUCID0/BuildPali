package dev.buildpali.api.region;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * How two selections combine (union, subtract, intersect): the one rule the server's selection and the editor's previews
 * both use, so a preview is the selection made. Two sets of blocks merge into one set; anything with a shape or a box
 * combines as a composite (a sphere stays a sphere in it); a set of blocks added to (or taken from) a composite folds
 * into the set already in it, so a freehand stroke of many dabs stays one set, not a chain of unions.
 */
public final class RegionSetOps {

    private RegionSetOps() {}

    /** {@code base} with {@code other} by {@code mode} ("union", "subtract", "intersect"); null for none left or another mode. */
    public static Region merge(Region base, Region other, String mode) {
        if (base == null || other == null || mode == null) return null;
        if (base instanceof BlockSetRegion && other instanceof BlockSetRegion) {
            Set<BlockPos3i> out = new HashSet<BlockPos3i>();
            for (BlockPos3i p : base.positions()) out.add(p);
            Set<BlockPos3i> o = new HashSet<BlockPos3i>();
            for (BlockPos3i p : other.positions()) o.add(p);
            if ("union".equals(mode)) out.addAll(o);
            else if ("subtract".equals(mode)) out.removeAll(o);
            else if ("intersect".equals(mode)) out.retainAll(o);
            else return null;
            return out.isEmpty() ? null : new BlockSetRegion(out);
        }
        if (other instanceof BlockSetRegion && "union".equals(mode) && base instanceof CompositeRegions.UnionRegion) {
            List<Region> members = new ArrayList<Region>(((CompositeRegions.UnionRegion) base).members());
            for (int i = 0; i < members.size(); i++) {
                if (members.get(i) instanceof BlockSetRegion) {
                    members.set(i, merge(members.get(i), other, "union"));
                    return new CompositeRegions.UnionRegion(members);
                }
            }
        }
        if (other instanceof BlockSetRegion && "subtract".equals(mode) && base instanceof CompositeRegions.DifferenceRegion
                && ((CompositeRegions.DifferenceRegion) base).subtracted() instanceof BlockSetRegion) {
            CompositeRegions.DifferenceRegion d = (CompositeRegions.DifferenceRegion) base;
            return new CompositeRegions.DifferenceRegion(d.base(), merge(d.subtracted(), other, "union"));
        }
        if ("union".equals(mode)) return new CompositeRegions.UnionRegion(base, other);
        if ("subtract".equals(mode)) return new CompositeRegions.DifferenceRegion(base, other);
        if ("intersect".equals(mode)) return new CompositeRegions.IntersectionRegion(base, other);
        return null;
    }

    /** Whether {@code r} has nothing in it by its bounds (an intersection of two that do not meet). */
    public static boolean emptyBounds(Region r) {
        if (r == null) return true;
        BlockPos3i lo = r.getMinimumPoint(), hi = r.getMaximumPoint();
        if (hi.getX() < lo.getX() || hi.getY() < lo.getY() || hi.getZ() < lo.getZ()) return true;
        // an intersection whose members' boxes do not meet keeps a one-block box (CompositeRegions clamps it), empty
        if (r instanceof CompositeRegions.IntersectionRegion) {
            int x0 = Integer.MIN_VALUE, y0 = Integer.MIN_VALUE, z0 = Integer.MIN_VALUE;
            int x1 = Integer.MAX_VALUE, y1 = Integer.MAX_VALUE, z1 = Integer.MAX_VALUE;
            for (Region m : ((CompositeRegions.IntersectionRegion) r).members()) {
                BlockPos3i a = m.getMinimumPoint(), b = m.getMaximumPoint();
                x0 = Math.max(x0, a.getX()); y0 = Math.max(y0, a.getY()); z0 = Math.max(z0, a.getZ());
                x1 = Math.min(x1, b.getX()); y1 = Math.min(y1, b.getY()); z1 = Math.min(z1, b.getZ());
            }
            return x1 < x0 || y1 < y0 || z1 < z0;
        }
        return false;
    }
}
