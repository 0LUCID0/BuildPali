/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link SelectionGizmoRenderer}</strong> - 3D Selection Gizmo Renderer.  Draws visual transform handles at the corners and faces of the current selection box, similar to Axiom's gizmo system:     §c R...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionGizmoStyleManager}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>label()</code>, <code>persist()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionGrabHandler}</strong> - 선택 박스 Grab 시스템. - 기본 G: Face 핸들(확장/축소) - Shift+G: Object 축 이동(선택 집합 이동)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>normal()</code>, <code>expandDir()</code>, <code>tick()</code>, <code>startGrab()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionObject3D}</strong> - 선택 블록 집합을 하나의 편집 객체처럼 다루기 위한 뷰 모델. 실제 월드 반영 전까지는 offset만 누적해 프리뷰 좌표를 계산한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>from()</code>, <code>shift()</code>, <code>previewPos1()</code>, <code>previewPos2()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionOverlapPolicyManager}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>label()</code>, <code>persist()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VoxelGizmoRenderer}</strong> - Voxel-style Selection Gizmo Renderer. Draws blocky (Minecraft-friendly) cube handles on each face and corner.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;