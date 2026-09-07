/**
 * Package <code>dev.buildpali.core.logic.generator.tree</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.generator.tree.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link TreeShapeGenerator}</strong> - 트리 생성기 —  vanilla Minecraft TreeFeature 알고리즘의 결정적 이식 .    설계 원리 (사용자 통찰 그대로)     바닐라 알고리즘은 이미 자연스럽다 →  알고리즘 구조 자체를 그대로 이식 .   바닐라의 예측 불가는 RandomSource 때문 →  ...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>heightUsed</code></li>
 *       <li><strong>Key Methods:</strong> <code>from()</code>, <code>computeSeed()</code>, <code>generate()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.generator.tree;