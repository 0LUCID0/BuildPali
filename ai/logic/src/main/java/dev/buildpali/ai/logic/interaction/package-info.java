/**
 * Package <code>dev.buildpali.ai.logic.interaction</code>.
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and {@code docs/guides/ai/INTERACTIVE_WORLD_GUIDE.md}.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link dev.buildpali.ai.logic.interaction.VersionLogicMatrix} components.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>Provides multi-tier interactive world synthesis (pure Redstone Survival vs Command Block Adventure vs Hybrid)
 * and deep version-aware intelligence across Minecraft 1.13 through 1.21.4+ and 1.22+.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link dev.buildpali.ai.logic.interaction.InteractionTier}</strong> - Target execution mode (REDSTONE_SURVIVAL, COMMAND_BLOCK_ADVENTURE, HYBRID)</li>
 *   <li><strong>{@link dev.buildpali.ai.logic.interaction.VersionLogicMatrix}</strong> - Version compatibility checking and component/syntax recommendations
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getRedstoneCapabilities()</code>, <code>getCommandCapabilities()</code>, <code>recommendArchitecture()</code>, <code>isAtLeast()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.interaction;
