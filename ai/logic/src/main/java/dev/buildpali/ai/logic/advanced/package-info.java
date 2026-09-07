/**
 * Package <code>dev.buildpali.ai.logic.advanced</code>.
 *
 *
 * <h2>🧭 Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2>📦 Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.advanced.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiOutcomeEvent}</strong> - Immutable event describing one AI generation outcome.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPlayerId()</code>, <code>getStrategyId()</code>, <code>isSuccess()</code>, <code>getLatencyMs()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiPerformanceAnomalyDetector}</strong> - Detects performance anomalies between a baseline snapshot and a current snapshot.  Two anomaly types are tracked:    Latency spike: p95 latency increased by ...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>successRate</code>, <code>averageReward</code>, <code>p95LatencyMs</code>, <code>timestampMs</code></li>
 *       <li><strong>Key Methods:</strong> <code>toString()</code>, <code>detect()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiStrategyCircuitBreaker}</strong> - Per-strategy circuit breaker used to isolate repeated failures.  State transitions:    CLOSED -> OPEN when consecutive failures reach `failureThreshold`.   O...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isAllowed()</code>, <code>recordSuccess()</code>, <code>recordFailure()</code>, <code>getState()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiStrategyDemoRunner}</strong> - Tiny runner to smoke-test policy learning outside Minecraft runtime.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>main()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiStrategyLearningOrchestrator}</strong> - Phase 10 orchestrator: online learning loop over strategy outcomes. Tracks recent events, calculates rolling statistics, and exposes strategy performance met...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>strategyId</code>, <code>impressions</code>, <code>successCount</code>, <code>successRate</code></li>
 *       <li><strong>Key Methods:</strong> <code>recommendNextStrategy()</code>, <code>ingestOutcome()</code>, <code>rollingSuccessRate()</code>, <code>recentEventCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PolicyBanditOptimizer}</strong> - Epsilon-greedy bandit optimizer used to choose a prompt/model strategy. Reward weights: - successWeight: 줄어든 생성 성공 (기본 40%) - qualityWeight: 생성 품질 평가 (기본 30%...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>registerStrategy()</code>, <code>setRewardWeights()</code>, <code>resetRewardWeightsToDefaults()</code>, <code>getRewardWeights()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PredictiveAnalyzer}</strong> - 예측 분석기 마르코프 체인과 패턴 매칭을 이용한 다음 사용자 행동 예측
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>userId</code>, <code>actions</code>, <code>actionType</code>, <code>satisfaction</code></li>
 *       <li><strong>Key Methods:</strong> <code>addAction()</code>, <code>getRecentActions()</code>, <code>toString()</code>, <code>predictNextAction()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RealtimeRetrainingEngine}</strong> - 실시간 재학습 엔진 사용자 피드백을 5초 이내에 반영하여 즉시 개선합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>displayName</code>, <code>jobId</code>, <code>status</code>, <code>startTime</code></li>
 *       <li><strong>Key Methods:</strong> <code>toString()</code>, <code>retrain()</code>, <code>validate()</code>, <code>getSatisfactionScore()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UserProfile}</strong> - 사용자 프로필 플레이어의 선호도, 패턴, 성향을 저장합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>style</code>, <code>score</code>, <code>interactionCount</code>, <code>satisfactionAverage</code></li>
 *       <li><strong>Key Methods:</strong> <code>recordInteraction()</code>, <code>recordStyleInteraction()</code>, <code>recordCommand()</code>, <code>setPreferredComplexity()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UserProfileLearner}</strong> - 사용자 프로필 학습기 사용자 패턴을 학습하고 맞춤 제안을 생성합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>totalUsers</code>, <code>averageSatisfaction</code>, <code>averageLoyalty</code>, <code>recommendedStyle</code></li>
 *       <li><strong>Key Methods:</strong> <code>createProfile()</code>, <code>getProfile()</code>, <code>generateRecommendation()</code>, <code>getStatistics()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.advanced;