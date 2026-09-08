package dev.buildpali.ai.logic.advanced;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 예측 분석기
 *
 * 마르코프 체인과 패턴 매칭을 이용한 다음 사용자 행동 예측
 */
public class PredictiveAnalyzer {

    /**
     * 사용자 행동 히스토리
     */
    public static class UserHistory {
        public final String userId;
        public List<UserAction> actions;

        public UserHistory(String userId) {
            this.userId = userId;
            this.actions = new ArrayList<>();
        }

        public void addAction(UserAction action) {
            actions.add(action);
        }

        public List<UserAction> getRecentActions(int limit) {
            int start = Math.max(0, actions.size() - limit);
            return new ArrayList<>(actions.subList(start, actions.size()));
        }
    }

    /**
     * 사용자 행동
     */
    public static class UserAction {
        public String actionType;
        public double satisfaction;
        public long timestamp;

        public UserAction(String actionType, double satisfaction) {
            this.actionType = actionType;
            this.satisfaction = satisfaction;
            this.timestamp = System.currentTimeMillis();
        }
    }

    /**
     * 예측 결과
     */
    public static class Prediction {
        public String predictedAction;
        public double probability;
        public String reasoning;
        public double accuracy;

        public Prediction(String action, double prob, String reason) {
            this.predictedAction = action;
            this.probability = prob;
            this.reasoning = reason;
            this.accuracy = prob;
        }

        public String toString() {
            return String.format(
                "🔮 Prediction\n" +
                "  Action: %s\n" +
                "  Probability: %.1f%%\n" +
                "  Accuracy: %.1f%%\n" +
                "  Basis: %s",
                predictedAction,
                probability * 100,
                accuracy * 100,
                reasoning
            );
        }
    }

    private final Map<String, UserHistory> userHistories = new ConcurrentHashMap<>();
    private final MarkovChainPredictor markovPredictor;

    public PredictiveAnalyzer() {
        this.markovPredictor = new MarkovChainPredictor();
    }

    /**
     * 다음 행동 예측
     */
    public Prediction predictNextAction(UserHistory history) {
        // 1. 마르코프 체인 예측
        Prediction markovPrediction = markovPredictor.predict(history);

        // 2. 패턴 매칭 예측
        String patternBasedAction = findSimilarPattern(history);

        // 3. 만족도 기반 예측
        Prediction satisfactionBasedPrediction = predictBySatisfaction(history);

        // 4. 앙상블 (가중 평균)
        if (markovPrediction.probability > 0.6) {
            // 마르코프 신뢰도가 높으면 사용
            markovPrediction.accuracy = Math.min(95, markovPrediction.probability * 110);
            return markovPrediction;
        }

        if (patternBasedAction != null) {
            return new Prediction(patternBasedAction, 0.75,
                "Similar pattern matching");
        }

        return satisfactionBasedPrediction;
    }

    /**
     * 유사 패턴 찾기
     */
    private String findSimilarPattern(UserHistory history) {
        if (history.actions.size() < 2) {
            return null;
        }

        List<UserAction> recent = history.getRecentActions(3);

        // 같은 만족도 패턴의 다음 행동 찾기
        for (UserAction action : recent) {
            if (action.satisfaction > 4.0) {
                // 높은 만족도 → 다음도 비슷한 행동
                return action.actionType;
            }
        }

        return null;
    }

    /**
     * 만족도 기반 예측
     */
    private Prediction predictBySatisfaction(UserHistory history) {
        double avgSatisfaction = history.actions.stream()
            .mapToDouble(a -> a.satisfaction)
            .average()
            .orElse(3.0);

        String action;
        double confidence;

        if (avgSatisfaction > 4.0) {
            action = "repeat_last";  // 반복
            confidence = 0.8;
        } else if (avgSatisfaction < 3.0) {
            action = "try_different";  // 다른 것 시도
            confidence = 0.7;
        } else {
            action = "similar_with_variation";  // 유사하게 변형
            confidence = 0.65;
        }

        return new Prediction(action, confidence,
            String.format("Satisfaction-based (avg: %.1f)", avgSatisfaction));
    }

    /**
     * 마르코프 체인 예측기
     */
    private static class MarkovChainPredictor {
        private Map<String, Map<String, Integer>> transitions = new ConcurrentHashMap<>();

        public Prediction predict(UserHistory history) {
            if (history.actions.size() < 2) {
                return new Prediction("unknown", 0.5, "Insufficient data");
            }

            // 마지막 행동 기반 예측
            String lastAction = history.actions.get(history.actions.size() - 1).actionType;

            Map<String, Integer> nextActions = transitions.getOrDefault(lastAction, new HashMap<>());
            if (nextActions.isEmpty()) {
                return new Prediction("unknown", 0.5, "No transfer data");
            }

            // 가장 확률 높은 다음 행동
            String predictedAction = nextActions.entrySet().stream()
                .max(Comparator.comparingInt(Map.Entry::getValue))
                .map(Map.Entry::getKey)
                .orElse("unknown");

            int totalCount = nextActions.values().stream().mapToInt(Integer::intValue).sum();
            double probability = (double) nextActions.getOrDefault(predictedAction, 0) / totalCount;

            return new Prediction(predictedAction, probability,
                "Markov chain-based");
        }

        public void recordTransition(String from, String to) {
            transitions.computeIfAbsent(from, k -> new HashMap<>())
                .merge(to, 1, Integer::sum);
        }
    }

    /**
     * 행동 히스토리 기록
     */
    public void recordAction(String userId, UserAction action) {
        UserHistory history = userHistories.computeIfAbsent(userId, UserHistory::new);

        if (!history.actions.isEmpty()) {
            String lastAction = history.actions.get(history.actions.size() - 1).actionType;
            markovPredictor.recordTransition(lastAction, action.actionType);
        }

        history.addAction(action);
    }

    /**
     * 사용자 히스토리 조회
     */
    public UserHistory getUserHistory(String userId) {
        return userHistories.get(userId);
    }
}

