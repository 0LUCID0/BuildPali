package dev.buildpali.ai.logic.feedback;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Week 1 통합 테스트: 피드백 수집 & 분석
 */
public class FeedbackIntegrationTest {

    public static void main(String[] args) {
        System.out.println("=== Feedback Collection & Analysis (Week 1) ===\n");

        testFeedbackCollection();
        testFeedbackAnalysis();
        testSentimentAnalysis();
        testStatistics();
    }

    /**
     * Test 1: 피드백 수집
     */
    private static void testFeedbackCollection() {
        System.out.println("📝 Test 1: Feedback collection");
        System.out.println(divider());

        FeedbackCollector collector = new FeedbackCollector();

        // 테스트 피드백 생성
        UserFeedback fb1 = new UserFeedback("ai_cmd_001", "player_1");
        fb1.setSatisfactionScore(5);
        fb1.setComment("Perfect structure! Accurate and creative.");
        fb1.setCategory(UserFeedback.FeedbackCategory.POSITIVE);
        fb1.addTags(Arrays.asList("creative", "accurate", "fast"));
        fb1.setBuildStyle("MEDIEVAL");
        collector.submit(fb1);

        UserFeedback fb2 = new UserFeedback("ai_cmd_001", "player_2");
        fb2.setSatisfactionScore(2);
        fb2.setComment("Too slow and odd material selection.");
        fb2.setCategory(UserFeedback.FeedbackCategory.NEGATIVE);
        fb2.addTags(Arrays.asList("slow", "inaccurate"));
        fb2.setBuildStyle("MEDIEVAL");
        collector.submit(fb2);

        UserFeedback fb3 = new UserFeedback("ai_cmd_002", "player_3");
        fb3.setSatisfactionScore(4);
        fb3.setComment("Good, but please pay more attention to symmetry.");
        fb3.setCategory(UserFeedback.FeedbackCategory.SUGGESTION);
        fb3.addTags(Arrays.asList("constructive", "needs_improvement"));
        fb3.setBuildStyle("MODERN");
        collector.submit(fb3);

        UserFeedback fb4 = new UserFeedback("ai_cmd_003", "player_1");
        fb4.setSatisfactionScore(4);
        fb4.setComment("Mostly satisfied, but color harmony is slightly lacking.");
        fb4.setCategory(UserFeedback.FeedbackCategory.SUGGESTION);
        fb4.addTags(Arrays.asList("satisfied", "color"));
        fb4.setBuildStyle("RUSTIC");
        collector.submit(fb4);

        UserFeedback fb5 = new UserFeedback("ai_cmd_003", "player_2");
        fb5.setSatisfactionScore(3);
        fb5.setComment("It's average.");
        fb5.setCategory(UserFeedback.FeedbackCategory.NEUTRAL);
        collector.submit(fb5);

        // 통계 출력
        FeedbackCollector.FeedbackStatistics stats = collector.getStatistics();
        System.out.println(stats.getSummary());
        System.out.println("✅ 5 entries collected\n");
    }

    /**
     * Test 2: 피드백 분석
     */
    private static void testFeedbackAnalysis() {
        System.out.println("🔍 Test 2: Feedback analysis");
        System.out.println(divider());

        FeedbackCollector collector = new FeedbackCollector();
        List<UserFeedback> feedbacks = generateTestFeedback(collector, 10);

        FeedbackAnalyzer analyzer = new FeedbackAnalyzer();
        FeedbackAnalyzer.FeedbackInsights insights = analyzer.analyze(feedbacks);

        System.out.println(insights.generateReport());
        System.out.println();
    }

    /**
     * Test 3: 감정 분석
     */
    private static void testSentimentAnalysis() {
        System.out.println("😊 Test 3: Sentiment analysis");
        System.out.println(divider());

        SentimentAnalyzer sentimentAnalyzer = new SentimentAnalyzer();

        String[] testTexts = {
            "Excellent structure! Perfect.",
            "Poor quality and slow.",
            "It's average.",
            "Good but there are bugs.",
            "Worst experience."
        };

        System.out.println("Text Sentiment Analysis:\n");
        for (String text : testTexts) {
            double score = sentimentAnalyzer.analyzeSentiment(text);
            SentimentAnalyzer.SentimentType type = sentimentAnalyzer.getSentimentType(text);
            List<String> keywords = sentimentAnalyzer.extractSentimentKeywords(text);

            System.out.printf("Sentence: \"%s\"\n", text);
            System.out.printf("  Sentiment: %s (score: %.2f)\n", type.displayName, score);
            System.out.printf("  Keywords: %s\n\n", String.join(", ", keywords));
        }
    }

    /**
     * Test 4: 통계
     */
    private static void testStatistics() {
        System.out.println("📊 Test 4: Integrated statistics");
        System.out.println(divider());

        FeedbackCollector collector = new FeedbackCollector();
        generateTestFeedback(collector, 20);

        List<UserFeedback> feedbacks = collector.getAllFeedback();

        // 학습 적합 피드백
        List<UserFeedback> learnableFeedback = collector.getLearnableFeedback();
        System.out.println(String.format(
            "Training-suitable feedback: %d / %d (%.1f%%)\n",
            learnableFeedback.size(),
            feedbacks.size(),
            (double) learnableFeedback.size() / feedbacks.size() * 100
        ));

        // 카테고리별 분석
        System.out.println("Analysis by category:");
        for (UserFeedback.FeedbackCategory cat : UserFeedback.FeedbackCategory.values()) {
            List<UserFeedback> catFeedback = collector.getFeedbackByCategory(cat);
            if (!catFeedback.isEmpty()) {
                System.out.printf("  %s: %d\n", cat.displayName, catFeedback.size());
            }
        }

        // 평균 품질 점수
        double avgQuality = feedbacks.stream()
            .mapToDouble(UserFeedback::getQualityScore)
            .average()
            .orElse(0);
        System.out.printf("\nAvg feedback quality: %.1f/100\n", avgQuality);
    }

    /**
     * 테스트용 피드백 생성
     */
    private static List<UserFeedback> generateTestFeedback(FeedbackCollector collector, int count) {
        String[] comments = {
            "Excellent result!",
            "Good, but needs a bit more improvement.",
            "Different from what was expected.",
            "Accurate and creative.",
            "Performance is poor.",
            "Perfect structure and design!",
            "Would prefer a clearer prompt.",
            "Faster than expected.",
            "Dissatisfied with the color selection.",
            "Good symmetry."
        };

        String[] styles = {"MEDIEVAL", "MODERN", "RUSTIC", "JAPANESE", "NATURAL"};
        Random rand = new Random();
        List<UserFeedback> feedbacks = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            UserFeedback fb = new UserFeedback("ai_cmd_" + (i / 3), "player_" + (i / 2));
            fb.setSatisfactionScore(rand.nextInt(5) + 1);
            fb.setComment(comments[rand.nextInt(comments.length)]);
            fb.setCategory(UserFeedback.FeedbackCategory.values()[rand.nextInt(5)]);
            fb.setBuildStyle(styles[rand.nextInt(styles.length)]);
            fb.setConfidenceRating(rand.nextDouble());

            if (rand.nextBoolean()) {
                fb.addTag("creative");
            }
            if (rand.nextBoolean()) {
                fb.addTag("fast");
            }

            collector.submit(fb);
            feedbacks.add(fb);
        }

        return feedbacks;
    }

    private static String divider() {
        char[] chars = new char[50];
        Arrays.fill(chars, '-');
        return new String(chars);
    }
}


