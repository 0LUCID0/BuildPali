package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles ambiguous prompt detection and suggestion generation
 */
public class PromptClarification {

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
        String lower = prompt.toLowerCase().trim();

        // Too short
        if (lower.split("\\s+").length <= 2) {
            return true;
        }

        // Vague terms without specifics
        String[] vagueTerms = {
            "건물", "집", "탑", "성", "마을", "도시", "구조물",
            "building", "house", "tower", "castle", "village", "city", "structure"
        };

        boolean hasVagueTerm = false;
        for (String term : vagueTerms) {
            if (lower.contains(term)) {
                hasVagueTerm = true;
                break;
            }
        }

        if (!hasVagueTerm) {
            return false;
        }

        // Check for specifics
        String[] specifics = {
            "크기", "높이", "너비", "재질", "스타일", "층", "방",
            "size", "height", "width", "material", "style", "floor", "room",
            "작은", "큰", "거대한", "중간",
            "small", "large", "huge", "medium", "massive",
            "나무", "돌", "벽돌", "유리",
            "wood", "stone", "brick", "glass",
            "중세", "현대", "판타지", "마법",
            "medieval", "modern", "fantasy", "magic"
        };

        for (String spec : specifics) {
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
        String lower = prompt.toLowerCase();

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
                    "작은 나무 오두막",
                    "5x5 크기의 아늑한 오크나무 집, 창문과 문 포함",
                    originalPrompt + " - 작은 나무 오두막, 5x5 크기, 오크나무 재질, 창문과 문 포함"));
                suggestions.add(new Suggestion(2,
                    "중간 크기 벽돌집",
                    "10x10 크기의 2층 벽돌집, 여러 방과 발코니 포함",
                    originalPrompt + " - 중간 크기 벽돌집, 10x10, 2층, 여러 방, 발코니"));
                suggestions.add(new Suggestion(3,
                    "대저택",
                    "20x20 크기의 화려한 3층 저택, 정원과 분수 포함",
                    originalPrompt + " - 대저택, 20x20, 3층, 화려한 디자인, 정원과 분수"));
                break;

            case "tower":
                suggestions.add(new Suggestion(1,
                    "감시탑",
                    "5x5x20 크기의 돌 감시탑, 나선 계단 포함",
                    originalPrompt + " - 감시탑, 5x5 기반, 높이 20, 돌 재질, 나선 계단"));
                suggestions.add(new Suggestion(2,
                    "마법사 탑",
                    "7x7x30 크기의 신비로운 탑, 여러 층과 마법진 포함",
                    originalPrompt + " - 마법사 탑, 7x7, 높이 30, 여러 층, 마법진 장식"));
                suggestions.add(new Suggestion(3,
                    "거대 첨탑",
                    "10x10x50 크기의 웅장한 첨탑, 발코니와 종 포함",
                    originalPrompt + " - 거대 첨탑, 10x10, 높이 50, 발코니, 종탑"));
                break;

            case "castle":
                suggestions.add(new Suggestion(1,
                    "작은 요새",
                    "15x15 크기의 기본 요새, 성벽과 탑 2개",
                    "[대규모 계획] " + originalPrompt + " - 작은 요새, 15x15, 기본 성벽, 탑 2개, 20-30 단계 계획"));
                suggestions.add(new Suggestion(2,
                    "중세 성",
                    "30x30 크기의 중세 성, 4개 모서리 탑, 큰 홀",
                    "[대규모 계획] " + originalPrompt + " - 중세 성, 30x30, 모서리 탑 4개, 큰 홀, 성벽, 40-60 단계 계획"));
                suggestions.add(new Suggestion(3,
                    "왕궁",
                    "50x50 크기의 거대한 왕궁, 여러 건물과 정원",
                    "[대규모 계획] " + originalPrompt + " - 왕궁, 50x50, 거대한 규모, 여러 건물, 정원, 분수, 80-120 단계 계획"));
                break;

            case "village":
                suggestions.add(new Suggestion(1,
                    "작은 마을",
                    "5-7개의 집, 작은 농장, 우물",
                    "[대규모 계획] " + originalPrompt + " - 작은 마을, 집 5-7개, 농장, 우물, 자연스러운 배치, 30-40 단계 계획"));
                suggestions.add(new Suggestion(2,
                    "중간 마을",
                    "10-15개의 건물, 시장, 교회, 농장",
                    "[대규모 계획] " + originalPrompt + " - 중간 마을, 건물 10-15개, 시장, 교회, 농장, 길, 50-70 단계 계획"));
                suggestions.add(new Suggestion(3,
                    "번화한 마을",
                    "20개 이상의 건물, 시장, 교회, 대장간, 농장, 광장",
                    "[대규모 계획] " + originalPrompt + " - 번화한 마을, 건물 20개 이상, 시장, 교회, 대장간, 광장, 도로망, 80-120 단계 계획"));
                break;

            case "city":
                suggestions.add(new Suggestion(1,
                    "작은 도시",
                    "중심 광장, 15-20개 건물, 성벽",
                    "[대규모 계획] " + originalPrompt + " - 작은 도시, 중심 광장, 건물 15-20개, 성벽, 주요 도로, 40-60 단계 계획"));
                suggestions.add(new Suggestion(2,
                    "중간 도시",
                    "여러 구역, 30-40개 건물, 성, 시장, 항구",
                    "[대규모 계획] " + originalPrompt + " - 중간 도시, 여러 구역, 건물 30-40개, 성, 시장, 항구, 80-100 단계 계획"));
                suggestions.add(new Suggestion(3,
                    "대도시",
                    "거대한 규모, 50개 이상 건물, 성, 여러 구역, 항구, 성벽",
                    "[대규모 계획] " + originalPrompt + " - 대도시, 거대 규모, 건물 50개 이상, 성, 구역들, 항구, 성벽, 도로망, 120-150 단계 계획"));
                break;

            default:
                suggestions.add(new Suggestion(1,
                    "작은 구조물",
                    "5-10 블록 크기의 작고 간단한 구조물",
                    originalPrompt + " - 작은 구조물, 5-10 블록, 간단한 디자인"));
                suggestions.add(new Suggestion(2,
                    "중간 구조물",
                    "15-20 블록 크기의 적당히 복잡한 구조물",
                    originalPrompt + " - 중간 구조물, 15-20 블록, 적당한 복잡도"));
                suggestions.add(new Suggestion(3,
                    "대형 구조물",
                    "30블록 이상의 크고 복잡한 구조물",
                    originalPrompt + " - 대형 구조물, 30블록 이상, 복잡한 디자인"));
        }

        return suggestions;
    }

    /**
     * Format suggestions for display to player
     */
    public static String formatSuggestionsMessage(List<Suggestion> suggestions, boolean korean) {
        StringBuilder sb = new StringBuilder();

        if (korean) {
            sb.append("§6[AI] ═══════════════════════════════════════\n");
            sb.append("§e[AI] 프롬프트가 모호합니다. 더 자세한 정보가 필요합니다.\n");
            sb.append("§e[AI] 다음 중 하나를 선택하거나 더 자세한 프롬프트를 입력하세요:\n");
            sb.append("§6[AI] ═══════════════════════════════════════\n");
        } else {
            sb.append("§6[AI] ═══════════════════════════════════════\n");
            sb.append("§e[AI] Your prompt is ambiguous. More details needed.\n");
            sb.append("§e[AI] Choose one option below or provide a more detailed prompt:\n");
            sb.append("§6[AI] ═══════════════════════════════════════\n");
        }

        for (Suggestion s : suggestions) {
            sb.append("\n§a[").append(s.getId()).append("] §f").append(s.getTitle()).append("\n");
            sb.append("§7    ").append(s.getDescription()).append("\n");
        }

        sb.append("\n§6[AI] ═══════════════════════════════════════\n");
        if (korean) {
            sb.append("§b[AI] 선택 방법:\n");
            sb.append("§b[AI]   /bp ai select <번호> §7- 옵션 선택 (예: /bp ai select 1)\n");
            sb.append("§b[AI]   /bp ai agent <상세 프롬프트> §7- 직접 상세 설명 입력\n");
        } else {
            sb.append("§b[AI] How to choose:\n");
            sb.append("§b[AI]   /bp ai select <number> §7- Select option (e.g., /bp ai select 1)\n");
            sb.append("§b[AI]   /bp ai agent <detailed prompt> §7- Provide detailed description\n");
        }
        sb.append("§6[AI] ═══════════════════════════════════════");

        return sb.toString();
    }
}
