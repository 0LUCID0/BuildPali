/**
 * Package <code>dev.buildpali.api.clipboard.impl</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.clipboard.impl.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link SimpleClipboard}</strong> - Clipboard 인터페이스의 표준 불변 구현체.  모든 모듈에서 Clipboard가 필요할 때 이 클래스를 사용한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>fromBlockIds()</code>, <code>getBounds()</code>, <code>getOrigin()</code>, <code>withOrigin()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SimpleClipboardBounds}</strong> - ClipboardBounds 인터페이스의 표준 불변 구현체.  모든 모듈에서 ClipboardBounds가 필요할 때 이 클래스를 사용한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>of()</code>, <code>fromPositions()</code>, <code>getMin()</code>, <code>getMax()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.clipboard.impl;