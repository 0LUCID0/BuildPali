package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.core.logic.edit.FunctionValues;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import dev.buildpali.core.logic.edit.NoiseField;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The masks written as functions, {@code name(args)}, so every mask that is not a block, a tag or logic has one
 * spelling with its arguments in order and ranges as Minecraft writes them ({@code 1..3}).
 * Parts:
 * <ul>
 *   <li>{@link #call}: the functions, their usage lines and their named arguments ({@code size=16}, always last);</li>
 *   <li>named masks without arguments ({@code solid()}, {@code surface()} ...);</li>
 *   <li>argument readers: masks, numbers, ranges ({@code 3}, {@code 1..3}, {@code 3..}, {@code ..3});</li>
 *   <li>units: a bare number is the value's own unit (a fraction 0..1, degrees), and {@code percent()},
 *       {@code deg()}, {@code rad()}, {@code slope()} say which unit a number is written in.</li>
 * </ul>
 * WorldEdit's and FAWE's spellings of the same masks are rewritten into these by {@link WorldEditMasks}.
 */
public final class MaskFunctions {
    private MaskFunctions() {}

    /** What a number measures, so a unit function can be checked against it. */
    public enum Quantity { PLAIN, FRACTION, ANGLE }

    /** Blocks across one noise blob when {@code size=} is not given. */
    public static final double DEFAULT_NOISE_SIZE = 16;

    /** The named arguments each function takes (written {@code name=value} after the others). */
    private static final Map<String, List<String>> NAMED_ARGS = Collections.singletonMap("noise", Arrays.asList("size", "seed"));

    /** Every function with how it is called, for the refusal message and the help; ordered as the help lists them. */
    public static final Map<String, String> USAGE;
    static {
        Map<String, String> u = new LinkedHashMap<>();
        for (String n : new String[]{"notair", "solid", "fullcube", "air", "surface", "wall", "underground", "region",
                                     "natural", "ores", "logs", "leaves", "liquid", "hotbar", "clipboard"}) {
            u.put(n, n + "()");
        }
        u.put("y", "y(min..max)");
        u.put("axis", "axis(x|y|z)");
        u.put("above", "above(mask)");
        u.put("below", "below(mask)");
        u.put("within", "within(position,radius)");
        u.put("offset", "offset(displacement,mask) / offset(x,y,z,mask)");
        u.put("touching", "touching(mask[,min..max])");
        u.put("beside", "beside(mask[,min..max])");
        u.put("around", "around(mask[,min..max])");
        u.put("near", "near(mask,distance)");
        u.put("chance", "chance(0..1)");
        u.put("biome", "biome(name)");
        u.put("angle", "angle(min..max[,exposed])");
        u.put("bend", "bend(min..max[,exposed])");
        u.put("peaks", "peaks(min..max[,exposed])");
        u.put("pits", "pits(min..max[,exposed])");
        u.put("surfaceangle", "surfaceangle(min..max[,size])");
        u.put("noise", "noise(simplex|perlin|ridged|voronoi,min..max[,size=blocks,seed=0])");
        u.put("brightness", "brightness(min..max[,sky])");
        u.put("radius", "radius(min..max)");
        u.put("expr", "expr(expression)");
        u.put("regex", "regex('pattern')");
        USAGE = Collections.unmodifiableMap(u);
    }

    /** Whether {@code name} is one of the functions (case ignored). */
    public static boolean isFunction(String name) {
        return name != null && USAGE.containsKey(name.toLowerCase(Locale.ROOT));
    }

    /** {@code name(argsText)}, written as {@code token}. */
    public static Mask call(String name, String argsText, String token) {
        String fn = name.trim().toLowerCase(Locale.ROOT);
        if (!USAGE.containsKey(fn)) {
            throw new InputException("msg.parse.mask.unknown_function", "Unknown mask function '" + name + "()' in " + token,
                "name", name, "token", token);
        }
        // expr(...) takes a raw math expression whose internals (e.g. min(x,z)) may contain commas
        if ("regex".equals(fn)) return BlockIdRegexMask.parse(argsText);
        if ("expr".equals(fn)) {
            String expr = argsText.trim();
            if (expr.isEmpty()) throw usage(fn, token);
            return new ExpressionMask(expr);
        }
        List<String> a = new ArrayList<>();
        Map<String, String> opt = new LinkedHashMap<>();
        List<String> names = NAMED_ARGS.getOrDefault(fn, Collections.<String>emptyList());
        if (!argsText.trim().isEmpty()) {
            for (String s : MaskParser.splitTop(argsText, ',', false)) {
                String arg = s.trim();
                int eq = arg.indexOf('=');
                String key = eq > 0 ? arg.substring(0, eq).trim().toLowerCase(Locale.ROOT) : "";
                if (names.contains(key)) {
                    if (opt.put(key, arg.substring(eq + 1).trim()) != null) throw usage(fn, token);
                } else if (!opt.isEmpty()) {
                    throw usage(fn, token);   // a named argument comes after the others
                } else {
                    a.add(arg);
                }
            }
        }
        Mask named = named(fn);
        if (named != null) {
            requireCount(fn, a, 0, 0, token);
            return named;
        }
        switch (fn) {
            case "axis": {
                requireCount(fn, a, 1, 1, token);
                int axis = "xyz".indexOf(a.get(0).toLowerCase(Locale.ROOT));
                if (a.get(0).length() != 1 || axis < 0) throw usage(fn, token);
                return new AxisMask(axis);
            }
            case "y": {
                requireCount(fn, a, 1, 1, token);
                int[] r = intRange(a.get(0), Integer.MIN_VALUE, Integer.MAX_VALUE, token);
                if (r[0] > r[1]) throw usage(fn, token);
                return Masks.heightRange(r[0], r[1]);
            }
            case "above":
                requireCount(fn, a, 1, 1, token);
                return new OffsetMask(0, -1, 0, MaskParser.parse(a.get(0)));   // the block below matches
            case "below":
                requireCount(fn, a, 1, 1, token);
                return new OffsetMask(0, 1, 0, MaskParser.parse(a.get(0)));
            case "within": {
                requireCount(fn, a, 2, 2, token);
                BlockPos3i center = FunctionValues.position(a.get(0));
                double radius = FunctionValues.number(a.get(1));
                if (radius < 0) throw usage(fn, token);
                String written = "within(position(" + center.getX() + "," + center.getY() + "," + center.getZ() + ")," + formatNum(radius) + ")";
                return new Mask() {
                    @Override public boolean test(BlockPos3i pos, String id) { return FunctionValues.distance(pos, center) <= radius; }
                    @Override public String toString() { return written; }
                };
            }
            case "offset":
                if (a.size() == 2) {
                    BlockPos3i d = FunctionValues.offset(a.get(0));
                    return new OffsetMask(d.getX(), d.getY(), d.getZ(), MaskParser.parse(a.get(1)));
                }
                requireCount(fn, a, 4, 4, token);
                return new OffsetMask(intArg(a.get(0), token), intArg(a.get(1), token), intArg(a.get(2), token),
                    MaskParser.parse(a.get(3)));
            case "touching":
            case "beside":
            case "around": {
                requireCount(fn, a, 1, 2, token);
                AdjacentMask.Reach reach = AdjacentMask.Reach.of(fn);
                int[] r = a.size() > 1 ? intRange(a.get(1), 0, reach.cells, token) : new int[]{1, reach.cells};
                return new AdjacentMask(MaskParser.parse(a.get(0)), r[0], r[1], reach);
            }
            case "near": {
                requireCount(fn, a, 2, 2, token);
                double distance = doubleArg(a.get(1), token);
                if (!(distance >= 1 && distance <= NearMask.MAX_DISTANCE)) throw usage(fn, token);
                return new NearMask(MaskParser.parse(a.get(0)), distance);
            }
            case "chance":
            {
                requireCount(fn, a, 1, 1, token);
                double share = num(a.get(0), Quantity.FRACTION, token);
                if (share < 0 || share > 1) throw usage(fn, token);   // chance(50) is 50 times too much: percent(50)
                return new PercentMask(share * 100);
            }
            case "biome": {
                requireCount(fn, a, 1, 1, token);
                String biome = PlatformBlockInfo.namespaced(a.get(0));
                if (!PlatformBlockInfo.get().biomeExists(biome)) {
                    throw new InputException("msg.parse.mask.unknown_biome", "Unknown biome: " + a.get(0), "biome", a.get(0));
                }
                return new BiomeMask(biome);
            }
            case "angle":
            case "bend":
            case "peaks":
            case "pits": {
                requireCount(fn, a, 1, 2, token);
                boolean exposed = a.size() > 1;
                if (exposed && !a.get(1).equalsIgnoreCase("exposed")) throw usage(fn, token);
                // angle() is a slope in degrees; bend() how much the slope changes, peaks() and pits() how far
                // the ground falls or rises to both sides: plain numbers, and for those two never below 0
                boolean angle = fn.equals("angle");
                double[] r = numRange(a.get(0), angle ? Quantity.ANGLE : Quantity.PLAIN, token);
                if (fn.equals("peaks") || fn.equals("pits")) {
                    if (Double.isNaN(r[0])) r[0] = 0;
                    if (Double.isNaN(r[1])) r[1] = Double.POSITIVE_INFINITY;
                    if (r[0] < 0) throw usage(fn, token);
                }
                if (Double.isNaN(r[0]) || Double.isNaN(r[1])) throw usage(fn, token);
                double lo = angle ? Math.tan(Math.toRadians(r[0])) : r[0];
                double hi = angle ? Math.tan(Math.toRadians(r[1])) : r[1];
                return new SlopeMask(SlopeMask.Kind.valueOf(fn.toUpperCase(Locale.ROOT)), lo, hi, exposed);
            }
            case "surfaceangle": {
                requireCount(fn, a, 1, 2, token);
                double[] r = numRange(a.get(0), Quantity.ANGLE, token);
                if (Double.isNaN(r[0]) || Double.isNaN(r[1])) throw usage(fn, token);
                return new SurfaceAngleMask(r[0], r[1],
                    a.size() > 1 ? intArg(a.get(1), token) : 1);
            }
            case "noise": {
                requireCount(fn, a, 2, 2, token);
                double[] r = numRange(a.get(1), Quantity.FRACTION, token);
                double lo = Double.isNaN(r[0]) ? 0 : r[0];
                double hi = Double.isNaN(r[1]) ? 1 : r[1];
                NoiseField noise = noiseField(a.get(0), opt, token);
                if (noise == null || lo < 0 || hi > 1 || lo > hi) throw usage(fn, token);
                return new NoiseMask(noise, lo, hi);
            }
            case "brightness": {
                requireCount(fn, a, 1, 2, token);
                boolean sky = a.size() > 1;
                if (sky && !a.get(1).equalsIgnoreCase("sky")) throw usage(fn, token);
                int[] r = intRange(a.get(0), 0, 15, token);
                return new BrightnessMask(r[0], r[1], sky);
            }
            case "radius": {
                requireCount(fn, a, 1, 1, token);
                String[] r = range(a.get(0), token);
                if (r[0].isEmpty() || r[1].isEmpty()) throw usage(fn, token);
                return new RadiusMask(intArg(r[0], token), intArg(r[1], token));
            }
            default:
                throw usage(fn, token);
        }
    }

    /** The noise {@code kind} with {@code size=} and {@code seed=}, for the mask and the pattern; null when one is wrong. */
    public static NoiseField noiseField(String kind, Map<String, String> opt, String token) {
        NoiseField.Kind k = NoiseField.Kind.of(kind);
        double size = opt.containsKey("size") ? num(opt.get("size"), Quantity.PLAIN, token) : DEFAULT_NOISE_SIZE;
        if (k == null || !(size > 0) || Double.isInfinite(size)) return null;
        return new NoiseField(k, size, opt.containsKey("seed") ? intArg(opt.get("seed"), token) : 0);
    }

    /** The masks named without arguments, or null when {@code fn} is not one. */
    private static Mask named(String fn) {
        switch (fn) {
            case "notair": return Mask.NON_AIR;
            case "air": return Mask.AIR_ONLY;
            case "solid":
                return new Mask() {
                    @Override public boolean test(BlockPos3i pos, String blockId) {
                        return blockId != null && PlatformBlockInfo.get().isSolid(PlatformBlockInfo.namespaced(blockId));
                    }
                    @Override public boolean needsOnlyTheBlockId() { return true; }
                    @Override public String toString() { return "solid()"; }
                };
            case "fullcube":
                return new Mask() {
                    @Override public boolean test(BlockPos3i pos, String blockId) {
                        return blockId != null && PlatformBlockInfo.get().isFullCube(PlatformBlockInfo.namespaced(blockId));
                    }
                    @Override public boolean needsOnlyTheBlockId() { return true; }
                    @Override public String toString() { return "fullcube()"; }
                };
            case "surface": return new SurfaceMask(SurfaceMask.Exposure.ANY);
            case "wall": return new SurfaceMask(SurfaceMask.Exposure.SIDE);
            case "underground": return new SurfaceMask(SurfaceMask.Exposure.NONE);
            case "region": return new SelectionRegionMask();
            case "hotbar": return new HotbarMask();
            case "clipboard": return new ClipboardMask();
            case "liquid": return new BlockMask("water", "lava", "flowing_water", "flowing_lava") {
                @Override public String toString() { return "liquid()"; }
            };
            case "natural":
                return new DynamicTagMask(fn,
                    Arrays.asList("c:natural_stones", "minecraft:base_stone_overworld", "minecraft:dirt", "minecraft:sand"),
                    "stone", "dirt", "grass_block", "sand", "gravel", "granite", "diorite", "andesite", "deepslate");
            case "ores":
                return new DynamicTagMask(fn,
                    Arrays.asList("c:ores", "c:ores_in_ground", "minecraft:ores"),
                    "coal_ore", "iron_ore", "gold_ore", "diamond_ore", "emerald_ore", "lapis_ore", "redstone_ore",
                    "copper_ore", "deepslate_coal_ore", "deepslate_iron_ore", "deepslate_gold_ore",
                    "deepslate_diamond_ore", "deepslate_emerald_ore", "deepslate_lapis_ore",
                    "deepslate_redstone_ore", "deepslate_copper_ore", "nether_gold_ore", "nether_quartz_ore",
                    "ancient_debris");
            case "logs":
                return new DynamicTagMask(fn,
                    Arrays.asList("minecraft:logs", "c:logs", "minecraft:logs_that_burn"),
                    "oak_log", "spruce_log", "birch_log", "jungle_log", "acacia_log", "dark_oak_log",
                    "mangrove_log", "cherry_log", "crimson_stem", "warped_stem");
            case "leaves":
                return new DynamicTagMask(fn,
                    Arrays.asList("minecraft:leaves", "c:leaves"),
                    "oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves", "acacia_leaves",
                    "dark_oak_leaves", "mangrove_leaves", "cherry_leaves", "azalea_leaves", "flowering_azalea_leaves");
            default: return null;
        }
    }

    /**
     * {@code a..b} as its two ends ({@code ""} where open); a single value {@code a} is {@code a..a}. Decimals keep
     * their one dot, so {@code 0.5..1.5} splits at the "..".
     */
    static String[] range(String s, String token) {
        String t = s.trim();
        int dots = topDots(t);
        if (dots < 0) return new String[]{t, t};
        String lo = t.substring(0, dots).trim();
        String hi = t.substring(dots + 2).trim();
        if (lo.isEmpty() && hi.isEmpty()) {
            throw new InputException("msg.parse.mask.not_number", "Not a number: '" + s + "' in " + token, "value", s, "token", token);
        }
        return new String[]{lo, hi};
    }

    /** Where the {@code ..} of a range is, outside brackets ({@code deg(30)..deg(45)}), or -1. */
    private static int topDots(String t) {
        int depth = 0;
        for (int i = 0; i + 1 < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch == '(' || ch == '[') depth++;
            else if (ch == ')' || ch == ']') depth--;
            else if (depth == 0 && ch == '.' && t.charAt(i + 1) == '.') return i;
        }
        return -1;
    }

    /**
     * A number in the value's own unit: plain ({@code 0.3}, {@code 30}) or written in a unit ({@code percent(30)},
     * {@code deg(30)}, {@code rad(0.52)}, {@code slope(0.5)}) that this kind of value takes.
     */
    public static double num(String s, Quantity q, String token) {
        return FunctionValues.number(s, atom -> {
            int open = atom.indexOf('(');
            if (open <= 0 || !isUnit(atom.substring(0, open))) return null;
            String name = atom.substring(0, open);
            double value = doubleArg(atom.substring(open + 1, atom.length() - 1), token);
            return unit(name, value, q, atom, token);
        });
    }

    /** {@code value} written in {@code unit}, as the value's own unit; refused when the unit does not fit. */
    private static boolean isUnit(String name) {
        switch (name.trim().toLowerCase(Locale.ROOT)) {
            case "percent": case "deg": case "rad": case "slope": return true;
            default: return false;
        }
    }

    private static double unit(String unit, double value, Quantity q, String s, String token) {
        switch (unit.trim().toLowerCase(Locale.ROOT)) {
            case "percent": if (q == Quantity.FRACTION) return value / 100.0; break;
            case "deg": if (q == Quantity.ANGLE) return value; break;
            case "rad": if (q == Quantity.ANGLE) return Math.toDegrees(value); break;
            case "slope": if (q == Quantity.ANGLE) return Math.toDegrees(Math.atan(value)); break;
            default: break;
        }
        throw new InputException("msg.parse.mask.unit_not_here", "'" + s.trim() + "' is not a unit this value takes, in " + token
            + ": shares take percent(), angles deg(), rad(), slope()",
            "value", s.trim(), "token", token);
    }

    /**
     * A range of numbers ({@code a..b}, {@code a..}, {@code ..b}, or one value), each end plain or in a unit, or the
     * whole range in one unit ({@code percent(30..70)}); an open end is NaN.
     */
    static double[] numRange(String s, Quantity q, String token) {
        String t = s.trim();
        int open = t.indexOf('(');
        if (topDots(t) < 0 && open > 0 && t.endsWith(")") && t.indexOf("..") > open && isUnit(t.substring(0, open))) {
            String unitName = t.substring(0, open);
            String[] r = range(t.substring(open + 1, t.length() - 1), token);
            return new double[]{
                r[0].isEmpty() ? Double.NaN : unit(unitName, doubleArg(r[0], token), q, s, token),
                r[1].isEmpty() ? Double.NaN : unit(unitName, doubleArg(r[1], token), q, s, token)};
        }
        String[] r = range(t, token);
        return new double[]{r[0].isEmpty() ? Double.NaN : num(r[0], q, token), r[1].isEmpty() ? Double.NaN : num(r[1], q, token)};
    }

    /** A whole-number range with its open ends filled from {@code min} and {@code max}. */
    static int[] intRange(String s, int min, int max, String token) {
        String[] r = range(s, token);
        return new int[]{r[0].isEmpty() ? min : intArg(r[0], token), r[1].isEmpty() ? max : intArg(r[1], token)};
    }

    public static int intArg(String s, String token) {
        return FunctionValues.component(s);
    }

    public static double doubleArg(String s, String token) {
        return FunctionValues.number(s);
    }

    /** Formats a number for canonical mask {@code toString()} without trailing {@code .0} or float noise. */
    public static String formatNum(double v) {
        if (!Double.isFinite(v)) return Double.toString(v);
        if (v == 0.0) return "0";
        String t = java.math.BigDecimal.valueOf(v)
            .round(new java.math.MathContext(6))
            .stripTrailingZeros()
            .toPlainString();
        return "-0".equals(t) ? "0" : t;
    }

    private static void requireCount(String fn, List<String> a, int min, int max, String token) {
        if (a.size() < min || a.size() > max) throw usage(fn, token);
    }

    private static InputException usage(String fn, String token) {
        String usage = USAGE.get(fn);
        return new InputException("msg.parse.mask.function_usage", "Write it " + usage + " — " + token,
            "usage", usage, "token", token);
    }
}
