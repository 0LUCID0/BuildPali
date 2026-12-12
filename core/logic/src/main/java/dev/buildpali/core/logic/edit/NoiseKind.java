package dev.buildpali.core.logic.edit;

import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.type.Keyword;
import dev.buildpali.core.logic.type.KeywordSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleBinaryOperator;

/**
 * The 2D noise set for height fields ({@code edit noise <type>}, the noise brush): each kind's word and other names,
 * and the seeded field it samples, so the command, the brush and their suggestions read one list and one implementation.
 */
public enum NoiseKind implements Keyword {
    PERLIN("perlin"),
    SIMPLEX("simplex"),
    /** Smoothed random values on a grid. */
    VALUE("value"),
    /** Sharp ridges: one minus the folded value noise. */
    RIDGED("ridged"),
    /** Rounded hills: the folded value noise. */
    BILLOW("billow"),
    /** Distance to the nearest random point (cells). */
    VORONOI("voronoi", "cellular", "worley");

    private final String word;
    private final List<String> synonyms;

    NoiseKind(String word, String... synonyms) {
        this.word = word;
        this.synonyms = Collections.unmodifiableList(Arrays.asList(synonyms));
    }

    @Override public String word() { return word; }
    @Override public List<String> synonyms() { return synonyms; }
    @Override public String setName() { return "noise"; }

    /** The keyword type of this set. */
    public static final KeywordSet<NoiseKind> SET = new KeywordSet<>("noise", NoiseKind.class, Collections.emptyMap());

    /** The kind for {@code word} (a canonical word or other name, any case); null when unknown or blank. */
    public static NoiseKind of(String word) {
        if (word == null) return null;
        String w = word.trim();
        return SET.accepts(w) ? SET.parse(w) : null;
    }

    /** Every canonical word, in the order suggestions show them. */
    public static List<String> words() {
        List<String> out = new ArrayList<>();
        for (NoiseKind k : values()) out.add(k.word);
        return Collections.unmodifiableList(out);
    }

    /** This noise seeded by {@code fieldSeed}, sampled at (x, z), in about -1..1. */
    public DoubleBinaryOperator field(long fieldSeed) {
        switch (this) {
            case PERLIN: return new dev.buildpali.api.terrain.noise.PerlinNoise(fieldSeed)::noise2D;
            case SIMPLEX: return new dev.buildpali.api.terrain.noise.SimplexNoise(fieldSeed)::noise2D;
            case VALUE: return (x, z) -> WorldEditCommandsHelper.valueNoise2D(x, z, fieldSeed);
            case RIDGED: return (x, z) -> 1.0 - 2.0 * Math.abs(WorldEditCommandsHelper.valueNoise2D(x, z, fieldSeed));
            case BILLOW: return (x, z) -> 2.0 * Math.abs(WorldEditCommandsHelper.valueNoise2D(x, z, fieldSeed)) - 1.0;
            default: return (x, z) -> WorldEditCommandsHelper.voronoiNoise2D(x, z, fieldSeed);
        }
    }
}
