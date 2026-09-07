/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.layout</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link GuiLayoutConstants}</strong> - GUI 레이아웃 상수 정의 책임: GUI 레이아웃 관련 상수 관리
 *   </li>
 *   <li><strong>{@link PanelLayoutManager}</strong> - 패널 레이아웃 관리자 책임: 패널 생성, 배치, 도킹 상태 관리
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>initialize()</code>, <code>getPanel()</code>, <code>getAllPanels()</code>, <code>updatePanelLayout()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SlotPositionCalculator}</strong> - 슬롯 위치 계산 유틸리티 책임: 인벤토리 슬롯의 화면 좌표 계산 (중앙 정렬 지원)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getSlotScreenPosition()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ViewportBounds}</strong>
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>x</code>, <code>y</code>, <code>width</code>, <code>height</code></li>
 *       <li><strong>Key Methods:</strong> <code>fromReserved()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.layout;