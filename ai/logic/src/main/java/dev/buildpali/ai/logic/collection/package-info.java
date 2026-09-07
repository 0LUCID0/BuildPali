/**
 * Package <code>dev.buildpali.ai.logic.collection</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.collection.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AutoClassifier}</strong> - 수집된 샘플 자동 분류 및 검증 시스템
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>sampleId</code>, <code>matchedRules</code>, <code>confidenceScore</code>, <code>recommendForLearning</code></li>
 *       <li><strong>Key Methods:</strong> <code>toString()</code>, <code>classifyBatch()</code>, <code>filterForLearning()</code>, <code>generateQualityReport()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildSampleCollector}</strong> - 건축 샘플 자동 추출 및 수집 시스템
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>sampleId</code>, <code>buildStyle</code>, <code>commandSequence</code>, <code>blockComposition</code></li>
 *       <li><strong>Key Methods:</strong> <code>isLearnable()</code>, <code>getScoreRange()</code>, <code>verifyBatch()</code>, <code>getLearnableSamples()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TrainingDataExporter}</strong> - 학습 데이터 내보내기/임포트 시스템
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.collection;