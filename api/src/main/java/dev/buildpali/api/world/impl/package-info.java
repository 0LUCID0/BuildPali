/**
 * Package <code>dev.buildpali.api.world.impl</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.world.impl.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link SimpleBlock}</strong> - Block 인터페이스의 표준 불변 구현체.  모든 모듈에서 Block이 필요할 때 이 클래스를 사용한다. 중복 구현을 방지하기 위한 공통 클래스.   사용 예시   Block stone = SimpleBlock.of("minecraft:stone"); Block oakLog = S...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>of()</code>, <code>parse()</code>, <code>getId()</code>, <code>getProperties()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.world.impl;