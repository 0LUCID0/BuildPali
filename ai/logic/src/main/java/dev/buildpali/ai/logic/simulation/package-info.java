/**
 * Package <code>dev.buildpali.ai.logic.simulation</code>.
 *
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.simulation.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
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
 *   <li><strong>{@link SimulationMetrics}</strong> - 오프라인 시뮬레이션 성능 지표 수집
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>recordBlockPlacement()</code>, <code>recordOperation()</code>, <code>recordSuccess()</code>, <code>recordFailure()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VirtualVoxelWorld}</strong> - 테스트·런타임 검증 및 벤치마크용 인메모리 가상 복셀 월드 시뮬레이터.</li>
 *   <li><strong>{@link VirtualWorldContext}</strong> - 오프라인 시뮬레이션용 가상 월드 컨텍스트 실제 게임 없이 AI 명령어 실행 결과를 시뮬레이션합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>z</code>, <code>blockType</code>, <code>properties</code></li>
 *       <li><strong>Key Methods:</strong> <code>equals()</code>, <code>hashCode()</code>, <code>toString()</code>, <code>withProperty()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VoxelIsometricSnapshotRenderer}</strong> - 가상 복셀 월드의 아이소메트릭 ASCII/스냅샷 렌더러.</li>
 * </ul>
 */
package dev.buildpali.ai.logic.simulation;