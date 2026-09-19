/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.pool</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.pool.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ObjectPool}</strong> - 객체 풀링 시스템 자주 생성/삭제되는 객체를 재사용하여 GC 압력 감소
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>acquire()</code>, <code>release()</code>, <code>getSize()</code>, <code>getTotalCreated()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ObjectPoolManager}</strong> - 전역 객체 풀 관리자
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>acquireStringBuilder()</code>, <code>releaseStringBuilder()</code>, <code>releaseArrayList()</code>, <code>releaseHashMap()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.pool;