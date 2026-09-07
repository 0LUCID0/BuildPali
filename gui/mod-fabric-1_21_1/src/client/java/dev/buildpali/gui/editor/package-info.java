/**
 * Package <code>dev.buildpali.gui.editor</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.editor.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link EditorSideToolbox}</strong> - 왼쪽 도킹 툴박스 — 아이콘 버튼 세로 배열 (베드락 에디터 스타일). 각 도구를 마인크래프트 아이템으로 시각화.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>render()</code>, <code>renderTooltip()</code>, <code>getClickedTool()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditorTool}</strong> - 에디터 도구 모드 — 베드락 에디터처럼 각 도구가 독립된 모드.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>label</code>, <code>iconItem</code>, <code>tooltip</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.editor;