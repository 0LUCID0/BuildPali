package dev.buildpali.api.region;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * A selection's shape as one line of text, and back: what the server sends the editor so it can draw the shape at any
 * size (as blocks, worked out on its side) where a list of the shape's blocks had to stop at 16384.
 *
 * <p>Prefix notation, space separated:</p>
 * <pre>
 *   box x1 y1 z1 x2 y2 z2            sphere cx cy cz r          cyl bx by bz r h
 *   ellipsoid cx cy cz rx ry rz      union n A1 .. An           intersect n A1 .. An
 *   diff A B                         fit x1 y1 z1 x2 y2 z2 A    (A fitted into that box)
 * </pre>
 * A shape it cannot write (a set of single blocks: a lasso, a magic select) is null.
 */
public final class RegionCodec {

    /** Past this many nodes a shape is not written (a long chain of set operations: its blocks go instead). */
    private static final int MAX_NODES = 64;

    private RegionCodec() {}

    public static String encode(Region region) {
        StringBuilder sb = new StringBuilder();
        int[] nodes = { 0 };
        return write(region, sb, nodes) ? sb.toString().trim() : null;
    }

    private static boolean write(Region r, StringBuilder sb, int[] nodes) {
        if (r == null || ++nodes[0] > MAX_NODES) return false;
        if (r instanceof SphereRegion) {
            SphereRegion s = (SphereRegion) r;
            ints(sb.append("sphere"), s.getCenter(), s.getRadius());
        } else if (r instanceof CylinderRegion) {
            CylinderRegion c = (CylinderRegion) r;
            ints(sb.append("cyl"), c.getBottomCenter(), c.getRadius(), c.getHeight());
        } else if (r instanceof EllipsoidRegion) {
            EllipsoidRegion e = (EllipsoidRegion) r;
            ints(sb.append("ellipsoid"), e.getCenter(), e.getRx(), e.getRy(), e.getRz());
        } else if (r instanceof CuboidRegion) {
            sb.append("box");
            ints(sb, r.getMinimumPoint());
            ints(sb, r.getMaximumPoint());
        } else if (r instanceof CompositeRegions.UnionRegion || r instanceof CompositeRegions.IntersectionRegion) {
            List<Region> members = r instanceof CompositeRegions.UnionRegion
                ? ((CompositeRegions.UnionRegion) r).members() : ((CompositeRegions.IntersectionRegion) r).members();
            sb.append(r instanceof CompositeRegions.UnionRegion ? "union " : "intersect ").append(members.size());
            for (Region m : members) {
                sb.append(' ');
                if (!write(m, sb, nodes)) return false;
            }
        } else if (r instanceof CompositeRegions.DifferenceRegion) {
            CompositeRegions.DifferenceRegion d = (CompositeRegions.DifferenceRegion) r;
            sb.append("diff ");
            if (!write(d.base(), sb, nodes)) return false;
            sb.append(' ');
            if (!write(d.subtracted(), sb, nodes)) return false;
        } else if (r instanceof FittedRegion) {
            sb.append("fit");
            ints(sb, r.getMinimumPoint());
            ints(sb, r.getMaximumPoint());
            sb.append(' ');
            if (!write(((FittedRegion) r).shape(), sb, nodes)) return false;
        } else {
            return false;
        }
        return true;
    }

    private static void ints(StringBuilder sb, BlockPos3i p, int... more) {
        sb.append(' ').append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ());
        for (int v : more) sb.append(' ').append(v);
    }

    /** The shape {@link #encode} wrote; null when the text is not one. */
    public static Region decode(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        String[] t = text.trim().split("\\s+");
        int[] at = { 0 };
        try {
            Region r = read(t, at);
            return at[0] == t.length ? r : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int num(String[] t, int[] at) {
        return Integer.parseInt(t[at[0]++]);
    }

    private static BlockPos3i pos(String[] t, int[] at) {
        return BlockPos3i.of(num(t, at), num(t, at), num(t, at));
    }

    private static Region read(String[] t, int[] at) {
        String kind = t[at[0]++];
        if ("sphere".equals(kind)) return new SphereRegion(pos(t, at), num(t, at));
        if ("cyl".equals(kind)) {
            BlockPos3i b = pos(t, at);
            int r = num(t, at);
            return new CylinderRegion(b, r, num(t, at));
        }
        if ("ellipsoid".equals(kind)) {
            BlockPos3i c = pos(t, at);
            int rx = num(t, at), ry = num(t, at);
            return new EllipsoidRegion(c, rx, ry, num(t, at));
        }
        if ("box".equals(kind)) return new CuboidRegion(pos(t, at), pos(t, at));
        if ("union".equals(kind) || "intersect".equals(kind)) {
            int n = num(t, at);
            List<Region> m = new ArrayList<Region>();
            for (int i = 0; i < n; i++) m.add(read(t, at));
            return "union".equals(kind) ? new CompositeRegions.UnionRegion(m) : new CompositeRegions.IntersectionRegion(m);
        }
        if ("diff".equals(kind)) {
            Region a = read(t, at);
            return new CompositeRegions.DifferenceRegion(a, read(t, at));
        }
        if ("fit".equals(kind)) {
            BlockPos3i lo = pos(t, at), hi = pos(t, at);
            return FittedRegion.fit(read(t, at), lo, hi);
        }
        throw new IllegalArgumentException(kind);
    }
}
