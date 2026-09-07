/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.selection</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.selection.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link SelectionVoxelAnalyzer}</strong> - 선택 영역 복셀 분석기 (SelectionVoxelAnalyzer) 1. 공기 자동 트림 (Auto-Crop Air): 실제 블록 경계로 선택 박스 축소 2. 재료 소모량 집계 (Material Bill): 블록 종류별 개수 통계
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>autoCropAir()</code>, <code>getMaterialCounts()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.selection;