/**
 * Package <code>dev.buildpali.ai.logic.design</code>.
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>건축 형상 합성, 평면도 그래프 분할, 구조 자동 수복, 방폭/스폰 방지 조명 배치, 계단실 헤드룸 클리어런스 등
 * 설계·시공 솔버 엔진을 제공합니다.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ParametricFormSynthesizer}</strong> - 3D 파라메트릭 곡면·지붕·나선·기둥 형상 합성기.</li>
 *   <li><strong>{@link FloorplanGraphPartitioner}</strong> - 건물 외곽 내부 다실 평면도 그래프 분할 솔버.</li>
 *   <li><strong>{@link StructuralAutoRepairEngine}</strong> - 구조 무결성 결함 자동 보강·지지 기둥 생성기.</li>
 *   <li><strong>{@link AntiSpawnLightingSolver}</strong> - 스폰 방지 최소 조도 만족 미적 조명 배치 솔버.</li>
 *   <li><strong>{@link StairwellClearanceEngine}</strong> - 다층 계단실 헤드룸 공간 확보 계산 엔진.</li>
 * </ul>
 */
package dev.buildpali.ai.logic.design;
