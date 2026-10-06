package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.text.Text;

/**
 * Handles ambiguous prompt detection and suggestion generation
 */
public class PromptClarification {

    /** Put before a suggestion's prompt that needs the large-structure planner: a token for AiAgentHandler, not text. */
    public static final String LARGE_PLAN_MARKER = "[large-plan]";

    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private static final String[] VAGUE_TERMS = {
        "건물", "집", "탑", "성", "마을", "도시", "구조물",
        "building", "house", "tower", "castle", "village", "city", "structure"
    };

    private static final String[] SPECIFICS = {
        "크기", "높이", "너비", "재질", "스타일", "층", "방",
        "size", "height", "width", "material", "style", "floor", "room",
        "작은", "큰", "거대한", "중간",
        "small", "large", "huge", "medium", "massive",
        "나무", "돌", "벽돌", "유리",
        "wood", "stone", "brick", "glass",
        "중세", "현대", "판타지", "마법",
        "medieval", "modern", "fantasy", "magic"
    };

    /**
     * Represents a clarification suggestion
     */
    public static class Suggestion {
        private final int id;
        private final String title;
        private final String description;
        private final String refinedPrompt;

        public Suggestion(int id, String title, String description, String refinedPrompt) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.refinedPrompt = refinedPrompt;
        }

        public int getId() { return id; }
        public String getTitle() { return title; }
        public String getDescription() { return description; }
        public String getRefinedPrompt() { return refinedPrompt; }
    }

    /**
     * Check if a prompt is ambiguous and needs clarification
     */
    public static boolean isAmbiguous(String prompt) {
        String lower = prompt.toLowerCase(Locale.ROOT).trim();

        // Too short
        if (WHITESPACE_PATTERN.split(lower).length <= 2) {
            return true;
        }

        boolean hasVagueTerm = false;
        for (String term : VAGUE_TERMS) {
            if (lower.contains(term)) {
                hasVagueTerm = true;
                break;
            }
        }

        if (!hasVagueTerm) {
            return false;
        }

        for (String spec : SPECIFICS) {
            if (lower.contains(spec)) {
                return false; // Has specifics, not ambiguous
            }
        }

        return true; // Vague term without specifics
    }

    /**
     * Detect the structure type from prompt
     */
    public static String detectStructureType(String prompt) {
        String lower = prompt.toLowerCase(Locale.ROOT);

        if (lower.contains("집") || lower.contains("house")) return "house";
        if (lower.contains("탑") || lower.contains("tower")) return "tower";
        if (lower.contains("성") || lower.contains("castle")) return "castle";
        if (lower.contains("마을") || lower.contains("village")) return "village";
        if (lower.contains("도시") || lower.contains("city")) return "city";
        if (lower.contains("다리") || lower.contains("bridge")) return "bridge";
        if (lower.contains("분수") || lower.contains("fountain")) return "fountain";
        if (lower.contains("정원") || lower.contains("garden")) return "garden";

        return "structure";
    }

    /**
     * Generate clarification suggestions based on ambiguous prompt
     */
    public static List<Suggestion> generateSuggestions(String originalPrompt) {
        List<Suggestion> suggestions = new ArrayList<>();
        String structureType = detectStructureType(originalPrompt);

        switch (structureType) {
            case "house":
                suggestions.add(new Suggestion(1,
                    Text.translatable("ai.suggestion.house.1.title").getString(),
                    Text.translatable("ai.suggestion.house.1.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.house.1.prompt").getString()));
                suggestions.add(new Suggestion(2,
                    Text.translatable("ai.suggestion.house.2.title").getString(),
                    Text.translatable("ai.suggestion.house.2.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.house.2.prompt").getString()));
                suggestions.add(new Suggestion(3,
                    Text.translatable("ai.suggestion.house.3.title").getString(),
                    Text.translatable("ai.suggestion.house.3.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.house.3.prompt").getString()));
                break;

            case "tower":
                suggestions.add(new Suggestion(1,
                    Text.translatable("ai.suggestion.tower.1.title").getString(),
                    Text.translatable("ai.suggestion.tower.1.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.tower.1.prompt").getString()));
                suggestions.add(new Suggestion(2,
                    Text.translatable("ai.suggestion.tower.2.title").getString(),
                    Text.translatable("ai.suggestion.tower.2.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.tower.2.prompt").getString()));
                suggestions.add(new Suggestion(3,
                    Text.translatable("ai.suggestion.tower.3.title").getString(),
                    Text.translatable("ai.suggestion.tower.3.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.tower.3.prompt").getString()));
                break;

            case "castle":
                suggestions.add(new Suggestion(1,
                    Text.translatable("ai.suggestion.castle.1.title").getString(),
                    Text.translatable("ai.suggestion.castle.1.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.castle.1.prompt").getString()));
                suggestions.add(new Suggestion(2,
                    Text.translatable("ai.suggestion.castle.2.title").getString(),
                    Text.translatable("ai.suggestion.castle.2.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.castle.2.prompt").getString()));
                suggestions.add(new Suggestion(3,
                    Text.translatable("ai.suggestion.castle.3.title").getString(),
                    Text.translatable("ai.suggestion.castle.3.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.castle.3.prompt").getString()));
                break;

            case "village":
                suggestions.add(new Suggestion(1,
                    Text.translatable("ai.suggestion.village.1.title").getString(),
                    Text.translatable("ai.suggestion.village.1.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.village.1.prompt").getString()));
                suggestions.add(new Suggestion(2,
                    Text.translatable("ai.suggestion.village.2.title").getString(),
                    Text.translatable("ai.suggestion.village.2.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.village.2.prompt").getString()));
                suggestions.add(new Suggestion(3,
                    Text.translatable("ai.suggestion.village.3.title").getString(),
                    Text.translatable("ai.suggestion.village.3.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.village.3.prompt").getString()));
                break;

            case "city":
                suggestions.add(new Suggestion(1,
                    Text.translatable("ai.suggestion.city.1.title").getString(),
                    Text.translatable("ai.suggestion.city.1.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.city.1.prompt").getString()));
                suggestions.add(new Suggestion(2,
                    Text.translatable("ai.suggestion.city.2.title").getString(),
                    Text.translatable("ai.suggestion.city.2.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.city.2.prompt").getString()));
                suggestions.add(new Suggestion(3,
                    Text.translatable("ai.suggestion.city.3.title").getString(),
                    Text.translatable("ai.suggestion.city.3.desc").getString(),
                    LARGE_PLAN_MARKER + " " + originalPrompt + Text.translatable("ai.suggestion.city.3.prompt").getString()));
                break;

            default:
                suggestions.add(new Suggestion(1,
                    Text.translatable("ai.suggestion.structure.1.title").getString(),
                    Text.translatable("ai.suggestion.structure.1.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.structure.1.prompt").getString()));
                suggestions.add(new Suggestion(2,
                    Text.translatable("ai.suggestion.structure.2.title").getString(),
                    Text.translatable("ai.suggestion.structure.2.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.structure.2.prompt").getString()));
                suggestions.add(new Suggestion(3,
                    Text.translatable("ai.suggestion.structure.3.title").getString(),
                    Text.translatable("ai.suggestion.structure.3.desc").getString(),
                    originalPrompt + Text.translatable("ai.suggestion.structure.3.prompt").getString()));
        }

        return suggestions;
    }

    /**
     * Format suggestions for display to player
     */
    public static String formatSuggestionsMessage(List<Suggestion> suggestions, boolean korean) {
        StringBuilder sb = new StringBuilder();

        sb.append("§6[AI] ═══════════════════════════════════════\n");
        if (korean) {
            sb.append(Text.translatable("ai.clarification.ambiguous").getString()).append("\n");
            sb.append(Text.translatable("ai.clarification.choose").getString()).append("\n");
        } else {
            sb.append("§e[AI] Your prompt is ambiguous. More details needed.\n");
            sb.append("§e[AI] Choose one option below or provide a more detailed prompt:\n");
        }
        sb.append("§6[AI] ═══════════════════════════════════════\n");

        for (Suggestion s : suggestions) {
            sb.append("\n§a[").append(s.getId()).append("] §f").append(s.getTitle()).append("\n");
            sb.append("§7    ").append(s.getDescription()).append("\n");
        }

        sb.append("\n§6[AI] ═══════════════════════════════════════\n");
        if (korean) {
            sb.append(Text.translatable("ai.clarification.how_to").getString()).append("\n");
            sb.append(Text.translatable("ai.clarification.select_cmd").getString()).append("\n");
            sb.append(Text.translatable("ai.clarification.agent_cmd").getString()).append("\n");
        } else {
            sb.append("§b[AI] How to choose:\n");
            sb.append("§b[AI]   /bp ai select <number> §7- Select option (e.g., /bp ai select 1)\n");
            sb.append("§b[AI]   /bp ai agent <detailed prompt> §7- Provide detailed description\n");
        }
        sb.append("§6[AI] ═══════════════════════════════════════");

        return sb.toString();
    }
}
