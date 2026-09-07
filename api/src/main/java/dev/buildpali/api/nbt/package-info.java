/**
 * Package <code>dev.buildpali.api.nbt</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.nbt.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link NbtCompat}</strong> - 공용 NBT 유틸리티: 간단한 NBT 값 읽기/쓰기 및 helper 메서드 이 클래스는 경량화된 내부 구현을 제공하며 프로젝트 전반에서 중복 제거용으로 사용됩니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>readNbtValue()</code>, <code>readNbtList()</code>, <code>readNbtCompound()</code>, <code>skipTag()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.nbt;