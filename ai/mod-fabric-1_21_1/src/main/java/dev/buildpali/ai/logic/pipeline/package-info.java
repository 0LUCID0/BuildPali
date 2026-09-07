/**
 * Package <code>dev.buildpali.ai.logic.pipeline</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.pipeline.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link PromptLoader}</strong> - Runtime prompt loader fallback for Fabric AI module startup.  Kept in mod-fabric source set so PromptLoader is always resolvable in Loom dev runtime.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>overridePrompt()</code>, <code>setOverrideDir()</code>, <code>getOverrideDir()</code>, <code>reload()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.pipeline;