/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.camera</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CameraController}</strong> - 카메라 제어 - 줌, 회전, 이동 기능
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleZoom()</code>, <code>handleRotation()</code>, <code>handleMovement()</code>, <code>handlePan()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CameraOffsetHelper}</strong> - GUI와 GameRenderer 간의 FOV 통신을 위한 헬퍼 클래스
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setFovMultiplier()</code>, <code>getFovMultiplier()</code>, <code>reset()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MannequinAngleCalculator}</strong> - 마네킹 각도 계산 유틸리티 책임: 마네킹의 yaw/pitch 각도 계산
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>calculateYaw()</code>, <code>calculatePitch()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;