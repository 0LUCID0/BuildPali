package dev.buildpali.core.logic.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An edit sent right after a question about the selection is done with the answer, not before it. */
class HeldInOrderTest {

    private final HeldInOrder<String> held = new HeldInOrder<>(3);
    private final List<String> done = new ArrayList<>();

    private Runnable says(String what) {
        return () -> done.add(what);
    }

    @Test
    void whatComesAfterTheQuestionWaitsForTheAnswerInOrder() {
        held.run("ann", says("before"));
        held.begin("ann");
        held.run("ann", says("fill"));
        held.run("ann", says("copy"));
        held.run("bea", says("bea"));
        assertEquals(Arrays.asList("before", "bea"), done);
        held.settled("ann");
        assertEquals(Arrays.asList("before", "bea", "fill", "copy"), done);
        held.run("ann", says("after"));
        assertEquals("after", done.get(4));
    }

    @Test
    void aSecondQuestionAmongThemKeepsTheRestWaiting() {
        held.begin("ann");
        held.run("ann", says("fill"));
        held.run("ann", () -> held.begin("ann"));
        held.run("ann", says("copy"));
        held.settled("ann");
        assertEquals(Collections.singletonList("fill"), done);
        held.settled("ann");
        assertEquals(Arrays.asList("fill", "copy"), done);
    }

    @Test
    void aQuestionIsReplacedOnlyWhileNothingBuildsOnIt() {
        assertFalse(held.mayReplace("ann"));
        held.begin("ann");
        assertTrue(held.mayReplace("ann"));
        held.run("ann", says("fill"));
        assertFalse(held.mayReplace("ann"));
    }

    @Test
    void failedFilterDropsTheRestEvenWhenItWasQueuedItself() {
        held.begin("ann");
        held.run("ann", says("unsafe"));
        assertTrue(held.failed("ann"));
        held.settled("ann");
        held.begin("ann");
        held.run("ann", () -> held.begin("ann"));
        held.run("ann", says("unsafe too"));
        held.settled("ann");
        assertTrue(held.failed("ann"));
        held.run("ann", says("fresh"));
        assertEquals(Collections.singletonList("fresh"), done);
    }

    @Test
    void onlySoManyWaitAndNothingAfterLeaving() {
        held.begin("ann");
        for (int i = 0; i < 3; i++) {
            assertFalse(held.isFull("ann"));
            held.run("ann", says("edit"));
        }
        assertTrue(held.isFull("ann"));
        held.forget("ann");
        held.settled("ann");
        assertEquals(Collections.emptyList(), done);
    }
}
