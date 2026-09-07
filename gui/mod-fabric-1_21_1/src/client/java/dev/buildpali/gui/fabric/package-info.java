/**
 * Package <code>dev.buildpali.gui.fabric</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.fabric.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link GuiClientInitializer}</strong> - Fabric client entry point for BuildPali GUI.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>onInitializeClient()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GuiEventHandler}</strong> - Fabric 이벤트 핸들러 — 키 바인딩 및 틱 이벤트.  키 바인딩 (모든 BuildPali 키의 단일 진입점)     B — 메인 GUI 토글 (GuiManager#toggleGui)   R — 에디터 라디얼 메뉴   X — 미러 X 토글   Y — 미러 Y 토글   Z — 미...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>initialize()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.fabric;