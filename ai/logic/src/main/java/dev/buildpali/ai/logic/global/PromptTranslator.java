package dev.buildpali.ai.logic.global;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 프롬프트 번역기
 *
 * AI 프롬프트를 언어 간 번역합니다.
 */
public class PromptTranslator {

    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    /**
     * 번역 결과
     */
    public static class TranslationResult {
        public String originalText;
        public String translatedText;
        public LanguageDetector.Language sourceLanguage;
        public LanguageDetector.Language targetLanguage;
        public double confidence;
        public long translationTimeMs;

        public TranslationResult(String original, String translated,
                                LanguageDetector.Language source,
                                LanguageDetector.Language target,
                                double conf, long timeMs) {
            this.originalText = original;
            this.translatedText = translated;
            this.sourceLanguage = source;
            this.targetLanguage = target;
            this.confidence = conf;
            this.translationTimeMs = timeMs;
        }
    }

    // 간단한 번역 맵 (실제로는 NMT 모델 사용)
    private static final Map<String, Map<String, String>> TRANSLATIONS = new HashMap<>();

    static {
        // 한국어 → 영어
        Map<String, String> koToEn = new HashMap<>();
        koToEn.put("대칭", "symmetrical");
        koToEn.put("중세", "medieval");
        koToEn.put("성", "castle");
        koToEn.put("지어줘", "build");
        koToEn.put("현대", "modern");
        koToEn.put("일본", "Japanese");

        // 영어 → 한국어
        Map<String, String> enToKo = new HashMap<>();
        enToKo.put("symmetrical", "대칭");
        enToKo.put("medieval", "중세");
        enToKo.put("castle", "성");
        enToKo.put("build", "지어줘");
        enToKo.put("modern", "현대");
        enToKo.put("Japanese", "일본");

        TRANSLATIONS.put("ko-en", koToEn);
        TRANSLATIONS.put("en-ko", enToKo);
    }

    /**
     * 프롬프트 번역
     */
    public TranslationResult translate(String text,
                                       LanguageDetector.Language source,
                                       LanguageDetector.Language target) {
        long startTime = System.currentTimeMillis();

        // 같은 언어면 그대로 반환
        if (source == target) {
            return new TranslationResult(text, text, source, target, 1.0, 0);
        }

        // 간단한 번역 시뮬레이션
        String translationKey = source.code + "-" + target.code;
        Map<String, String> translationMap = TRANSLATIONS.getOrDefault(translationKey, new HashMap<>());

        String translated = text;
        double confidence = 0.85;  // 기본 신뢰도

        // 단어별 번역 시도
        String[] words = WHITESPACE_PATTERN.split(text);
        StringBuilder result = new StringBuilder();

        for (String word : words) {
            String lowerWord = word.toLowerCase(Locale.ROOT);
            String mapped = translationMap.get(lowerWord);
            if (mapped != null) {
                result.append(mapped).append(' ');
                confidence = Math.min(1.0, confidence + 0.05);
            } else {
                result.append(word).append(' ');
                confidence = Math.max(0.5, confidence - 0.02);
            }
        }

        translated = result.toString().trim();
        long translationTime = System.currentTimeMillis() - startTime;

        return new TranslationResult(text, translated, source, target, confidence, translationTime);
    }

    /**
     * 일괄 번역
     */
    public List<TranslationResult> translateBatch(List<String> texts,
                                                  LanguageDetector.Language source,
                                                  LanguageDetector.Language target) {
        return texts.stream()
            .map(text -> translate(text, source, target))
            .collect(Collectors.toList());
    }
}

