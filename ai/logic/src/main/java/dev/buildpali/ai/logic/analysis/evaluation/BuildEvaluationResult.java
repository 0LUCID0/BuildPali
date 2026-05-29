package dev.buildpali.ai.logic.analysis.evaluation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 건축 평가 결과 모델.
 */
public final class BuildEvaluationResult {
    private final int visibleScore;
    private final int antiBiasAdjustedScore;
    private final int finalScore;
    private final boolean passed;
    private final List<String> notes;

    public BuildEvaluationResult(
        int visibleScore,
        int antiBiasAdjustedScore,
        int finalScore,
        boolean passed,
        List<String> notes
    ) {
        this.visibleScore = visibleScore;
        this.antiBiasAdjustedScore = antiBiasAdjustedScore;
        this.finalScore = finalScore;
        this.passed = passed;
        this.notes = Collections.unmodifiableList(new ArrayList<>(notes));
    }

    public int getVisibleScore() {
        return visibleScore;
    }

    public int getAntiBiasAdjustedScore() {
        return antiBiasAdjustedScore;
    }

    public int getFinalScore() {
        return finalScore;
    }

    public boolean isPassed() {
        return passed;
    }

    public List<String> getNotes() {
        return notes;
    }
}

