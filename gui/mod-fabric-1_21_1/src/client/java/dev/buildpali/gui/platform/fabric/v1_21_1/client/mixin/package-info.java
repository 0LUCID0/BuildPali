/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link GameRendererFovMixin}</strong> - FOV를 조정하여 줌 효과를 구현하는 Mixin
 *   </li>
 *   <li><strong>{@link InGameHudMixin}</strong>
 *   </li>
 *   <li><strong>{@link MouseGizmoMixin}</strong> - Intercepts mouse cursor position updates to drive the selection-gizmo drag.  When SelectionGrabHandler#isGrabbing() returns true, each cursor-position callba...
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;