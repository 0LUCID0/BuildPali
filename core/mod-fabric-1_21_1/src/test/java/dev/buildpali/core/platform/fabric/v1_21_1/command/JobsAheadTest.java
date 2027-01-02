package dev.buildpali.core.platform.fabric.v1_21_1.command;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which edits an undo typed now has to wait for: those still running or waiting that no earlier undo takes back. */
class JobsAheadTest {

    private static void check(int edits, int undone, String... labels) {
        assertEquals(new PlayerWorkQueue.Ahead(edits, undone), PlayerWorkQueue.ahead(List.of(labels)));
    }

    @Test
    void anUndoTakesTheEditBeforeIt() {
        check(0, 0);
        check(1, 0, "set");
        check(0, 1, "set", "undo");
        check(1, 0, "set", "undo", "redo");
        check(1, 0, "set", "undo", "replace");
    }

    @Test
    void anUndoOfAnEditAlreadyInTheHistoryLeavesNothingToWaitFor() {
        check(0, 0, "undo");
        check(0, 0, "undo", "undo", "redo");
        check(1, 0, "undo", "set");
    }
}
