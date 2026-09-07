/**
 * Package <code>dev.buildpali.ai.logic.feedback</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.feedback.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ContinuousFeedbackLoop}</strong> - 연속 피드백 루프 피드백 수집 → 분석 → 학습 → 개선을 자동으로 반복합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>cycleStartTime</code>, <code>cycleEndTime</code>, <code>feedbackCount</code>, <code>summary</code></li>
 *       <li><strong>Key Methods:</strong> <code>getReport()</code>, <code>generateReport()</code>, <code>runImprovementCycle()</code>, <code>addFeedback()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FeedbackAnalyzer}</strong> - 피드백 분석 엔진 사용자 피드백을 분석하여 패턴과 인사이트를 추출합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>totalCount</code>, <code>averageScore</code>, <code>averageConfidence</code>, <code>satisfactionDistribution</code></li>
 *       <li><strong>Key Methods:</strong> <code>analyze()</code>, <code>generateReport()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FeedbackCollector}</strong> - 사용자 피드백 수집 엔진 AI 명령어에 대한 사용자 피드백을 수집하고 관리합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>totalCount</code>, <code>averageScore</code>, <code>averageConfidence</code>, <code>positiveCount</code></li>
 *       <li><strong>Key Methods:</strong> <code>submit()</code>, <code>submitBatch()</code>, <code>getFeedbackByPlayer()</code>, <code>getFeedbackByCommand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FeedbackLearner}</strong> - 피드백 학습 엔진 사용자 피드백에서 패턴을 추출하고 프롬프트를 자동으로 개선합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>improvements</code>, <code>confidenceChanges</code>, <code>recommendedActions</code>, <code>totalImprovementScore</code></li>
 *       <li><strong>Key Methods:</strong> <code>getSummary()</code>, <code>learnFromFeedback()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SentimentAnalyzer}</strong>
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>score</code>, <code>displayName</code></li>
 *       <li><strong>Key Methods:</strong> <code>analyzeSentiment()</code>, <code>getSentimentType()</code>, <code>extractSentimentKeywords()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UserFeedback}</strong> - 사용자 피드백 데이터 모델 AI 명령어에 대한 사용자의 평가/의견을 저장합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>score</code>, <code>displayName</code>, <code>displayName</code></li>
 *       <li><strong>Key Methods:</strong> <code>setSatisfactionLevel()</code>, <code>setSatisfactionScore()</code>, <code>setConfidenceRating()</code>, <code>setComment()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.feedback;