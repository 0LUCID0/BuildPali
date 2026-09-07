/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link PanelUiToolkit}</strong> - 월드 에디터 패널 렌더링을 위한 UI 프리미티브 툴킷.  SRP: 이 클래스는 오직 "낮은 수준의 UI 위젯 그리기 + 히트 테스트" 책임만 갖는다. 섹션 렌더러들은 이 툴킷에만 의존하며, 특정 도메인(WorldEdit)에는 관심이 없다.   OCP: 새로운 위젯이 필요하면 기존 ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>colText()</code>, <code>colMuted()</code>, <code>colAccent()</code>, <code>colBorder()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui;