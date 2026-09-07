/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link WorldEditorSectionRenderer}</strong> - 월드 에디터 도킹 패널의 개별 섹션 렌더러 계약.  SRP: 각 구현체는 정확히 하나의 섹션(SHAPE, TERRAIN 등)에 대한 렌더링과 클릭 처리만 담당한다.   DIP: 상위 계층(WorldEditorPanelRenderer 파사드)은 구체 클래스가 아닌 이 인터페이스에 의...
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer;