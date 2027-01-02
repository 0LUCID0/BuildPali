package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * One player's steps in the order they were made - block edits and changes of the selection - so that each undo takes
 * back the newest and the next one the step before it. {@code S} is a selection as it was at one moment.
 */
final class HistorySteps<S> {

    enum Kind { EDIT, SELECTION }

    /** A step, with the selection before it ({@code null}: not known) and, once undone, the one its undo found. */
    static final class Step<S> {
        final Kind kind;
        final S before;
        S after;

        private Step(Kind kind, S before) {
            this.kind = kind;
            this.before = before;
        }
    }

    private static final int MAX = 50;

    private final Deque<Step<S>> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();

    synchronized void add(Kind kind, S before) {
        undo.push(new Step<>(kind, before));
        while (undo.size() > MAX) undo.removeLast();
        redo.clear();
    }

    /**
     * What the next undo ({@code redo}: redo) takes, or null when nothing is known. A selection step that left the
     * selection {@code now} as it was before it is dropped: undoing it would show nothing.
     */
    synchronized Kind next(boolean redo, S now) {
        if (redo) return this.redo.isEmpty() ? null : this.redo.peek().kind;
        while (!undo.isEmpty() && changedNothing(undo.peek(), now)) undo.pop();
        return undo.isEmpty() ? null : undo.peek().kind;
    }

    /** How many edits follow each other from the newest step on. */
    synchronized int editsInARow(boolean redo) {
        int n = 0;
        for (Step<S> step : redo ? this.redo : undo) {
            if (step.kind != Kind.EDIT) break;
            n++;
        }
        return n;
    }

    /** Moves the newest step of {@code kind} to the other list, also from under steps of the other kind; null: none. */
    synchronized Step<S> move(Kind kind, boolean redo, S now) {
        Deque<Step<S>> from = redo ? this.redo : undo, to = redo ? undo : this.redo;
        Step<S> step = newest(from, kind);
        while (!redo && step != null && changedNothing(step, now)) {
            from.removeFirstOccurrence(step);
            step = newest(from, kind);
        }
        if (step == null) return null;
        from.removeFirstOccurrence(step);
        to.push(step);
        return step;
    }

    /** Takes the newest edit out of the list; the answer puts everything back as it was. */
    synchronized Runnable takeNewestEdit() {
        List<Step<S>> undoBefore = new ArrayList<>(undo), redoBefore = new ArrayList<>(redo);
        Step<S> step = newest(undo, Kind.EDIT);
        if (step != null) undo.removeFirstOccurrence(step);
        return () -> {
            synchronized (this) {
                undo.clear();
                undo.addAll(undoBefore);
                redo.clear();
                redo.addAll(redoBefore);
            }
        };
    }

    synchronized int count(Kind kind, boolean redo) {
        return (int) (redo ? this.redo : undo).stream().filter(step -> step.kind == kind).count();
    }

    synchronized void clear(Kind kind) {
        undo.removeIf(step -> step.kind == kind);
        redo.removeIf(step -> step.kind == kind);
    }

    private static <S> Step<S> newest(Deque<Step<S>> steps, Kind kind) {
        for (Step<S> step : steps) if (step.kind == kind) return step;
        return null;
    }

    private static <S> boolean changedNothing(Step<S> step, S now) {
        return step.kind == Kind.SELECTION && step.before != null && step.before.equals(now);
    }
}
