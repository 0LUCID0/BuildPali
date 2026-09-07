/**
 * Package <code>dev.buildpali.terrain.logic</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.terrain.logic.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildPaliTerrainExtension}</strong> - BuildPali Terrain 확장 모듈.  지형 생성/편집 기능을 Core에 등록한다.   주요 기능     Smooth 브러시 - 지형 스무딩   Erode 브러시 - 침식 효과   Raise 브러시 - 지형 높이기   Lower 브러시 - 지형 낮추기
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getModuleId()</code>, <code>getDisplayName()</code>, <code>getVersion()</code>, <code>onEnable()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.terrain.logic;