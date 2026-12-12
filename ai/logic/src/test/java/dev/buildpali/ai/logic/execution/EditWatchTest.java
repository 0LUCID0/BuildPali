package dev.buildpali.ai.logic.execution;

import dev.buildpali.api.history.EditEvents;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that an edit watch follows one source's edits by ID: pending until finished, recorded ones counted, cancels seen. */
class EditWatchTest {

    @Test
    void anEditIsPendingUntilItFinishesAndThenNamedInTheResult() {
        try (EditWatch watch = EditWatch.open("p1")) {
            EditEvents.started("p1", "e-1");
            assertTrue(watch.hasPending());

            EditEvents.finished("p1", "e-1", EditEvents.Status.RECORDED, 12);

            assertFalse(watch.hasPending());
            assertEquals(Arrays.asList("e-1"), watch.editIds());
            assertEquals(12, watch.changedBlocks());
            assertFalse(watch.wasReverted());
        }
    }

    @Test
    void theSeedOfTheCommandIsKept() {
        try (EditWatch watch = EditWatch.open("p1")) {
            EditEvents.seeded("p2", 1L);
            assertNull(watch.seed());
            EditEvents.seeded("p1", 99L);
            assertEquals(Long.valueOf(99L), watch.seed());
        }
    }

    @Test
    void aRefusalInsideTheJobIsKept() {
        try (EditWatch watch = EditWatch.open("p1")) {
            EditEvents.refused("p2", "not mine");
            assertNull(watch.refusal());
            EditEvents.refused("p1", "unknown block");
            EditEvents.refused("p1", "later");
            assertEquals("unknown block", watch.refusal());
        }
    }

    @Test
    void anotherSourcesEditsAreIgnored() {
        try (EditWatch watch = EditWatch.open("p1")) {
            EditEvents.started("p2", "e-2");
            EditEvents.finished("p2", "e-2", EditEvents.Status.RECORDED, 5);

            assertFalse(watch.hasPending());
            assertTrue(watch.editIds().isEmpty());
        }
    }

    @Test
    void aCancelledEditIsSeenAsReverted() {
        try (EditWatch watch = EditWatch.open("p1")) {
            EditEvents.started("p1", "e-3");
            EditEvents.finished("p1", "e-3", EditEvents.Status.REVERTED, 0);

            assertFalse(watch.hasPending());
            assertTrue(watch.wasReverted());
            assertTrue(watch.editIds().isEmpty());
        }
    }

    @Test
    void aClosedWatchHearsNothing() {
        EditWatch watch = EditWatch.open("p1");
        watch.close();
        EditEvents.started("p1", "e-4");
        assertFalse(watch.hasPending());
    }
}
