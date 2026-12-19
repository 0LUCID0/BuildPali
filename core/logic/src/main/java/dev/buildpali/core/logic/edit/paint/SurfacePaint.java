package dev.buildpali.core.logic.edit.paint;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.edit.pattern.PositionRandom;
import dev.buildpali.core.logic.edit.terrain.SmoothingField;
import dev.buildpali.core.logic.edit.terrain.SurfaceSmoothing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Recolours a surface's ground by its shape (SURFACE_PAINT_DESIGN): one score per cell from the normal, hollowness,
 * depth, noise and a painted light, mapped through a preset's block ramp with blue-noise dither, then kept physical.
 *
 * <p>A cell's block depends only on which cells were filled within {@link #REACH} of it before the edit (never on
 * their materials), the preset and the seed: overlapping strokes, threads, order and undo/redo all agree.
 *
 * <p>Parts:
 * <ul>
 *   <li>tiles: 8-block cubes read once with a margin, their distance field and normals, results cached per cube</li>
 *   <li>score: preset terms per cell, strata picked by depth with noise on the edges</li>
 *   <li>pick: the score on the ramp, a blue-noise threshold read in the plane facing the normal</li>
 *   <li>physics: {@link PaintPhysics} on the pick, against the pre-edit neighbours</li>
 * </ul>
 */
public final class SurfacePaint {

    /** Reads the world as it was before the edit. */
    public interface Cells {
        Block at(int x, int y, int z);
    }

    /** Cube edge of a tile, in blocks. */
    static final int TILE = 8;
    /** Distance a cell's result depends on: field clamp + blur + gradient, curvature ball and physics all fit. */
    public static final int REACH = 9;
    /** Furthest a tile read goes from a cell it serves: the pattern's declared read distance. */
    public static final int READ_DISTANCE = REACH + TILE - 1;
    private static final int W = TILE + 2 * REACH;
    private static final float CLAMP = 4f;
    private static final int NORMAL_PASSES = 2;
    private static final int BALL = 3;
    /** How far a layer-sorted ramp's score moves toward its light end on a dimly shaded face, with shade compensation. */
    static final double SHADE_GAIN = 0.6;
    private static final int MAX_TILES = 4096;

    private final PaintPreset preset;
    private final long seed;
    private final int depth;
    private final boolean shade;
    private final boolean dither;
    private final Function<String, Block> blocks;
    private final List<List<String>> ramps;
    private final long noiseSalt, strataSalt;
    private final int[] planeOffset = new int[6];
    private final Map<Long, Tile> tiles = new LinkedHashMap<Long, Tile>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Tile> e) {
            return size() > MAX_TILES;
        }
    };
    private final Map<String, Block> resolved = new HashMap<String, Block>();

    /**
     * @param depth  layers painted: 1 is the exposed cells only, more paints the strata under them
     * @param shade  shade compensation: lighten faces Minecraft draws darker (ramps sorted by lightness only)
     * @param colors the painter's block colours (their resource pack), for ramps sorted by lightness
     * @param blocks makes a block from a full id
     */
    public SurfacePaint(PaintPreset preset, long seed, int depth, boolean shade, BlockColorTable colors,
                        Function<String, Block> blocks) {
        this(preset, seed, depth, shade, colors, blocks, true);
    }

    /** The same; without {@code dither} the score is rounded (a baseline the tests compare against). */
    SurfacePaint(PaintPreset preset, long seed, int depth, boolean shade, BlockColorTable colors,
                 Function<String, Block> blocks, boolean dither) {
        this.dither = dither;
        this.preset = preset;
        this.seed = seed;
        this.depth = Math.max(1, depth);
        this.shade = shade;
        this.blocks = blocks;
        this.noiseSalt = PositionRandom.salt("surfacepaint.noise", preset.name);
        this.strataSalt = PositionRandom.salt("surfacepaint.strata", preset.name);
        long h = PositionRandom.hash(seed, PositionRandom.salt("surfacepaint.dither", preset.name), 0, 0, 0);
        for (int i = 0; i < planeOffset.length; i++) {
            planeOffset[i] = PositionRandom.nextInt(PositionRandom.next(h, i), BlueNoise.SIZE);
        }
        List<List<String>> r = new ArrayList<List<String>>();
        for (PaintPreset.Layer l : preset.layers) r.add(l.byLightness ? byLightness(l.ramp, colors) : l.ramp);
        this.ramps = r;
    }

    /** {@code ramp} sorted light to dark by the top-face colours in {@code colors}; unknown blocks keep their place. */
    static List<String> byLightness(List<String> ramp, BlockColorTable colors) {
        if (colors == null) return ramp;
        for (String id : ramp) if (colors.top(id) < 0) return ramp;
        List<String> sorted = new ArrayList<String>(ramp);
        Collections.sort(sorted, Comparator.comparingDouble((String id) -> -Oklab.lightness(colors.top(id))));
        return Collections.unmodifiableList(sorted);
    }

    /** The ramp layer {@code i} picks from, after sorting. */
    List<String> ramp(int i) {
        return ramps.get(i);
    }

    /** The block to place at (x, y, z), or null to keep what is there (not painted ground, or not on the surface). */
    public Block paint(Cells cells, int x, int y, int z) {
        Tile t = tileAt(cells, x, y, z);
        return t.out[t.index(x, y, z)];
    }

    /** The cell's score before the ramp (0..1), or NaN when not painted: what colour error is measured against. */
    double score(Cells cells, int x, int y, int z) {
        Tile t = tileAt(cells, x, y, z);
        return t.score[t.index(x, y, z)];
    }

    private Tile tileAt(Cells cells, int x, int y, int z) {
        int tx = Math.floorDiv(x, TILE), ty = Math.floorDiv(y, TILE), tz = Math.floorDiv(z, TILE);
        long key = ((long) tx & 0x1FFFFF) << 42 | ((long) ty & 0x1FFFFF) << 21 | ((long) tz & 0x1FFFFF);
        Tile tile;
        synchronized (tiles) {
            tile = tiles.get(key);
        }
        if (tile == null) {
            tile = tile(cells, tx * TILE, ty * TILE, tz * TILE);
            synchronized (tiles) {
                tiles.put(key, tile);
            }
        }
        return tile;
    }

    // ---------------------------------------------------------------- tiles

    /** One cube's results: the block to place (null keeps) and the score, z fastest. */
    private static final class Tile {
        final int bx, by, bz;
        final Block[] out = new Block[TILE * TILE * TILE];
        final float[] score = new float[TILE * TILE * TILE];

        Tile(int bx, int by, int bz) {
            this.bx = bx;
            this.by = by;
            this.bz = bz;
        }

        int index(int x, int y, int z) {
            return ((x - bx) * TILE + (y - by)) * TILE + (z - bz);
        }
    }

    private Tile tile(Cells cells, int bx, int by, int bz) {
        int ox = bx - REACH, oy = by - REACH, oz = bz - REACH;
        int n = W * W * W;
        Block[] snap = new Block[n];
        boolean[] fills = new boolean[n];
        boolean[] water = new boolean[n];
        for (int x = 0; x < W; x++) {
            for (int y = 0; y < W; y++) {
                for (int z = 0; z < W; z++) {
                    int i = SmoothingField.index(x, y, z, W, W);
                    Block b = cells.at(ox + x, oy + y, oz + z);
                    snap[i] = b;
                    fills[i] = b != null && SurfaceSmoothing.fillsCell(b);
                    water[i] = b != null && (b.getId().endsWith(":water")
                        || "true".equals(b.getProperties().get("waterlogged")));
                }
            }
        }
        float[] phi = SmoothingField.signedDistance(fills, W, W, W, CLAMP);
        float[] normals = SmoothingField.blurredNormals(phi, W, W, W, NORMAL_PASSES);
        Tile out = new Tile(bx, by, bz);
        for (int x = 0; x < TILE; x++) {
            for (int y = 0; y < TILE; y++) {
                for (int z = 0; z < TILE; z++) {
                    int k = (x * TILE + y) * TILE + z;
                    out.score[k] = Float.NaN;
                    out.out[k] = cell(snap, fills, water, phi, normals, REACH + x, REACH + y, REACH + z, ox, oy, oz,
                        out.score, k);
                }
            }
        }
        return out;
    }

    private Block cell(Block[] snap, boolean[] fills, boolean[] water, float[] phi, float[] normals,
                       int x, int y, int z, int ox, int oy, int oz, float[] scores, int slot) {
        int i = SmoothingField.index(x, y, z, W, W);
        Block b = snap[i];
        if (b == null || !SurfaceSmoothing.isGround(b) || b.getDataKey() != null) return null;
        boolean exposed = false;
        for (int[] f : FACES) exposed |= !fills[SmoothingField.index(x + f[0], y + f[1], z + f[2], W, W)];
        double under = -phi[i] - 0.5;
        if (!exposed && under > depth - 1 + 1e-3) return null;
        if (exposed) under = 0;

        int wx = ox + x, wy = oy + y, wz = oz + z;
        double nx = normals[i * 3], ny = normals[i * 3 + 1], nz = normals[i * 3 + 2];
        if (nx == 0 && ny == 0 && nz == 0) ny = 1;
        double noise = valueNoise(noiseSalt, wx, wy, wz);

        double edge = under + preset.strataJitter * valueNoise(strataSalt, wx, wy, wz);
        int li = preset.layers.size() - 1;
        for (int k = 0; k < preset.layers.size(); k++) {
            if (edge < preset.layers.get(k).depth) { li = k; break; }
        }
        PaintPreset.Layer layer = preset.layers.get(li);
        double s = layer.bias;
        for (PaintPreset.Weight w : layer.weights) {
            double v;
            switch (w.term) {
                case STEEP: v = 1 - ny; break;
                case CONCAVE: v = hollowness(fills, x, y, z); break;
                case NOISE: v = noise; break;
                default: v = nx * preset.light[0] + ny * preset.light[1] + nz * preset.light[2]; break;
            }
            s += w.share(v);
        }
        if (shade && layer.byLightness) s -= (1 - faceShade(nx, ny, nz)) * SHADE_GAIN;
        s = Math.max(0, Math.min(1, s));
        scores[slot] = (float) s;

        List<String> ramp = ramps.get(li);
        double t = dither ? threshold(wx, wy, wz, nx, ny, nz) : 0.5;
        int idx = Math.min(ramp.size() - 1, (int) Math.floor(s * (ramp.size() - 1) + t));
        String id = PaintPhysics.survivor(ramp.get(idx), new PaintPhysics.Around() {
            @Override public boolean fills(int dx, int dy, int dz) {
                return fills[SmoothingField.index(x + dx, y + dy, z + dz, W, W)];
            }
            @Override public boolean water(int dx, int dy, int dz) {
                return water[SmoothingField.index(x + dx, y + dy, z + dz, W, W)];
            }
        });
        if (id.equals(b.getId()) && b.getProperties().isEmpty()) return null;
        return block(id);
    }

    private Block block(String id) {
        synchronized (resolved) {
            Block b = resolved.get(id);
            if (b == null) {
                b = blocks.apply(id);
                if (PaintPhysics.keepsPersistent(id)) b = b.withProperty("persistent", "true");
                resolved.put(id, b);
            }
            return b;
        }
    }

    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** Filled share of the ball of radius {@link #BALL} around the cell, minus 0.5. */
    private static double hollowness(boolean[] fills, int x, int y, int z) {
        int in = 0, all = 0;
        for (int dx = -BALL; dx <= BALL; dx++) {
            for (int dy = -BALL; dy <= BALL; dy++) {
                for (int dz = -BALL; dz <= BALL; dz++) {
                    if (dx * dx + dy * dy + dz * dz > BALL * BALL) continue;
                    all++;
                    if (fills[SmoothingField.index(x + dx, y + dy, z + dz, W, W)]) in++;
                }
            }
        }
        return (double) in / all - 0.5;
    }

    /**
     * How bright Minecraft draws the face looking most along the normal: 1 on top, 0.8 north and south, 0.6 east and
     * west, 0.5 underneath.
     */
    static double faceShade(double nx, double ny, double nz) {
        double ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
        if (ay >= ax && ay >= az) return ny >= 0 ? 1.0 : 0.5;
        return az >= ax ? 0.8 : 0.6;
    }

    /** The dither threshold, read from the blue-noise table in the plane of the axis closest to the normal. */
    double threshold(int x, int y, int z, double nx, double ny, double nz) {
        double ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
        int plane;
        int u, v;
        if (ay >= ax && ay >= az) { plane = ny >= 0 ? 0 : 1; u = x; v = z; }
        else if (ax >= az) { plane = nx >= 0 ? 2 : 3; u = z; v = y; }
        else { plane = nz >= 0 ? 4 : 5; u = x; v = y; }
        // the plane's depth axis shifts the tile too, so stacked layers do not repeat one pattern
        int w = plane < 2 ? y : plane < 4 ? x : z;
        return BlueNoise.at(u + planeOffset[plane] + 23 * w, v + 37 * w);
    }

    /** Smooth value noise in -1..1 on a lattice {@code preset.noiseSize} blocks apart, from the position hash. */
    private double valueNoise(long salt, int x, int y, int z) {
        double s = preset.noiseSize;
        double fx = x / s, fy = y / s, fz = z / s;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy), iz = (int) Math.floor(fz);
        double tx = fade(fx - ix), ty = fade(fy - iy), tz = fade(fz - iz);
        double sum = 0;
        for (int c = 0; c < 8; c++) {
            int dx = c & 1, dy = (c >> 1) & 1, dz = (c >> 2) & 1;
            double v = PositionRandom.nextDouble(PositionRandom.hash(seed, salt, ix + dx, iy + dy, iz + dz)) * 2 - 1;
            sum += v * (dx == 1 ? tx : 1 - tx) * (dy == 1 ? ty : 1 - ty) * (dz == 1 ? tz : 1 - tz);
        }
        return sum;
    }

    private static double fade(double t) {
        return t * t * (3 - 2 * t);
    }
}
