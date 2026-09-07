/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ScoreboardObjectiveRenderer}</strong> - Handles rendering and clearing Minecraft scoreboard objectives for build progress.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPlayer()</code>, <code>onPlayerDisconnect()</code>, <code>clearAll()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ScoreboardOperationQueue}</strong> - Manages player-specific sequential execution of scoreboard updates on Minecraft server main thread.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>queueScoreboardOperation()</code>, <code>removePlayer()</code>, <code>clear()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ScoreboardProgressFormatter}</strong> - Formats job progress into Minecraft scoreboard sidebar text lines.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>extractShortName()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard;