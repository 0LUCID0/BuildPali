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
        System.out.println("=== 피드백 수집 & 분석 (Week 1) ===\n");

        testFeedbackCollection();
        testFeedbackAnalysis();
        testSentimentAnalysis();
        testStatistics();
    }

    /**
     * Test 1: 피드백 수집
     */
    private static void testFeedbackCollection() {
        System.out.println("📝 Test 1: 피드백 수집");
        System.out.println(divider());

        FeedbackCollector collector = new FeedbackCollector();

        // 테스트 피드백 생성
        UserFeedback fb1 = new UserFeedback("ai_cmd_001", "player_1");
        fb1.setSatisfactionScore(5);
        fb1.setComment("완벽한 구조! 정확하고 창의적이었습니다.");
        fb1.setCategory(UserFeedback.FeedbackCategory.POSITIVE);
        fb1.addTags(Arrays.asList("창의적", "정확한", "빠른"));
        fb1.setBuildStyle("MEDIEVAL");
        collector.submit(fb1);

        UserFeedback fb2 = new UserFeedback("ai_cmd_001", "player_2");
        fb2.setSatisfactionScore(2);
        fb2.setComment("너무 느리고 재료 선택이 이상했습니다.");
        fb2.setCategory(UserFeedback.FeedbackCategory.NEGATIVE);
        fb2.addTags(Arrays.asList("느린", "부정확한"));
        fb2.setBuildStyle("MEDIEVAL");
        collector.submit(fb2);

        UserFeedback fb3 = new UserFeedback("ai_cmd_002", "player_3");
        fb3.setSatisfactionScore(4);
        fb3.setComment("좋은데 대칭성을 더 신경써주면 좋겠습니다.");
        fb3.setCategory(UserFeedback.FeedbackCategory.SUGGESTION);
        fb3.addTags(Arrays.asList("건설적", "개선필요"));
        fb3.setBuildStyle("MODERN");
        collector.submit(fb3);

        UserFeedback fb4 = new UserFeedback("ai_cmd_003", "player_1");
        fb4.setSatisfactionScore(4);
        fb4.setComment("대부분 만족하는데 색상 조화가 조금 아쉬움");
        fb4.setCategory(UserFeedback.FeedbackCategory.SUGGESTION);
        fb4.addTags(Arrays.asList("만족", "색상"));
        fb4.setBuildStyle("RUSTIC");
        collector.submit(fb4);

        UserFeedback fb5 = new UserFeedback("ai_cmd_003", "player_2");
        fb5.setSatisfactionScore(3);
        fb5.setComment("보통입니다.");
        fb5.setCategory(UserFeedback.FeedbackCategory.NEUTRAL);
        collector.submit(fb5);

        // 통계 출력
        FeedbackCollector.FeedbackStatistics stats = collector.getStatistics();
        System.out.println(stats.getSummary());
        System.out.println("✅ 5건 수집 완료\n");
    }

    /**
     * Test 2: 피드백 분석
     */
    private static void testFeedbackAnalysis() {
        System.out.println("🔍 Test 2: 피드백 분석");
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
        System.out.println("😊 Test 3: 감정 분석");
        System.out.println(divider());

        SentimentAnalyzer sentimentAnalyzer = new SentimentAnalyzer();

        String[] testTexts = {
            "훌륭한 구조! 완벽합니다.",
            "나쁜 품질이고 느립니다.",
            "보통입니다.",
            "좋긴 한데 버그가 있어요.",
            "최악의 경험입니다."
        };

        System.out.println("텍스트 감정 분석:\n");
        for (String text : testTexts) {
            double score = sentimentAnalyzer.analyzeSentiment(text);
            SentimentAnalyzer.SentimentType type = sentimentAnalyzer.getSentimentType(text);
            List<String> keywords = sentimentAnalyzer.extractSentimentKeywords(text);

            System.out.printf("문장: \"%s\"\n", text);
            System.out.printf("  감정: %s (점수: %.2f)\n", type.displayName, score);
            System.out.printf("  키워드: %s\n\n", String.join(", ", keywords));
        }
    }

    /**
     * Test 4: 통계
     */
    private static void testStatistics() {
        System.out.println("📊 Test 4: 통합 통계");
        System.out.println(divider());

        FeedbackCollector collector = new FeedbackCollector();
        generateTestFeedback(collector, 20);

        List<UserFeedback> feedbacks = collector.getAllFeedback();

        // 학습 적합 피드백
        List<UserFeedback> learnableFeedback = collector.getLearnableFeedback();
        System.out.println(String.format(
            "학습 적합 피드백: %d건 / %d건 (%.1f%%)\n",
            learnableFeedback.size(),
            feedbacks.size(),
            (double) learnableFeedback.size() / feedbacks.size() * 100
        ));

        // 카테고리별 분석
        System.out.println("카테고리별 분석:");
        for (UserFeedback.FeedbackCategory cat : UserFeedback.FeedbackCategory.values()) {
            List<UserFeedback> catFeedback = collector.getFeedbackByCategory(cat);
            if (!catFeedback.isEmpty()) {
                System.out.printf("  %s: %d건\n", cat.displayName, catFeedback.size());
            }
        }

        // 평균 품질 점수
        double avgQuality = feedbacks.stream()
            .mapToDouble(UserFeedback::getQualityScore)
            .average()
            .orElse(0);
        System.out.printf("\n평균 피드백 품질: %.1f/100\n", avgQuality);
    }

    /**
     * 테스트용 피드백 생성
     */
    private static List<UserFeedback> generateTestFeedback(FeedbackCollector collector, int count) {
        String[] comments = {
            "훌륭한 결과입니다!",
            "좋은데 조금 더 개선이 필요합니다.",
            "예상과 다릅니다.",
            "정확하고 창의적이었습니다.",
            "성능이 떨어집니다.",
            "완벽한 구조와 디자인!",
            "프롬프트가 더 명확했으면 좋겠습니다.",
            "생각보다 빠릅니다.",
            "색상 선택에 불만족합니다.",
            "대칭성이 좋습니다."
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
                fb.addTag("창의적");
            }
            if (rand.nextBoolean()) {
                fb.addTag("빠른");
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


