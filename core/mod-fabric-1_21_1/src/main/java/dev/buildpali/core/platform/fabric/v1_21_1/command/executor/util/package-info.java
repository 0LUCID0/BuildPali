/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link UtilAnalysisHandler}</strong> - Handles count and distribution analysis within selections.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeCount()</code>, <code>executeDistr()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UtilBiomeHandler}</strong> - Handles biome related utility commands.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeSetBiome()</code>, <code>executeBiomeList()</code>, <code>executeBiomeInfo()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UtilEntityCleanupHandler}</strong> - Handles butcher and entity cleanup commands.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeButcher()</code>, <code>executeRemove()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UtilPlayerConfigHandler}</strong> - Manages player-specific building configuration (fast mode, block limits, movement speed).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isFastMode()</code>, <code>getPlayerLimit()</code>, <code>executeFastToggle()</code>, <code>executeFastSet()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;