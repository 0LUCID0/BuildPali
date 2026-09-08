package dev.buildpali.ai.logic.global;

import java.util.List;

/**
 * 다언어 AI 시스템
 *
 * 언어 감지, 번역, 처리를 통합 관리합니다.
 */
public class MultilingualAI {

    private final LanguageDetector languageDetector;
    private final PromptTranslator translator;
    private final CulturalAI culturalAI;

    public MultilingualAI() {
        this.languageDetector = new LanguageDetector();
        this.translator = new PromptTranslator();
        this.culturalAI = new CulturalAI();
    }

    /**
     * 사용자 입력 처리 (다언어)
     */
    public AIResponse processMultilingualInput(String userId, String input) {
        long startTime = System.currentTimeMillis();

        // 1. 사용자 언어 감지
        LanguageDetector.Language detectedLanguage =
            languageDetector.detectFromText(input);
        languageDetector.setUserLanguage(userId, detectedLanguage);

        // 2. 영어로 번역 (내부 처리용)
        PromptTranslator.TranslationResult translated =
            translator.translate(input, detectedLanguage, LanguageDetector.Language.ENGLISH);

        // 3. AI 처리 (영어 프롬프트)
        String aiResult = processAICommand(translated.translatedText);

        // 4. 결과를 원본 언어로 역번역
        PromptTranslator.TranslationResult backTranslated =
            translator.translate(aiResult,
                                LanguageDetector.Language.ENGLISH,
                                detectedLanguage);

        long processingTime = System.currentTimeMillis() - startTime;

        return new AIResponse(
            input,
            backTranslated.translatedText,
            detectedLanguage,
            translated.confidence,
            processingTime
        );
    }

    /**
     * AI 명령어 처리 (시뮬레이션)
     */
    private String processAICommand(String command) {
        // 실제로는 AI 모델이 처리
        if (command.contains("castle")) {
            return "Building a medieval castle with symmetric structure";
        } else if (command.contains("modern")) {
            return "Building a modern architectural structure";
        } else if (command.contains("Japanese")) {
            return "Building a traditional Japanese temple";
        }
        return "Building structure based on your requirements";
    }

    /**
     * 사용자 언어 설정
     */
    public void setUserLanguage(String userId, LanguageDetector.Language language) {
        languageDetector.setUserLanguage(userId, language);
    }

    /**
     * 지원 언어 목록
     */
    public List<LanguageDetector.Language> getSupportedLanguages() {
        return languageDetector.getSupportedLanguages();
    }

    /**
     * 문화별 맞춤 AI 응답
     */
    public AIResponse processWithCulturalContext(String userId, String input, String culture) {
        AIResponse response = processMultilingualInput(userId, input);

        // 문화별 맞춤 처리 추가
        String culturalizedResult = culturalAI.adapToBulture(response.result, culture);
        response.result = culturalizedResult;

        return response;
    }

    /**
     * AI 응답
     */
    public static class AIResponse {
        public String originalInput;
        public String result;
        public LanguageDetector.Language language;
        public double translationConfidence;
        public long processingTimeMs;

        public AIResponse(String input, String result,
                         LanguageDetector.Language lang,
                         double confidence, long timeMs) {
            this.originalInput = input;
            this.result = result;
            this.language = lang;
            this.translationConfidence = confidence;
            this.processingTimeMs = timeMs;
        }

        public String toString() {
            return String.format(
                "AI Response\n" +
                "  Input: %s\n" +
                "  Language: %s\n" +
                "  Result: %s\n" +
                "  Translation confidence: %.1f%%\n" +
                "  Processing time: %dms",
                originalInput,
                language.displayName,
                result,
                translationConfidence * 100,
                processingTimeMs
            );
        }
    }
}

/**
 * 문화별 AI (placeholder)
 */
class CulturalAI {
    public String adapToBulture(String text, String culture) {
        // 실제로는 문화별 조정 로직 구현
        return text;
    }
}

