/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.menu</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.menu.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link MenuBarClickHandler}</strong> - 메뉴 바 클릭 핸들러 책임: 상단 메뉴 바 클릭 처리
 *   </li>
 *   <li><strong>{@link MenuHandler}</strong> - 메뉴 바 및 드롭다운 메뉴 처리
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>renderMenuBar()</code>, <code>getMenuBarClickedIndex()</code>, <code>getDropdownMenuClickedItem()</code>, <code>toggleMenu()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MenuServiceModule}</strong> - 메뉴 아이템 클릭 처리 모듈
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.menu;