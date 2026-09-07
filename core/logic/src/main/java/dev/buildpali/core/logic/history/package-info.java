/**
 * Package <code>dev.buildpali.core.logic.history</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.history.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ChangeSetImpl}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isEmpty()</code>, <code>recordBlockChange()</code>, <code>recordEntityChange()</code>, <code>getBlockChangesInternal()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ChangeSetSerializer}</strong>
 *   </li>
 *   <li><strong>{@link CoreHistoryModule}</strong> - Main facade for the history system in core:logic. Provides unified access to EditSession and HistoryService.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>createHistoryService()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditSessionImpl}</strong> - Implementation of EditSession. Manages a single editing session with begin/commit/rollback support.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getWorld()</code>, <code>begin()</code>, <code>commit()</code>, <code>rollback()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HistoryServiceImpl}</strong> - Tree-based undo/redo history that supports branching.  Linear behaviour (compatible with old HistoryService callers):    record always moves the cursor forwa...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>record()</code>, <code>undo()</code>, <code>redo()</code>, <code>clearHistory()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HistoryStore}</strong>
 *   </li>
 *   <li><strong>{@link JsonChangeSetSerializer}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>append()</code>, <code>poll()</code>, <code>getEntityType()</code>, <code>getPosition()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SnapshotManager}</strong> - Per-player named snapshot storage for world-edit undo/restore.  A snapshot captures the block-state of an arbitrary set of positions at a specific point in t...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>blocks</code>, <code>timestamp</code></li>
 *       <li><strong>Key Methods:</strong> <code>get()</code>, <code>list()</code>, <code>delete()</code>, <code>latestName()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.history;