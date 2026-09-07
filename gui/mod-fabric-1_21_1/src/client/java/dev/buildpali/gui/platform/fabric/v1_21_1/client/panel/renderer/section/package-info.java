/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiSectionRenderer}</strong>
 *   </li>
 *   <li><strong>{@link ClipboardSectionRenderer}</strong>
 *   </li>
 *   <li><strong>{@link HistorySectionRenderer}</strong>
 *   </li>
 *   <li><strong>{@link IoSectionRenderer}</strong>
 *   </li>
 *   <li><strong>{@link SelectionSectionRenderer}</strong>
 *   </li>
 *   <li><strong>{@link SettingsSectionRenderer}</strong> - SETTINGS 섹션: 테마 / 옵션 / 속도 / 인터랙션 모드 / 성능.  참고: 원본 파일에는 halfW가 두 번 선언되는 컴파일 에러가 있었으며, 리팩터링 과정에서 두 번째 중복 선언을 제거해 수정했다.
 *   </li>
 *   <li><strong>{@link ShapeSectionRenderer}</strong> - SHAPE 섹션 렌더러.  SRP: 도형/재질/크기 선택 UI와 AXIOM 스타일 도구 활성화만 담당. 낮은 수준의 위젯 그리기는 dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit 에 ...
 *   </li>
 *   <li><strong>{@link TerrainSectionRenderer}</strong>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;