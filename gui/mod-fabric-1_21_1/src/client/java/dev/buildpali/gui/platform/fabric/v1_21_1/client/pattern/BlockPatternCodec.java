package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel.PatternEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel.PatternType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Serializes and parses BuildPali native pattern syntax to and from {@link BlockPatternModel}.
 * <p>Parts: weighted and plain block list serialization · native pattern string emission · native syntax parser
 * (gradient, noise, cycle, scatter, surface, atomic specials) · entry list and parenthesis helpers
 */
final class BlockPatternCodec {

    private BlockPatternCodec() {}

    static String toPatternString(BlockPatternModel m) {
        m.ensureDefaults();
        if (m.rawSpecialPattern != null && !m.rawSpecialPattern.isBlank() && m.entries.size() <= 1) {
            return m.rawSpecialPattern;
        }
        String weightedList = serializeWeightedEntries(m.entries);
        String plainList = serializePlainBlockList(m.entries);
        String wrappedWeighted = m.entries.size() > 1 ? "(" + weightedList + ")" : weightedList;
        String sizeStr = MaskFunctions.formatNum(m.noiseScale);
        return switch (m.patternType) {
            case RANDOM -> weightedList;
            case GRADIENT -> "gradient(" + m.gradientAxis + "," + plainList
                + m.gradientRange + m.gradientDither + m.gradientCurve + m.gradientCut + ")";
            case PERLIN -> "noise(perlin," + weightedList + ",size=" + sizeStr + m.noiseSeed + ")";
            case SIMPLEX -> "noise(simplex," + weightedList + ",size=" + sizeStr + m.noiseSeed + ")";
            case RIDGED -> "noise(ridged," + weightedList + ",size=" + sizeStr + m.noiseSeed + ")";
            case VORONOI -> "noise(voronoi," + weightedList + ",size=" + sizeStr + m.noiseSeed + ")";
            case CYCLE -> m.cycleDims == 2
                ? "cycle2d(" + plainList + ",x=" + m.cycleScale + ",z=" + m.cycleScale + ")"
                : m.cycleDims == 3
                    ? "cycle3d(" + plainList + ",x=" + m.cycleScale + ",y=" + m.cycleScale + ",z=" + m.cycleScale + ")"
                    : "cycle(" + plainList + ")";
            case SCATTER -> "scatter(" + fmtDec(m.scatterDensity) + "," + wrappedWeighted + ")";
            case SURFACE -> "surfacelayer(" + m.surfaceDepth + "," + wrappedWeighted + ")";
        };
    }

    static boolean loadFromPatternString(BlockPatternModel m, String str) {
        m.ensureDefaults();
        if (str == null || str.isBlank()) return false;
        String canonical = str.trim();
        String lower = canonical.toLowerCase(Locale.ROOT);

        m.rawSpecialPattern = null;
        m.patternType = PatternType.RANDOM;

        if (isAtomicSpecialPattern(canonical, lower)) {
            return m.loadAsWritten(canonical);
        }

        if (lower.startsWith("gradient(") && canonical.endsWith(")")) {
            List<String> args = splitTopLevelCommas(canonical.substring("gradient(".length(), canonical.length() - 1));
            if (args.size() >= 2) {
                m.patternType = PatternType.GRADIENT;
                setAxisQuiet(m, args.get(0));
                m.gradientDither = "";
                boolean mixed = true;
                m.gradientRange = "";
                m.gradientCurve = "";
                m.gradientCut = "";
                StringBuilder stops = new StringBuilder();
                for (int i = 1; i < args.size(); i++) {
                    String a = args.get(i).trim();
                    String al = a.toLowerCase(Locale.ROOT);
                    if (al.startsWith("dither=")) {
                        mixed = !al.endsWith("=none");
                        m.gradientDither = "," + al + m.gradientDither;
                    } else if (al.startsWith("blend=")) {
                        m.gradientDither += "," + al;
                    } else if (al.startsWith("curve=")) {
                        m.gradientCurve = al.endsWith("=linear") ? "" : "," + al;
                    } else if (al.startsWith("from=") || al.startsWith("to=")) {
                        m.gradientRange += "," + al;
                    } else if (al.startsWith("cut=")) {
                        m.gradientCut = al.endsWith("=false") ? "" : "," + al;
                    } else {
                        if (!stops.isEmpty()) stops.append(',');
                        stops.append(a);
                    }
                }
                if (!mixed) m.gradientDither = "";
                if (!stops.isEmpty()) return loadEntryList(m, stops.toString());
            }
        }

        if (lower.startsWith("noise(") && canonical.endsWith(")")) {
            List<String> args = splitTopLevelCommas(canonical.substring("noise(".length(), canonical.length() - 1));
            if (args.size() >= 2) {
                String kind = args.get(0).trim().toLowerCase(Locale.ROOT);
                PatternType target = switch (kind) {
                    case "simplex" -> PatternType.SIMPLEX;
                    case "perlin" -> PatternType.PERLIN;
                    case "ridged" -> PatternType.RIDGED;
                    case "voronoi" -> PatternType.VORONOI;
                    default -> null;
                };
                if (target == null) return m.loadAsWritten(canonical);
                m.noiseSeed = "";
                m.noiseScale = MaskFunctions.DEFAULT_NOISE_SIZE;
                StringBuilder list = new StringBuilder();
                for (int i = 1; i < args.size(); i++) {
                    String a = args.get(i).trim();
                    String al = a.toLowerCase(Locale.ROOT);
                    if (al.startsWith("seed=")) {
                        m.noiseSeed = "," + al;
                    } else if (al.startsWith("size=")) {
                        try {
                            m.noiseScale = Double.parseDouble(al.substring("size=".length()).trim());
                        } catch (NumberFormatException notPlain) {
                            return m.loadAsWritten(canonical);   // a sum, a constant
                        }
                    } else {
                        if (!list.isEmpty()) list.append(',');
                        list.append(a);
                    }
                }
                if (!list.isEmpty()) {
                    m.patternType = target;
                    return loadEntryList(m, list.toString());
                }
            }
        }

        if ((lower.startsWith("cycle(") || lower.startsWith("cycle2d(") || lower.startsWith("cycle3d("))
                && canonical.endsWith(")")) {
            int open = canonical.indexOf('(');
            List<String> args = splitTopLevelCommas(canonical.substring(open + 1, canonical.length() - 1));
            if (!args.isEmpty()) {
                m.patternType = PatternType.CYCLE;
                m.cycleDims = lower.startsWith("cycle3d(") ? 3 : lower.startsWith("cycle2d(") ? 2 : 1;
                List<Integer> scales = new ArrayList<>();
                StringBuilder list = new StringBuilder();
                for (String rawArg : args) {
                    String a = rawArg.trim();
                    String al = a.toLowerCase(Locale.ROOT);
                    if (al.startsWith("x=") || al.startsWith("y=") || al.startsWith("z=")) {
                        try {
                            scales.add(Integer.parseInt(al.substring(2).trim()));
                        } catch (NumberFormatException notPlain) {
                            return m.loadAsWritten(canonical);
                        }
                    } else {
                        if (!list.isEmpty()) list.append(',');
                        list.append(a);
                    }
                }
                // the window has one scale for every axis: an axis left out counts 1
                while (scales.size() < m.cycleDims) scales.add(1);
                if (scales.stream().distinct().count() > 1 || scales.get(0) < 1) return m.loadAsWritten(canonical);
                m.cycleScale = scales.get(0);
                if (!list.isEmpty()) return loadEntryList(m, list.toString());
            }
        }

        if (lower.startsWith("scatter(") && canonical.endsWith(")")) {
            List<String> args = splitTopLevelCommas(canonical.substring("scatter(".length(), canonical.length() - 1));
            if (args.size() == 2) {
                try {
                    m.scatterDensity = MaskFunctions.num(args.get(0).trim(), MaskFunctions.Quantity.FRACTION, canonical);
                    if (Math.abs(Double.parseDouble(fmtDec(m.scatterDensity)) - m.scatterDensity) > 1e-9 || m.scatterDensity <= 0) {
                        return m.loadAsWritten(canonical);   // finer than the window writes
                    }
                } catch (RuntimeException notNumber) {
                    return m.loadAsWritten(canonical);
                }
                String inner = stripOuterParens(args.get(1).trim());
                if (!inner.isEmpty()) {
                    m.patternType = PatternType.SCATTER;
                    return loadEntryList(m, inner);
                }
            }
        }

        if (lower.startsWith("surfacelayer(") && canonical.endsWith(")")) {
            List<String> args = splitTopLevelCommas(canonical.substring("surfacelayer(".length(), canonical.length() - 1));
            if (args.size() == 2) {
                try {
                    m.surfaceDepth = Integer.parseInt(args.get(0).trim());
                } catch (NumberFormatException notPlain) {
                    return m.loadAsWritten(canonical);
                }
                String inner = stripOuterParens(args.get(1).trim());
                if (!inner.isEmpty()) {
                    m.patternType = PatternType.SURFACE;
                    return loadEntryList(m, inner);
                }
            }
        }

        return loadEntryList(m, canonical);
    }

    private static String serializeWeightedEntries(List<PatternEntry> entries) {
        if (entries.isEmpty()) return "stone";
        if (entries.size() == 1) return entries.get(0).getBlockId();

        StringBuilder sb = new StringBuilder();
        for (PatternEntry e : entries) {
            if (e.getWeight() <= 0.0) continue;
            if (!sb.isEmpty()) sb.append(",");
            double w = e.getWeight();
            if (Math.abs(w - 1.0) < 1e-6) {
                sb.append(e.getBlockId());
            } else {
                String wStr = (Math.abs(w - Math.round(w)) < 0.05 && Math.round(w) > 0)
                    ? Long.toString(Math.round(w))
                    : String.format(Locale.ROOT, "%.1f", w);
                sb.append("weight(").append(wStr).append(',').append(e.getBlockId()).append(')');
            }
        }
        return sb.isEmpty() ? "stone" : sb.toString();
    }

    private static String serializePlainBlockList(List<PatternEntry> entries) {
        if (entries.isEmpty()) return "stone";
        StringBuilder sb = new StringBuilder();
        for (PatternEntry e : entries) {
            String id = e.getBlockId();
            if (id == null || id.isBlank()) continue;
            if (!sb.isEmpty()) sb.append(",");
            sb.append(id);
        }
        return sb.isEmpty() ? "stone" : sb.toString();
    }

    private static String fmtDec(double v) {
        String s = String.format(Locale.ROOT, "%.3f", v);
        int dot = s.indexOf('.');
        if (dot < 0) return s;
        int end = s.length();
        while (end > dot + 2 && s.charAt(end - 1) == '0') end--;
        return s.substring(0, end);
    }

    private static void setAxisQuiet(BlockPatternModel m, String axis) {
        String written = axis.trim().toLowerCase(Locale.ROOT);
        m.gradientAxis = written.equals("r") ? "radial" : written;   // -x, line(...) and sphere(...) have no button, yet stay
    }

    private static boolean isAtomicSpecialPattern(String trimmed, String lower) {
        if (!splitTopLevelCommas(trimmed).isEmpty() && splitTopLevelCommas(trimmed).size() > 1) return false;
        if (trimmed.startsWith("#") || trimmed.startsWith("$")) return true;
        return lower.equals("same()") || lower.equals("hand()") || lower.equals("hotbar()")
            || lower.equals("biomesurface()") || lower.equals("darken()") || lower.equals("lighten()")
            || lower.startsWith("anglecolor(") || lower.startsWith("slot(") || lower.startsWith("expr(")
            || lower.startsWith("clipboard(") || lower.startsWith("biome(") || lower.startsWith("color(")
            || lower.startsWith("desaturate(") || lower.startsWith("saturate(") || lower.startsWith("averagecolor(")
            || lower.startsWith("if(") || lower.startsWith("offset(") || lower.startsWith("relative(")
            || lower.startsWith("typeswap(") || lower.startsWith("spread(") || lower.startsWith("spaced(") || lower.startsWith("spaced2d(") || lower.startsWith("solidspread(")
            || lower.startsWith("surfacespread(") || lower.startsWith("once(") || lower.startsWith("once2d(")
            || lower.startsWith("ignore(") || lower.startsWith("keep(") || lower.startsWith("anystate(");
    }

    private static String stripOuterParens(String s) {
        String cur = s;
        while (cur.length() >= 2 && cur.startsWith("(") && cur.endsWith(")")) {
            int depth = 0;
            boolean wrapped = true;
            for (int i = 0; i < cur.length(); i++) {
                char c = cur.charAt(i);
                if (c == '(' || c == '[') depth++;
                else if (c == ')' || c == ']') {
                    depth--;
                    if (depth == 0 && i < cur.length() - 1) {
                        wrapped = false;
                        break;
                    }
                }
            }
            if (!wrapped || depth != 0) break;
            cur = cur.substring(1, cur.length() - 1).trim();
        }
        return cur;
    }

    private static boolean loadEntryList(BlockPatternModel m, String spec) {
        List<String> tokens = splitTopLevelCommas(stripOuterParens(spec.trim()));
        List<PatternEntry> parsed = new ArrayList<>();

        for (String rawToken : tokens) {
            String token = rawToken.trim();
            if (token.isEmpty()) continue;
            double weight = 1.0;
            String blockId = token;
            if (token.toLowerCase(Locale.ROOT).startsWith("weight(") && token.endsWith(")")) {
                List<String> wArgs = splitTopLevelCommas(token.substring("weight(".length(), token.length() - 1));
                if (wArgs.size() == 2) {
                    try {
                        weight = MaskFunctions.num(wArgs.get(0).trim(), MaskFunctions.Quantity.FRACTION, token);
                        String inner = stripOuterParens(wArgs.get(1).trim());
                        blockId = splitTopLevelCommas(inner).size() > 1 ? "(" + inner + ")" : inner;
                    } catch (RuntimeException ignored) {}
                }
            }
            // anything else is one block or pattern as written; other spellings (60%stone, stone:3) are refused when run
            parsed.add(new PatternEntry(blockId, weight));
        }

        if (!parsed.isEmpty()) {
            m.entries.clear();
            m.entries.addAll(parsed);
            if (!BlockPatternModel.integerMode && Math.abs(m.getTotalWeight() - 100.0) > 1.0) {
                m.normalize();
            }
            m.notifyChanged();
            return true;
        }
        return false;
    }

    private static List<String> splitTopLevelCommas(String s) {
        return s == null || s.isEmpty() ? List.of() : MaskParser.splitTop(s, ',', false);
    }
}
