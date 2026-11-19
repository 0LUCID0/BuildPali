package dev.buildpali.ai.logic.feedback;

import dev.buildpali.ai.logic.strategy.PredictiveAnalyzer;
import dev.buildpali.ai.logic.strategy.RealtimeRetrainingEngine;
import dev.buildpali.ai.logic.strategy.UserProfile;
import dev.buildpali.ai.logic.strategy.UserProfileLearner;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for AI-05 feedback analysis and realtime retraining loop.
 */
public class FeedbackLoopTest {

    @Test
    public void analyzerHandlesEmptyAndPopulatedFeedbackLists() {
        FeedbackAnalyzer analyzer = new FeedbackAnalyzer();

        FeedbackAnalyzer.FeedbackInsights empty = analyzer.analyze(Collections.<UserFeedback>emptyList());
        assertEquals(0, empty.totalCount);
        assertTrue(empty.problemAreas.isEmpty());

        UserFeedback positive = new UserFeedback("cmd-1", "playerA");
        positive.setSatisfactionScore(5);
        positive.setConfidenceRating(0.95);
        positive.setCategory(UserFeedback.FeedbackCategory.POSITIVE);
        positive.setComment("Clean proportions");
        positive.addTag("clean");
        positive.addTag("fast");

        UserFeedback bug = new UserFeedback("cmd-2", "playerB");
        bug.setSatisfactionScore(1);
        bug.setConfidenceRating(0.30);
        bug.setCategory(UserFeedback.FeedbackCategory.BUG);
        bug.setComment("Floating roof blocks");
        bug.addTag("clean");
        bug.addTag("roof");

        UserFeedback suggestion = new UserFeedback("cmd-3", "playerB");
        suggestion.setSatisfactionScore(2);
        suggestion.setConfidenceRating(0.45);
        suggestion.setCategory(UserFeedback.FeedbackCategory.SUGGESTION);
        suggestion.setComment("Use darker trim");
        suggestion.addTag("palette");

        List<UserFeedback> batch = Arrays.asList(positive, bug, suggestion);
        FeedbackAnalyzer.FeedbackInsights insights = analyzer.analyze(batch);

        assertEquals(3, insights.totalCount);
        assertEquals(8.0 / 3.0, insights.averageScore, 1e-6);
        assertTrue(insights.averageConfidence < 0.6);
        assertEquals(Integer.valueOf(2), insights.tagFrequency.get("clean"));
        assertTrue(insights.commonIssues.contains("Floating roof blocks"));
        assertTrue(insights.topSuggestions.contains("Use darker trim"));

        assertEquals(1.0 / 3.0, insights.sentimentDistribution.get("positive"), 1e-6);
        assertEquals(2.0 / 3.0, insights.sentimentDistribution.get("negative"), 1e-6);

        assertEquals(2, insights.playerSegments.size());
        Map<String, Object> playerBSegment = insights.playerSegments.get("playerB");
        assertEquals(Integer.valueOf(2), playerBSegment.get("feedbackCount"));

        // Low avg score (< 3.0), high negative rate (> 25%), and low confidence (< 0.6)
        assertEquals(3, insights.problemAreas.size());

        String report = insights.generateReport();
        assertTrue(report.contains("Total feedback: 3"));
        assertTrue(report.contains("Use darker trim"));
    }

    @Test
    public void retrainingEngineUpdatesProfileAndEnforcesValidationThreshold() {
        UserProfileLearner learner = new UserProfileLearner();
        UserProfile profile = learner.createProfile("builder1");
        profile.setPreferredComplexity(UserProfile.BuildComplexity.MEDIUM);

        PredictiveAnalyzer predictor = new PredictiveAnalyzer();
        RealtimeRetrainingEngine engine = new RealtimeRetrainingEngine(learner, predictor);

        RealtimeRetrainingEngine.UserFeedback negative = new RealtimeRetrainingEngine.UserFeedback(
                1.5, "Size and Color need work", "GOTHIC");
        RealtimeRetrainingEngine.RetrainingResult completed = engine.retrain("builder1", negative);

        assertEquals(RealtimeRetrainingEngine.RetrainingResult.Status.COMPLETED, completed.status);
        assertTrue(completed.autoApplied);
        assertEquals(15.0, completed.performanceGain, 1e-6);
        assertFalse(completed.improvements.isEmpty());
        assertEquals(1, profile.getTotalInteractions());
        assertEquals(UserProfile.BuildComplexity.EASY, profile.getPreferredComplexity());
        assertTrue(profile.getStylePreferences().containsKey("GOTHIC"));
        assertEquals(1, engine.getJobHistory().size());
        assertTrue(engine.getAverageRetrainingTime() >= 0.0);

        RealtimeRetrainingEngine.UserFeedback noOpPositive = new RealtimeRetrainingEngine.UserFeedback(
                5.0, "Great layout", "MODERN");
        RealtimeRetrainingEngine.RetrainingResult failed = engine.retrain("builder1", noOpPositive);

        assertEquals(RealtimeRetrainingEngine.RetrainingResult.Status.FAILED, failed.status);
        assertFalse(failed.autoApplied);
    }
}
