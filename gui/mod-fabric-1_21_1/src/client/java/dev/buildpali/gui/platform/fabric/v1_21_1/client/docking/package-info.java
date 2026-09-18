/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.docking</code>.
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
 * <p>Provides floating canvas windows, dragging, and split mechanics for 3D viewports.
 * <em>Note:</em> For the main screen's fixed/collapsible sidebar dock zones and layout persistence,
 * see {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.dock}.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link DockingSystem}</strong> - 통합 도킹 시스템 책임: - 도킹된 패널(LEFT, RIGHT, TOP, BOTTOM)의 레이아웃 관리 - 플로팅 패널의 Z-order 관리 - 패널 간 드래그/리사이징/분할 처리 - 스크린 경계 내 패널 배치
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>panelId</code>, <code>tabManager</code>, <code>x</code>, <code>y</code></li>
 *       <li><strong>Key Methods:</strong> <code>isMouseOver()</code>, <code>updateLastInteraction()</code>, <code>setDockedPanel()</code>, <code>removeDockedPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FloatingWindowManager}</strong> - BuildPali 차세대 플로팅 윈도우 스튜디오 매니저 (FloatingWindowManager) AXIOM / Blender처럼 3D 뷰포트 위에서 사용자가 마우스로 드래그 이동/리사이징/최소화할 수 있는 다중 플로팅 윈도우 레이어를 독립적으로 총괄 관리한다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>id</code>, <code>title</code>, <code>x</code>, <code>y</code></li>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>createFloatingWindow()</code>, <code>updateDragging()</code>, <code>endDragging()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ResizeEdge}</strong> - 패널 리사이징 모서리 타입
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;