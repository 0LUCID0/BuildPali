/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CreativeCategoryManager}</strong> - 크리에이티브 카테고리 관리 클래스 책임: - 카테고리 정의 및 필터링 - 활성화된 카테고리 관리 - 카테고리별 아이템 필터링
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getLabel()</code>, <code>getCategories()</code>, <code>toggleCategory()</code>, <code>getFilteredItems()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CreativeInventoryHandler}</strong> - 크리에이티브 인벤토리 인터랙션 처리 클래스 책임: - 카테고리 체크박스 클릭 처리 - 아이템 그리드 클릭 처리 (마우스 좌/우/휠 클릭을 Minecraft 인벤토리에 매핑) - 검색 박스 및 내장 보조 기능 단축 버튼 클릭 처리 - 마우스 휠 스크롤 처리 (행 단위 스크롤) - 향...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleItemClick()</code>, <code>handleSearchBoxClick()</code>, <code>handleSearchInput()</code>, <code>handleBackspace()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CreativeInventoryRenderer}</strong> - 크리에이티브 인벤토리 렌더링 전담 클래스 책임: - 크리에이티브 아이템 그리드 렌더링 - 카테고리 체크박스 렌더링 - 검색 바 및 내장 보조 기능 버튼 렌더링 - 향상된 기능 버튼 및 오버레이 렌더링 위임 - 하단 상태 로그/요약 정보 표시
 *   </li>
 *   <li><strong>{@link CreativeSearchManager}</strong> - 크리에이티브 검색 관리 클래스 책임: - 검색 쿼리 관리 - 검색 결과 캐싱 - 아이템 검색 로직
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>startSearching()</code>, <code>stopSearching()</code>, <code>isSearching()</code>, <code>getSearchQuery()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EnhancedFeaturePanelManager}</strong> - 향상된 기능 패널 관리 클래스 책임: - 10가지 향상된 기능 패널 상태 관리 (열림/닫힘 및 내부 데이터) - 패널 토글 - 패널 인터랙션 처리 (슬라이더 조절, 버튼 클릭 등)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>togglePanel()</code>, <code>isPanelOpen()</code>, <code>getGradientStartBlock()</code>, <code>setGradientStartBlock()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EnhancedFeaturePanelRenderer}</strong> - 향상된 기능 오버레이 패널 렌더러 코디네이터 책임: - 10가지 향상된 크리에이티브 기능 패널의 가시성 상태에 따른 렌더링 조정
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>render()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FeatureWidgetRenderer}</strong> - Common UI widget rendering utilities for creative overlay panels.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>renderToggle()</code>, <code>renderSlider()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FilterPanelsRenderer}</strong> - Renders filter and inspection panels: Property Filter, Color Filter, BlockState Inspector.
 *   </li>
 *   <li><strong>{@link InteractivePanelsRenderer}</strong> - Renders interactive creative panels: 3D Viewport, History Time-machine, Radial Menu.
 *   </li>
 *   <li><strong>{@link PalettePanelsRenderer}</strong> - Renders palette and collection management panels: Custom Collections, Gradient Builder, Share Codec, Palette Presets.
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;