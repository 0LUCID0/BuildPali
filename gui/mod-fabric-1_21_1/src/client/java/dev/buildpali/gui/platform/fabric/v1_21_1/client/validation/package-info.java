/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.validation</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.validation.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BiomeValidator}</strong> - Biome namespace 유효성 검사 및 정규화. 형식: "namespace:name" (예: "minecraft:plains")
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isValid()</code>, <code>normalize()</code>, <code>shortName()</code>, <code>namespace()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BlockValidator}</strong> - Block ID 유효성 검사 및 정규화. 형식: "namespace:name" (예: "minecraft:stone")
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isValid()</code>, <code>normalize()</code>, <code>shortName()</code>, <code>namespace()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FormInputValidator}</strong> - AXIOM GUI 폼 입력 유효성 검사 및 피드백. block, biome, radius 필드의 종합 검증.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>valid</code>, <code>errorMessage</code>, <code>suggestion</code>, <code>type</code></li>
 *       <li><strong>Key Methods:</strong> <code>ok()</code>, <code>warning()</code>, <code>error()</code>, <code>validateBlock()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;