/**
 * Package <code>dev.buildpali.api.ui</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.ui.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ProgressDisplay}</strong> - Interface for displaying multiple job progress to a player. Implementations may use scoreboard sidebar, boss bar, action bar, etc.  This interface is designe...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getJobId()</code>, <code>getJobName()</code>, <code>getProgress()</code>, <code>getCompletedBlocks()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.ui;