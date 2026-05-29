package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * AI 프롬프트용 locale i18n 해석 유틸.
 *
 * <p>전체 locale(예: {@code zh_cn})를 먼저 조회하고,
 * 없으면 언어 코드(예: {@code zh})로 fallback 한다.
 */
public final class AiLocaleSupport {
    public static final String DEFAULT_LOCALE_CODE = "en_us";
    private static final String DEFAULT_RESPONSE_LANGUAGE = "English";

    private static final Map<String, String> PROMPT_LANGUAGE_BY_LOCALE = createPromptLanguageMap();

    private AiLocaleSupport() {}

    public static String resolvePromptLanguage(String localeCode) {
        String normalizedLocale = normalizeLocale(localeCode);
        if (normalizedLocale == null) {
            return DEFAULT_RESPONSE_LANGUAGE;
        }

        String fullMatch = PROMPT_LANGUAGE_BY_LOCALE.get(normalizedLocale);
        if (fullMatch != null) {
            return fullMatch;
        }

        int separator = normalizedLocale.indexOf('_');
        String languageCode = separator >= 0 ? normalizedLocale.substring(0, separator) : normalizedLocale;
        return PROMPT_LANGUAGE_BY_LOCALE.getOrDefault(languageCode, DEFAULT_RESPONSE_LANGUAGE);
    }

    public static String normalizeLocale(String localeCode) {
        if (localeCode == null || localeCode.isBlank()) {
            return null;
        }
        return localeCode.trim().toLowerCase(Locale.ROOT).replace('-', '_');
    }

    public static String normalizeLocaleOrDefault(String localeCode) {
        String normalized = normalizeLocale(localeCode);
        return normalized == null ? DEFAULT_LOCALE_CODE : normalized;
    }

    private static Map<String, String> createPromptLanguageMap() {
        Map<String, String> map = new HashMap<>();

        map.put("en", "English");
        map.put("ko", "Korean");
        map.put("ja", "Japanese");
        map.put("zh", "Chinese");
        map.put("zh_cn", "Simplified Chinese");
        map.put("zh_tw", "Traditional Chinese");
        map.put("es", "Spanish");
        map.put("fr", "French");
        map.put("de", "German");
        map.put("it", "Italian");
        map.put("pt", "Portuguese");
        map.put("pt_br", "Brazilian Portuguese");
        map.put("ru", "Russian");
        map.put("tr", "Turkish");
        map.put("pl", "Polish");
        map.put("nl", "Dutch");
        map.put("sv", "Swedish");
        map.put("uk", "Ukrainian");
        map.put("vi", "Vietnamese");
        map.put("th", "Thai");
        map.put("id", "Indonesian");
        map.put("cs", "Czech");
        map.put("ro", "Romanian");
        map.put("hu", "Hungarian");

        return Map.copyOf(map);
    }
}

