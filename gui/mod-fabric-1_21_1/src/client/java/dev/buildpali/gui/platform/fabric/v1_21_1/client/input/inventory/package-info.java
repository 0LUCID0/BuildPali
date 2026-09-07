/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link InventoryCollectHandler}</strong> - 인벤토리 더블클릭 아이템 모으기 및 동일 아이템 병합 전담 처리기.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleCollectItems()</code>, <code>handleCollectItemsFromCursorExcept()</code>, <code>consolidateSameItems()</code>, <code>handleCollectItemsFromCursor()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InventoryQuickMoveHandler}</strong> - 인벤토리 Shift+클릭 빠른 이동(Quick Move) 전담 처리기. 방어구 장착/교환, 핫바 ↔ 메인 인벤토리, 왼손 슬롯 이동 로직을 캡슐화합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getArmorSlotForItem()</code>, <code>handleQuickMove()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InventorySlotClipboard}</strong> - 인벤토리 슬롯 클립보드(잘라내기, 복사, 붙여넣기, 복제, 삭제) 전담 처리기.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getClipboard()</code>, <code>cutItem()</code>, <code>copyItem()</code>, <code>pasteItem()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory;