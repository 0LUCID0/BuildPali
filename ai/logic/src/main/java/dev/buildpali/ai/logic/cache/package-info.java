/**
 * Package <code>dev.buildpali.ai.logic.cache</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.cache.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiBuildCache}</strong> - AI 요청 캐싱 및 성능 최적화 시스템 - 유사 요청 패턴화 - 빌드 결과 재사용 - 실패 패턴 학습
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>hashRequest()</code>, <code>lookupSimilar()</code>, <code>cacheBuild()</code>, <code>getHighQualityPatterns()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CachePersistence}</strong> - 캐시 영속성 관리: 파일 기반 저장/로드
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>saveBuild()</code>, <code>cleanupOldCaches()</code>, <code>updateIndex()</code>, <code>queryIndex()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.cache;