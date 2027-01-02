package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.NoiseField;
import dev.buildpali.core.logic.edit.paint.Dither;
import dev.buildpali.core.logic.edit.paint.PaintPreset;
import dev.buildpali.core.logic.edit.FunctionValues;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.mask.MaskParser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * Built-in pattern functions ({@code name(args)}), providing one canonical spelling for every
 * BuildPali pattern beyond plain blocks, block tags, and random comma lists.
 *
 * <p>WorldEdit and FAWE pattern spellings are rejected by {@link PatternParser} with a hint
 * produced by {@link WorldEditPatterns}.</p>
 *
 * <p>Parts: names, named arguments and usage lines; {@link #call}, which builds each function's pattern; readers of
 * the noise, gradient, list, keep and state arguments; argument count and usage refusals.</p>
 */
public final class PatternFunctions {
    private PatternFunctions() {}

    /** Named arguments accepted after positional arguments for each function. */
    private static final Map<String, List<String>> NAMED_ARGS;
    static {
        Map<String, List<String>> m = new HashMap<>();
        m.put("noise", Arrays.asList("size", "seed"));
        m.put("gradient", Arrays.asList("from", "to", "dither", "blend", "curve", "cut"));
        m.put("cycle2d", Arrays.asList("x", "z"));
        m.put("cycle3d", Arrays.asList("x", "y", "z"));
        m.put("surfacepaint", Arrays.asList("seed", "depth", "shade"));
        NAMED_ARGS = Collections.unmodifiableMap(m);
    }

    /** The farthest {@code anglecolor(distance)} compares the ground. */
    private static final int MAX_SLOPE_DISTANCE = 64;

    /** FAWE's whole-clipboard pattern, left out on purpose: one cell would change cells outside the edit. */
    private static final Set<String> RESERVED = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "fullcopy"
    )));

    /** Canonical usage signatures shown in refusal messages and pattern syntax help. */
    public static final Map<String, String> USAGE;
    static {
        Map<String, String> u = new LinkedHashMap<>();
        u.put("same", "same()");
        u.put("hand", "hand([state])");
        u.put("offhand", "offhand([state])");
        u.put("pos1", "pos1([state])");
        u.put("slot", "slot(0..35[,[state]])");
        u.put("hotbar", "hotbar()");
        u.put("clipboard", "clipboard([x,y,z])");
        u.put("weight", "weight(ratio,pattern)");
        u.put("pick", "pick(pattern,...)");
        u.put("exact", "exact(pattern,...)");
        u.put("keep", "keep(block|#tag|[state])");
        u.put("nbt", "nbt(block,'{SNBT with $i}',i=1..20)");
        u.put("sign", "sign(block,'line 1',...,'line 4',i=1..20)");
        u.put("typeswap", "typeswap(from,to)");
        u.put("anystate", "anystate(block|#tag)");
        u.put("noise", "noise(simplex|perlin|ridged|voronoi,pattern...,size=blocks,seed=0)");
        u.put("scatter", "scatter(chance,pattern)");
        u.put("spaced", "spaced(distance,pattern)");
        u.put("spaced2d", "spaced2d(distance,pattern)");
        u.put("surfacelayer", "surfacelayer(depth,pattern)");
        u.put("surfacepaint", "surfacepaint(natural_hill|mossy_stone|sandstone_mesa,seed=,depth=,shade=compensate)");
        u.put("gradient", "gradient(axis,pattern...,from=,to=,dither=none|blue|bayer,blend=0..1,curve=,cut=)");
        u.put("spread", "spread(dx,dy,dz,pattern)");
        u.put("solidspread", "solidspread(dx,dy,dz,pattern)");
        u.put("surfacespread", "surfacespread(moves,pattern)");
        u.put("offset", "offset(displacement,pattern) / offset(dx,dy,dz,pattern)");
        u.put("randomoffset", "randomoffset(dx,dy,dz,pattern)");
        u.put("relative", "relative(pattern)");
        u.put("cycle", "cycle(pattern...)");
        u.put("cycle2d", "cycle2d(pattern...,x=1,z=1)");
        u.put("cycle3d", "cycle3d(pattern...,x=1,y=1,z=1)");
        u.put("once", "once(pattern)");
        u.put("once2d", "once2d(pattern)");
        u.put("ignore", "ignore(x|y|z,pattern)");
        u.put("if", "if(mask,then[,else])");
        u.put("height", "height(min..max,pattern,...)");
        u.put("expr", "expr(expression)");
        u.put("biome", "biome(name)");
        u.put("biomesurface", "biomesurface()");
        u.put("color", "color(hex|name|r,g,b)");
        u.put("lighten", "lighten()");
        u.put("darken", "darken()");
        u.put("anglecolor", "anglecolor([distance])");
        u.put("desaturate", "desaturate(amount)");
        u.put("saturate", "saturate(hex|name|r,g,b)");
        u.put("averagecolor", "averagecolor(hex|name|r,g,b)");
        USAGE = Collections.unmodifiableMap(u);
    }

    /** Returns {@code true} if {@code name} is an implemented or reserved pattern function name. */
    public static boolean isFunction(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return USAGE.containsKey(lower) || RESERVED.contains(lower);
    }

    /** Parses a single {@code name(argsText)} pattern call. */
    public static Pattern call(String name, String argsText, String token, PatternParser.BlockResolver r) {
        String fn = name.trim().toLowerCase(Locale.ROOT);
        if (RESERVED.contains(fn)) {
            throw new InputException("msg.parse.pattern.left_out",
                "'" + fn + "()' is left out: one cell would write outside the edit; /bp tool brush scatterclipboard places whole clipboards", "name", fn, "token", token);
        }
        if (!USAGE.containsKey(fn)) {
            throw new InputException("msg.parse.pattern.unknown_function",
                "Unknown pattern function '" + name + "()' in " + token, "name", name, "token", token);
        }

        if ("expr".equals(fn)) {   // its commas belong to the formula: min(x,z)
            if (argsText.trim().isEmpty()) throw usage(fn, token);
            return new ExpressionPattern(argsText.trim(), r);
        }

        if (NbtFunctions.isFunction(fn)) {
            List<Pattern> patterns = NbtFunctions.patterns(fn, argsText, token, r);
            return patterns.size() == 1 ? patterns.get(0) : RandomPattern.ofPatterns(patterns);
        }

        List<String> a = new ArrayList<>();
        Map<String, String> opt = new LinkedHashMap<>();
        List<String> allowedNamed = NAMED_ARGS.getOrDefault(fn, Collections.<String>emptyList());
        if (!argsText.trim().isEmpty()) {
            for (String s : MaskParser.splitTop(argsText, ',', false)) {
                String arg = s.trim();
                int eq = arg.indexOf('=');
                if (eq > 0 && !arg.substring(0, eq).contains("[") && !arg.substring(0, eq).contains("(")) {
                    String key = arg.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                    if (isIdentifier(key)) {
                        if (!allowedNamed.contains(key) || opt.put(key, arg.substring(eq + 1).trim()) != null) {
                            throw usage(fn, token);
                        }
                        continue;
                    }
                }
                if (!opt.isEmpty()) {
                    throw usage(fn, token);
                }
                a.add(arg);
            }
        }

        switch (fn) {
            case "same":
                requireCount(fn, a, 0, 0, token);
                return samePattern();
            case "hand":
            case "offhand":
            case "pos1": {
                requireCount(fn, a, 0, 1, token);
                return new HandPattern(HandPattern.Source.valueOf(fn.toUpperCase(Locale.ROOT)),
                    a.isEmpty() ? Collections.<String, String>emptyMap() : stateOnly(a.get(0), fn, token));
            }
            case "slot": {
                requireCount(fn, a, 1, 2, token);
                int slot = MaskFunctions.intArg(a.get(0), token);
                if (slot < 0 || slot >= HandPattern.SLOTS) throw usage(fn, token);
                return new HandPattern(slot, a.size() < 2 ? Collections.<String, String>emptyMap() : stateOnly(a.get(1), fn, token));
            }
            case "hotbar":
                requireCount(fn, a, 0, 0, token);
                return new HotbarPattern(r);
            case "clipboard": {
                if (a.isEmpty()) return new ClipboardPattern(null, null);
                requireCount(fn, a, 3, 3, token);
                return new ClipboardPattern(null, BlockPos3i.of(
                    MaskFunctions.intArg(a.get(0), token),
                    MaskFunctions.intArg(a.get(1), token),
                    MaskFunctions.intArg(a.get(2), token)));
            }
            case "weight": {
                requireCount(fn, a, 2, 2, token);
                double w = MaskFunctions.num(a.get(0), MaskFunctions.Quantity.FRACTION, token);
                if (w <= 0 || Double.isNaN(w) || Double.isInfinite(w)) {
                    throw new InputException("msg.parse.pattern.invalid_weight_pattern",
                        "Invalid weight in pattern: " + token, "part", token);
                }
                return PatternParser.parse(a.get(1), r);
            }
            case "pick": {
                if (a.isEmpty()) throw usage(fn, token);
                List<WeightedPattern.WeightedEntry> entries = new ArrayList<>();
                for (String entry : a) entries.addAll(parseEntries(entry, r));
                return new PickPattern(entries);
            }
            case "exact": {
                if (a.isEmpty()) throw usage(fn, token);
                List<WeightedPattern.WeightedEntry> entries = new ArrayList<>();
                for (String entry : a) entries.addAll(parseEntries(entry, r));
                for (WeightedPattern.WeightedEntry e : entries) cellByCell(e.getPattern(), fn);
                return new ExactPattern(entries);
            }
            case "keep":
                requireCount(fn, a, 1, 1, token);
                return parseKeep(a.get(0), r, token);
            case "typeswap":
                requireCount(fn, a, 2, 2, token);
                return new TypeSwapPattern(a.get(0), a.get(1), r);
            case "anystate":
                requireCount(fn, a, 1, 1, token);
                return parseAnystate(a.get(0), r);
            case "noise":
                return parseNoise(a, opt, r, token);
            case "scatter": {
                requireCount(fn, a, 2, 2, token);
                double chance = MaskFunctions.num(a.get(0), MaskFunctions.Quantity.FRACTION, token);
                if (chance < 0 || chance > 1 || Double.isNaN(chance)) {
                    throw new InputException("msg.parse.pattern.scatter_chance_range",
                        "Chance must be between 0 and 1: " + a.get(0), "value", a.get(0));
                }
                return new ScatterPattern(chance, PatternParser.parse(a.get(1), r));
            }
            case "spaced":
            case "spaced2d": {
                requireCount(fn, a, 2, 2, token);
                double distance = MaskFunctions.num(a.get(0), MaskFunctions.Quantity.PLAIN, token);
                if (!(distance >= 1 && distance <= SpacedPattern.MAX_DISTANCE)) throw usage(fn, token);
                return new SpacedPattern(distance, fn.equals("spaced2d"), PatternParser.parse(a.get(1), r));
            }
            case "surfacelayer": {
                requireCount(fn, a, 2, 2, token);
                int depth = MaskFunctions.intArg(a.get(0), token);
                if (depth < 1) throw usage(fn, token);
                return new SurfaceLayerPattern(depth, PatternParser.parse(a.get(1), r));
            }
            case "surfacepaint": {
                requireCount(fn, a, 1, 1, token);
                PaintPreset preset = PaintPreset.named(a.get(0).trim());
                if (preset == null) throw usage(fn, token);
                long seed = opt.containsKey("seed") ? MaskFunctions.intArg(opt.get("seed"), token) : 0L;
                int depth = opt.containsKey("depth") ? MaskFunctions.intArg(opt.get("depth"), token) : 1;
                if (depth < 1 || depth > 4) throw usage(fn, token);
                String shade = opt.getOrDefault("shade", "off").toLowerCase(Locale.ROOT);
                if (!shade.equals("off") && !shade.equals("compensate")) throw usage(fn, token);
                return new SurfacePaintPattern(preset, seed, depth, shade.equals("compensate"), r);
            }
            case "gradient":
                return parseGradient(a, opt, r, token);
            case "spread":
            case "randomoffset":
            case "solidspread": {
                if (a.size() != 2 && a.size() != 4) throw usage(fn, token);
                SpreadPattern.Mode mode = fn.equals("solidspread")
                    ? SpreadPattern.Mode.SOLID
                    : SpreadPattern.Mode.RANDOM;
                int dx = MaskFunctions.intArg(a.get(0), token);
                int dy = a.size() == 4 ? MaskFunctions.intArg(a.get(1), token) : dx;
                int dz = a.size() == 4 ? MaskFunctions.intArg(a.get(2), token) : dx;
                Pattern inner = cellByCell(PatternParser.parse(a.get(a.size() - 1), r), fn);
                return new SpreadPattern(inner, mode, dx, dy, dz);
            }
            case "surfacespread": {
                requireCount(fn, a, 2, 2, token);
                int moves = MaskFunctions.intArg(a.get(0), token);
                return new SpreadPattern(cellByCell(PatternParser.parse(a.get(1), r), fn), SpreadPattern.Mode.SURFACE, moves, 0, 0);
            }
            case "offset": {
                if (a.size() == 2) {
                    BlockPos3i d = FunctionValues.offset(a.get(0));
                    return new ShiftedPattern(PatternParser.parse(a.get(1), r), ShiftedPattern.Mode.OFFSET,
                        d.getX(), d.getY(), d.getZ());
                }
                requireCount(fn, a, 4, 4, token);
                return new ShiftedPattern(PatternParser.parse(a.get(3), r), ShiftedPattern.Mode.OFFSET,
                    MaskFunctions.intArg(a.get(0), token),
                    MaskFunctions.intArg(a.get(1), token),
                    MaskFunctions.intArg(a.get(2), token));
            }
            case "relative":
                requireCount(fn, a, 1, 1, token);
                return new ShiftedPattern(PatternParser.parse(a.get(0), r), ShiftedPattern.Mode.RELATIVE, 0, 0, 0);
            case "cycle": {
                if (a.isEmpty()) throw usage(fn, token);
                return new CyclePattern(parseList(a, r), CyclePattern.Mode.SEQUENCE, 1, 1, 1);
            }
            case "cycle2d": {
                if (a.isEmpty()) throw usage(fn, token);
                int x = opt.containsKey("x") ? MaskFunctions.intArg(opt.get("x"), token) : 1;
                int z = opt.containsKey("z") ? MaskFunctions.intArg(opt.get("z"), token) : 1;
                return new CyclePattern(parseList(a, r), CyclePattern.Mode.PLANE, x, 1, z);
            }
            case "cycle3d": {
                if (a.isEmpty()) throw usage(fn, token);
                int x = opt.containsKey("x") ? MaskFunctions.intArg(opt.get("x"), token) : 1;
                int y = opt.containsKey("y") ? MaskFunctions.intArg(opt.get("y"), token) : 1;
                int z = opt.containsKey("z") ? MaskFunctions.intArg(opt.get("z"), token) : 1;
                return new CyclePattern(parseList(a, r), CyclePattern.Mode.SPACE, x, y, z);
            }
            case "once":
                requireCount(fn, a, 1, 1, token);
                return new OncePattern(cellByCell(PatternParser.parse(a.get(0), r), fn), false);
            case "once2d":
                requireCount(fn, a, 1, 1, token);
                return new OncePattern(cellByCell(PatternParser.parse(a.get(0), r), fn), true);
            case "ignore": {
                requireCount(fn, a, 2, 2, token);
                String ax = a.get(0).toLowerCase(Locale.ROOT);
                ShiftedPattern.Mode mode = "x".equals(ax) ? ShiftedPattern.Mode.NO_X
                    : "y".equals(ax) ? ShiftedPattern.Mode.NO_Y
                    : "z".equals(ax) ? ShiftedPattern.Mode.NO_Z : null;
                if (mode == null) throw usage(fn, token);
                return new ShiftedPattern(cellByCell(PatternParser.parse(a.get(1), r), fn), mode, 0, 0, 0);
            }
            case "height": {
                if (a.isEmpty() || a.size() % 2 != 0) throw usage(fn, token);
                List<HeightPattern.Band> bands = new ArrayList<>();
                for (int i = 0; i < a.size(); i += 2) {
                    int dots = a.get(i).indexOf("..");
                    if (dots <= 0 || dots + 2 == a.get(i).length()) throw usage(fn, token);
                    int low;
                    int high;
                    try {
                        low = MaskFunctions.intArg(a.get(i).substring(0, dots), token);
                        high = MaskFunctions.intArg(a.get(i).substring(dots + 2), token);
                    } catch (RuntimeException notNumbers) {
                        throw usage(fn, token);
                    }
                    if (high < low) throw usage(fn, token);
                    bands.add(new HeightPattern.Band(low, high, PatternParser.parse(a.get(i + 1), r)));
                }
                return new HeightPattern(bands);
            }
            case "if": {
                requireCount(fn, a, 2, 3, token);
                return new MaskedPattern(
                    MaskParser.parse(a.get(0)),
                    PatternParser.parse(a.get(1), r),
                    a.size() > 2 ? PatternParser.parse(a.get(2), r) : null);
            }
            case "biome": {
                requireCount(fn, a, 1, 1, token);
                String id = a.get(0).trim();
                if (id.isEmpty()) throw usage(fn, token);
                String ns = PlatformBlockInfo.namespaced(id);
                if (!PlatformBlockInfo.get().biomeExists(ns)) {
                    throw new InputException("msg.parse.mask.unknown_biome", "Unknown biome: " + id, "biome", id);
                }
                return new BiomeApplyPattern(ns);
            }
            case "biomesurface":
                requireCount(fn, a, 0, 0, token);
                return new BiomePattern();
            case "color":
                return ColorPattern.fromRgb(parseRgb(a, fn, token), r);
            case "lighten":
                requireCount(fn, a, 0, 0, token);
                return new ShadePattern(ShadePattern.Op.LIGHTEN, 0, 0, r);
            case "darken":
                requireCount(fn, a, 0, 0, token);
                return new ShadePattern(ShadePattern.Op.DARKEN, 0, 0, r);
            case "anglecolor":
{
                requireCount(fn, a, 0, 1, token);
                int distance = a.isEmpty() ? 1 : MaskFunctions.intArg(a.get(0), token);
                if (distance < 1 || distance > MAX_SLOPE_DISTANCE) throw usage(fn, token);
                return new ShadePattern(ShadePattern.Op.ANGLE, 0, distance, r);
            }
            case "desaturate": {
                requireCount(fn, a, 1, 1, token);
                double amt = MaskFunctions.num(a.get(0), MaskFunctions.Quantity.FRACTION, token);
                double clamped = Math.max(0.0, Math.min(1.0, amt));
                return new ShadePattern(ShadePattern.Op.DESATURATE, 0, clamped, r);
            }
            case "saturate": {
                int[] c = parseRgb(a, fn, token);
                int rgb = (c[0] << 16) | (c[1] << 8) | c[2];
                return new ShadePattern(ShadePattern.Op.SATURATE, rgb, 0, r);
            }
            case "averagecolor": {
                int[] c = parseRgb(a, fn, token);
                int rgb = (c[0] << 16) | (c[1] << 8) | c[2];
                return new ShadePattern(ShadePattern.Op.AVERAGE, rgb, 0, r);
            }
            default:
                throw usage(fn, token);
        }
    }

    /** The {@code [facing=east]} of {@code hand([facing=east])}. */
    private static Map<String, String> stateOnly(String text, String fn, String token) {
        Matcher m = TYPE_AND_STATE.matcher(text);
        if (!m.matches() || !m.group(1).isEmpty() || m.group(2) == null) throw usage(fn, token);
        return writtenProperties(m.group(2));
    }

    /** One item of a list as its entries: {@code nbt(...,i=1..20)} is twenty of them, everything else one. */
    static List<WeightedPattern.WeightedEntry> parseEntries(String item, PatternParser.BlockResolver r) {
        String[] call = PatternParser.splitCall(PatternParser.unwrapOuterParens(item.trim()));
        if (call == null || !NbtFunctions.isFunction(call[0])) return Collections.singletonList(parseWeightedEntry(item, r));
        List<WeightedPattern.WeightedEntry> out = new ArrayList<>();
        for (Pattern pattern : NbtFunctions.patterns(call[0], call[1], item.trim(), r)) {
            out.add(new WeightedPattern.WeightedEntry(pattern, 1.0));
        }
        return out;
    }

    /** One item of a list with its {@code weight(ratio,pattern)}, 1 when it has none. */
    static WeightedPattern.WeightedEntry parseWeightedEntry(String item, PatternParser.BlockResolver r) {
        String s = PatternParser.unwrapOuterParens(item.trim());
        String[] callParts = PatternParser.splitCall(s);
        if (callParts != null && "weight".equalsIgnoreCase(callParts[0])) {
            List<String> args = MaskParser.splitTop(callParts[1], ',', false);
            if (args.size() != 2) throw usage("weight", s);
            double w = MaskFunctions.num(args.get(0), MaskFunctions.Quantity.FRACTION, s);
            if (w <= 0 || Double.isNaN(w) || Double.isInfinite(w)) {
                throw new InputException("msg.parse.pattern.invalid_weight_pattern",
                    "Invalid weight in pattern: " + s, "part", s);
            }
            return new WeightedPattern.WeightedEntry(PatternParser.parse(args.get(1), r), w);
        }
        return new WeightedPattern.WeightedEntry(PatternParser.parse(item, r), 1.0);
    }

    /** Keeps the block that is there; the identity pattern returned by {@code same()}. */
    static Pattern samePattern() {
        return new Pattern() {
            @Override public String getId() { return "same"; }
            @Override public boolean readsCurrentBlock() { return true; }
            @Override public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
                return currentBlock;
            }
            @Override public String toString() { return "same()"; }
        };
    }

    private static Pattern parseNoise(List<String> a, Map<String, String> opt,
                                      PatternParser.BlockResolver r, String token) {
        if (a.size() < 2) throw usage("noise", token);
        NoiseField noise = MaskFunctions.noiseField(a.get(0), opt, token);
        if (noise == null) throw usage("noise", token);

        List<WeightedPattern.WeightedEntry> entries = new ArrayList<>();
        for (String entry : a.subList(1, a.size())) entries.addAll(parseEntries(entry, r));
        Pattern[] patterns = new Pattern[entries.size()];
        double[] weights = new double[entries.size()];
        for (int i = 0; i < weights.length; i++) {
            patterns[i] = entries.get(i).getPattern();
            weights[i] = entries.get(i).getWeight();
        }
        return new NoisePickPattern(noise, patterns, weights);
    }

    private static Pattern parseGradient(List<String> a, Map<String, String> opt,
                                         PatternParser.BlockResolver r, String token) {
        if (a.size() < 2) throw usage("gradient", token);
        String ax = a.get(0).trim().toLowerCase(Locale.ROOT);
        boolean reversed = ax.startsWith("-");
        String core = reversed ? ax.substring(1).trim() : ax;

        GradientPattern.Axis axis;
        double[] p1 = null;
        double[] p2 = null;
        if ((core.startsWith("line(") || core.startsWith("sphere(")) && core.endsWith(")")) {
            boolean line = core.startsWith("line(");
            String inner = core.substring(line ? "line(".length() : "sphere(".length(), core.length() - 1);
            List<String> nums = MaskParser.splitTop(inner, ',', false);
            if (nums.size() != 6) {
                throw new InputException("msg.parse.pattern.gradient_points",
                    "line() and sphere() gradient axes take 6 coordinates: line(x1,y1,z1,x2,y2,z2) — " + token,
                    "text", token);
            }
            p1 = new double[]{
                MaskFunctions.doubleArg(nums.get(0), token),
                MaskFunctions.doubleArg(nums.get(1), token),
                MaskFunctions.doubleArg(nums.get(2), token)};
            p2 = new double[]{
                MaskFunctions.doubleArg(nums.get(3), token),
                MaskFunctions.doubleArg(nums.get(4), token),
                MaskFunctions.doubleArg(nums.get(5), token)};
            axis = line ? GradientPattern.Axis.LINE : GradientPattern.Axis.SPHERE;
        } else if ("x".equals(core)) axis = GradientPattern.Axis.X;
        else if ("y".equals(core)) axis = GradientPattern.Axis.Y;
        else if ("z".equals(core)) axis = GradientPattern.Axis.Z;
        else if ("radial".equals(core) || "r".equals(core)) axis = GradientPattern.Axis.RADIAL;
        else if ("path".equals(core)) {
            if (!(r instanceof PatternParser.PathResolver)) {
                throw new InputException("msg.parse.pattern.gradient_path_only",
                    "gradient(path,...) runs along a path: use it with /bp generate path line — " + token, "text", token);
            }
            axis = GradientPattern.Axis.PATH;
        }
        else {
            throw new InputException("msg.parse.pattern.gradient_axis_x_y_z_radial_y_high_low",
                "Gradient axis must be x, y, z, radial, line(...), sphere(...), or path — " + token, "text", token);
        }

        Pattern[] stops = parseList(a.subList(1, a.size()), r);

        Double from = opt.containsKey("from") ? MaskFunctions.doubleArg(opt.get("from"), token) : null;
        if (axis == GradientPattern.Axis.PATH && from != null) throw usage("gradient", token);
        Double to = opt.containsKey("to") ? MaskFunctions.doubleArg(opt.get("to"), token) : null;
        if ((from == null) != (to == null)) {
            throw new InputException("msg.parse.pattern.gradient_range_needs_both_ends",
                "A gradient range needs both from= and to=");
        }

        double blend = opt.containsKey("blend") ? MaskFunctions.num(opt.get("blend"), MaskFunctions.Quantity.FRACTION, token) : 1;
        // a blend alone asks for mixing too
        Dither dither = opt.containsKey("dither") ? Dither.of(opt.get("dither"))
            : opt.containsKey("blend") ? Dither.BLUE : Dither.NONE;
        if (dither == null || !(blend > 0 && blend <= 1)) throw usage("gradient", token);

        GradientPattern.Curve curve = GradientPattern.Curve.LINEAR;
        if (opt.containsKey("curve")) {
            String c = opt.get("curve").trim().toLowerCase(Locale.ROOT);
            if ("linear".equals(c)) curve = GradientPattern.Curve.LINEAR;
            else if ("smooth".equals(c)) curve = GradientPattern.Curve.SMOOTH;
            else if ("in".equals(c)) curve = GradientPattern.Curve.IN;
            else if ("out".equals(c)) curve = GradientPattern.Curve.OUT;
            else throw usage("gradient", token);
        }

        boolean cut = false;
        if (opt.containsKey("cut")) {
            String ct = opt.get("cut").trim().toLowerCase(Locale.ROOT);
            if ("true".equals(ct)) cut = true;
            else if ("false".equals(ct)) cut = false;
            else throw usage("gradient", token);
        }

        return new GradientPattern(axis, reversed, stops, dither, blend, from, to, p1, p2, curve, cut,
            axis == GradientPattern.Axis.PATH ? (PatternParser.PathResolver) r : null);
    }

    private static Pattern[] parseList(List<String> args, PatternParser.BlockResolver r) {
        List<Pattern> out = new ArrayList<>();
        for (String arg : args) {
            for (WeightedPattern.WeightedEntry e : parseEntries(arg, r)) out.add(e.getPattern());
        }
        return out.toArray(new Pattern[0]);
    }

    private static Pattern parseKeep(String spec, PatternParser.BlockResolver r, String token) {
        if (spec.trim().startsWith("#")) {
            List<Pattern> each = new ArrayList<>();
            for (Block type : PatternParser.tagBlocks(spec.trim().substring(1).trim(), r)) {
                each.add(new TypeOrStateApplyPattern(type, Collections.emptyMap()));
            }
            return RandomPattern.ofPatterns(each);
        }
        Matcher m = TYPE_AND_STATE.matcher(spec.trim());
        if (spec.trim().isEmpty() || !m.matches() || (m.group(1).isEmpty() && m.group(2) == null)) {
            throw new InputException("msg.parse.pattern.needs_block_state_spruce_stairs_facing_n",
                "keep() needs a block and/or a state: keep(spruce_stairs), keep([facing=north]) — " + token);
        }
        Block type = m.group(1).isEmpty() ? null : PatternParser.placed(r.resolve(m.group(1)), "");
        if (!m.group(1).isEmpty() && type == null) {
            throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + m.group(1), "block", m.group(1));
        }
        return new TypeOrStateApplyPattern(type, writtenProperties(m.group(2)));
    }

    /** {@code facing=north,half=top} as a map (null: none); each state needs its value. */
    private static Map<String, String> writtenProperties(String body) {
        Map<String, String> props = new LinkedHashMap<>();
        if (body != null) {
            for (String kv : body.split(",")) {
                int eq = kv.indexOf('=');
                if (eq <= 0 || eq == kv.length() - 1) {
                    throw new InputException("msg.parse.mask.bad_block_property_want_name_value",
                        "Bad block property '" + kv.trim() + "' (want name=value)", "pair", kv.trim());
                }
                props.put(kv.substring(0, eq).trim().toLowerCase(Locale.ROOT),
                          kv.substring(eq + 1).trim().toLowerCase(Locale.ROOT));
            }
        }
        return props;
    }

    private static Pattern parseAnystate(String target, PatternParser.BlockResolver r) {
        String s = target.trim();
        if (s.startsWith("#")) {
            String rawTag = s.substring(1).trim();
            String ns = PlatformBlockInfo.namespaced(rawTag);
            PlatformBlockInfo info = PlatformBlockInfo.get();
            if (rawTag.isEmpty() || !info.tagExists(ns)) {
                throw new InputException("msg.parse.mask.unknown_block_tag", "Unknown block tag: " + s, "tag", s);
            }
            List<Block> blocks = new ArrayList<>();
            for (String id : info.tagBlocks(ns)) {
                blocks.addAll(allStatesOf(id, r));
            }
            if (blocks.isEmpty()) {
                throw new InputException("msg.parse.pattern.block_tag_holds_no_blocks",
                    "Block tag " + s + " holds no blocks", "spec", s);
            }
            return new RandomPattern(blocks);
        }
        return new RandomPattern(allStatesOf(s, r));
    }

    static List<Block> allStatesOf(String id, PatternParser.BlockResolver r) {
        if (id == null || id.isEmpty()) {
            throw new InputException("msg.parse.pattern.needs_block_oak_log",
                "anystate() needs a block: anystate(oak_log)");
        }
        Block base = r.resolve(id);
        if (base == null) {
            throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + id, "block", id);
        }
        Matcher target = TYPE_AND_STATE.matcher(id);
        if (!target.matches() || target.group(1).isEmpty()) {
            throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + id, "block", id);
        }
        Map<String, String> required = writtenProperties(target.group(2));
        List<Map<String, String>> states = PlatformBlockInfo.get().allStates(PlatformBlockInfo.namespaced(base.getId()));
        List<Block> out = new ArrayList<>();
        for (Map<String, String> state : states) {
            if (!state.entrySet().containsAll(required.entrySet())) continue;
            Block b = base;
            for (Map.Entry<String, String> p : state.entrySet()) {
                b = b.withProperty(p.getKey(), p.getValue());
            }
            out.add(b);
        }
        if (out.isEmpty()) {
            if (!states.isEmpty()) {
                throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + id, "block", id);
            }
            out.add(base);
        }
        return out;
    }

    private static int[] parseRgb(List<String> a, String fn, String token) {
        if (a.size() == 1) {
            return ColorPattern.rgb(a.get(0).trim().toLowerCase(Locale.ROOT));
        }
        if (a.size() == 3) {
            int[] c = {
                MaskFunctions.intArg(a.get(0), token),
                MaskFunctions.intArg(a.get(1), token),
                MaskFunctions.intArg(a.get(2), token)
            };
            for (int v : c) {
                if (v < 0 || v > 255) {
                    throw new InputException("msg.parse.pattern.color_s_parts_are",
                        "A colour's parts are 0 to 255: " + token, "value", token);
                }
            }
            return c;
        }
        throw usage(fn, token);
    }

    private static boolean isIdentifier(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_')) return false;
        }
        return true;
    }

    private static void requireCount(String fn, List<String> a, int min, int max, String token) {
        if (a.size() < min || a.size() > max) throw usage(fn, token);
    }

    /** Refuses a pattern that counts its cells inside {@code fn}, which asks for some cells several times or for none. */
    private static Pattern cellByCell(Pattern inner, String fn) {
        if (inner.needsAllCells()) {
            throw new InputException("msg.parse.pattern.exact_inside",
                "exact(...) counts the cells it fills, so it cannot be inside " + fn + "(...)", "function", fn);
        }
        return inner;
    }

    static InputException usage(String fn, String token) {
        String usage = USAGE.get(fn);
        return new InputException("msg.parse.pattern.function_usage",
            "Write it " + usage + " — " + token, "usage", usage, "token", token);
    }

    private static final java.util.regex.Pattern TYPE_AND_STATE = java.util.regex.Pattern.compile(
        "([a-z0-9_.:/-]*)(?:\\[([^\\]]*)])?", java.util.regex.Pattern.CASE_INSENSITIVE);
}
