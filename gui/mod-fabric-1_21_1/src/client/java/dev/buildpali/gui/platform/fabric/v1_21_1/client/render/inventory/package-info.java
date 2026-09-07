/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.render.inventory</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.render.inventory.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link PlayerInventoryRenderer}</strong> - 플레이어 인벤토리 렌더링 전담 클래스 책임: - 플레이어 인벤토리 슬롯 렌더링 (핫바, 인벤토리 그리드) - 3D 플레이어 마네킹 렌더링 위임 - 포커싱 및 선택 하이라이트 렌더링 - 손 교체 버튼 렌더링 및 처리
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setStateManager()</code>, <code>render()</code>, <code>renderHandSwapButton()</code>, <code>handleHandSwapButtonClick()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.inventory;