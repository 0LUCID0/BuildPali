/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BasicClipboardActionHandler}</strong> - Handles basic clipboard manipulation and delegations to ShapeCommands.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeCopy()</code>, <code>executeCopyWithOptions()</code>, <code>executeCut()</code>, <code>executeCutWithOptions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EntityClipboardHandler}</strong> - Handles capturing and pasting entities associated with clipboard operations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>captureEntities()</code>, <code>pasteEntities()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NamedSlotClipboardHandler}</strong> - Handles named clipboard save, load, list, and delete commands.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeSaveSlot()</code>, <code>executeLoadSlot()</code>, <code>executeListSlots()</code>, <code>executeDeleteSlot()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShareClipboardHandler}</strong> - Handles sharing clipboard content between players.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeShare()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;