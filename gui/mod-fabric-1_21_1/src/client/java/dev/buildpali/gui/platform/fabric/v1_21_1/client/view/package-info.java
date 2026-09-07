/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.view</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.view.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BPPanelView}</strong> - AXIOM 스타일 순수 UI 패널 뷰 (BPPanelView) Screen을 상속하지 않는 순수 경량 함수형 UI 컴포넌트 빌더 인터페이스.
 *   </li>
 *   <li><strong>{@link BPViewBuilder}</strong> - AXIOM 스타일 순수 UI 컴포넌트 빌더 유틸리티 (BPViewBuilder)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>sectionHeader()</code>, <code>separator()</code>, <code>infoLabel()</code>, <code>fullWidthBtn()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PanelViews}</strong> - AXIOM 스타일 통합 순수 패널 뷰 레지스트리 (PanelViews)  왼쪽 도구 도크는 AXIOM과 동일한 모델로 동작한다:  도구(Tools) 는 도구의 종류만 고르고,  도구 옵션(Options) 은 선택된 그 도구의 세부 파라미터만 결정한다. 모든 명령어를 버튼으로 나열하...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPanelView()</code>, <code>buildLeftToolView()</code>, <code>buildAiView()</code>, <code>buildOperationsView()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;