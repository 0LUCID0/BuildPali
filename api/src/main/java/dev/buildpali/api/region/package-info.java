/**
 * Package <code>dev.buildpali.api.region</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.region.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CompositeRegions}</strong> - Composite region implementations for boolean operations on regions.    UnionRegion — positions in A  or  B   IntersectionRegion — positions in A  and  B   Di...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>contains()</code>, <code>positions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CuboidRegion}</strong> - A cuboidal (box-shaped) region defined by two corner points. This is the most common region type for selection-based operations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getMinimumPoint()</code>, <code>getMaximumPoint()</code>, <code>getWidth()</code>, <code>getHeight()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CylinderRegion}</strong> - A cylindrical region aligned to the Y-axis, defined by a bottom-center position, radius, and height.  A block at (x, y, z) is contained when:   (x - cx)² + (...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBottomCenter()</code>, <code>getRadius()</code>, <code>getHeight()</code>, <code>getMinimumPoint()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EllipsoidRegion}</strong> - An ellipsoidal region defined by a center point and three semi-axis radii (rx, ry, rz).  A block at (x, y, z) is contained when:    ((x - cx)/rx)² + ((y - cy...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getCenter()</code>, <code>getRx()</code>, <code>getRy()</code>, <code>getRz()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link Region}</strong> - Represents a discrete 3D region of blocks. A Region describes a set of block coordinates within a world. Implementations may represent simple shapes (cuboids...
 *   </li>
 *   <li><strong>{@link SphereRegion}</strong> - A spherical region defined by a center point and radius.  All block positions within distance radius (inclusive) from the center are contained in this region...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getCenter()</code>, <code>getRadius()</code>, <code>getMinimumPoint()</code>, <code>getMaximumPoint()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.region;