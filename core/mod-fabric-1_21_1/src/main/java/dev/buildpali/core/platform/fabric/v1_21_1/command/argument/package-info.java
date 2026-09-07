/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command.argument</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.argument.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ArgumentTypeRegistration}</strong> - Registers custom ArgumentTypes with Fabric API. Must be called during mod initialization BEFORE commands are registered.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BlockIdArgumentType}</strong> - Brigadier argument type for block identifiers that supports optional namespaces.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>blockId()</code>, <code>getIdentifier()</code>, <code>parse()</code>, <code>listSuggestions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PatternArgumentType}</strong> - Custom ArgumentType for block patterns - WorldEdit style Reads everything until the next SPACE, allowing: - Commas: stone,dirt - Percentages: 50%stone,50%dir...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>pattern()</code>, <code>getPattern()</code>, <code>parse()</code>, <code>listSuggestions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PositionArgumentType}</strong> - Argument type for parsing position/center point selectors.  Supported formats: -
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>position()</code>, <code>getPosition()</code>, <code>parse()</code>, <code>listSuggestions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RegionArgumentType}</strong> - Argument type for parsing region selectors. Supported formats: -
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>region()</code>, <code>getRegion()</code>, <code>parse()</code>, <code>listSuggestions()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;