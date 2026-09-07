/**
 * Package <code>dev.buildpali.terrain.platform.fabric.v1_21_1</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.terrain.platform.fabric.v1_21_1.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildPaliTerrainFabricMod}</strong> - BuildPali Terrain 모드 - Fabric 1.21.1 구현.  지형 편집 브러시와 노이즈 생성기를 제공한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>onInitialize()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TerrainCommands}</strong> - Terrain 관련 명령어 구현.  명령어 목록     /bp terrain brush [type] [radius] [intensity] - 지형 브러시 설정   /bp terrain generate [type] [radius] - 노이즈 기반 지형 생성
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>registerTerrainCommands()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.terrain.platform.fabric.v1_21_1;