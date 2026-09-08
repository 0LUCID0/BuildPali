package dev.buildpali.ai.logic.global;

import java.util.HashMap;
import java.util.Map;

/**
 * 문화 프로필
 *
 * 지역별 건축 문화와 미학적 특성을 정의합니다.
 */
public class CultureProfile {

    /**
     * 문화 유형
     */
    public enum Culture {
        KOREAN("ko", "Korea", 0.9, 0.8, 0.7),      // 대칭성 높음, 색상 풍부, 복잡도 중간
        JAPANESE("ja", "Japan", 0.5, 0.3, 0.4),    // 미니멀, 정원 강조, 간결함
        CHINESE("zh", "China", 0.8, 0.9, 0.9),     // 장식성, 기하학, 복잡도 높음
        EUROPEAN("eu", "Europe", 0.6, 0.7, 0.8),    // 클래식, 상세함, 대칭
        ARABIC("ar", "Arab", 0.7, 0.8, 0.6),      // 기하학 패턴, 정교함, 무늬
        AMERICAN("am", "USA", 0.4, 0.5, 0.5);    // 실용성, 단순함, 현대

        public final String code;
        public final String displayName;
        public final double symmetryPreference;
        public final double decorationLevel;
        public final double complexityLevel;

        Culture(String code, String name, double sym, double dec, double cmp) {
            this.code = code;
            this.displayName = name;
            this.symmetryPreference = sym;
            this.decorationLevel = dec;
            this.complexityLevel = cmp;
        }
    }

    private final Culture culture;
    private Map<String, Double> styleWeights = new HashMap<>();
    private Map<String, Double> colorPreferences = new HashMap<>();
    private Map<String, Double> materialWeights = new HashMap<>();

    private double symmetryScore;
    private double decorationScore;
    private double complexityScore;

    public CultureProfile(Culture culture) {
        this.culture = culture;
        this.symmetryScore = culture.symmetryPreference;
        this.decorationScore = culture.decorationLevel;
        this.complexityScore = culture.complexityLevel;

        initializeWeights();
    }

    /**
     * 가중치 초기화
     */
    private void initializeWeights() {
        switch (culture) {
            case KOREAN:
                // 한국 건축: 대칭성, 화려한 색상, 복잡한 지붕
                styleWeights.put("traditional", 0.9);
                styleWeights.put("symmetric", 0.9);
                colorPreferences.put("red", 0.9);
                colorPreferences.put("blue", 0.8);
                colorPreferences.put("gold", 0.7);
                materialWeights.put("wood", 0.8);
                materialWeights.put("tile", 0.9);
                break;

            case JAPANESE:
                // 일본 건축: 미니멀리즘, 목재 강조, 정원
                styleWeights.put("minimalist", 0.9);
                styleWeights.put("garden", 0.9);
                colorPreferences.put("natural_wood", 0.9);
                colorPreferences.put("white", 0.8);
                colorPreferences.put("black", 0.7);
                materialWeights.put("wood", 0.95);
                materialWeights.put("stone", 0.6);
                break;

            case CHINESE:
                // 중국 건축: 장식성, 기하학, 정교함
                styleWeights.put("decorative", 0.95);
                styleWeights.put("geometric", 0.9);
                colorPreferences.put("red", 0.95);
                colorPreferences.put("gold", 0.9);
                colorPreferences.put("yellow", 0.8);
                materialWeights.put("ceramic", 0.9);
                materialWeights.put("jade", 0.8);
                break;

            case EUROPEAN:
                // 유럽 건축: 클래식, 상세함, 아치
                styleWeights.put("classical", 0.9);
                styleWeights.put("detailed", 0.85);
                colorPreferences.put("stone_gray", 0.9);
                colorPreferences.put("white", 0.8);
                colorPreferences.put("earth_brown", 0.7);
                materialWeights.put("stone", 0.95);
                materialWeights.put("marble", 0.85);
                break;

            default:
                // 기본값
                styleWeights.put("modern", 0.7);
                colorPreferences.put("neutral", 0.8);
                materialWeights.put("concrete", 0.7);
        }
    }

    /**
     * 스타일 가중치 조회
     */
    public double getStyleWeight(String style) {
        return styleWeights.getOrDefault(style, 0.5);
    }

    /**
     * 색상 선호도 조회
     */
    public double getColorPreference(String color) {
        return colorPreferences.getOrDefault(color, 0.5);
    }

    /**
     * 재료 가중치 조회
     */
    public double getMaterialWeight(String material) {
        return materialWeights.getOrDefault(material, 0.5);
    }

    /**
     * 문화 특성 적용
     */
    public Map<String, Double> getAIAdjustments() {
        Map<String, Double> adjustments = new HashMap<>();

        adjustments.put("symmetry", symmetryScore);
        adjustments.put("decoration", decorationScore);
        adjustments.put("complexity", complexityScore);

        // 추가 조정
        adjustments.put("garden_integration", culture == Culture.JAPANESE ? 0.9 : 0.3);
        adjustments.put("geometric_patterns", culture == Culture.ARABIC ? 0.9 : 0.4);
        adjustments.put("minimalism", culture == Culture.JAPANESE ? 0.8 : 0.2);
        adjustments.put("ornamentation", culture == Culture.CHINESE ? 0.9 : 0.4);

        return adjustments;
    }

    /**
     * 문화 정보 출력
     */
    public String toString() {
        return String.format(
            "🌏 Culture Profile: %s\n" +
            "  Symmetry: %.1f%%\n" +
            "  Ornamentation: %.1f%%\n" +
            "  Complexity: %.1f%%",
            culture.displayName,
            symmetryScore * 100,
            decorationScore * 100,
            complexityScore * 100
        );
    }

    // Getters
    public Culture getCulture() { return culture; }
    public double getSymmetryScore() { return symmetryScore; }
    public double getDecorationScore() { return decorationScore; }
    public double getComplexityScore() { return complexityScore; }
}

