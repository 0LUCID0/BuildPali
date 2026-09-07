/**
 * Package <code>dev.buildpali.ai.logic.pipeline.modules</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.pipeline.modules.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildingModule}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parseResponse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DecorationModule}</strong>
 *   </li>
 *   <li><strong>{@link InteriorModule}</strong>
 *   </li>
 *   <li><strong>{@link NatureModule}</strong>
 *   </li>
 *   <li><strong>{@link PlotLayoutModule}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parseResponse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RedstoneOptimizationModule}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildSystemPrompt()</code>, <code>buildUserPrompt()</code>, <code>parseResponse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RoadModule}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parseResponse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TerrainModule}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parseResponse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ValidationModule}</strong> - 검증 모듈: LLM 호출 없이 누적된 명령을 검사한다. (BuildPipeline.execute 도중에도 chat은 호출되지만, 시스템 프롬프트가 비어 있으면 플랫폼 어댑터에서 호출을 건너뛰는 것이 권장된다. 현재 구현은 안전한 no-op 응답으로 처리.)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildSystemPrompt()</code>, <code>buildUserPrompt()</code>, <code>parseResponse()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.pipeline.modules;