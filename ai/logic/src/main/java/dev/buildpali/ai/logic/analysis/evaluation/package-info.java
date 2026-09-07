/**
 * Package <code>dev.buildpali.ai.logic.analysis.evaluation</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.analysis.evaluation.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiAuditBridgeHandler}</strong> - AI 감사 리포트 요청(BUILDPALI_AUDIT_REQ)을 구독하고 처리하는 플랫폼 독립적인 브리지 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>accept()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AntiBiasBuildEvaluator}</strong> - 점수 편향(Goodhart's Law) 완화를 위한 건축 평가기.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>evaluate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildEvaluationRequest}</strong> - 편향 방지형 건축 평가 입력 모델.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>builder()</code>, <code>getDimensionScores()</code>, <code>getHumanReviewScore()</code>, <code>getHiddenAuditScore()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildEvaluationResult}</strong> - 건축 평가 결과 모델.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getVisibleScore()</code>, <code>getAntiBiasAdjustedScore()</code>, <code>getFinalScore()</code>, <code>isPassed()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EvaluationDimension}</strong> - 건축 품질 평가의 핵심 축입니다. 각 축은 0~100 범위 점수로 입력됩니다.
 *   </li>
 *   <li><strong>{@link PlatformBuildScorer}</strong> - 플랫폼 독립적으로 마인크래프트 빌드의 점수를 계산하기 위한 SPI 인터페이스. 플랫폼 모듈(예: Fabric, Forge 등)에서 이를 구현하여 등록합니다.
 *   </li>
 *   <li><strong>{@link PlatformScorerRegistry}</strong> - 플랫폼 빌드 스코어러 구현체를 등록하고 조회하는 글로벌 레지스트리.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setScorer()</code>, <code>getScorer()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ResourcePackColorVarianceDetector}</strong> - 리소스팩별 블록 색 변동 폭을 계산합니다. 입력 색상은 0xRRGGBB 형식의 정수값을 사용합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBlockId()</code>, <code>getAverageDistance()</code>, <code>getSampleCount()</code>, <code>isHighVariance()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.analysis.evaluation;