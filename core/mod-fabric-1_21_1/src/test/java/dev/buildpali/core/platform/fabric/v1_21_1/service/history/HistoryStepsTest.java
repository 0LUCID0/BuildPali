package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.core.platform.fabric.v1_21_1.service.history.HistorySteps.Kind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Undo and redo go through edits and selection changes one step at a time, in the order they were made. */
class HistoryStepsTest {

    private final HistorySteps<String> steps = new HistorySteps<>();
    private String selection = "";

    private void select(String to) {
        steps.add(Kind.SELECTION, selection);
        selection = to;
    }

    /** What {@code /bp history undo} (redo) does with the next step; "-" when there is none. */
    private String step(boolean redo) {
        Kind kind = steps.next(redo, selection);
        if (kind == null) return "-";
        HistorySteps.Step<String> step = steps.move(kind, redo, selection);
        if (kind == Kind.EDIT) return "edit";
        if (!redo) step.after = selection;
        selection = redo ? step.after : step.before;
        return selection;
    }

    @Test
    void undoReachesTheEditBehindSelectionChangesAndRedoComesBack() {
        select("A");
        steps.add(Kind.EDIT, null);
        select("B");
        select("C");
        assertEquals("B", step(false));
        assertEquals("A", step(false));
        assertEquals("edit", step(false));
        assertEquals("", step(false));
        assertEquals("-", step(false));
        assertEquals("A", step(true));
        assertEquals("edit", step(true));
        assertEquals("B", step(true));
        assertEquals("C", step(true));
        assertEquals("-", step(true));
    }

    @Test
    void aStepThatChangedNothingIsNotOne() {
        steps.add(Kind.EDIT, null);
        select("");
        assertEquals("edit", step(false));
    }

    @Test
    void oneKindAloneIsTakenFromUnderTheOther() {
        select("A");
        steps.add(Kind.EDIT, null);
        select("B");
        assertEquals(0, steps.editsInARow(false));
        assertNotNull(steps.move(Kind.EDIT, false, null));
        assertEquals(1, steps.editsInARow(true));
        assertEquals(2, steps.count(Kind.SELECTION, false));
        assertEquals("A", step(false));
        assertEquals("", step(false));
    }

    @Test
    void aNewStepEndsTheRedoAndClearingForgetsOneKind() {
        select("A");
        steps.add(Kind.EDIT, null);
        step(false);
        select("B");
        assertNull(steps.next(true, selection));
        steps.add(Kind.EDIT, null);
        steps.clear(Kind.EDIT);
        assertEquals("A", step(false));
    }

    @Test
    void anEditRunAgainGoesBackToItsPlace() {
        steps.add(Kind.EDIT, null);
        select("A");
        Runnable back = steps.takeNewestEdit();
        assertEquals(0, steps.count(Kind.EDIT, false));
        back.run();
        assertEquals("", step(false));
        assertEquals("edit", step(false));
    }
}
