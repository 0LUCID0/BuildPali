/**
 * Package <code>dev.buildpali.core.logic.clipboard.transform</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.clipboard.transform.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ClipboardTransform}</strong> - Transforms clipboard data through rotation and flipping operations.  Supports:     /bp rotate   - Rotate around Y-axis (90, 180, 270 degrees)   /bp flip   - ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getDegrees()</code>, <code>fromDegrees()</code>, <code>add()</code>, <code>rotate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardTransformAdapters}</strong>
 *   </li>
 *   <li><strong>{@link FlipParser}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FlipTransform}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ITransform}</strong> - Marker interface for block/transforms that can be applied to clipboard data.
 *   </li>
 *   <li><strong>{@link MirrorParser}</strong> - Mirror parser: arguments may be axis 'x' or 'z' (default 'x')
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MirrorTransform}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getAxis()</code>, <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OffsetParser}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OffsetTransform}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RotateParser}</strong> - Parse examples: - "90" -> rotate 90 - "" or null -> rotate 90 (default)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RotateTransform}</strong> - A simple rotate transform which stores rotation degrees around Y axis (for example).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getDegrees()</code>, <code>id()</code>, <code>toString()</code>, <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ScaleParser}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ScaleTransform}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getFactor()</code>, <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShearParser}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShearTransform}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TransformParser}</strong> - Functional interface to parse a transform from a string representation.
 *   </li>
 *   <li><strong>{@link TransformParseUtils}</strong>
 *   </li>
 *   <li><strong>{@link TransformRegistry}</strong> - Registry for transform parsers. Singleton pattern.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>register()</code>, <code>getAvailableTransforms()</code>, <code>create()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TransformRegistryBootstrap}</strong> - Simple bootstrap helper to register built-in transforms. Call TransformRegistryBootstrap.init() during module startup where appropriate.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>init()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.clipboard.transform;