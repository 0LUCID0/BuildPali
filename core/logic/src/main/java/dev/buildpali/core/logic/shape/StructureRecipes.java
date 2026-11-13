package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Small ready-made structures ("recipes"): the blocks of a pillar, an arch, a spiral staircase or
 * a fortress wall, as positions with a role. Blocks take the chosen material; stairs its stairs
 * variant facing the way up (the platform picks the block and falls back to the material). All
 * start at {@code base}: the lowest block, at the centre (pillar, spiral), the middle of the span
 * (arch) or the first block (wall). {@code facing} is north / south / east / west.
 */
public final class StructureRecipes {

    public enum Role { BLOCK, STAIR }

    /** One block of a recipe; {@code facing} is set for stairs (the way up). */
    public static final class Part {
        public final BlockPos3i pos;
        public final Role role;
        public final String facing;

        Part(BlockPos3i pos, Role role, String facing) {
            this.pos = pos;
            this.role = role;
            this.facing = facing;
        }

        @Override
        public String toString() {
            return pos + " " + role + (facing == null ? "" : " " + facing);
        }
    }

    private StructureRecipes() {}

    /** A 3x3 base and capital with a one-block shaft between them; {@code height} 3 or more. */
    public static List<Part> pillar(BlockPos3i base, int height) {
        int h = Math.max(3, height);
        Parts out = new Parts();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                out.block(base, dx, 0, dz);
                out.block(base, dx, h - 1, dz);
            }
        }
        for (int y = 1; y < h - 1; y++) out.block(base, 0, y, 0);
        return out.list();
    }

    /**
     * A round arch across the view: two legs as tall as its radius and a half ring on them, one
     * block deep. {@code span} (3 or more) is the width from leg to leg; it goes across
     * {@code facing} (a north-facing arch spans east to west).
     */
    public static List<Part> arch(BlockPos3i base, int span, String facing) {
        int r = Math.max(1, Math.max(3, span) / 2);
        int[] across = across(facing);
        Parts out = new Parts();
        for (int y = 0; y < r; y++) {
            out.block(base, -r * across[0], y, -r * across[1]);
            out.block(base, r * across[0], y, r * across[1]);
        }
        for (int u = -r; u <= r; u++) {
            for (int v = 0; v <= r; v++) {
                double d = Math.sqrt(u * u + v * v);
                if (d > r - 0.5 && d <= r + 0.5) out.block(base, u * across[0], r + v, u * across[1]);
            }
        }
        return out.list();
    }

    /**
     * A spiral staircase: a centre column {@code height} tall and, on each level, a wedge of stairs
     * out to {@code radius}, turning anticlockwise (seen from above) by an eighth each level, each
     * stair facing the way round and up.
     */
    public static List<Part> spiral(BlockPos3i base, int radius, int height) {
        int r = Math.max(2, radius), h = Math.max(2, height);
        int perTurn = 8;
        double step = 2 * Math.PI / perTurn;
        Parts out = new Parts();
        for (int y = 0; y < h; y++) out.block(base, 0, y, 0);
        for (int y = 0; y < h; y++) {
            int slot = y % perTurn;
            double from = slot * step;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist > r + 0.5) continue;
                    // angle in the x-z plane, anticlockwise seen from above (-z is north, up the screen)
                    double a = Math.atan2(-dz, dx);
                    if (a < 0) a += 2 * Math.PI;
                    if (a < from || a >= from + step) continue;
                    // the way round: a quarter turn on from the wedge's middle
                    double way = from + step / 2 + Math.PI / 2;
                    out.stair(base, dx, y, dz, cardinal(Math.cos(way), -Math.sin(way)));
                }
            }
        }
        return out.list();
    }

    /**
     * A fortress wall {@code length} long toward {@code facing}: four blocks high, one thick, with
     * merlons on every other block along its top.
     */
    public static List<Part> wall(BlockPos3i base, int length, String facing) {
        int n = Math.max(2, length);
        int[] along = along(facing);
        Parts out = new Parts();
        for (int i = 0; i < n; i++) {
            for (int y = 0; y < 4; y++) out.block(base, i * along[0], y, i * along[1]);
            if (i % 2 == 0) out.block(base, i * along[0], 4, i * along[1]);
        }
        return out.list();
    }

    /** The unit step toward {@code facing}. */
    static int[] along(String facing) {
        String f = facing == null ? "north" : facing.toLowerCase(Locale.ROOT);
        if (f.equals("south")) return new int[]{0, 1};
        if (f.equals("east")) return new int[]{1, 0};
        if (f.equals("west")) return new int[]{-1, 0};
        return new int[]{0, -1};
    }

    /** The unit step across {@code facing} (to its right). */
    static int[] across(String facing) {
        int[] a = along(facing);
        return new int[]{-a[1], a[0]};
    }

    /** The nearest horizontal direction to (x, z). */
    static String cardinal(double x, double z) {
        if (Math.abs(x) >= Math.abs(z)) return x >= 0 ? "east" : "west";
        return z >= 0 ? "south" : "north";
    }

    /** Parts keyed by place, the first role written at a place kept. */
    private static final class Parts {
        private final Map<BlockPos3i, Part> byPos = new LinkedHashMap<BlockPos3i, Part>();

        void block(BlockPos3i base, int dx, int dy, int dz) {
            BlockPos3i p = BlockPos3i.of(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
            if (!byPos.containsKey(p)) byPos.put(p, new Part(p, Role.BLOCK, null));
        }

        void stair(BlockPos3i base, int dx, int dy, int dz, String facing) {
            BlockPos3i p = BlockPos3i.of(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
            if (!byPos.containsKey(p)) byPos.put(p, new Part(p, Role.STAIR, facing));
        }

        List<Part> list() {
            return new ArrayList<Part>(byPos.values());
        }
    }
}
