package dev.buildpali.ai.logic.global;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 언어 감지기
 *
 * 사용자 입력과 설정을 통해 사용 언어를 감지합니다.
 */
public class LanguageDetector {

    /**
     * 지원 언어
     */
    public enum Language {
        KOREAN("ko", "Korean"),
        JAPANESE("ja", "日本語"),
        CHINESE("zh", "中文"),
        ENGLISH("en", "English"),
        SPANISH("es", "Español"),
        FRENCH("fr", "Français"),
        GERMAN("de", "Deutsch"),
        RUSSIAN("ru", "Русский"),
        PORTUGUESE("pt", "Português"),
        ARABIC("ar", "العربية");

        public final String code;
        public final String displayName;

        Language(String code, String displayName) {
            this.code = code;
            this.displayName = displayName;
        }

        public static Language fromCode(String code) {
            for (Language lang : values()) {
                if (lang.code.equals(code)) {
                    return lang;
                }
            }
            return ENGLISH;  // 기본값
        }
    }

    private Map<String, Language> userLanguageCache = new HashMap<>();

    /**
     * 사용자 언어 감지
     */
    public Language detectLanguage(String userId) {
        // 캐시 확인
        if (userLanguageCache.containsKey(userId)) {
            return userLanguageCache.get(userId);
        }

        // 기본값 영어
        return Language.ENGLISH;
    }

    /**
     * 언어 설정
     */
    public void setUserLanguage(String userId, Language language) {
        userLanguageCache.put(userId, language);
    }

    /**
     * 텍스트 기반 언어 감지
     */
    public Language detectFromText(String text) {
        if (text == null || text.isEmpty()) {
            return Language.ENGLISH;
        }

        // 문자 범위를 기반으로 언어 식별
        for (char c : text.toCharArray()) {
            // 한글 (Korean)
            if (c >= 0xAC00 && c <= 0xD7AF) {
                return Language.KOREAN;
            }
            // 히라가나/가타카나 (Japanese)
            if ((c >= 0x3040 && c <= 0x309F) || (c >= 0x30A0 && c <= 0x30FF)) {
                return Language.JAPANESE;
            }
            // 한자 (Chinese)
            if ((c >= 0x4E00 && c <= 0x9FFF) || (c >= 0x3400 && c <= 0x4DBF)) {
                return Language.CHINESE;
            }
            // 아랍어 (Arabic)
            if (c >= 0x0600 && c <= 0x06FF) {
                return Language.ARABIC;
            }
            // 키릴 (Russian)
            if (c >= 0x0400 && c <= 0x04FF) {
                return Language.RUSSIAN;
            }
        }

        return Language.ENGLISH;  // 기본값
    }

    /**
     * 모든 지원 언어 조회
     */
    public List<Language> getSupportedLanguages() {
        return Arrays.asList(Language.values());
    }
}

