/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CustomEnchantmentScreenHandler}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>onContentChanged()</code>, <code>canUse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InventorySyncManager}</strong> - GUI 내부와 외부의 인벤토리 변경을 동기화하는 매니저 - GUI에서 변경된 인벤토리를 추적 - 외부에서 변경된 인벤토리를 감지 - 양쪽 변경사항을 동기화
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>initializeSync()</code>, <code>syncAfterDrag()</code>, <code>checkForExternalChanges()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory;