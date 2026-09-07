/**
 * Package <code>dev.buildpali.core.logic.extension</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.extension.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CoreServicesImpl}</strong> - CoreServices의 기본 구현체.  Platform 모듈에서 실제 구현체를 제공하고, 이 클래스는 그것들을 위임한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setSelectionProvider()</code>, <code>setClipboardProvider()</code>, <code>setHistoryProvider()</code>, <code>setBatchQueueFactory()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ExtensionLoader}</strong> - BuildPali 확장 모듈 로더.  ServiceLoader를 통해 BuildPaliExtension 구현체를 자동으로 발견하고 로드한다.   사용 예시    ExtensionLoader loader = ExtensionLoader.getInstance(); loader.load...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>loadExtensions()</code>, <code>unloadExtensions()</code>, <code>getLoadedExtensions()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.extension;