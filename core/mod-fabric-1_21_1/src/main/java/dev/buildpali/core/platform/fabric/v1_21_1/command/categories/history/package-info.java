/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BrushHistoryHandler}</strong> - Handles brush history inspection, undo, redo, and clearing.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeBrushHistoryInfo()</code>, <code>executeBrushHistoryUndo()</code>, <code>executeBrushHistoryRedo()</code>, <code>executeBrushHistoryClear()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HistoryBranchHandler}</strong> - Handles branch (undo tree) commands: branch listing and switching.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeListBranches()</code>, <code>executeSwitchBranch()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HistorySnapshotHandler}</strong> - Handles snapshot commands: snapshot saving, restoring, listing, and deletion.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeSnapshot()</code>, <code>executeRestore()</code>, <code>executeSnapshotList()</code>, <code>executeDeleteSnapshot()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionHistoryHandler}</strong> - Handles selection history inspection, undo, redo, and clearing.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeSelHistoryInfo()</code>, <code>executeSelHistoryUndo()</code>, <code>executeSelHistoryRedo()</code>, <code>executeSelHistoryClear()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UnifiedHistoryHandler}</strong> - Handles unified undo, redo, clear all, and summary status.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeUnified()</code>, <code>executeRedoUnified()</code>, <code>undoBlock()</code>, <code>redoBlock()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;