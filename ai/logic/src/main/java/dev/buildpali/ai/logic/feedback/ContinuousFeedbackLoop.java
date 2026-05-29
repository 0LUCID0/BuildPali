package dev.buildpali.ai.logic.feedback;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * 연속 피드백 루프
 *
 * 피드백 수집 → 분석 → 학습 → 개선을 자동으로 반복합니다.
 */
public class ContinuousFeedbackLoop {

    /**
     * 개선 사이클 결과
     */
    public static class ImprovementCycleResult {
        public final LocalDateTime cycleStartTime;
        public final LocalDateTime cycleEndTime;
        public final int feedbackCount;
        public final FeedbackAnalyzer.FeedbackInsights insights;
        public final FeedbackLearner.LearningResult learningResult;
        public final ImprovementSummary summary;

        public ImprovementCycleResult(
            LocalDateTime start,
            LocalDateTime end,
            int feedbackCount,
            FeedbackAnalyzer.FeedbackInsights insights,
            FeedbackLearner.LearningResult learningResult,
            ImprovementSummary summary) {
            this.cycleStartTime = start;
            this.cycleEndTime = end;
            this.feedbackCount = feedbackCount;
            this.insights = insights;
            this.learningResult = learningResult;
            this.summary = summary;
        }

        public String getReport() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== 개선 사이클 리포트 ===\n\n");

            sb.append(String.format("🔄 사이클 정보\n"));
            sb.append(String.format("  시작: %s\n", cycleStartTime));
            sb.append(String.format("  종료: %s\n", cycleEndTime));
            sb.append(String.format("  수집 피드백: %d건\n\n", feedbackCount));

            sb.append(insights.generateReport());
            sb.append("\n");
            sb.append(learningResult.getSummary());
            sb.append("\n");
            sb.append(summary.generateReport());

            return sb.toString();
        }
    }

    /**
     * 개선 요약
     */
    public static class ImprovementSummary {
        public double confidenceScoreBefore;
        public double confidenceScoreAfter;
        public double satisfactionScoreBefore;
        public double satisfactionScoreAfter;
        public List<String> appliedImprovements;
        public List<String> nextSteps;

        public ImprovementSummary() {
            this.appliedImprovements = new ArrayList<>();
            this.nextSteps = new ArrayList<>();
        }

        public String generateReport() {
            StringBuilder sb = new StringBuilder();
            sb.append("📊 개선 요약\n\n");

            sb.append("신뢰도 변화\n");
            sb.append(String.format("  이전: %.1f/100\n", confidenceScoreBefore));
            sb.append(String.format("  이후: %.1f/100\n", confidenceScoreAfter));
            sb.append(String.format("  변화: %+.1f\n\n", confidenceScoreAfter - confidenceScoreBefore));

            sb.append("만족도 변화\n");
            sb.append(String.format("  이전: %.2f/5\n", satisfactionScoreBefore));
            sb.append(String.format("  이후: %.2f/5\n", satisfactionScoreAfter));
            sb.append(String.format("  변화: %+.2f\n\n", satisfactionScoreAfter - satisfactionScoreBefore));

            if (!appliedImprovements.isEmpty()) {
                sb.append("✅ 적용된 개선사항\n");
                appliedImprovements.forEach(i -> sb.append(String.format("  • %s\n", i)));
                sb.append("\n");
            }

            if (!nextSteps.isEmpty()) {
                sb.append("📋 다음 단계\n");
                nextSteps.forEach(s -> sb.append(String.format("  • %s\n", s)));
            }

            return sb.toString();
        }
    }

    private final FeedbackCollector collector;
    private final FeedbackAnalyzer analyzer;
    private final FeedbackLearner learner;
    private final List<ImprovementCycleResult> cycleHistory;

    private double baselineConfidenceScore;
    private double baselineSatisfactionScore;

    public ContinuousFeedbackLoop() {
        this.collector = new FeedbackCollector();
        this.analyzer = new FeedbackAnalyzer();
        this.learner = new FeedbackLearner();
        this.cycleHistory = new ArrayList<>();
        this.baselineConfidenceScore = 68.0;  // Phase 4 기준값
        this.baselineSatisfactionScore = 3.8;  // Phase 4 기준값
    }

    /**
     * 개선 사이클 실행
     */
    public ImprovementCycleResult runImprovementCycle() {
        LocalDateTime cycleStart = LocalDateTime.now();
        System.out.println(String.format(
            "🔄 개선 사이클 시작: %s\n", cycleStart
        ));

        // 1. 피드백 수집
        List<UserFeedback> feedbacks = collector.getAllFeedback();
        System.out.println(String.format("📝 피드백 수집: %d건\n", feedbacks.size()));

        // 2. 피드백 분석
        FeedbackAnalyzer.FeedbackInsights insights = analyzer.analyze(feedbacks);
        System.out.println("🔍 피드백 분석 완료");

        // 3. 학습
        FeedbackLearner.LearningResult learningResult = learner.learnFromFeedback(feedbacks);
        System.out.println("🧠 학습 완료: " + learningResult.improvements.size() + "개 개선사항");

        // 4. 개선 요약 생성
        ImprovementSummary summary = generateImprovementSummary(insights, learningResult);

        LocalDateTime cycleEnd = LocalDateTime.now();

        // 5. 결과 저장
        ImprovementCycleResult result = new ImprovementCycleResult(
            cycleStart,
            cycleEnd,
            feedbacks.size(),
            insights,
            learningResult,
            summary
        );

        cycleHistory.add(result);

        System.out.println(String.format(
            "✅ 개선 사이클 완료: %d초\n",
            ChronoUnit.SECONDS.between(cycleStart, cycleEnd)
        ));

        return result;
    }

    /**
     * 개선 요약 생성
     */
    private ImprovementSummary generateImprovementSummary(
        FeedbackAnalyzer.FeedbackInsights insights,
        FeedbackLearner.LearningResult learningResult) {

        ImprovementSummary summary = new ImprovementSummary();

        // 신뢰도 변화 예측
        summary.confidenceScoreBefore = baselineConfidenceScore;
        double improvementScore = learningResult.totalImprovementScore;
        summary.confidenceScoreAfter = baselineConfidenceScore + (improvementScore / 10);

        // 만족도 변화
        summary.satisfactionScoreBefore = baselineSatisfactionScore;
        double avgScore = insights.averageScore;
        summary.satisfactionScoreAfter = Math.min(5.0, baselineSatisfactionScore + (avgScore - 3) * 0.1);

        // 적용된 개선사항
        summary.appliedImprovements.addAll(learningResult.improvements);

        // 다음 단계
        if (insights.averageScore < 3.0) {
            summary.nextSteps.add("프롬프트 템플릿 재작성");
        }
        if (insights.problemAreas.size() > 2) {
            summary.nextSteps.add("성능 최적화 필요");
        }
        if (!insights.topSuggestions.isEmpty()) {
            summary.nextSteps.add("사용자 제안 기능 구현 검토");
        }

        // 새로운 기준값 설정
        baselineConfidenceScore = summary.confidenceScoreAfter;
        baselineSatisfactionScore = summary.satisfactionScoreAfter;

        return summary;
    }

    /**
     * 피드백 추가
     */
    public void addFeedback(UserFeedback feedback) {
        collector.submit(feedback);
    }

    /**
     * 모든 사이클 히스토리 조회
     */
    public List<ImprovementCycleResult> getCycleHistory() {
        return new ArrayList<>(cycleHistory);
    }

    /**
     * 최초 사이클 대비 누적 개선도
     */
    public String getCumulativeImprovement() {
        if (cycleHistory.isEmpty()) {
            return "사이클 실행 이력 없음";
        }

        ImprovementCycleResult firstCycle = cycleHistory.get(0);
        ImprovementCycleResult lastCycle = cycleHistory.get(cycleHistory.size() - 1);

        double confidenceImprovement =
            lastCycle.summary.confidenceScoreAfter - firstCycle.summary.confidenceScoreBefore;
        double satisfactionImprovement =
            lastCycle.summary.satisfactionScoreAfter - firstCycle.summary.satisfactionScoreBefore;

        return String.format(
            "누적 개선도\n" +
            "  신뢰도: %+.1f (%.0f → %.0f)\n" +
            "  만족도: %+.2f (%.2f → %.2f)\n" +
            "  총 사이클: %d번",
            confidenceImprovement,
            firstCycle.summary.confidenceScoreBefore,
            lastCycle.summary.confidenceScoreAfter,
            satisfactionImprovement,
            firstCycle.summary.satisfactionScoreBefore,
            lastCycle.summary.satisfactionScoreAfter,
            cycleHistory.size()
        );
    }
}

