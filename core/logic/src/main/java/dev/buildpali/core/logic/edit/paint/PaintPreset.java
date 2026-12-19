package dev.buildpali.core.logic.edit.paint;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The style half of surface painting as data: which surface measures move the score, by how much, and which blocks
 * the score maps to, layer by layer, so no look is baked into the rule and each preset is opt-in by name.
 */
public final class PaintPreset {

    /** A surface measure the score can follow. */
    public enum Term {
        /** 1 - n.y: 0 on a flat top, 1 on a wall, 2 under a ceiling. */
        STEEP,
        /** Solid share of the ball around the cell minus 0.5: above 0 in a hollow, below 0 on a ridge. */
        CONCAVE,
        /** Smooth position-hash noise, -1..1. */
        NOISE,
        /** Normal dot the preset's light direction, -1..1. */
        LIGHT
    }

    /** One term's share: {@code weight} times where the term's value sits between {@code from} (0) and {@code to} (1). */
    public static final class Weight {
        public final Term term;
        public final double weight, from, to;

        public Weight(Term term, double weight, double from, double to) {
            this.term = term;
            this.weight = weight;
            this.from = from;
            this.to = to;
        }

        /** This term's share of the score for {@code value}. */
        public double share(double value) {
            double t = to == from ? (value >= to ? 1 : 0) : (value - from) / (to - from);
            return weight * Math.max(0, Math.min(1, t));
        }
    }

    /**
     * Cells less than {@code depth} blocks under the surface: a score and a ramp. With {@code byLightness} the ramp is
     * sorted light to dark by the painter's own block colours, so a higher score reads darker in any resource pack.
     */
    public static final class Layer {
        public final double depth;
        public final List<String> ramp;
        public final boolean byLightness;
        public final double bias;
        public final List<Weight> weights;

        public Layer(double depth, List<String> ramp, boolean byLightness, double bias, Weight... weights) {
            this.depth = depth;
            this.ramp = Collections.unmodifiableList(ramp);
            this.byLightness = byLightness;
            this.bias = bias;
            this.weights = Collections.unmodifiableList(Arrays.asList(weights));
        }
    }

    public final String name;
    public final List<Layer> layers;
    /** Lattice spacing of the noise term, in blocks. */
    public final double noiseSize;
    /** How far (in blocks) noise moves a layer's lower edge, so strata do not run as flat bands. */
    public final double strataJitter;
    /** Unit direction the painted light comes from. */
    public final double[] light;

    public PaintPreset(String name, double noiseSize, double strataJitter, double[] light, Layer... layers) {
        this.name = name;
        this.noiseSize = noiseSize;
        this.strataJitter = strataJitter;
        double len = Math.sqrt(light[0] * light[0] + light[1] * light[1] + light[2] * light[2]);
        this.light = new double[]{light[0] / len, light[1] / len, light[2] / len};
        this.layers = Collections.unmodifiableList(Arrays.asList(layers));
    }

    private static final double[] SUN = {0.4, 1.0, 0.25};
    private static final Map<String, PaintPreset> BUILT_IN = new LinkedHashMap<String, PaintPreset>();

    static {
        add(new PaintPreset("natural_hill", 7, 0.8, SUN,
            new Layer(1, ids("grass_block", "coarse_dirt", "stone", "andesite"), false, -0.05,
                new Weight(Term.STEEP, 1.0, 0.3, 1.0), new Weight(Term.NOISE, 0.15, -1, 1)),
            new Layer(3.5, ids("dirt", "coarse_dirt", "stone"), false, -0.05,
                new Weight(Term.STEEP, 1.0, 0.4, 1.0), new Weight(Term.NOISE, 0.15, -1, 1)),
            new Layer(Double.MAX_VALUE, ids("stone", "andesite", "tuff"), false, 0,
                new Weight(Term.NOISE, 1.0, -0.8, 0.8))));
        add(new PaintPreset("mossy_stone", 5, 0.5, SUN,
            new Layer(Double.MAX_VALUE, ids("stone", "cobblestone", "mossy_cobblestone", "moss_block"), true, 0,
                new Weight(Term.CONCAVE, 0.8, -0.12, 0.18), new Weight(Term.NOISE, 0.25, -1, 1))));
        add(new PaintPreset("sandstone_mesa", 6, 0.8, SUN,
            new Layer(1, ids("red_sand", "red_sandstone", "terracotta", "orange_terracotta"), false, -0.05,
                new Weight(Term.STEEP, 0.85, 0.25, 1.0), new Weight(Term.LIGHT, 0.15, 1, -1),
                new Weight(Term.NOISE, 0.15, -1, 1)),
            new Layer(Double.MAX_VALUE, ids("red_sandstone", "terracotta", "orange_terracotta"), false, 0,
                new Weight(Term.NOISE, 1.0, -0.8, 0.8))));
    }

    private static List<String> ids(String... names) {
        String[] out = new String[names.length];
        for (int i = 0; i < names.length; i++) out[i] = "minecraft:" + names[i];
        return Arrays.asList(out);
    }

    private static void add(PaintPreset p) {
        BUILT_IN.put(p.name, p);
    }

    /** The built-in preset of that name (any case), or null. */
    public static PaintPreset named(String name) {
        return name == null ? null : BUILT_IN.get(name.toLowerCase(Locale.ROOT));
    }

    /** Built-in preset names, in a fixed order (for completion and usage text). */
    public static Set<String> names() {
        return Collections.unmodifiableSet(BUILT_IN.keySet());
    }
}
