package dev.buildpali.ai.logic.prompt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Architectural prompt strategy and template library.
 */
public final class OptimizedPromptLibrary {

    /**
     * Build strategy definitions.
     */
    public enum BuildStrategy {
        MEDIEVAL("Medieval", "stone_bricks,oak_log,cobblestone", true, 3),
        MODERN("Modern", "concrete,glass,iron_block", false, 2),
        RUSTIC("Rustic", "oak_planks,dirt,grass_block", true, 4),
        JAPANESE("Japanese", "dark_oak_log,stone,cherry_log", true, 5),
        NATURAL("Natural", "oak_log,dirt,moss_block", true, 4),
        CUSTOM("Custom", "", false, 1);

        private final String displayName;
        private final String recommendedMaterials;
        private final boolean useSymmetry;
        private final int complexityTier;

        BuildStrategy(String displayName, String recommendedMaterials, boolean useSymmetry, int complexityTier) {
            this.displayName = displayName;
            this.recommendedMaterials = recommendedMaterials;
            this.useSymmetry = useSymmetry;
            this.complexityTier = complexityTier;
        }

        public String getDisplayName() { return displayName; }
        public String getRecommendedMaterials() { return recommendedMaterials; }
        public boolean usesSymmetry() { return useSymmetry; }
        public int getComplexityTier() { return complexityTier; }
    }

    /**
     * Prompt template representation.
     */
    public static class PromptTemplate {
        private final String styleDefinition;
        private final String structureHints;
        private final String decorationGuidelines;
        private final String commonPatterns;
        private final String failureAvoidance;

        public PromptTemplate(String styleDefinition, String structureHints, String decorationGuidelines,
                              String commonPatterns, String failureAvoidance) {
            this.styleDefinition = styleDefinition;
            this.structureHints = structureHints;
            this.decorationGuidelines = decorationGuidelines;
            this.commonPatterns = commonPatterns;
            this.failureAvoidance = failureAvoidance;
        }

        public String format(String userRequest, String contextInfo) {
            return String.format(
                "[Style] %s\n\n" +
                "[Structure Guidelines] %s\n\n" +
                "[Current Context]\n%s\n\n" +
                "[General Patterns]\n%s\n\n" +
                "[Constraints to Avoid]\n%s\n\n" +
                "[User Request]\n%s\n\n" +
                "[Response Format]\n" +
                "1. Architectural Plan\n" +
                "2. Recommended Palette\n" +
                "3. Execution Commands (Max 5)\n" +
                "4. Expected Result",
                styleDefinition, structureHints, contextInfo, commonPatterns, failureAvoidance, userRequest
            );
        }
    }

    private static final Map<BuildStrategy, PromptTemplate> templates = new HashMap<>();

    public static void registerTemplate(BuildStrategy strategy, PromptTemplate template) {
        templates.put(strategy, template);
    }

    static {
        templates.put(BuildStrategy.MEDIEVAL, new PromptTemplate(
            "Medieval Architecture",
            "- Foundation: Stone / brick base\n- Walls: Solid fortress structure\n- Roof: Pitched or gabled",
            "- Lighting: Lanterns and torches\n- Details: Banners and stone accents",
            "- Symmetrical or organic fortress layout\n- Height variance across towers",
            "- Overly flat facades without depth"
        ));

        templates.put(BuildStrategy.MODERN, new PromptTemplate(
            "Modern Architecture",
            "- Foundation: Clean concrete or quartz\n- Walls: Clean geometric planes\n- Windows: Large glass panels",
            "- Lighting: Integrated minimal light blocks\n- Details: Clean geometric contrast",
            "- Orthogonal focus\n- Open floor plan layouts",
            "- Excessive unstructured noise or ornamentation"
        ));

        templates.put(BuildStrategy.RUSTIC, new PromptTemplate(
            "Rustic Architecture",
            "- Foundation: Timber and rough stone\n- Walls: Mixed wood logs and planks\n- Roof: Steep gable",
            "- Details: Fences, planters, barrels, organic details",
            "- Terrain-following foundations\n- Asymmetrical natural forms",
            "- Rigid unnatural grids"
        ));

        templates.put(BuildStrategy.JAPANESE, new PromptTemplate(
            "Japanese Traditional Architecture",
            "- Foundation: Stone base\n- Walls: Timber framing with light infill\n- Roof: Curved layered eaves",
            "- Details: Garden integration, lanterns, wooden trim",
            "- Harmonic proportions\n- Tiered overhangs",
            "- Clash between heavy stonework and delicate woodwork"
        ));

        templates.put(BuildStrategy.NATURAL, new PromptTemplate(
            "Organic / Natural Integration",
            "- Foundation: Blends into existing terrain and foliage\n- Materials: Wood, moss, stone, leaves",
            "- Lighting: Hidden glow blocks and natural light\n- Form: Flowing organic curves",
            "- Contoured to environment\n- Non-rectilinear growth",
            "- Abrupt unnatural edges"
        ));

        templates.put(BuildStrategy.CUSTOM, new PromptTemplate(
            "Custom User Architecture",
            "- Freeform construction according to prompt directives",
            "- Dynamic details tailored to user specifications",
            "- Flexible architectural composition",
            "- None"
        ));
    }

    /**
     * Generates an optimized prompt matching strategy and context.
     */
    public static String generateOptimizedPrompt(
        BuildStrategy style,
        String userRequest,
        String selectionInfo,
        String environmentInfo,
        boolean useCaching
    ) {
        PromptTemplate template = templates.getOrDefault(style, templates.get(BuildStrategy.CUSTOM));

        String contextInfo = String.format(
            "Selection: %s\nEnvironment: %s",
            selectionInfo, environmentInfo
        );

        String basePrompt = template.format(userRequest, contextInfo);

        if (useCaching) {
            basePrompt += "\n\n[Cache Optimization] If a matching previous architectural pattern exists, adapt it.";
        }

        return basePrompt;
    }

    /**
     * Compresses context info to conserve tokens.
     */
    public static String compressContextInfo(
        BuildStrategy style,
        int selectionVolume,
        String topMaterials,
        String detectedPatterns
    ) {
        return String.format(
            "Style:%s | Size:%d blocks | Materials:%s | Patterns:%s",
            style.getDisplayName(),
            selectionVolume,
            topMaterials,
            detectedPatterns
        );
    }

    /**
     * Failure pattern tracking for prompt adaptation.
     */
    static class FailurePattern {
        String pattern;
        int occurrences;
        BuildStrategy affectedStyle;

        FailurePattern(String pattern, BuildStrategy affectedStyle) {
            this.pattern = pattern;
            this.occurrences = 1;
            this.affectedStyle = affectedStyle;
        }

        void increment() { this.occurrences++; }
    }

    private static final List<FailurePattern> failurePatterns = new ArrayList<>();

    public static void recordFailure(String description, BuildStrategy style) {
        boolean found = false;
        for (FailurePattern fp : failurePatterns) {
            if (fp.pattern.equals(description) && fp.affectedStyle == style) {
                fp.increment();
                found = true;
                break;
            }
        }
        if (!found) {
            failurePatterns.add(new FailurePattern(description, style));
        }
    }

    public static String getTopFailurePatterns(BuildStrategy style, int limit) {
        return failurePatterns.stream()
            .filter(fp -> fp.affectedStyle == style)
            .sorted((a, b) -> Integer.compare(b.occurrences, a.occurrences))
            .limit(limit)
            .map(fp -> fp.pattern + " (" + fp.occurrences + ")")
            .reduce((a, b) -> a + "\n  - " + b)
            .orElse("None");
    }
}

