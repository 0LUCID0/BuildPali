package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;

import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.GradientLadder;
import dev.buildpali.core.logic.texture.SideKinds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;

/**
 * How Axiom picks blocks by colour, measured from the outside when it is in the run (no region is edited): its
 * public colour map ({@code BlockColourMap.getLab}, {@code getNearestLab[N]}) is called and only its answers are
 * looked at. Three things: which colour space and average its Lab values fit, which block it picks for a colour
 * next to ours, and a ladder made its way (its Lab line between the ends, the nearest block at each rung — our
 * reading of a colour-only gradient, not its Gradient Painter itself) scored by the same measures as ours.
 * Report only: it passes when the answers could be read.
 */
public final class AxiomCompareCases {

    private AxiomCompareCases() {}

    private static Method getLab, nearestN;
    private static int flags;

    public static void add(List<Case> CASES) {
        if (!FabricLoader.getInstance().isModLoaded("axiom")) return;
        CASES.add(new Case("color.axiom_compare", 254,
            () -> { },
            () -> { },
            () -> { },
            () -> bind() && lab(Blocks.STONE) != null,
            AxiomCompareCases::measure, 0));
    }

    private static boolean bind() {
        if (getLab != null) return true;
        try {
            Class<?> map = Class.forName("com.moulberry.axiom.block_maps.BlockColourMap");
            getLab = map.getMethod("getLab", Block.class);
            nearestN = map.getMethod("getNearestLabN", double.class, double.class, double.class, int.class, int.class);
            flags = 0;
            for (String f : new String[]{"FLAG_SOLID", "FLAG_OPAQUE", "FLAG_FULL_CUBE", "FLAG_NO_ORES", "FLAG_NO_TILE_ENTITIES"}) {
                flags |= map.getField(f).getInt(null);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static double[] lab(Block b) {
        try {
            Vec3d v = (Vec3d) getLab.invoke(null, b);
            return v == null ? null : new double[]{v.x, v.y, v.z};
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<BlockState> nearest(double[] lab, int n) {
        try {
            return (List<BlockState>) nearestN.invoke(null, lab[0], lab[1], lab[2], flags, n);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return List.of();
        }
    }

    // ---------------------------------------------------------------- CIELAB (D65), for Axiom's side

    private static double[] cielabLinear(double r, double g, double b) {
        double x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047;
        double y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b;
        double z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883;
        double fx = f(x), fy = f(y), fz = f(z);
        return new double[]{116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }

    private static double f(double t) {
        return t > 216.0 / 24389 ? Math.cbrt(t) : (24389.0 / 27 * t + 16) / 116;
    }

    private static double[] cielab(int rgb) {
        return cielabLinear(Oklab.toLinear(rgb >> 16), Oklab.toLinear(rgb >> 8), Oklab.toLinear(rgb));
    }

    private static double de(double[] p, double[] q) {
        double dl = p[0] - q[0], da = p[1] - q[1], db = p[2] - q[2];
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    /** The three readings of a face's colour: CIELAB of the linear mean, of the sRGB mean, and the mean of CIELABs. */
    private static double[][] hypotheses(FaceFeatures face) {
        double sr = 0, sg = 0, sb = 0, ll = 0, la = 0, lb = 0;
        int k = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                float[] c = face.cell(x, y);
                if (c == null) continue;
                int rgb = Oklab.toRgb(c[0], c[1], c[2]);
                sr += (rgb >> 16) & 0xFF;
                sg += (rgb >> 8) & 0xFF;
                sb += rgb & 0xFF;
                double[] cl = cielab(rgb);
                ll += cl[0];
                la += cl[1];
                lb += cl[2];
                k++;
            }
        }
        int srgbMean = ((int) Math.round(sr / k) << 16) | ((int) Math.round(sg / k) << 8) | (int) Math.round(sb / k);
        return new double[][]{cielab(face.rgb), cielab(srgbMean), {ll / k, la / k, lb / k}};
    }

    /** Scales of the model of Axiom's space (L from CIELAB L*, a and b from Oklab), fitted in {@link #measure}. */
    private static final double[] scale = {1, 1, 1};

    /** {sRGB-mean CIELAB L*, Oklab a, Oklab b} of a face. */
    private static double[] raw(FaceFeatures f) {
        return new double[]{hypotheses(f)[1][0], f.a, f.b};
    }

    private static double[] model(FaceFeatures f) {
        double[] r = raw(f);
        return new double[]{r[0] * scale[0], r[1] * scale[1], r[2] * scale[2]};
    }

    private static double[] modelOf(int rgb) {
        double[] ok = Oklab.fromRgb(rgb);
        return new double[]{cielab(rgb)[0] * scale[0], ok[1] * scale[1], ok[2] * scale[2]};
    }

    private static FaceFeatures top(Block b) {
        return BlockFaceTable.face(b.getDefaultState(), Direction.UP);
    }

    private static String id(Block b) {
        return Registries.BLOCK.getId(b).getPath();
    }

    private static String measure() {
        StringBuilder out = new StringBuilder();

        // 1) colour space and average, on blocks drawn alike all round
        String[] names = {"linear-mean CIELAB", "sRGB-mean CIELAB", "mean of CIELAB"};
        double[] sum = new double[3], max = new double[3];
        int n = 0;
        for (Block b : BlockTextureColors.buildingBlocks()) {
            BlockState st = b.getDefaultState();
            FaceFeatures t = top(b), d = BlockFaceTable.face(st, Direction.DOWN);
            if (t == null || d == null || t.rgb != d.rgb) continue;
            if (SideKinds.classify(BlockColorUpload.sides(st)).kind != SideKinds.Kind.SAME) continue;
            FaceFeatures s = BlockFaceTable.face(st, Direction.NORTH);
            if (s == null || s.rgb != t.rgb) continue;
            double[] ax = lab(b);
            if (ax == null) continue;
            double[][] h = hypotheses(t);
            for (int i = 0; i < 3; i++) {
                double e = de(ax, h[i]);
                sum[i] += e;
                max[i] = Math.max(max[i], e);
            }
            n++;
        }
        out.append(String.format(Locale.ROOT, "colour space over %d blocks alike all round (mean/max distance to Axiom's Lab):", n));
        int bestH = 0;
        for (int i = 0; i < 3; i++) {
            out.append(String.format(Locale.ROOT, " %s %.2f/%.2f;", names[i], sum[i] / n, max[i]));
            if (sum[i] < sum[bestH]) bestH = i;
        }
        out.append(" closest: ").append(names[bestH]);
        double[] wc = lab(Blocks.WHITE_CONCRETE);
        out.append(String.format(Locale.ROOT, " (white concrete L %.1f)", wc[0]));
        out.append(" | per axis (Axiom vs reading: mean |diff|, best scale, correlation):");
        for (int hyp = 0; hyp < 4; hyp++) {
            double[][] xs = new double[3][], ys = new double[3][];
            List<double[]> pairs = new ArrayList<>();
            for (Block b : BlockTextureColors.buildingBlocks()) {
                BlockState st = b.getDefaultState();
                FaceFeatures t = top(b), d = BlockFaceTable.face(st, Direction.DOWN), s2 = BlockFaceTable.face(st, Direction.NORTH);
                if (t == null || d == null || s2 == null || t.rgb != d.rgb || s2.rgb != t.rgb) continue;
                if (SideKinds.classify(BlockColorUpload.sides(st)).kind != SideKinds.Kind.SAME) continue;
                double[] ax = lab(b);
                if (ax == null) continue;
                double[] r = hyp < 3 ? hypotheses(t)[hyp] : new double[]{t.l, t.a, t.b};
                pairs.add(new double[]{ax[0], ax[1], ax[2], r[0], r[1], r[2]});
            }
            out.append(' ').append(hyp < 3 ? names[hyp] : "Oklab x100").append(':');
            for (int ax = 0; ax < 3; ax++) {
                double sxy = 0, sxx = 0, syy = 0, mx = 0, my = 0, dif = 0;
                for (double[] q : pairs) { mx += q[ax + 3]; my += q[ax]; }
                mx /= pairs.size(); my /= pairs.size();
                for (double[] q : pairs) {
                    double x = q[ax + 3], y = q[ax];
                    sxy += x * y; sxx += x * x; dif += Math.abs(y - x);
                    syy += (y - my) * (y - my);
                }
                double cov = 0, vx = 0;
                for (double[] q : pairs) { cov += (q[ax + 3] - mx) * (q[ax] - my); vx += (q[ax + 3] - mx) * (q[ax + 3] - mx); }
                out.append(String.format(Locale.ROOT, " %s %.1f/x%.2f/r%.3f", "Lab".charAt(ax), dif / pairs.size(), sxy / sxx, cov / Math.sqrt(vx * syy)));
            }
            out.append(';');
        }
        // a few blocks side by side
        out.append(" | samples (Axiom Lab / linear-mean CIELAB):");
        for (Block b : new Block[]{Blocks.WHITE_CONCRETE, Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.LIME_CONCRETE, Blocks.STONE, Blocks.OAK_PLANKS}) {
            double[] ax = lab(b), h = hypotheses(top(b))[0];
            out.append(String.format(Locale.ROOT, " %s %.1f,%.1f,%.1f / %.1f,%.1f,%.1f;", id(b), ax[0], ax[1], ax[2], h[0], h[1], h[2]));
        }

        // a model of Axiom's space from what matched: lightness from CIELAB L*, a and b from Oklab, each scaled
        List<double[]> fit = new ArrayList<>();
        for (Block b : BlockTextureColors.buildingBlocks()) {
            BlockState st = b.getDefaultState();
            FaceFeatures t = top(b), d = BlockFaceTable.face(st, Direction.DOWN), s2 = BlockFaceTable.face(st, Direction.NORTH);
            if (t == null || d == null || s2 == null || t.rgb != d.rgb || s2.rgb != t.rgb) continue;
            if (SideKinds.classify(BlockColorUpload.sides(st)).kind != SideKinds.Kind.SAME) continue;
            double[] ax = lab(b);
            if (ax == null) continue;
            double[] r = raw(t);
            fit.add(new double[]{ax[0], ax[1], ax[2], r[0], r[1], r[2]});
        }
        for (int a = 0; a < 3; a++) {
            double sxy = 0, sxx = 0;
            for (double[] q : fit) { sxy += q[a] * q[a + 3]; sxx += q[a + 3] * q[a + 3]; }
            scale[a] = sxy / sxx;
        }
        double res = 0, resMax = 0;
        for (double[] q : fit) {
            double e = de(new double[]{q[0], q[1], q[2]}, new double[]{q[3] * scale[0], q[4] * scale[1], q[5] * scale[2]});
            res += e;
            resMax = Math.max(resMax, e);
        }
        out.append(String.format(Locale.ROOT, " | model of Axiom's space: L = %.3f x sRGB-mean CIELAB L*, a = %.3f x Oklab a, b = %.3f x Oklab b"
            + " -> distance to Axiom's values mean %.2f, max %.2f over %d blocks", scale[0], scale[1], scale[2], res / fit.size(), resMax, fit.size()));

        // which faces a block's one value comes from (in the model)
        out.append(" | faces (model distance to Axiom's value):");
        for (Block b : new Block[]{Blocks.OAK_LOG, Blocks.GRASS_BLOCK, Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.JACK_O_LANTERN, Blocks.PUMPKIN}) {
            BlockState st = b.getDefaultState();
            double[] ax = lab(b);
            if (ax == null) continue;
            StringBuilder per = new StringBuilder();
            double[] all = new double[3];
            for (Direction dir : Direction.values()) {
                double[] m = model(BlockFaceTable.face(st, dir));
                per.append(String.format(Locale.ROOT, " %s %.1f", dir.asString(), de(ax, m)));
                for (int k = 0; k < 3; k++) all[k] += m[k] / 6;
            }
            out.append(String.format(Locale.ROOT, " %s:%s, six-face mean %.1f;", id(b), per, de(ax, all)));
        }

        // 2) the block each picks for a colour, asked in Axiom's space through the model
        out.append(" | nearest for a colour (Axiom / ours):");
        int[] colours = {0xFF0000, 0x0000FF, 0xFFDC00, 0x00FF00, 0x808080, 0xC8B080, 0x6B3A2A};
        for (int c : colours) {
            List<BlockState> ax = nearest(modelOf(c), 1);
            Block ours = BlockTextureColors.nearest(c, null);
            out.append(String.format(Locale.ROOT, " %06X %s / %s;", c, ax.isEmpty() ? "-" : id(ax.get(0).getBlock()), ours == null ? "-" : id(ours)));
        }

        // 3) a ladder made by Axiom's colour map, scored by our measures (floor: top faces)
        out.append(" | ladders (largest colour step, its spread, texture cost, grey dips):");
        double[][] totals = new double[VARIANTS.length][3];
        int pairsDone = 0;
        Object[][] pairs = {
            {Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE, 6}, {Blocks.STONE, Blocks.DEEPSLATE, 5},
            {Blocks.SAND, Blocks.ORANGE_TERRACOTTA, 5}, {Blocks.DIRT, Blocks.MOSS_BLOCK, 4},
            {Blocks.YELLOW_CONCRETE, Blocks.BLUE_CONCRETE, 5}};
        for (Object[] p : pairs) {
            Block a = (Block) p[0], b = (Block) p[1];
            int rungs = (Integer) p[2];
            List<Block> axL = axiomLadder(a, b, rungs);
            out.append(String.format(Locale.ROOT, " %s>%s: Axiom-map %s %s", id(a), id(b), score(axL), ids(axL)));
            for (int v = 0; v < VARIANTS.length; v++) {
                List<Block> l = GradientBuilder.buildGradient(a, b, rungs, null, GradientBuilder.Surface.FLOOR, VARIANTS[v]).blocks;
                out.append(String.format(Locale.ROOT, "; %s %s %s", VARIANT_NAMES[v], score(l), ids(l)));
                double[] m = metrics(l), ax = metrics(axL);
                totals[v][0] += m[0] / ax[0];
                totals[v][1] += m[2];
                totals[v][2] += m[3];
            }
            out.append(';');
            pairsDone++;
        }
        out.append(" | per variant over the pairs (largest step vs Axiom-map's, mean texture cost, grey dips):");
        for (int v = 0; v < VARIANTS.length; v++) {
            out.append(String.format(Locale.ROOT, " %s x%.2f %.2f %d;", VARIANT_NAMES[v], totals[v][0] / pairsDone, totals[v][1] / pairsDone,
                (int) totals[v][2]));
        }
        return "PASS measured Axiom's answers | " + out;
    }

    /** Axiom's Lab line between the ends, each rung its nearest block not used yet. */
    private static List<Block> axiomLadder(Block a, Block b, int rungs) {
        double[] la = lab(a), lb = lab(b);
        List<Block> out = new ArrayList<>();
        out.add(a);
        for (int k = 1; k < rungs - 1; k++) {
            double t = k / (double) (rungs - 1);
            double[] want = {la[0] + (lb[0] - la[0]) * t, la[1] + (lb[1] - la[1]) * t, la[2] + (lb[2] - la[2]) * t};
            for (BlockState st : nearest(want, rungs + 4)) {
                Block c = st.getBlock();
                if (c != a && c != b && !out.contains(c)) {
                    out.add(c);
                    break;
                }
            }
        }
        out.add(b);
        return out;
    }

    private static final GradientLadder.Params[] VARIANTS = {
        new GradientLadder.Params(15, 0), new GradientLadder.Params(10, 0), new GradientLadder.Params(7, 0),
        GradientLadder.Params.DEFAULT, new GradientLadder.Params(10, GradientLadder.SLACK)};
    private static final String[] VARIANT_NAMES = {"sigma15 no limit", "sigma10 no limit", "sigma7 no limit", "default (sigma15, limit1.25)",
        "sigma10 limit1.25"};

    /**
     * {largest colour step, spread (standard deviation) of the colour steps, texture cost, grey dips}: measures that
     * don't favour either way — the texture cost is the roughness and junction part of our step cost alone, squared and
     * summed.
     */
    private static double[] metrics(List<Block> ladder) {
        double maxStep = 0, sum = 0, sumSq = 0, texture = 0;
        int dips = 0, n = ladder.size() - 1;
        double c0 = GradientLadder.chroma(top(ladder.get(0))), c1 = GradientLadder.chroma(top(ladder.get(n)));
        for (int k = 1; k <= n; k++) {
            FaceFeatures p = top(ladder.get(k - 1)), q = top(ladder.get(k));
            double step = GradientLadder.colourStep(p, q);
            maxStep = Math.max(maxStep, step);
            sum += step;
            sumSq += step * step;
            double c = GradientLadder.boundary(p, q);
            double t = Math.abs(p.dInternal - q.dInternal) / GradientLadder.SIGMA_D + (c > 1 ? Math.log(c) : 0);
            texture += t * t;
            if (k < n) {
                double expected = c0 + (c1 - c0) * k / (double) n;
                if (expected >= GradientLadder.GREY_CHROMA && GradientLadder.chroma(q) < GradientLadder.KEEP_CHROMA * expected) dips++;
            }
        }
        double mean = sum / n;
        return new double[]{maxStep, Math.sqrt(Math.max(0, sumSq / n - mean * mean)), texture, dips};
    }

    private static String score(List<Block> ladder) {
        double[] m = metrics(ladder);
        return String.format(Locale.ROOT, "(step %.1f, spread %.1f, texture %.2f, dips %d)", m[0], m[1], m[2], (int) m[3]);
    }

    /** Our sum of squared step costs, the largest Oklab colour step, and the rungs below half the expected chroma. */
    private static String scoreOld(List<Block> ladder) {
        double sq = 0, maxStep = 0;
        int dips = 0;
        double c0 = GradientLadder.chroma(top(ladder.get(0))), c1 = GradientLadder.chroma(top(ladder.get(ladder.size() - 1)));
        for (int k = 1; k < ladder.size(); k++) {
            FaceFeatures p = top(ladder.get(k - 1)), q = top(ladder.get(k));
            double c = GradientLadder.cost(p, q);
            sq += c * c;
            maxStep = Math.max(maxStep, Math.sqrt(Oklab.distanceSq(new double[]{p.l, p.a, p.b}, new double[]{q.l, q.a, q.b})));
            if (k < ladder.size() - 1) {
                double expected = c0 + (c1 - c0) * k / (ladder.size() - 1.0);
                if (expected >= GradientLadder.GREY_CHROMA && GradientLadder.chroma(q) < GradientLadder.KEEP_CHROMA * expected) dips++;
            }
        }
        return String.format(Locale.ROOT, "(%.2f, step %.1f, dips %d)", sq, maxStep, dips);
    }

    private static String ids(List<Block> blocks) {
        List<String> s = new ArrayList<>();
        for (Block b : blocks) s.add(id(b));
        return s.toString();
    }
}

