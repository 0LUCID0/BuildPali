/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.panel</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ComponentEditor}</strong> - 컴포넌트 편집기 - 아이템의 컴포넌트 데이터를 편집합니다
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>value</code>, <code>type</code>, <code>options</code></li>
 *       <li><strong>Key Methods:</strong> <code>isMouseOver()</code>, <code>loadFromItem()</code>, <code>handleClick()</code>, <code>handleKeyPress()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DockablePanel}</strong> - 도킹 가능한 패널 - 탭에 부착되는 콘텐츠 컨테이너 퍼사드 패턴 및 SRP 준수를 위한 리팩토링 완료: - 패널의 위치, 크기, 도킹 상태 관리 및 레이아웃 배치 로직 담당 - 실제 콘텐츠 렌더링은 DockablePanelContentRenderer 로 위임 - 스크롤 오프셋 및 ...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>displayName</code>, <code>panelType</code>, <code>width</code>, <code>height</code></li>
 *       <li><strong>Key Methods:</strong> <code>getScrollManager()</code>, <code>getContentRenderer()</code>, <code>getInputHandler()</code>, <code>getPropertiesItemStack()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FunctionalBlocksPanel}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>show()</code>, <code>hide()</code>, <code>isVisible()</code>, <code>render()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ItemPropertiesPanel}</strong> - 아이템 속성 패널 (ItemPropertiesPanel) 책임: SRP 원칙에 따라 순수 뷰포트 레이아웃 및 렌더링을 전담하며, 유효성 검증(Validator), 스크롤(ScrollHandler), 입력 편집(InputEditor), 데이터 동기화(DataSync)를 각각의 전문 ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>show()</code>, <code>showWithSize()</code>, <code>hide()</code>, <code>updatePosition()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PanelConfig}</strong> - 패널 및 탭 설정 영속성 관리
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>x</code>, <code>y</code>, <code>width</code>, <code>height</code></li>
 *       <li><strong>Key Methods:</strong> <code>load()</code>, <code>save()</code>, <code>loadSettings()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PanelInputHandler}</strong> - 패널 마우스 및 키보드 입력 핸들러 책임: - 월드 에디터 및 속성 편집기 패널 마우스 클릭 처리 - 월드 에디터 패널의 텍스트 박스 입력/수정 키 처리 (Ctrl+A, C, V, X 및 방향키/백스페이스) - 인벤토리/마네킹 슬롯 클릭 좌표 해석 및 슬롯 인덱스 반환
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handlePropertiesClick()</code>, <code>handleWorldEditorClick()</code>, <code>handleWorldEditorKeyPress()</code>, <code>handleWorldEditorCharTyped()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PanelScrollManager}</strong> - 패널 스크롤 관리 클래스 책임: - 패널별 가로/세로 스크롤 오프셋 변수 보유 및 관리 - 마우스 휠 스크롤 감지 및 변위 적용 - 스크롤바 영역 클릭 및 드래그 제어
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>inventoryScrollX</code>, <code>inventoryScrollY</code>, <code>creativeScrollX</code>, <code>creativeScrollY</code></li>
 *       <li><strong>Key Methods:</strong> <code>handleScroll()</code>, <code>handleScrollbarClick()</code>, <code>handleScrollbarDrag()</code>, <code>handleScrollbarRelease()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WorldEditorPanelState}</strong> - 월드 에디터 패널 상태 보관 클래스 SHAPE / SELECTION / CLIPBOARD / HISTORY / TERRAIN / IO / AI / SETTINGS 각 DockablePanel 인스턴스가 소유하고, 사용자 인터랙션 상태를 지속시킨다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>shapeTypeIndex</code>, <code>shapeMaterialIndex</code>, <code>shapeRadius</code>, <code>shapeHeight</code></li>
 *       <li><strong>Key Methods:</strong> <code>buildPatternExpr()</code>, <code>filteredBiomeIndices()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;