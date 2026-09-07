/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.ai</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiChatMessage}</strong> - AI 코파일럿 대화 메시지 모델 (AiChatMessage)
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>role</code>, <code>content</code>, <code>timestamp</code>, <code>styleTag</code></li>
 *       <li><strong>Key Methods:</strong> <code>user()</code>, <code>assistant()</code>, <code>system()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiSessionManager}</strong> - AI 코파일럿 멀티턴 대화 세션 및 6대 건축 스타일 템플릿 매니저 (AiSessionManager)
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>id</code>, <code>name</code>, <code>promptAugmentation</code></li>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>getMessages()</code>, <code>getSelectedStyleId()</code>, <code>setSelectedStyleId()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;