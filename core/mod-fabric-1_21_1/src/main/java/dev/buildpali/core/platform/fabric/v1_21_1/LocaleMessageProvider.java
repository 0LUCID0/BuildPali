package dev.buildpali.core.platform.fabric.v1_21_1;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Language;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Helper for translating BuildPali messages using Minecraft's language resources.
 */
public final class LocaleMessageProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocaleMessageProvider.class);
    private static final Gson GSON = new Gson();
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() { }.getType();

    // Global cache for loaded locale maps to avoid repeated parsing
    private static final ConcurrentHashMap<String, Map<String, String>> LOCALE_CACHE = new ConcurrentHashMap<>();

    private final BuildPaliConfig config;
    private final Map<String, String> fallbackTranslations;

    public LocaleMessageProvider(BuildPaliConfig config) {
        this.config = config;

        // Ensure default english is loaded eagerly for reliable fallbacks
        ensureLocaleLoaded("en_us");

        String fallback = config != null ? config.getFallbackLocale() : null;
        if (fallback != null) {
            ensureLocaleLoaded(fallback);
        }

        this.fallbackTranslations = loadLocale(fallback == null ? "en_us" : fallback);
    }

    public MutableText translate(String key, String... placeholders) {
        String raw = getRawString(key, placeholders);
        return Text.literal(raw);
    }

    /**
     * Gets the raw translated string with placeholders substituted.
     * Useful for help messages that need to be split by newlines.
     */
    public String getRawString(String key, String... placeholders) {
        String raw = resolveTranslation(key);
        Map<String, String> values = new HashMap<>();
        values.put("prefix", resolveTranslation("msg.prefix"));

        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            values.put(placeholders[i], placeholders[i + 1]);
        }

        // Replace named placeholders
        for (Map.Entry<String, String> entry : values.entrySet()) {
            raw = raw.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        return raw;
    }

    private String resolveTranslation(String key) {
        if (config != null && config.isEnableLocalization()) {
            Language language = Language.getInstance();
            if (language != null && language.hasTranslation(key)) {
                return language.get(key);
            }
        }
        return fallbackTranslations.getOrDefault(key, key);
    }

    private void ensureLocaleLoaded(String localeId) {
        if (localeId == null) return;
        String normalized = localeId.toLowerCase(Locale.ROOT);
        LOCALE_CACHE.computeIfAbsent(normalized, id -> {
            Map<String, String> loaded = loadLocaleInternal(id);
            return loaded != null ? loaded : Collections.emptyMap();
        });
    }

    private Map<String, String> loadLocale(String localeId) {
        if (localeId == null) {
            return Collections.emptyMap();
        }
        String normalized = localeId.toLowerCase(Locale.ROOT);
        Map<String, String> cached = LOCALE_CACHE.get(normalized);
        if (cached != null) return cached;

        Map<String, String> loaded = loadLocaleInternal(normalized);
        if (loaded == null) return Collections.emptyMap();
        LOCALE_CACHE.putIfAbsent(normalized, loaded);
        return loaded;
    }

    private Map<String, String> loadLocaleInternal(String normalized) {
        String resourcePath = "assets/" + BuildPaliCoreFabricMod.MOD_ID + "/lang/" + normalized + ".json";
        try (InputStream input = LocaleMessageProvider.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (input == null) {
                LOGGER.warn("Missing locale resource {}", resourcePath);
                return Collections.emptyMap();
            }
            try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                Map<String, String> parsed = GSON.fromJson(reader, MAP_TYPE);
                return parsed != null ? parsed : Collections.emptyMap();
            }
        } catch (IOException ex) {
            LOGGER.error("Failed to load locale {}", resourcePath, ex);
            return Collections.emptyMap();
        }
    }
}
