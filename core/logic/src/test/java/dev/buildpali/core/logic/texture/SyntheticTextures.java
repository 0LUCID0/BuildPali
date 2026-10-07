package dev.buildpali.core.logic.texture;

import dev.buildpali.core.logic.edit.Oklab;

import java.util.Random;

/**
 * Generated block pictures whose right answers are known by construction, for judging the surface measures without
 * any resource pack: each {@link Kind} draws one kind of surface in continuous coordinates (u, v in 0..1, so the same
 * picture can be drawn at 16, 32 or 64 pixels), and an instance picks its seed, base lightness, contrast and colour.
 * Two instances of one kind are "the same surface"; two kinds are different ones.
 */
final class SyntheticTextures {

    private SyntheticTextures() {}

    /**
     * The kinds of surface. Inside a kind the size of its parts varies (3 to 5 brick courses, 3 to 5 boards...); some
     * kinds have a near kind ({@link #near}) that a good measure still tells apart: small bricks from bricks, plain
     * lines from planks, small tiles from tiles, blobs from noise.
     */
    enum Kind { NOISE, BLOBS, BRICKS, SMALL_BRICKS, PLANKS, LINES, RINGS, TILES, SMALL_TILES, CHECKER, STRIPES, SPOTS, FRAME }

    /** The near kind of {@code k}, or null. */
    static Kind near(Kind k) {
        switch (k) {
            case BRICKS: return Kind.SMALL_BRICKS;
            case SMALL_BRICKS: return Kind.BRICKS;
            case PLANKS: return Kind.LINES;
            case LINES: return Kind.PLANKS;
            case TILES: return Kind.SMALL_TILES;
            case SMALL_TILES: return Kind.TILES;
            case NOISE: return Kind.BLOBS;
            case BLOBS: return Kind.NOISE;
            default: return null;
        }
    }

    /** One drawn surface: its kind and everything the drawing depends on. */
    static final class Spec {
        final Kind kind;
        final long seed;
        final double base, contrast, a, b;

        Spec(Kind kind, long seed, double base, double contrast, double a, double b) {
            this.kind = kind;
            this.seed = seed;
            this.base = base;
            this.contrast = contrast;
            this.a = a;
            this.b = b;
        }

        /** A random instance of {@code kind}: base lightness 35..75, contrast ×0.7..1.4, colour up to chroma 20. */
        static Spec random(Kind kind, Random r) {
            double h = r.nextDouble() * 2 * Math.PI, c = r.nextDouble() * 20;
            return new Spec(kind, r.nextLong(), 35 + r.nextDouble() * 40, 0.7 + r.nextDouble() * 0.7, c * Math.cos(h), c * Math.sin(h));
        }

        Spec recoloured(double a2, double b2, double base2) {
            return new Spec(kind, seed, base2, contrast, a2, b2);
        }

        Spec withContrast(double c2) {
            return new Spec(kind, seed, base, c2, a, b);
        }
    }

    /** The picture of {@code s} at {@code size} pixels, turned a quarter {@code turns} times, as ARGB. */
    static int[] draw(Spec s, int size, int turns) {
        Pattern p = new Pattern(s.kind, s.seed);
        int[] px = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double u = (x + 0.5) / size, v = (y + 0.5) / size;
                for (int t = 0; t < (turns & 3); t++) {
                    double w = u;
                    u = v;
                    v = 1 - w;
                }
                double l = s.base + s.contrast * p.at(u, v, size);
                px[y * size + x] = 0xFF000000 | Oklab.toRgb(Math.max(1, Math.min(99, l)), s.a, s.b);
            }
        }
        return px;
    }

    static FaceFeatures measure(Spec s, int size, int turns) {
        return TextureFeatures.compute(new int[][]{draw(s, size, turns)}, size);
    }

    /** A kind's lightness offsets around 0 (about ±10), with its random parts fixed by the seed. */
    private static final class Pattern {
        final Kind kind;
        final double[] cell = new double[256];
        final double[] fine = new double[64 * 64];
        final double[] phase = new double[8];
        final double[][] spots = new double[12][2];
        final double[] rowShift = new double[8];
        /** The size of the kind's parts, varied inside the kind: courses, boards, rings' spacing, tiles across. */
        final int parts;
        final double partLength;

        Pattern(Kind kind, long seed) {
            this.kind = kind;
            Random r = new Random(seed);
            for (int i = 0; i < cell.length; i++) cell[i] = r.nextDouble() * 2 - 1;
            for (int i = 0; i < fine.length; i++) fine[i] = r.nextDouble() * 2 - 1;
            for (int i = 0; i < phase.length; i++) phase[i] = r.nextDouble() * 2 * Math.PI;
            for (double[] sp : spots) { sp[0] = r.nextDouble(); sp[1] = r.nextDouble(); }
            for (int i = 0; i < rowShift.length; i++) rowShift[i] = r.nextDouble();
            switch (kind) {
                case BRICKS: parts = 3 + r.nextInt(3); break;            // 3..5 courses
                case SMALL_BRICKS: parts = 7 + r.nextInt(2); break;      // 7..8 courses
                case PLANKS: case LINES: parts = 3 + r.nextInt(3); break;
                case RINGS: parts = 2 + r.nextInt(2); break;             // a ring every 2..3 cells
                case TILES: parts = 2; break;
                case SMALL_TILES: parts = 4; break;
                case CHECKER: parts = 3 + r.nextInt(3); break;
                case STRIPES: parts = 3 + r.nextInt(3); break;
                default: parts = 4;
            }
            partLength = 0.4 + r.nextDouble() * 0.2;
        }

        /** Per 16-cell value plus detail below a cell (which a 64px picture shows and the 16-cell grid averages away). */
        double grain(double u, double v, int size) {
            int cx = Math.min(15, (int) (u * 16)), cy = Math.min(15, (int) (v * 16));
            double g = cell[cy * 16 + cx];
            if (size > 16) {
                int fx = Math.min(63, (int) (u * 64)), fy = Math.min(63, (int) (v * 64));
                g += 0.5 * fine[fy * 64 + fx];
            }
            return g;
        }

        double at(double u, double v, int size) {
            switch (kind) {
                case NOISE:
                    return 9 * grain(u, v, size);
                case BLOBS: {
                    double s = 0;
                    for (int k = 0; k < 4; k++) {
                        double fx = 1 + (k & 1), fy = 1 + (k >> 1);
                        s += Math.sin(2 * Math.PI * (fx * u + fy * v) + phase[k]) * Math.cos(2 * Math.PI * (fy * u - fx * v) + phase[k + 4]);
                    }
                    return 5 * s + 1.5 * grain(u, v, size);
                }
                case BRICKS:
                case SMALL_BRICKS: {
                    int row = (int) (v * parts);
                    double inRow = v * parts - row;
                    double len = kind == Kind.BRICKS ? partLength : partLength / 2;
                    double uu = u + (row % 2 == 0 ? 0 : len / 2);
                    double inBrick = (uu / len) % 1;
                    boolean mortar = inRow > 1 - parts / 16.0 || inBrick > 1 - 0.0625 / len;
                    int brick = (int) Math.floor(uu / len) + row * 7;
                    return mortar ? -12 : 4 + 3 * cell[Math.floorMod(brick * 37, 256)] + 2 * grain(u, v, size);
                }
                case PLANKS:
                case LINES: {
                    int board = Math.min(7, (int) (v * parts));
                    double inBoard = v * parts - board;
                    if (inBoard > 1 - parts / 16.0) return -10;
                    if (kind == Kind.LINES) return 3 + 1.5 * grain(u, v, size);
                    double end = rowShift[board];
                    double du = Math.abs(((u - end) % 1 + 1) % 1);
                    if (du < 0.0625) return -8;
                    return 2 + 4 * Math.sin(2 * Math.PI * (inBoard * 2) + phase[board]) + 2 * grain(u, v, size);
                }
                case RINGS: {
                    double d = Math.max(Math.abs(u - 0.5), Math.abs(v - 0.5));
                    return ((int) (d * 16) % (parts + 1) == 0 ? 7 : -4) + 2 * grain(u, v, size);
                }
                case TILES:
                case SMALL_TILES: {
                    double tu = (u * parts) % 1, tv = (v * parts) % 1;
                    double edge = 1 - parts / 16.0;
                    boolean line = tu > edge || tv > edge;
                    return line ? -11 : 2 + 2 * grain(u, v, size);
                }
                case CHECKER: {
                    boolean on = ((int) (u * parts) + (int) (v * parts)) % 2 == 0;
                    return (on ? 7 : -7) + 1.5 * grain(u, v, size);
                }
                case STRIPES: {
                    double t = ((u + v) * parts) % 1;
                    return (t < 0.5 ? 6 : -6) + 1.5 * grain(u, v, size);
                }
                case SPOTS: {
                    double s = -2 + 1.5 * grain(u, v, size);
                    for (double[] sp : spots) {
                        double du = Math.abs(u - sp[0]), dv = Math.abs(v - sp[1]);
                        du = Math.min(du, 1 - du);
                        dv = Math.min(dv, 1 - dv);
                        if (du * du + dv * dv < 0.0625 * 0.0625) s = 25;
                    }
                    return s;
                }
                case FRAME: {
                    boolean border = u < 0.125 || u > 0.875 || v < 0.125 || v > 0.875;
                    return (border ? 9 : -2) + 2 * grain(u, v, size);
                }
                default:
                    return 0;
            }
        }
    }
}
