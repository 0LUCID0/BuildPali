/**
 * Package <code>dev.buildpali.core.logic.network</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.network.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CommonBridgeClient}</strong> - 플랫폼 독립적인 외부 웹소켓 서버 연동용 브리지 클라이언트 구현체 (Java 8 기준). Java-WebSocket 라이브러리를 사용하여 Java 8 호환성을 유지하면서도 플랫폼 독립적으로 소켓 연결을 직접 관리할 수 있습니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>connect()</code>, <code>disconnect()</code>, <code>isConnected()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.network;