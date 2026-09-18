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
 *   <li><strong>{@link DockingManager}</strong> - 도킹 시스템 관리자 역할: - 플로팅 패널의 위치/크기 관리 - 도킹 영역 감지 및 자동 정렬 - 패널 간 오버래핑 관리 - 도킹 프리셋 (좌측, 우측, 위, 아래, 중앙) 도킹 모드: - FLOATING: 자유로운 위치 (플레이어가 임의로 배치) - LEFT: 화면 왼쪽에 자동 ...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>panelId</code>, <code>tabManager</code>, <code>x</code>, <code>y</code></li>
 *       <li><strong>Key Methods:</strong> <code>addPanel()</code>, <code>removePanel()</code>, <code>updatePanelPosition()</code>, <code>updatePanelSize()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DockingSystem}</strong> - 통합 도킹 시스템 책임: - 도킹된 패널(LEFT, RIGHT, TOP, BOTTOM)의 레이아웃 관리 - 플로팅 패널의 Z-order 관리 - 패널 간 드래그/리사이징/분할 처리 - 스크린 경계 내 패널 배치 도킹 모드: - FIXED_LEFT(0): 좌측 도킹 (고정 너비) -...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>panelId</code>, <code>tabManager</code>, <code>x</code>, <code>y</code></li>
 *       <li><strong>Key Methods:</strong> <code>isMouseOver()</code>, <code>updateLastInteraction()</code>, <code>setDockedPanel()</code>, <code>removeDockedPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DragSplitHandler}</strong> - 아이템 분할 드래그 처리
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>startDragSplit()</code>, <code>updateDragPosition()</code>, <code>endDragSplit()</code>, <code>isDragging()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FloatingTabManager}</strong> - 플로팅 탭 관리자 - 독립적인 탭 및 패널을 자유롭게 배치 기능: - 패널을 자유로운 위치에 배치 - 마우스로 드래그하여 이동 - 모서리에서 드래그하여 리사이징 - 타이틀 바 클릭하여 제거 - Z-order 관리 (맨 앞으로 가져오기)
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>x</code>, <code>y</code>, <code>width</code>, <code>height</code></li>
 *       <li><strong>Key Methods:</strong> <code>render()</code>, <code>mouseClicked()</code>, <code>mouseDragged()</code>, <code>mouseReleased()</code></li>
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