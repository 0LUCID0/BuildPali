/**
 * Package <code>dev.buildpali.api.materials</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.materials.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link LegacyMappingStore}</strong> - SPI for loading legacy id:meta -> canonical mappings.
 *   </li>
 *   <li><strong>{@link MappingException}</strong>
 *   </li>
 *   <li><strong>{@link MaterialCategory}</strong> - Represents a logical material category. Examples: WOOL.RED CONCRETE.BLUE WOOD.OAK STONE.ANDESITE Categories are NOT block IDs — they are abstract groups used...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getLabel()</code>, <code>equals()</code>, <code>hashCode()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MaterialMapper}</strong> - Maps platform-specific material representations (for example id:meta from legacy Minecraft versions) to canonical material IDs (e.g. "minecraft:stone" + prop...
 *   </li>
 *   <li><strong>{@link MaterialMapping}</strong> - Represents a resolved mapping between a logical MaterialCategory (e.g., WOOL.RED) and one or more actual Minecraft block IDs (e.g., ["minecraft: red_wool", "...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getCategory()</code>, <code>getBlockIds()</code>, <code>toString()</code>, <code>equals()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MaterialMappingStore}</strong> - Service provider interface for loading and optionally persisting MaterialMappings. Typical implementations: • JSON file in the config directory • Built-in de...
 *   </li>
 *   <li><strong>{@link UnknownMappingPolicy}</strong> - Policy to apply when a legacy mapping cannot be resolved.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.materials;