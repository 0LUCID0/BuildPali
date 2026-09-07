/**
 * Package <code>dev.buildpali.ai.logic.pipeline.schema</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.pipeline.schema.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildingGenerationModel}</strong> - 건축 생성 모델의 메타데이터.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>builder()</code>, <code>id()</code>, <code>displayName()</code>, <code>version()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildingGenerationRequest}</strong> - 건축 생성 요청 입력.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>builder()</code>, <code>requestId()</code>, <code>modelId()</code>, <code>modLoader()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildingGenerationResponse}</strong> - 건축 생성 응답.  최종 결과는 예측 라벨, 배치 계획, 경고/메트릭을 포함한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>builder()</code>, <code>requestId()</code>, <code>modelId()</code>, <code>success()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildingGenerationSchema}</strong> - 현재 모드/월드 컨텍스트를 바탕으로 거대 건축물을 생성하는 모델 계약.  이 인터페이스는 occupancy-first, hierarchy-aware 생성 흐름을 전제로 한다.
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.pipeline.schema;