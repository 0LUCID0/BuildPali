/**
 * Package <code>dev.buildpali.core.logic.shape</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.shape.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AbstractShape}</strong> - Base helper for shapes that accumulate positions into a list and expose a stream. Subclasses call #positions() to add points and override #generatePositions(...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getMinX()</code>, <code>getMinY()</code>, <code>getMinZ()</code>, <code>getMaxX()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CircleShape}</strong> - Circle shape generator with axis support. Can generate circles in XY, XZ (horizontal), or YZ planes.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>generateSurface()</code>, <code>estimateBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ConeShape}</strong> - Cone shape generator. Generates cones along X, Y, or Z axis.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>generateSurface()</code>, <code>estimateBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CuboidShape}</strong> - Cube/Cuboid shape generator.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>generateSurface()</code>, <code>estimateBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CurveGenerator}</strong> - Generates block positions along a smooth cubic Catmull-Rom spline through a series of waypoints.  A Catmull-Rom spline passes  through  every control point (...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>addWaypoint()</code>, <code>getWaypoints()</code>, <code>clearWaypoints()</code>, <code>waypointCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CylinderShape}</strong> - Cylinder shape generator. Generates cylinders along X, Y, or Z axis.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>generateSurface()</code>, <code>estimateBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DomeShape}</strong> - Dome (half sphere) shape generator. Generates half of a sphere in any direction. Directions: up (default), down, north, south, east, west
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>getRadius()</code>, <code>isHollow()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EllipsoidShape}</strong> - Ellipsoid shape generator. Generates ellipsoids with different radii for X, Y, and Z axes.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>getRadiusX()</code>, <code>getRadiusY()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MeshDeformEngine}</strong> - Mesh-deformation engine for smooth terrain sculpting.  Unlike hard-edged sphere brushes, mesh deformation applies a continuous  falloff function  so blocks n...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>weight()</code>, <code>pos()</code>, <code>blockId()</code>, <code>isRemoval()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PyramidShape}</strong> - Pyramid shape generator. Generates pyramids with square base.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>generateSurface()</code>, <code>estimateBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeRegistryImpl}</strong> - Implementation of ShapeRegistry with built-in shape generators.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>getGenerator()</code>, <code>hasGenerator()</code>, <code>getShapeTypes()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SphereShape}</strong> - Sphere shape generator. Generates filled or hollow spheres.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>generateSurface()</code>, <code>estimateBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TorusShape}</strong> - Torus (donut) shape generator.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getShapeType()</code>, <code>generatePositions()</code>, <code>generateSurface()</code>, <code>estimateBlockCount()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.shape;