/**
 * Package <code>dev.buildpali.api.history</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.history.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BranchHistoryService}</strong> - Extension of HistoryService with branching undo-tree support.  When a new action is recorded after an undo, instead of discarding the redo chain (linear beha...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>index</code>, <code>size</code>, <code>summary</code></li>
 *       <li><strong>Key Methods:</strong> <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ChangeSet}</strong> - Represents a single atomic edit consisting of: - Block changes (before → after) - Entity changes (spawn/remove/modify) A ChangeSet is immutable, created typi...
 *   </li>
 *   <li><strong>{@link EditSession}</strong> - Represents a mutable editing context tied to a specific world. Responsibilities: - Collect block/entity edits - Allow atomic commit/rollback - Produce a Chan...
 *   </li>
 *   <li><strong>{@link HistoryService}</strong> - HistoryService defines the undo/redo storage and application mechanism. This is an SPI such platform or core may provide different persistence strategies (in...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.history;