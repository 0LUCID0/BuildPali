package dev.buildpali.core.logic.shape.maze;

import java.util.Set;

/** Draws the carved grid into columns. */
final class PolarDrawing {
    final PolarMaze.Grid g;
    final Set<Long> open;
    final PolarLayout at;
    final int room, wall, cell;
    final double core;
    final java.util.Map<Integer, Double> entrances;   // outer-ring cell -> the arc angle its door opens at (NaN: middle)
    final boolean inner;            // the centre room opens through the flat side or corner

    final int door;                 // doorway width
    PolarCut cut;                        // cells left out (null: none)

    PolarDrawing(PolarMaze.Grid g, Set<Long> open, PolarLayout at, int room, int wall, java.util.Map<Integer, Double> entrances, boolean inner) {
        this(g, open, at, room, wall, entrances, inner, MazeStyle.DEFAULT.curvedDoorFor(room));
    }

    PolarDrawing(PolarMaze.Grid g, Set<Long> open, PolarLayout at, int room, int wall, java.util.Map<Integer, Double> entrances, boolean inner,
            int door) {
        this.door = door;
        this.g = g;
        this.open = open;
        this.at = at;
        this.room = room;
        this.wall = wall;
        this.cell = room + wall;
        this.core = PolarMaze.core(at.shape(), cell, wall);
        this.entrances = entrances;
        this.inner = inner;
    }

    /** The angle of a point measured from the sweep's start, in [0, 2π). */
    double angle(double px, double pz) {
        double a = Math.atan2(pz - at.oz(), px - at.ox()) - at.start();
        a %= 2 * Math.PI;
        return a < 0 ? a + 2 * Math.PI : a;
    }

    /** Distance from a point at radius {@code d} and angle {@code a} past a ray to that ray (behind it: d). */
    static double offRay(double d, double a) {
        return a >= Math.PI / 2 ? d : d * Math.sin(a);
    }

    PolarColumn at(double px, double pz) {
        double d = Math.hypot(px - at.ox(), pz - at.oz());
        double a = angle(px, pz);
        int rings = g.rings();
        double outer = inner(rings);
        if (d >= outer + wall) return PolarColumn.OUTSIDE;
        if (!g.wrap && a > g.sweep) return PolarColumn.OUTSIDE;
        if (cut != null) {
            // a cell left out: nothing, but a wall where it borders the maze (so no room opens onto it)
            int idx = cut.index((int) Math.floor(px), (int) Math.floor(pz));
            int c = idx >= 0 ? cut.owner[idx] : cellAt(px, pz);
            if (c >= 0 && !cut.keep[c]) return idx >= 0 && cut.edge[idx] ? PolarColumn.WALL : PolarColumn.OUTSIDE;
        }

        // the way out of the centre room: along the middle of the arc, through the flat side or the corner
        if (innerDoor(d, a)) return PolarColumn.OPEN;

        // the straight sides of a half or quarter
        if (!g.wrap && (offRay(d, a) < wall || offRay(d, g.sweep - a) < wall)) return PolarColumn.WALL;

        if (d >= outer) {
            int n = g.count(rings - 1);
            double span = g.sweep / n;
            int j = Math.min(n - 1, (int) (a / span));
            Double asked = entrances.get(g.id(rings - 1, j));
            if (asked == null) return PolarColumn.WALL;
            return d * Math.abs(a - doorAngle(rings - 1, j, d, asked)) <= door / 2.0 ? PolarColumn.OPEN : PolarColumn.WALL;
        }

        int ring = d < core ? 0 : Math.min(rings - 1, 1 + (int) ((d - core) / cell));
        int n = g.count(ring);
        double span = g.sweep / n;
        int j = Math.min(n - 1, (int) (a / span));
        int id = g.id(ring, j);
        double t = d - inner(ring);

        // the band on the inner edge, with a doorway into the cell inside when that passage is open
        if (ring > 0 && t < wall) {
            boolean doorway = open.contains(PolarMaze.key(id, g.parent(id)))
                && d * Math.abs(a - roomMid(ring, j, d)) <= door / 2.0;
            if (!doorway) return PolarColumn.WALL;
        }

        // the wall on the counter-clockwise side, open along the room when that passage is open
        if (n > 1 && (j > 0 || (g.wrap && n > 2))) {
            double past = a - j * span;
            if (offRay(d, past) < wall) {
                int side = g.id(ring, j > 0 ? j - 1 : n - 1);
                boolean doorway = open.contains(PolarMaze.key(id, side)) && sideDoor(t);
                if (!doorway) return PolarColumn.WALL;
            }
        } else if (n == 2 && j == 0 && g.wrap) {
            // two cells in a full ring share both sides: the wall at angle 0 too
            if (offRay(d, a) < wall && !(open.contains(PolarMaze.key(id, g.id(ring, 1))) && sideDoor(t))) return PolarColumn.WALL;
        }
        return PolarColumn.OPEN;
    }

    /** The cell a point's column belongs to (its room or the walls it owns), -1 outside the maze. */
    int cellAt(double px, double pz) {
        double d = Math.hypot(px - at.ox(), pz - at.oz());
        double a = angle(px, pz);
        int rings = g.rings();
        double outer = inner(rings);
        if (d >= outer + wall || (!g.wrap && a > g.sweep)) return -1;
        int ring = d >= outer ? rings - 1 : d < core ? 0 : Math.min(rings - 1, 1 + (int) ((d - core) / cell));
        int n = g.count(ring);
        return g.id(ring, Math.min(n - 1, (int) (a / (g.sweep / n))));
    }

    /**
     * The angle through the middle of cell {@code j}'s room at radius {@code d}: past the wall on its counter-clockwise
     * side (every cell has one but a lone cell in a full ring) and, for the last cell of a half or quarter, short of
     * the straight side, so doorways are not pinched by either.
     */
    double roomMid(int ring, int j, double d) {
        double span = g.sweep / g.count(ring);
        int n = g.count(ring);
        double low = n > 1 || !g.wrap ? wall / d : 0;
        double high = !g.wrap && j == n - 1 ? wall / d : 0;   // the straight side of a half or quarter
        return j * span + (span + low - high) / 2;
    }

    /**
     * Where cell {@code j}'s outer doorway is centred at radius {@code d}: at {@code asked} (an arc angle; NaN for
     * the room's middle), slid just inside the room's open stretch - past its counter-clockwise wall and, for the
     * last cell of a half or quarter, short of the straight side - so a place on a wall still gives a walkable door.
     */
    double doorAngle(int ring, int j, double d, double asked) {
        if (Double.isNaN(asked)) return roomMid(ring, j, d);
        int n = g.count(ring);
        double span = g.sweep / n;
        double half = door / 2.0 / d;
        double lo = j * span + (n > 1 || !g.wrap ? wall / d : 0) + half;
        double hi = (j + 1) * span - (!g.wrap && j == n - 1 ? wall / d : 0) - half;
        if (lo > hi) return roomMid(ring, j, d);
        // a full ring's cell 0 starts at angle 0: an angle just under a full turn belongs to it from below
        double a = asked;
        if (g.wrap && j == 0 && a > Math.PI) a -= 2 * Math.PI;
        return Math.max(lo, Math.min(hi, a));
    }

    /** Whether a point {@code t} out from a ring's inner edge is in the doorway through a side wall (centred in the room). */
    boolean sideDoor(double t) {
        double from = wall + (room - door) / 2.0;
        return t >= from && t < from + door;
    }

    /** Whether a point is on the centre room's way out (a half or quarter with {@code in}). */
    boolean innerDoor(double d, double a) {
        return inner && (cut == null || cut.keep[0]) && !g.wrap && d < core && d * Math.abs(Math.sin(a - g.sweep / 2)) <= door / 2.0;
    }

    /** Where ring {@code i} starts, out from the centre. */
    double inner(int i) {
        return i == 0 ? 0 : core + (i - 1) * (double) cell;
    }

    /** A point well inside cell {@code id}'s room: mid-angle, mid-depth of the part past its inner wall. */
    double[] middle(int id) {
        int r = g.ring(id);
        double span = g.sweep / g.count(r);
        double d = r == 0 ? 0 : inner(r) + wall + room / 2.0;
        double a = at.start() + (r == 0 ? (g.index(id) + 0.5) * span : roomMid(r, g.index(id), d));
        if (r == 0 && !g.wrap) {
            // between the straight walls: past them (at the middle angle) and short of the first ring
            double clear = wall / Math.sin(g.sweep / 2);
            d = (clear + core) / 2;
        }
        return new double[]{at.ox() + d * Math.cos(a), at.oz() + d * Math.sin(a)};
    }
}
