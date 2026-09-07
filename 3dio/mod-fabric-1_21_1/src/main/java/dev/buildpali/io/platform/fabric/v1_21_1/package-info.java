/**
 * Package <code>dev.buildpali.io.platform.fabric.v1_21_1</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.io.platform.fabric.v1_21_1.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildPali3dioFabricMod}</strong> - BuildPali 3D I/O 모드 - Fabric 1.21.1 구현.  Schematic 파일 저장/로드 기능을 제공한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>onInitialize()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicCommands}</strong> - Schematic 관련 명령어 구현.  명령어 목록     /bp schem save [name] - 클립보드를 schematic 파일로 저장   /bp schem load [name] - schematic 파일을 클립보드로 로드   /bp schem list - 사용 가능한 sc...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>setOrigin()</code>, <code>set()</code>, <code>getOrigin()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.io.platform.fabric.v1_21_1;