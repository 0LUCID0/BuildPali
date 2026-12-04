package dev.buildpali.gui.common.search;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;

/**
 * Checks fuzzy search scoring order (prefix, initials, contains, fuzzy) and result ranking for empty and mismatched
 * queries.
 */
class FuzzyMatcherTest {

    @Test
    @DisplayName("null 또는 빈 쿼리 전달 시 안전하게 기본 점수 반환")
    void testNullOrEmptyQueries() {
        assertEquals(0, FuzzyMatcher.score(null, "brush"));
        assertEquals(0, FuzzyMatcher.score("brush", null));
        assertEquals(0, FuzzyMatcher.score("brush", ""));
        assertEquals(Integer.MIN_VALUE, FuzzyMatcher.scoreAny("brush", (String[]) null));
        assertEquals(Integer.MIN_VALUE, FuzzyMatcher.scoreAny("brush"));
    }

    @Test
    @DisplayName("접두사 완전 일치(Prefix Match) 최고 우선순위 점수 산정 검증")
    void testPrefixMatch() {
        int score1 = FuzzyMatcher.score("Brush Studio", "brush");
        int score2 = FuzzyMatcher.score("Brush Studio", "br");
        assertTrue(score1 > 100);
        assertTrue(score2 > 100);
    }

    @Test
    @DisplayName("단어 이니셜 매칭 (공백, 하이픈, 언더스코어, 슬래시) 검증")
    void testInitialsMatch() {
        int scoreSpaces = FuzzyMatcher.score("Brush Studio Modal", "bs");
        assertTrue(scoreSpaces >= 50);

        int scoreHyphen = FuzzyMatcher.score("world-edit-brush", "web");
        assertTrue(scoreHyphen >= 50);

        int scoreSlash = FuzzyMatcher.score("//set-sphere", "ss");
        assertTrue(scoreSlash >= 50);
    }

    @Test
    @DisplayName("부분 문자열(contains) 매칭 검증")
    void testContainsMatch() {
        int score = FuzzyMatcher.score("Select Region Inspector", "region");
        assertEquals(30, score);
    }

    @Test
    @DisplayName("비연속 퍼지 매칭 및 불일치 시 Integer.MIN_VALUE 반환 검증")
    void testFuzzyMatchAndMismatch() {
        int fuzzyScore = FuzzyMatcher.score("SelectionBoxRenderer", "sbr");
        assertTrue(fuzzyScore > 0 && fuzzyScore < 50);

        int mismatch = FuzzyMatcher.score("SelectionBoxRenderer", "xyz");
        assertEquals(Integer.MIN_VALUE, mismatch);
    }

    @Test
    @DisplayName("scoreAny: 다중 후보 중 최고 점수 선택 검증")
    void testScoreAny() {
        int best = FuzzyMatcher.scoreAny("set", "Brush Tool", "WorldEdit //set", "Palette Studio");
        // "WorldEdit //set" should score at least contains (+30) or prefix
        assertTrue(best >= 30);

        int noMatch = FuzzyMatcher.scoreAny("xyz", "Apple", "Banana", "Cherry");
        assertEquals(Integer.MIN_VALUE, noMatch);
    }

    @Test
    @DisplayName("rankMatches: 퍼지 점수순 랭킹 및 상위 개수 제한 검증")
    void testRankMatches() {
        var list = List.of("minecraft:stone", "minecraft:stone_bricks", "minecraft:cobblestone", "minecraft:smooth_stone");
        var ranked = FuzzyMatcher.rankMatches(list, "stbr", 2);
        assertFalse(ranked.isEmpty());
        assertEquals("minecraft:stone_bricks", ranked.get(0));

        var emptyQ = FuzzyMatcher.rankMatches(list, "", 2);
        assertEquals(2, emptyQ.size());

        var noMatch = FuzzyMatcher.rankMatches(list, "zzz", 5);
        assertTrue(noMatch.isEmpty());
    }
}
