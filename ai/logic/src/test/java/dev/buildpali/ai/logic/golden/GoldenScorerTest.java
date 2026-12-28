package dev.buildpali.ai.logic.golden;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks golden scoring: normalising, form matching, invented-command detection and the run summary. */
class GoldenScorerTest {

    private static final List<String> REFERENCE = Arrays.asList(
            "/bp edit set [<pattern>] [<opts>]",
            "/bp generate sphere [<pattern>] [<radius>] [<opts>]",
            "/bp history undo [<type>] [<times>]");

    private final GoldenScorer scorer = new GoldenScorer(GoldenScorer.pathsFromReference(REFERENCE));

    @Test
    void normalisesSlashCaseNamespaceAndBackticks() {
        assertEquals(Arrays.asList("bp", "edit", "set", "stone"), GoldenScorer.normalize("`/BP  edit set Minecraft:Stone`"));
        assertTrue(GoldenScorer.normalize("  ").isEmpty());
        assertEquals(Arrays.asList("bp", "edit", "set", "stone"), GoldenScorer.normalize("@offset 0 1 0 /bp edit set stone"));
        assertEquals(Arrays.asList("@offset", "0", "1", "0"), GoldenScorer.normalize("@offset 0 1 0"));
    }

    @Test
    void formNeedsPathPrefixAndArgsInOrderWithGapsAllowed() {
        GoldenCase.Form f = GoldenSet.parseForm("x", "bp generate sphere : glass 15 -h|hollow=true");
        assertTrue(GoldenScorer.matches(f, GoldenScorer.normalize("/bp generate sphere glass 15 at=0,64,0 hollow=true")));
        assertFalse(GoldenScorer.matches(f, GoldenScorer.normalize("/bp generate sphere glass 15")), "missing hollow");
        assertFalse(GoldenScorer.matches(f, GoldenScorer.normalize("/bp generate sphere 15 glass -h")), "wrong order");
        assertFalse(GoldenScorer.matches(f, GoldenScorer.normalize("/bp generate dome glass 15 -h")), "wrong path");
    }

    @Test
    void argSpecsSupportAnyPrefixAndContains() {
        assertTrue(GoldenScorer.argMatches("*", "anything"));
        assertTrue(GoldenScorer.argMatches("spruce*", "spruce_mega"));
        assertTrue(GoldenScorer.argMatches("~mossy", "70%stone_bricks,30%mossy_stone_bricks"));
        assertTrue(GoldenScorer.argMatches("up|down", "down"));
        assertFalse(GoldenScorer.argMatches("~", "x"), "a bare ~ is not a wildcard");
        assertFalse(GoldenScorer.argMatches("stone", "cobblestone"));
    }

    @Test
    void unknownBpPathIsInvalidButVanillaAndOffsetAreNot() {
        assertTrue(scorer.isInvalid(GoldenScorer.normalize("bp edit paint stone")));
        assertFalse(scorer.isInvalid(GoldenScorer.normalize("bp edit set stone")));
        assertFalse(scorer.isInvalid(GoldenScorer.normalize("fill 0 0 0 1 1 1 stone")));
        assertFalse(scorer.isInvalid(GoldenScorer.normalize("@offset 0 1 0")));
        assertFalse(new GoldenScorer(Collections.<List<String>>emptyList()).isInvalid(GoldenScorer.normalize("bp x")));
    }

    @Test
    void aBareCategoryLineDoesNotMakeItsUnknownSubcommandsValid() {
        GoldenScorer s = new GoldenScorer(GoldenScorer.pathsFromReference(Arrays.asList("/bp edit", "/bp edit set [<pattern>]")));
        assertTrue(s.isInvalid(GoldenScorer.normalize("bp edit clear")));
        assertFalse(s.isInvalid(GoldenScorer.normalize("bp edit")));
        assertFalse(s.isInvalid(GoldenScorer.normalize("bp edit set stone")));
    }

    @Test
    void caseIsAcceptedByAnyCommandAndInvalidOnesAreListed() {
        GoldenCase c = new GoldenCase("set-01", "set", "fill with stone", "ctx",
                Collections.singletonList(GoldenSet.parseForm("set-01", "bp edit set : stone")));
        GoldenScorer.CaseResult ok = scorer.score(c, Arrays.asList("@offset 0 0 0", "bp edit walls stone", "bp edit set stone"));
        assertTrue(ok.accepted());
        assertEquals("bp edit set stone", ok.matched());
        assertEquals(Collections.singletonList("bp edit walls stone"), ok.invalid());

        GoldenScorer.CaseResult miss = scorer.score(c, Collections.<String>emptyList());
        assertFalse(miss.accepted());
        assertNull(miss.matched());
    }

    @Test
    void summaryCountsRatesPerCategoryAndEmptyOrInvalidAnswers() {
        GoldenCase a = new GoldenCase("a", "set", "i", "c", Collections.singletonList(GoldenSet.parseForm("a", "bp edit set : stone")));
        GoldenCase b = new GoldenCase("b", "history", "i", "c", Collections.singletonList(GoldenSet.parseForm("b", "bp history undo")));
        GoldenScorer.Summary s = GoldenScorer.summarize(Arrays.asList(
                scorer.score(a, Collections.singletonList("bp edit set stone")),
                scorer.score(a, Collections.singletonList("bp edit fill stone")),
                scorer.score(b, Collections.<String>emptyList())));
        assertEquals(3, s.total());
        assertEquals(1, s.accepted());
        assertEquals(1, s.noCommand());
        assertEquals(1, s.withInvalid());
        assertEquals(1.0 / 3.0, s.rate(), 1e-9);
        assertArrayEquals(new int[]{1, 2}, s.byCategory().get("set"));
        assertArrayEquals(new int[]{0, 1}, s.byCategory().get("history"));
    }
}
