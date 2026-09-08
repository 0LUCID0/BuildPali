package dev.buildpali.ai.logic.feedback;

import java.util.Arrays;
import java.util.Random;

/**
 * 피드백 루프 최종 통합 테스트
 */
public class FeedbackFinalIntegrationTest {
    private static final int FIRST_CYCLE_FEEDBACK_COUNT = 15;
    private static final int MULTI_CYCLE_BASE_FEEDBACK_COUNT = 10;
    private static final int MULTI_CYCLE_INCREMENT = 2;
    private static final int MULTI_CYCLE_COUNT = 3;
    private static final int MAX_COMMAND_ID = 10;
    private static final int MAX_PLAYER_ID = 5;
    private static final int MAX_SCORE = 5;

    public static void main(String[] args) {
        System.out.println("=== User Feedback Loop - Final Integration Test ===\n");

        testContinuousFeedbackLoop();
        testMultipleCycles();
    }

    /**
     * Test 1: 연속 피드백 루프
     */
    private static void testContinuousFeedbackLoop() {
        System.out.println("🔄 Test 1: Continuous feedback loop");
        System.out.println(divider());

        ContinuousFeedbackLoop loop = new ContinuousFeedbackLoop();

        // 테스트 피드백 추가
        addTestFeedback(loop, FIRST_CYCLE_FEEDBACK_COUNT);

        // 개선 사이클 실행
        ContinuousFeedbackLoop.ImprovementCycleResult result = loop.runImprovementCycle();
        System.out.println(result.getReport());
    }

    /**
     * Test 2: 다중 사이클
     */
    private static void testMultipleCycles() {
        System.out.println("\n\n🔄 Test 2: Multi-cycle (improvement tracking)");
        System.out.println(divider());

        ContinuousFeedbackLoop loop = new ContinuousFeedbackLoop();

        // 3개 사이클 실행
        for (int cycle = 1; cycle <= MULTI_CYCLE_COUNT; cycle++) {
            System.out.println(String.format("\n📍 Cycle %d\n", cycle));

            // 각 사이클에 새로운 피드백 추가
            addTestFeedback(loop, MULTI_CYCLE_BASE_FEEDBACK_COUNT + cycle * MULTI_CYCLE_INCREMENT);

            // 사이클 실행
            loop.runImprovementCycle();
        }

        // 누적 개선도 출력
        System.out.println("\n" + loop.getCumulativeImprovement());
    }

    /**
     * 테스트 피드백 추가
     */
    private static void addTestFeedback(ContinuousFeedbackLoop loop, int count) {
        String[] comments = {
            "Excellent structure!",
            "Good, but needs a bit more improvement.",
            "Different from what was expected.",
            "Accurate and creative.",
            "Performance is poor.",
            "Perfect design!",
            "Would prefer a clearer prompt.",
            "Faster than expected.",
            "Dissatisfied with the color selection.",
            "Good symmetry."
        };

        String[] styles = {"MEDIEVAL", "MODERN", "RUSTIC", "JAPANESE", "NATURAL"};
        Random rand = new Random();

        for (int i = 0; i < count; i++) {
            UserFeedback fb = new UserFeedback(
                    "ai_cmd_" + rand.nextInt(MAX_COMMAND_ID),
                    "player_" + rand.nextInt(MAX_PLAYER_ID));

            // 피드백 내용 설정
            int score = rand.nextInt(MAX_SCORE) + 1;
            fb.setSatisfactionScore(score);
            fb.setComment(comments[rand.nextInt(comments.length)]);
            fb.setBuildStyle(styles[rand.nextInt(styles.length)]);
            fb.setConfidenceRating(score / (double) MAX_SCORE);

            // 카테고리 설정 (점수에 따라)
            UserFeedback.FeedbackCategory category;
            if (score >= 4) category = UserFeedback.FeedbackCategory.POSITIVE;
            else if (score <= 2) category = UserFeedback.FeedbackCategory.NEGATIVE;
            else if (rand.nextBoolean()) category = UserFeedback.FeedbackCategory.SUGGESTION;
            else category = UserFeedback.FeedbackCategory.NEUTRAL;

            fb.setCategory(category);

            // 태그 추가
            if (rand.nextBoolean()) fb.addTag("creative");
            if (rand.nextBoolean()) fb.addTag("fast");
            if (rand.nextBoolean()) fb.addTag("accurate");

            loop.addFeedback(fb);
        }
    }

    private static String divider() {
        char[] chars = new char[50];
        Arrays.fill(chars, '-');
        return new String(chars);
    }
}


