/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.client</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.client.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildPaliCoreFabricModClient}</strong> - BuildPali Core Fabric Client Mod Initializer
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>onInitializeClient()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SculptPacketSender}</strong> - Client-side packet sender for sculpt/mesh-deform actions.  This class lives in the  core  client module so it can directly reference dev.buildpali.core.platf...
 *   </li>
 *   <li><strong>{@link SelectionRenderer}</strong> - Fallback selection box renderer for the core module.  Draws a cyan wireframe around the current selection using VertexFormat.DrawMode#DEBUG_LINES + VertexFor...
 *   </li>
 *   <li><strong>{@link VisualizerClientInit}</strong>
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>pos1</code>, <code>pos2</code></li>
 *       <li><strong>Key Methods:</strong> <code>onInitializeClient()</code>, <code>updateSelection()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.client;