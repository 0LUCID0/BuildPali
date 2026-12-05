package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.mask.FaweMaskSyntax;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.WorldEditMasks;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Iterator;
import java.util.regex.Matcher;

/**
 * FastAsyncWorldEdit's bracketed patterns ({@code #name[arg][arg]...}), for {@link PatternParser}.
 * Each argument that is a pattern or a list goes back through the parser, so they nest.
 */
final class FawePatternSyntax {

    private FawePatternSyntax() {}

    private static boolean starts(String lower, String... prefixes) {
        for (String p : prefixes) if (lower.startsWith(p)) return true;
        return false;
    }

    /** The bracketed arguments after the prefix (the text up to the first '['). */
    private static List<String> args(String t) {
        return FaweMaskSyntax.richArgs(t.substring(t.indexOf('[')));
    }

    private static int intArg(String s, String t) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            throw new InputException("msg.parse.mask.not_whole_number", "Not a whole number: '" + s + "' in " + t, "value", s, "token", t);
        }
    }

    private static double doubleArg(String s, String t) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            throw new InputException("msg.parse.mask.not_number", "Not a number: '" + s + "' in " + t, "value", s, "token", t);
        }
    }

    /** "x,y,z" as three numbers. */
    private static double[] point(String s, String t) {
        String[] c = s.split(",");
        if (c.length != 3) {
            throw new InputException("msg.parse.pattern.gradient_points", "#gradient line and sphere take two points, line:x,y,z:x,y,z - " + t, "text", t);
        }
        return new double[]{doubleArg(c[0], t), doubleArg(c[1], t), doubleArg(c[2], t)};
    }

    private static void count(List<String> a, int min, int max, String usage, String t) {
        if (a.size() < min || a.size() > max) throw new IllegalArgumentException(usage + " — " + t);
    }

    /** "stone,50%dirt" as its patterns, the weights (1 unless given) into {@code weights}. */
    private static Pattern[] entries(String spec, PatternParser.BlockResolver r, List<Double> weights) {
        List<Pattern> out = new ArrayList<>();
        for (String raw : PatternParser.splitTopLevel(spec)) {
            String part = raw.trim();
            if (part.isEmpty()) continue;
            double w = 1;
            Matcher m = WEIGHT.matcher(part);
            if (m.matches()) {
                w = Double.parseDouble(m.group(1));
                part = m.group(2).trim();
            }
            out.add(PatternParser.parse(part, r));
            if (weights != null) weights.add(w);
        }
        if (out.isEmpty()) throw new InputException("msg.parse.pattern.empty_list", "Empty list: " + spec, "spec", spec);
        return out.toArray(new Pattern[0]);
    }

    private static final java.util.regex.Pattern WEIGHT = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)%(.+)");

    /** The FAWE pattern {@code t} spells, or null when it isn't one of them. */
    static Pattern parse(String t, PatternParser.BlockResolver r) {
        String lower = t.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("#")) return null;
        if (lower.equals("#hotbar")) return new HotbarPattern(r);
        if (lower.equals("#darken")) return new ShadePattern(ShadePattern.Op.DARKEN, 0, 0, r);
        if (lower.equals("#lighten")) return new ShadePattern(ShadePattern.Op.LIGHTEN, 0, 0, r);
        if (lower.equals("#anglecolor") || lower.equals("#anglecolour")) return new ShadePattern(ShadePattern.Op.ANGLE, 0, 0, r);
        if (lower.indexOf('[') < 0) return null;

        if (lower.startsWith("#desaturate[")) {
            List<String> a = args(t);
            count(a, 1, 1, "#desaturate[percent]", t);
            return new ShadePattern(ShadePattern.Op.DESATURATE, 0, Math.max(0, Math.min(100, doubleArg(a.get(0), t))) / 100.0, r);
        }
        ShadePattern.Op tint = lower.startsWith("#saturate[") ? ShadePattern.Op.SATURATE
            : starts(lower, "#averagecolor[", "#averagecolour[") ? ShadePattern.Op.AVERAGE : null;
        if (tint != null) {
            List<String> a = args(t);
            int rgb;
            if (a.size() == 3 || a.size() == 4) {   // FAWE: [r][g][b][a], the alpha unused
                rgb = 0;
                for (int i = 0; i < 3; i++) {
                    int v = intArg(a.get(i), t);
                    if (v < 0 || v > 255) throw new InputException("msg.parse.pattern.color_s_parts_are", "A colour's parts are 0 to 255: " + t, "value", t);
                    rgb = (rgb << 8) | v;
                }
            } else if (a.size() == 1) {             // BP: any colour #color takes (ff0000, 255,0,0, red)
                int[] c = ColorPattern.rgb(a.get(0).trim().toLowerCase(Locale.ROOT));
                rgb = (c[0] << 16) | (c[1] << 8) | c[2];
            } else {
                throw new InputException("msg.parse.pattern.r_b_color", "#" + (tint == ShadePattern.Op.SATURATE ? "saturate" : "averagecolor")
                    + "[r][g][b] or [colour] — " + t, "pattern", (tint == ShadePattern.Op.SATURATE ? "saturate" : "averagecolor"), "text", t);
            }
            return new ShadePattern(tint, rgb, 0, r);
        }
        if (starts(lower, "#anglecolor[", "#anglecolour[")) {
            List<String> a = args(t);
            count(a, 0, 1, "#anglecolor[distance]", t);   // FAWE's sampling distance: BP samples the next columns
            return new ShadePattern(ShadePattern.Op.ANGLE, 0, 0, r);
        }

        if (starts(lower, "#gradient[", "#grad[")) {
            List<String> a = args(t);
            count(a, 2, 7, "#gradient[axis][list] ([from][to], [dither], [smooth|in|out], [cut])", t);
            String ax = a.get(0).trim().toLowerCase(Locale.ROOT);
            boolean reversed = ax.startsWith("-");
            if (reversed) ax = ax.substring(1);
            GradientPattern.Axis axis;
            double[] p1 = null, p2 = null;
            if (ax.startsWith("line:") || ax.startsWith("sphere:")) {
                String[] parts = ax.split(":");
                if (parts.length != 3) {
                    throw new InputException("msg.parse.pattern.gradient_points", "#gradient line and sphere take two points, line:x,y,z:x,y,z - " + t, "text", t);
                }
                p1 = point(parts[1], t);
                p2 = point(parts[2], t);
                ax = parts[0];
            }
            if (ax.equals("line") && p1 != null) axis = GradientPattern.Axis.LINE;
            else if (ax.equals("sphere") && p1 != null) axis = GradientPattern.Axis.SPHERE;
            else if (ax.equals("x")) axis = GradientPattern.Axis.X;
            else if (ax.equals("y")) axis = GradientPattern.Axis.Y;
            else if (ax.equals("z")) axis = GradientPattern.Axis.Z;
            else if (ax.equals("radial") || ax.equals("r")) axis = GradientPattern.Axis.RADIAL;
            else throw new InputException("msg.parse.pattern.gradient_axis_x_y_z_radial_y_high_low", "#gradient axis is x, y, z or radial (-y: high to low) - " + t, "text", t);
            List<String> rest = new ArrayList<>(a.subList(2, a.size()));
            boolean dither = false, cut = false;
            GradientPattern.Curve curve = GradientPattern.Curve.LINEAR;
            for (Iterator<String> it = rest.iterator(); it.hasNext(); ) {
                String flag = it.next().trim().toLowerCase(Locale.ROOT);
                if (flag.equals("dither") || flag.equals("d")) dither = true;
                else if (flag.equals("smooth")) curve = GradientPattern.Curve.SMOOTH;
                else if (flag.equals("in")) curve = GradientPattern.Curve.IN;
                else if (flag.equals("out")) curve = GradientPattern.Curve.OUT;
                else if (flag.equals("cut")) cut = true;
                else continue;
                it.remove();
            }
            if (rest.size() == 1 || rest.size() > 2) throw new InputException("msg.parse.pattern.gradient_range_needs_from", "#gradient range needs [from][to] - " + t, "text", t);
            Double from = rest.size() == 2 ? doubleArg(rest.get(0), t) : null;
            Double to = rest.size() == 2 ? doubleArg(rest.get(1), t) : null;
            return new GradientPattern(axis, reversed, entries(a.get(1), r, null), dither, from, to, p1, p2, curve, cut);
        }
        if (starts(lower, "#linear2d[", "#l2d[")) {
            List<String> a = args(t);
            count(a, 1, 3, "#linear2d[list][xscale][zscale]", t);
            return new LinearPattern(entries(a.get(0), r, null), LinearPattern.Mode.PLANE,
                a.size() > 1 ? intArg(a.get(1), t) : 1, 1, a.size() > 2 ? intArg(a.get(2), t) : 1);
        }
        if (starts(lower, "#linear3d[", "#l3d[")) {
            List<String> a = args(t);
            count(a, 1, 4, "#linear3d[list][xscale][yscale][zscale]", t);
            return new LinearPattern(entries(a.get(0), r, null), LinearPattern.Mode.SPACE,
                a.size() > 1 ? intArg(a.get(1), t) : 1, a.size() > 2 ? intArg(a.get(2), t) : 1, a.size() > 3 ? intArg(a.get(3), t) : 1);
        }
        if (starts(lower, "#linear[", "#l[")) {
            List<String> a = args(t);
            count(a, 1, 1, "#linear[list]", t);
            return new LinearPattern(entries(a.get(0), r, null), LinearPattern.Mode.SEQUENCE, 1, 1, 1);
        }
        if (lower.startsWith("#mask[")) {
            List<String> a = args(t);
            count(a, 2, 3, "#mask[mask][pattern][else pattern]", t);
            return new MaskedPattern(MaskParser.parse(WorldEditMasks.convert(a.get(0))), PatternParser.parse(a.get(1), r),
                a.size() > 2 ? PatternParser.parse(a.get(2), r) : null);
        }
        ShiftedPattern.Mode axis = starts(lower, "#!x[", "#nx[", "#nox[") ? ShiftedPattern.Mode.NO_X
            : starts(lower, "#!y[", "#ny[", "#noy[") ? ShiftedPattern.Mode.NO_Y
            : starts(lower, "#!z[", "#nz[", "#noz[") ? ShiftedPattern.Mode.NO_Z : null;
        if (axis != null) {
            List<String> a = args(t);
            count(a, 1, 1, "#!x[pattern]", t);
            return new ShiftedPattern(PatternParser.parse(a.get(0), r), axis, 0, 0, 0);
        }
        if (lower.startsWith("#offset[")) {
            List<String> a = args(t);
            count(a, 4, 4, "#offset[pattern][dx][dy][dz]", t);
            return new ShiftedPattern(PatternParser.parse(a.get(0), r), ShiftedPattern.Mode.OFFSET,
                intArg(a.get(1), t), intArg(a.get(2), t), intArg(a.get(3), t));
        }
        if (starts(lower, "#relative[", "#~[", "#r[", "#rel[")) {
            List<String> a = args(t);
            count(a, 1, 1, "#relative[pattern]", t);
            return new ShiftedPattern(PatternParser.parse(a.get(0), r), ShiftedPattern.Mode.RELATIVE, 0, 0, 0);
        }
        SpreadPattern.Mode spread = starts(lower, "#spread[", "#randomoffset[") ? SpreadPattern.Mode.RANDOM
            : lower.startsWith("#solidspread[") ? SpreadPattern.Mode.SOLID : null;
        if (spread != null) {
            List<String> a = args(t);
            if (a.size() != 2 && a.size() != 4) throw new InputException("msg.parse.pattern.spread_pattern_d_pattern_dx_dy_dz", "#spread[pattern][d] or [pattern][dx][dy][dz] — " + t, "text", t);
            int x = intArg(a.get(1), t);
            int y = a.size() == 4 ? intArg(a.get(2), t) : x;
            int z = a.size() == 4 ? intArg(a.get(3), t) : x;
            return new SpreadPattern(PatternParser.parse(a.get(0), r), spread, x, y, z);
        }
        if (lower.startsWith("#surfacespread[")) {
            List<String> a = args(t);
            count(a, 2, 2, "#surfacespread[pattern][moves]", t);
            return new SpreadPattern(PatternParser.parse(a.get(0), r), SpreadPattern.Mode.SURFACE, intArg(a.get(1), t), 0, 0);
        }
        if (starts(lower, "#typeswap[", "#ts[", "#swaptype[")) {
            List<String> a = args(t);
            count(a, 2, 2, "#typeswap[from][to]", t);
            return new TypeSwapPattern(a.get(0), a.get(1), r);
        }
        if (starts(lower, "#buffer2d[", "#buffer[")) {
            List<String> a = args(t);
            count(a, 1, 1, "#buffer[pattern]", t);
            return new BufferedPattern(PatternParser.parse(a.get(0), r), lower.startsWith("#buffer2d["));
        }
        NoisePickPattern.Kind noise = lower.startsWith("#simplex[") ? NoisePickPattern.Kind.SIMPLEX
            : lower.startsWith("#rmf[") ? NoisePickPattern.Kind.RIDGED
            : lower.startsWith("#voronoi[") ? NoisePickPattern.Kind.VORONOI
            // BP's own #perlin[0.05](a,b) has a ( after the scale; FAWE's has a second [
            : lower.matches("#perlin\\[[^\\]]*]\\[.*") ? NoisePickPattern.Kind.PERLIN : null;
        if (noise != null) {
            List<String> a = args(t);
            count(a, 2, 2, "#" + noise.name().toLowerCase(Locale.ROOT) + "[scale][list]", t);
            List<Double> w = new ArrayList<>();
            Pattern[] list = entries(a.get(1), r, w);
            double[] weights = new double[w.size()];
            for (int i = 0; i < weights.length; i++) weights[i] = w.get(i);
            return new NoisePickPattern(noise, doubleArg(a.get(0), t), list, weights);
        }
        return null;
    }
}
