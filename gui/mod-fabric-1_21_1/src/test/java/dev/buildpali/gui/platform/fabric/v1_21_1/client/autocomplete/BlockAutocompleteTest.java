package dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete;

import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BlockAutocomplete Unit Tests")
class BlockAutocompleteTest {

    @BeforeAll
    static void setUp() {
        try {
            SharedConstants.createGameVersion();
        } catch (Throwable ignored) {
        }
        BlockAutocomplete.invalidateCache();
    }

    @Test
    @DisplayName("suggest: null 또는 빈 입력 시 기본 상위 제안 반환")
    void testSuggestEmpty() {
        String[] emptySuggest = BlockAutocomplete.suggest("");
        assertNotNull(emptySuggest);

        String[] nullSuggest = BlockAutocomplete.suggest(null);
        assertNotNull(nullSuggest);
    }

    @Test
    @DisplayName("isBlockKnown: null 또는 빈 문자열 입력 시 false 반환")
    void testIsBlockKnownEdgeCases() {
        assertFalse(BlockAutocomplete.isBlockKnown(null));
        assertFalse(BlockAutocomplete.isBlockKnown(""));
        assertFalse(BlockAutocomplete.isBlockKnown("completely_impossible_block_name_xyz_999"));
    }

    @Test
    @DisplayName("suggestShort: null 또는 빈 입력 시 빈 배열 반환")
    void testSuggestShortEdgeCases() {
        assertEquals(0, BlockAutocomplete.suggestShort(null).length);
        assertEquals(0, BlockAutocomplete.suggestShort("").length);
    }

    @Test
    @DisplayName("invalidateCache: 캐시 무효화 후 재조회 안전성 검증")
    void testInvalidateCache() {
        BlockAutocomplete.invalidateCache();
        String[] blocks = BlockAutocomplete.getAllBlocks();
        assertNotNull(blocks);

        // 다시 무효화해도 안전하게 동작
        BlockAutocomplete.invalidateCache();
        assertNotNull(BlockAutocomplete.suggest("stone"));
    }

    @Test
    @DisplayName("suggestGrouped: 제안 결과 카테고리 그룹화 검증")
    void testSuggestGrouped() {
        var grouped = BlockAutocomplete.suggestGrouped("stone");
        assertNotNull(grouped);
    }

    @Test
    @DisplayName("getColorVariants: 특정 재질 색상 변종 조회 안전성 검증")
    void testGetColorVariants() {
        String[] variants = BlockAutocomplete.getColorVariants("wool");
        assertNotNull(variants);
    }

    @Test
    @DisplayName("suggest: 퍼지 매칭(FuzzyMatcher)을 통한 약어 검색 제안 검증")
    void testFuzzyMatchSuggest() {
        String[] suggestions = BlockAutocomplete.suggest("stbr");
        assertNotNull(suggestions);
        assertTrue(suggestions.length > 0);
        boolean foundStoneBricks = false;
        for (String s : suggestions) {
            if (s.contains("stone_bricks")) {
                foundStoneBricks = true;
                break;
            }
        }
        assertTrue(foundStoneBricks, "약어 stbr 검색 시 stone_bricks가 제안되어야 함");
    }
}
