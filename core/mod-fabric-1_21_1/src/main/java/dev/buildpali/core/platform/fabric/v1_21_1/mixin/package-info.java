/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.mixin</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.mixin.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link NeighborUpdateSuppressionMixin}</strong> - Drops neighbor updates a block raises by itself while BuildPali places it with physics off.
 *   </li>
 *   <li><strong>{@link ScheduledTickSuppressionMixin}</strong> - Drops block and fluid ticks scheduled while BuildPali places a block with physics off.
 *   </li>
 *   <li><strong>{@link ClientConnectionFramingMixin}</strong> - Forces real length-prefix framing on integrated (local) server connections.  Vanilla optimises local connections by skipping packet framing: getPrepender(tru...
 *   </li>
 *   <li><strong>{@link DecoderHandlerMixin}</strong> - Universal safety net for DecoderHandler — see docs/packet_networking_documentation.md §5 and docs/minecraft_1_21_1_full_packet_catalog.md.  External mods (ow...
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.mixin;