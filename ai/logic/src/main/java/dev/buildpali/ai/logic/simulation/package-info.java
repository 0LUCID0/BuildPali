/**
 * Package <code>dev.buildpali.ai.logic.simulation</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.simulation.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ABTestFramework}</strong> - A/B 테스트 프레임워크 두 가지 AI 전략을 자동으로 비교 평가합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>promptVersion</code>, <code>parameters</code>, <code>testId</code></li>
 *       <li><strong>Key Methods:</strong> <code>withParameter()</code>, <code>toString()</code>, <code>addTestCommand()</code>, <code>getConfidenceScore()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiDashboard}</strong> - 실시간 모니터링을 위한 대시보드 AI 성능을 시각화하고 모니터링합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>timestamp</code>, <code>averageConfidence</code>, <code>successRate</code>, <code>totalBlocksPlaced</code></li>
 *       <li><strong>Key Methods:</strong> <code>getName()</code>, <code>update()</code>, <code>render()</code>, <code>recordSnapshot()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OfflineBlockPlacer}</strong> - 오프라인 블록 배치 처리
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>placeSphere()</code>, <code>placeCylinder()</code>, <code>placeBox()</code>, <code>placeWall()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OfflineSimulationEngine}</strong> - 오프라인 시뮬레이션 엔진 실제 게임 없이 AI 명령어의 예상 결과를 시뮬레이션합니다. Phase 4: 자동 평가 & 피드백 루프의 핵심 컴포넌트
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>simulationId</code>, <code>totalBlocks</code>, <code>blockComposition</code>, <code>metrics</code></li>
 *       <li><strong>Key Methods:</strong> <code>startSimulation()</code>, <code>endSimulation()</code>, <code>executeCommand()</code>, <code>executeCommands()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RegressionDetector}</strong> - 회귀 감지 엔진 새로운 코드 버전이 이전 버전보다 성능이 떨어지지 않도록 자동 검사합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>version</code>, <code>timestamp</code>, <code>metrics</code>, <code>metricName</code></li>
 *       <li><strong>Key Methods:</strong> <code>setMetric()</code>, <code>getMetric()</code>, <code>toString()</code>, <code>getCriticalCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SimulationMetrics}</strong> - 오프라인 시뮬레이션 성능 지표 수집
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>recordBlockPlacement()</code>, <code>recordOperation()</code>, <code>recordSuccess()</code>, <code>recordFailure()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VirtualWorldContext}</strong> - 오프라인 시뮬레이션용 가상 월드 컨텍스트 실제 게임 없이 AI 명령어 실행 결과를 시뮬레이션합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>z</code>, <code>blockType</code>, <code>properties</code></li>
 *       <li><strong>Key Methods:</strong> <code>equals()</code>, <code>hashCode()</code>, <code>toString()</code>, <code>withProperty()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.simulation;