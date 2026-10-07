/**
 * Package <code>dev.buildpali.core.logic.texture</code>.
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
 * <p>Measures what a block face looks like from its picture, without the game: the client hands in the face's
 * pixels (from the loaded resource pack) and keeps the results per block state and face.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link TextureFeatures}</strong> - the measures: representative colour, contrast, roughness, seam,
 *     repeat, border, open share, animation change
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>compute()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FaceFeatures}</strong> - one face's results and its 16x16 picture
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>cell()</code>, <code>edgeBand()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.texture;
