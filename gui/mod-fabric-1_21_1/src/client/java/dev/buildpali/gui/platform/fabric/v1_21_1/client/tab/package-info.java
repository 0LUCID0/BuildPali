/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.tab</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link TabManager}</strong> - 탭 매니저 - 브라우저 스타일 탭 UI 컨테이너 역할: - 탭 UI 렌더링 및 레이아웃 - 탭 추가/제거/전환 - 탭 드래그 & 도킹 - 탭 리사이징 - 포커싱 상태 관리 제외된 역할 (DockablePanel 또는 별도 핸들러로 분리): - 패널 내부 콘텐츠 렌더링 - 비즈니스 ...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>panel</code>, <code>canClose</code>, <code>disabled</code></li>
 *       <li><strong>Key Methods:</strong> <code>disabled()</code>, <code>setFocused()</code>, <code>isFocused()</code>, <code>addTab()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TabPanelManager}</strong> - 탭/패널 통합 관리 모듈 메뉴, 컨트롤 클릭, 버튼 등 모든 경로에서 동일한 탭/패널을 생성/관리
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>hasInventoryTab()</code>, <code>hasCreativeTab()</code>, <code>hasPropertiesTab()</code>, <code>validateTabPanelPlacement()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.tab;