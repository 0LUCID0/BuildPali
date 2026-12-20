package dev.buildpali.api.object;

import java.util.Map;

/**
 * Represents a reverse-engineered procedural generation recipe.
 * Holds inferred parametric rules, period repetition intervals, symmetry axes, or noise profiles.
 */
public interface ProceduralRecipe {

    /**
     * Unique identifier of this recipe rule.
     */
    String id();

    /**
     * Human-readable rule type (e.g. "PeriodicModule-4x4", "FractalLSystem-Oak", "VoronoiNoise-0.02").
     */
    String ruleType();

    /**
     * Confidence score of the inferred rule [0.0 ~ 1.0].
     */
    double confidence();

    /**
     * Key-value parameters extracted from the voxel object (e.g. "stepX" -> "4", "octaves" -> "3").
     */
    Map<String, String> parameters();

    /**
     * Serializes this procedural rule to an AI/engine friendly summary string.
     */
    String toSummaryString();

    /**
     * Sub-interface for periodic shape grammar rules.
     */
    interface ShapeGrammarRecipe extends ProceduralRecipe {
        int getPeriodX();
        int getPeriodZ();
        int getRepeatCountX();
        int getRepeatCountZ();
        ShapeGrammarRecipe withRepeatCount(int newRepeatX, int newRepeatZ);
    }

    /**
     * Sub-interface for procedural noise terrain profiles.
     */
    interface NoiseTerrainRecipe extends ProceduralRecipe {
        String getNoiseType();
        double getFrequency();
        double getAmplitude();
        int getOctaves();
        double getRoughness();
    }

    /**
     * A round shape kept as its parameters, so an object made from it is re-sampled from the shape's field on every
     * bake instead of from blocks: turning or scaling it loses nothing. The shape's field origin sits on the object's
     * pivot.
     */
    interface ShapeFieldRecipe extends ProceduralRecipe {
        /** The shape as the shape registry names it: sphere, cylinder, cone, torus, dome, ellipsoid or circle. */
        String getShapeType();

        /** The shape's numbers by registry name (radius, height, major, minor, rx, ry, rz). */
        Map<String, Double> getShapeParameters();

        /** Whether only the shell is kept. */
        boolean isHollow();

        /** The shape's axis ({@code x}, {@code y}, {@code z}); a dome's facing ({@code up}, {@code north} ...). */
        String getAxis();

        /** The block state every block of the shape gets, e.g. {@code minecraft:stone}. */
        String getBlockState();
    }
}
