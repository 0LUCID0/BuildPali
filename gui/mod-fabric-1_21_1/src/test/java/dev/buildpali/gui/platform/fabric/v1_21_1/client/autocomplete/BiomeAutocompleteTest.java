package dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete;

import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks biome name suggestions: empty, partial and unknown queries, short and grouped lists, known-biome checks and
 * cache reset.
 */
@DisplayName("BiomeAutocomplete Unit Tests")
class BiomeAutocompleteTest {

    @BeforeAll
    static void setUp() {
        try {
            SharedConstants.createGameVersion();
        } catch (Throwable ignored) {
        }
        BiomeAutocomplete.invalidateCache();
    }

    @Test
    @DisplayName("suggest: null 또는 빈 입력 시 기본 상위 제안 반환")
    void testSuggestEmpty() {
        String[] emptySuggest = BiomeAutocomplete.suggest("");
        assertNotNull(emptySuggest);
        assertTrue(emptySuggest.length > 0);
        assertTrue(emptySuggest.length <= 5);

        String[] nullSuggest = BiomeAutocomplete.suggest(null);
        assertNotNull(nullSuggest);
        assertTrue(nullSuggest.length > 0);
        assertTrue(nullSuggest.length <= 5);
    }

    @Test
    @DisplayName("suggest: shorthand 및 namespace 검색 매칭")
    void testSuggestQuery() {
        String[] shorthand = BiomeAutocomplete.suggest("plains");
        assertNotNull(shorthand);
        assertTrue(shorthand.length > 0);
        boolean containsPlains = false;
        for (String b : shorthand) {
            if (b.equals("minecraft:plains")) {
                containsPlains = true;
                break;
            }
        }
        assertTrue(containsPlains, "Should contain minecraft:plains");

        String[] namespace = BiomeAutocomplete.suggest("minecraft:desert");
        assertNotNull(namespace);
        assertTrue(namespace.length > 0);
        assertEquals("minecraft:desert", namespace[0]);
    }

    @Test
    @DisplayName("suggest: 일치하는 바이옴이 없을 경우 정규화된 입력 반환")
    void testSuggestUnknownFallback() {
        String[] result = BiomeAutocomplete.suggest("unknown_custom_biome_123");
        assertNotNull(result);
        assertEquals(1, result.length);
        assertEquals("minecraft:unknown_custom_biome_123", result[0]);
    }

    @Test
    @DisplayName("isBiomeKnown: 표준 바이옴 및 예외 입력 검증")
    void testIsBiomeKnown() {
        assertTrue(BiomeAutocomplete.isBiomeKnown("minecraft:plains"));
        assertTrue(BiomeAutocomplete.isBiomeKnown("plains"));
        assertTrue(BiomeAutocomplete.isBiomeKnown("desert"));
        assertTrue(BiomeAutocomplete.isBiomeKnown("minecraft:badlands"));

        assertFalse(BiomeAutocomplete.isBiomeKnown(null));
        assertFalse(BiomeAutocomplete.isBiomeKnown(""));
        assertFalse(BiomeAutocomplete.isBiomeKnown("completely_fake_biome_xyz_999"));
    }

    @Test
    @DisplayName("suggestShort: 접두사 기반 단축 이름 제안 검증")
    void testSuggestShort() {
        assertEquals(0, BiomeAutocomplete.suggestShort(null).length);
        assertEquals(0, BiomeAutocomplete.suggestShort("").length);

        String[] suggestions = BiomeAutocomplete.suggestShort("pla");
        assertNotNull(suggestions);
        assertTrue(suggestions.length > 0);
        boolean foundPlains = false;
        for (String s : suggestions) {
            if (s.equals("plains")) {
                foundPlains = true;
                break;
            }
        }
        assertTrue(foundPlains);
    }

    @Test
    @DisplayName("suggestGrouped: 카테고리별 바이옴 그룹화 검증")
    void testSuggestGrouped() {
        var grouped = BiomeAutocomplete.suggestGrouped("desert");
        assertNotNull(grouped);
        assertFalse(grouped.isEmpty());
    }

    @Test
    @DisplayName("getAllBiomes and invalidateCache: 캐시 및 전체 목록 반환 검증")
    void testGetAllBiomesAndInvalidateCache() {
        String[] all = BiomeAutocomplete.getAllBiomes();
        assertNotNull(all);
        assertTrue(all.length >= 50, "Vanilla biomes fallback should provide 50+ biomes");

        BiomeAutocomplete.invalidateCache();
        String[] afterInvalidate = BiomeAutocomplete.getAllBiomes();
        assertNotNull(afterInvalidate);
        assertEquals(all.length, afterInvalidate.length);
    }
}
