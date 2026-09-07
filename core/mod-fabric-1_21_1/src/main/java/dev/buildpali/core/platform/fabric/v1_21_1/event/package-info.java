/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.event</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.event.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BrushEventHandler}</strong> - Handles brush tool interactions. When a player right-clicks with a brush-bound item, applies the brush.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>getPlayerId()</code>, <code>getTargetPos()</code>, <code>getHitFace()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CompassEventHandler}</strong> - Handles compass interactions mapping to navigation commands: - Left click (attack) with compass -> /bp nav jumpto       - Right click (use) with compass -> /...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ToolEventHandler}</strong> - Handles special tool interactions. Tools are bound to items per-player and trigger on click. Each item can have separate left-click and right-click tool bind...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>leftClick</code>, <code>rightClick</code></li>
 *       <li><strong>Key Methods:</strong> <code>isEmpty()</code>, <code>register()</code>, <code>bindTool()</code>, <code>unbindTool()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WandEventHandler}</strong> - Handles wand (wooden axe) interactions for selection. - Left click: set pos1 - Right click: set pos2
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.event;