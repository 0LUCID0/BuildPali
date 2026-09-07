/**
 * Package <code>dev.buildpali.api.network</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.network.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BridgeClientRegistry}</strong> - 플랫폼 독립적으로 웹소켓 브리지 연결 인스턴스를 보관하고, 연결 수립 전이라도 메시지 수신 핸들러를 등록할 수 있게 하는 범용 레지스트리.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setConnection()</code>, <code>getConnection()</code>, <code>registerGlobalMessageHandler()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BridgeConnection}</strong> - 외부 에디터 브리지와의 웹소켓 연결을 추상화하는 API 인터페이스.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.network;