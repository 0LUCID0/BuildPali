package dev.buildpali.core.logic.brush;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Resolves tree spacing ({@code spacing=<n>} or {@code spacing=auto}) and weighted species picking for forest edits.
 *
 * <p>When spacing is disabled ({@code mode == OFF}), every candidate passes through unchanged. Otherwise a candidate is
 * skipped whenever its horizontal distance to any standing or previously accepted tree is smaller than the required
 * minimum distance.
 */
public final class ForestSpacing {

    /** Spacing strategy for forest generation. */
    public enum Mode {
        OFF,
        FIXED,
        AUTO
    }

    /** A tree species with its positive selection weight. */
    public static final class WeightedSpecies {
        private final String species;
        private final double weight;

        public WeightedSpecies(String species, double weight) {
            this.species = species;
            this.weight = weight;
        }

        public String species() { return species; }
        public double weight() { return weight; }
    }

    /** One 2D horizontal tree center (x, z) and its crown radius in blocks. */
    public static final class PlacedTree {
        private final int x;
        private final int z;
        private final int crownRadius;

        public PlacedTree(int x, int z, int crownRadius) {
            this.x = x;
            this.z = z;
            this.crownRadius = Math.max(0, crownRadius);
        }

        public int x() { return x; }
        public int z() { return z; }
        public int crownRadius() { return crownRadius; }
    }

    /** Parsed spacing specification from a command option or editor setting. */
    public static final class Spec {
        private final Mode mode;
        private final int distance;

        private Spec(Mode mode, int distance) {
            this.mode = mode;
            this.distance = Math.max(0, distance);
        }

        public static Spec off() { return new Spec(Mode.OFF, 0); }
        public static Spec fixed(int blocks) { return blocks <= 0 ? off() : new Spec(Mode.FIXED, blocks); }
        public static Spec auto() { return new Spec(Mode.AUTO, 0); }

        public Mode mode() { return mode; }
        public int distance() { return distance; }

        /** Parses {@code "auto"}, a positive integer, or returns {@link #off()} for empty/zero/invalid values. */
        public static Spec parse(String raw) {
            if (raw == null) return off();
            String s = raw.trim().toLowerCase(Locale.ROOT);
            if (s.isEmpty() || "0".equals(s) || "off".equals(s) || "none".equals(s)) return off();
            if ("auto".equals(s)) return auto();
            try {
                return fixed(Integer.parseInt(s));
            } catch (NumberFormatException ignored) {
                return off();
            }
        }
    }

    private ForestSpacing() {}

    /**
     * Returns whether a candidate tree at ({@code x}, {@code z}) with {@code crownRadius} satisfies {@code spec}
     * against every tree in {@code existing}.
     */
    public static boolean allows(Spec spec, int x, int z, int crownRadius, List<PlacedTree> existing) {
        if (spec == null || spec.mode() == Mode.OFF || existing == null || existing.isEmpty()) {
            return true;
        }
        int r = Math.max(0, crownRadius);
        for (PlacedTree t : existing) {
            double minDist = spec.mode() == Mode.AUTO ? (r + t.crownRadius()) : spec.distance();
            double dx = x - t.x();
            double dz = z - t.z();
            if (dx * dx + dz * dz < minDist * minDist) {
                return false;
            }
        }
        return true;
    }

    /**
     * Parses a comma-separated species list with optional weights, such as {@code "oak:3,spruce:1,birch"}.
     * Entries without an explicit weight receive weight {@code 1.0}.
     */
    public static List<WeightedSpecies> parseSpecies(String raw) {
        List<WeightedSpecies> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        for (String part : raw.split(",")) {
            String token = part.trim();
            if (token.isEmpty()) continue;
            int colon = token.indexOf(':');
            if (colon < 0) {
                out.add(new WeightedSpecies(token.toLowerCase(Locale.ROOT), 1.0));
                continue;
            }
            String name = token.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String wStr = token.substring(colon + 1).trim();
            double weight = 1.0;
            try {
                weight = Double.parseDouble(wStr);
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (!name.isEmpty() && weight > 0.0 && Double.isFinite(weight)) {
                out.add(new WeightedSpecies(name, weight));
            }
        }
        return out;
    }

    /** Picks one species proportionally to its weight using {@code random}, or {@code null} when empty. */
    public static String pickSpecies(List<WeightedSpecies> entries, Random random) {
        if (entries == null || entries.isEmpty()) return null;
        double total = 0.0;
        for (WeightedSpecies e : entries) {
            if (e.weight() > 0.0) total += e.weight();
        }
        if (total <= 0.0) return entries.get(0).species();
        double roll = random.nextDouble() * total;
        double acc = 0.0;
        for (WeightedSpecies e : entries) {
            if (e.weight() <= 0.0) continue;
            acc += e.weight();
            if (roll < acc) return e.species();
        }
        return entries.get(entries.size() - 1).species();
    }
}
