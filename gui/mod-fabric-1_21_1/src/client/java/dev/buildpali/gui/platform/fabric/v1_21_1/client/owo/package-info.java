/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.owo</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link OwoBlockField}</strong> - 블록 ID 자동완성 필드.  입력하면 BlockAutocomplete 제안이 드롭다운으로 표시됨. Axiom의 블록 검색 필드와 동일한 UX.   사용법   FlowLayout blockInput = OwoBlockField.create("stone", value -> fillBl...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>create()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OwoCompat}</strong> - owo mixin bridge helpers.  Some owo widgets do not expose Component APIs at compile-time, so we centralize the runtime bridge casts here.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>w()</code>, <code>ws()</code>, <code>size()</code>, <code>tooltip()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;