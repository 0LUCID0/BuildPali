package dev.buildpali.core.logic.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link OutputPolicy} defaults, parsing, alias expansion thresholds, coalescing windows, and chat milestones.
 */
class OutputPolicyTest {

    @Test
    void defaultsDescribeAndImmutableMutations() {
        OutputPolicy d = OutputPolicy.DEFAULT;
        assertEquals(OutputPolicy.AliasExpand.FIRST, d.aliasExpand());
        assertEquals(OutputPolicy.ResultDetail.SUMMARY, d.result());
        assertTrue(d.coalesce());
        assertEquals(OutputPolicy.ProgressDisplay.ACTIONBAR, d.progress());
        assertTrue(d.errorHints());
        assertEquals("alias_expand=first result=summary coalesce=on progress=actionbar error_hints=on", d.describe());

        OutputPolicy edited = d.withAliasExpand(OutputPolicy.AliasExpand.OFF)
            .withResult(OutputPolicy.ResultDetail.VERBOSE)
            .withCoalesce(false)
            .withProgress(OutputPolicy.ProgressDisplay.CHAT)
            .withErrorHints(false);
        assertEquals(OutputPolicy.AliasExpand.FIRST, d.aliasExpand());
        assertEquals("alias_expand=off result=verbose coalesce=off progress=chat error_hints=off", edited.describe());
    }

    @Test
    void enumParsersAreCaseInsensitiveAndRejectUnknowns() {
        assertEquals(OutputPolicy.AliasExpand.ALWAYS, OutputPolicy.AliasExpand.parse(" Always "));
        assertNull(OutputPolicy.AliasExpand.parse("sometimes"));
        assertNull(OutputPolicy.AliasExpand.parse(null));

        assertEquals(OutputPolicy.ResultDetail.VERBOSE, OutputPolicy.ResultDetail.parse("VERBOSE"));
        assertNull(OutputPolicy.ResultDetail.parse("full"));

        assertEquals(OutputPolicy.ProgressDisplay.CHAT, OutputPolicy.ProgressDisplay.parse("chat"));
        assertNull(OutputPolicy.ProgressDisplay.parse("bossbar"));
    }

    @Test
    void aliasExpansionRespectsFirstAlwaysAndOff() {
        OutputPolicy first = OutputPolicy.DEFAULT;
        assertTrue(first.shouldShowAliasExpansion(0));
        assertTrue(first.shouldShowAliasExpansion(1));
        assertTrue(first.shouldShowAliasExpansion(2));
        assertFalse(first.shouldShowAliasExpansion(3));

        OutputPolicy always = first.withAliasExpand(OutputPolicy.AliasExpand.ALWAYS);
        assertTrue(always.shouldShowAliasExpansion(0));
        assertTrue(always.shouldShowAliasExpansion(99));

        OutputPolicy off = first.withAliasExpand(OutputPolicy.AliasExpand.OFF);
        assertFalse(off.shouldShowAliasExpansion(0));
    }

    @Test
    void coalescingChecksCategoryTimeWindowAndToggle() {
        OutputPolicy enabled = OutputPolicy.DEFAULT;
        assertTrue(enabled.shouldCoalesce("job.set", 1500L, "job.set", 1000L));
        assertFalse(enabled.shouldCoalesce("job.set", 2200L, "job.set", 1000L));
        assertFalse(enabled.shouldCoalesce("job.replace", 1500L, "job.set", 1000L));
        assertFalse(enabled.shouldCoalesce("job.set", 900L, "job.set", 1000L));

        OutputPolicy disabled = enabled.withCoalesce(false);
        assertFalse(disabled.shouldCoalesce("job.set", 1500L, "job.set", 1000L));
    }

    @Test
    void chatMilestonesAdvanceStrictlyUpThroughSeventyFivePercent() {
        OutputPolicy d = OutputPolicy.DEFAULT;
        assertEquals(-1, d.chatMilestone(10.0, 0));
        assertEquals(25, d.chatMilestone(25.0, 0));
        assertEquals(-1, d.chatMilestone(49.0, 25));
        assertEquals(50, d.chatMilestone(60.0, 25));
        assertEquals(75, d.chatMilestone(80.0, 50));
        assertEquals(-1, d.chatMilestone(95.0, 75));
        assertEquals(-1, d.chatMilestone(100.0, 0));
    }
}
