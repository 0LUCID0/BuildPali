/**
 * Package <code>dev.buildpali.core.logic.command.worldedit.handler</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.command.worldedit.handler.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BaseCommandHandler}</strong> - Base class for command handlers with common utilities.
 *   </li>
 *   <li><strong>{@link CommandHandler}</strong> - Interface for handling individual BuildPali commands. Each command (sphere, cuboid, etc.) has its own handler implementation.
 *   </li>
 *   <li><strong>{@link CommandRegistry}</strong> - Registry for command handlers and their patterns. Manages pattern matching and handler lookup for BuildPali commands.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>matcher</code>, <code>handler</code></li>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>findHandler()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EnvironmentCommandHandler}</strong> - Handler for environment-related commands (thaw, naturalize, overlay, green, snow, smooth, light). These commands modify the terrain appearance in the selection.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setSelection()</code>, <code>canHandle()</code>, <code>handle()</code>, <code>getHandlerName()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HistoryCommandHandler}</strong> - Handler for history-related commands (undo, redo, clearhistory). Manages command history and allows reverting/reapplying changes.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>canHandle()</code>, <code>handle()</code>, <code>getHandlerName()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionCommandHandler}</strong> - Handler for selection-based commands (set, fill, replace, hollow, walls, faces, swap, remap). These commands operate on a selection region rather than genera...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setSelection()</code>, <code>canHandle()</code>, <code>handle()</code>, <code>getHandlerName()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeCommandHandler}</strong> - Handler for shape-related commands (sphere, cuboid, cylinder, etc.). Implements actual shape generation logic.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>canHandle()</code>, <code>handle()</code>, <code>getHandlerName()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.command.worldedit.handler;