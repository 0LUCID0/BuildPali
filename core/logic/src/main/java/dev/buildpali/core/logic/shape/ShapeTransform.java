package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns and stretches a shape's blocks around its anchor ({@code dir=}, {@code scale=}), so every shape gets both
 * from one place instead of each generator taking its own axis and size arguments.
 */
public final class ShapeTransform {

    /** The six directions a shape's "up" can point to. */
    public static final List<String> DIRECTIONS = java.util.Arrays.asList("up", "down", "north", "south", "east", "west");

    /** Smallest and largest stretch per axis. */
    public static final double MIN_SCALE = 0.1, MAX_SCALE = 8.0;

    /** Most cells the stretched shape's bounding box may hold. */
    public static final long MAX_CELLS = 64L * 1024 * 1024;

    /** No turn, no stretch. */
    public static final ShapeTransform NONE = new ShapeTransform("up", 1, 1, 1);

    private static final Pattern OPTION = Pattern.compile("\\s+(dir|scale)=(\\S+)$");

    public final String dir;
    public final double sx, sy, sz;

    public ShapeTransform(String dir, double sx, double sy, double sz) {
        this.dir = dir;
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
    }

    public boolean isIdentity() {
        return dir.equals("up") && sx == 1 && sy == 1 && sz == 1;
    }

    /** The engine line with its trailing {@code dir=} / {@code scale=} words taken off, and the transform they give. */
    public static final class Split {
        public final String line;
        public final ShapeTransform transform;
        /** The first word that is not allowed (like {@code dir=left}), or null. */
        public final String error;

        Split(String line, ShapeTransform transform, String error) {
            this.line = line;
            this.transform = transform;
            this.error = error;
        }
    }

    /**
     * Takes trailing {@code dir=<direction>} and {@code scale=<s>|<sx,sy,sz>} off an engine line.
     *
     * A direction or stretch outside what is allowed is reported in {@link Split#error}, not thrown.
     */
    public static Split split(String line) {
        String dir = "up";
        double sx = 1, sy = 1, sz = 1;
        String rest = line;
        String error = null;
        Matcher m;
        while ((m = OPTION.matcher(rest)).find()) {
            String value = m.group(2).toLowerCase(Locale.ROOT);
            if (m.group(1).equals("dir")) {
                if (DIRECTIONS.contains(value)) dir = value;
                else if (error == null) error = "dir=" + value;
            } else {
                try {
                    double[] s = parseScale(value);
                    sx = s[0];
                    sy = s[1];
                    sz = s[2];
                } catch (IllegalArgumentException e) {
                    if (error == null) error = e.getMessage();
                }
            }
            rest = rest.substring(0, m.start());
        }
        return new Split(rest, new ShapeTransform(dir, sx, sy, sz), error);
    }

    /** {@code 2} or {@code 1,2,1}: the stretch along the shape's own x, y (its height) and z. */
    public static double[] parseScale(String value) {
        String[] parts = value.split(",");
        if (parts.length != 1 && parts.length != 3) throw new IllegalArgumentException("scale=" + value);
        double[] s = new double[3];
        for (int i = 0; i < 3; i++) {
            double v;
            try {
                v = Double.parseDouble(parts[parts.length == 1 ? 0 : i]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("scale=" + value);
            }
            if (!(v >= MIN_SCALE && v <= MAX_SCALE)) throw new IllegalArgumentException("scale=" + value);
            s[i] = v;
        }
        return s;
    }

    /**
     * The blocks after stretching (in the shape's own frame) and then turning its "up" to {@link #dir}, both around
     * {@code anchor}. Stretching samples back into the original blocks, so a stretched shell has no gaps.
     *
     * @throws IllegalStateException when the stretched bounding box would exceed {@link #MAX_CELLS}
     */
    public List<BlockPos3i> apply(List<BlockPos3i> positions, BlockPos3i anchor) {
        if (isIdentity() || positions.isEmpty()) return positions;
        int ax = anchor.getX(), ay = anchor.getY(), az = anchor.getZ();
        List<int[]> local = new ArrayList<int[]>(positions.size());
        for (BlockPos3i p : positions) local.add(new int[]{p.getX() - ax, p.getY() - ay, p.getZ() - az});
        if (sx != 1 || sy != 1 || sz != 1) local = stretch(local);
        List<BlockPos3i> out = new ArrayList<BlockPos3i>(local.size());
        for (int[] v : local) {
            int[] r = turn(v[0], v[1], v[2]);
            out.add(BlockPos3i.of(ax + r[0], ay + r[1], az + r[2]));
        }
        return out;
    }

    private List<int[]> stretch(List<int[]> local) {
        Set<Long> source = new HashSet<Long>(local.size() * 2);
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int[] v : local) {
            source.add(key(v[0], v[1], v[2]));
            minX = Math.min(minX, v[0]); maxX = Math.max(maxX, v[0]);
            minY = Math.min(minY, v[1]); maxY = Math.max(maxY, v[1]);
            minZ = Math.min(minZ, v[2]); maxZ = Math.max(maxZ, v[2]);
        }
        int x0 = (int) Math.floor((minX - 0.5) * sx), x1 = (int) Math.ceil((maxX + 0.5) * sx);
        int y0 = (int) Math.floor((minY - 0.5) * sy), y1 = (int) Math.ceil((maxY + 0.5) * sy);
        int z0 = (int) Math.floor((minZ - 0.5) * sz), z1 = (int) Math.ceil((maxZ + 0.5) * sz);
        long cells = (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
        if (cells > MAX_CELLS) throw new IllegalStateException(String.valueOf(cells));
        List<int[]> out = new ArrayList<int[]>();
        for (int x = x0; x <= x1; x++) {
            int bx = back(x, sx);
            for (int y = y0; y <= y1; y++) {
                int by = back(y, sy);
                for (int z = z0; z <= z1; z++) {
                    if (source.contains(key(bx, by, back(z, sz)))) out.add(new int[]{x, y, z});
                }
            }
        }
        return out;
    }

    /** The original cell whose stretched span {@code [(c-0.5)s, (c+0.5)s)} holds the centre of target cell {@code t}. */
    private static int back(int t, double s) {
        return (int) Math.floor(t / s + 0.5);
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }

    /** A rotation (no mirror) that takes +y to the direction. */
    int[] turn(int x, int y, int z) {
        switch (dir) {
            case "down": return new int[]{x, -y, -z};
            case "north": return new int[]{x, z, -y};
            case "south": return new int[]{x, -z, y};
            case "east": return new int[]{y, -x, z};
            case "west": return new int[]{-y, x, z};
            default: return new int[]{x, y, z};
        }
    }
}
