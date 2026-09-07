/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.input</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.input.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ActiveToolExecutionHandler}</strong> - AXIOM 스타일 활성 도구 실행 핸들러 (ActiveToolExecutionHandler) 책임: 패널 외부 중앙 뷰포트 좌클릭 시 활성 도구(Replace, Pattern, Brush, Shape 등) 실행 및 커맨드 발송
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleActiveToolClick()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BlockEyedropper}</strong> - 블록 스포이드 — 게임 세계에서 블록을 선택해 패턴/마스크에 추가.  E키(또는 설정 키)를 누르면 플레이어가 바라보는 블록의 ID를 패턴 팔레트 슬롯에 추가하거나 클립보드에 복사한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>eyedrop()</code>, <code>eyedropAndFill()</code>, <code>eyedropAndSend()</code>, <code>toggleMode()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliGuiInput}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>tick()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClickInteractionHandler}</strong> - Handles click-based interactions for eyedropper and click-replace modes.    Eyedropper active + left click  → sample block → set as material   Click-replace ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CountSelectionHandler}</strong> - 아이템 개수 선택 모드 핸들러 (CountSelectionHandler) 책임: 마우스 휠 스크롤을 통한 아이템 개수 조절 및 분할 스택 적용 전담
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>adjustSelectedCount()</code>, <code>applySelectedCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CreativePanelClickHandler}</strong> - 크리에이티브 패널 클릭 핸들러 책임: 크리에이티브 패널 아이템 클릭 처리
 *   </li>
 *   <li><strong>{@link DockingInputHandler}</strong> - 도킹 시스템 입력 처리 책임: - 플로팅 패널 드래그 처리 - 플로팅 패널 리사이징 처리 - 플로팅 패널 닫기 처리 - Z-order 관리 (클릭한 패널을 맨 앞으로)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleMouseClick()</code>, <code>handleMouseMove()</code>, <code>handleMouseRelease()</code>, <code>handleScroll()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GuiInputDispatcher}</strong> - GUI 입력 디스패처 (GuiInputDispatcher) 책임: SRP(단일 책임 원칙)에 따라 입력 이벤트를 MouseInputRouter 및 KeyboardInputRouter로 라우팅하는 최상위 디스패처.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleMouseClick()</code>, <code>handleKeyPress()</code>, <code>handleCharType()</code>, <code>getCameraController()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InventoryClickHandler}</strong> - 인벤토리 클릭 디스패처 - 통합 인벤토리 시스템 상호작용 단일 책임 원칙(SRP)에 따라 세부 알고리즘을 독립 서브모듈로 위임하고, 마우스 슬롯 클릭 이벤트 분배 및 포커스 상태 관리를 전담합니다. 슬롯 매핑: - 0-8: 핫바 - 9-35: 인벤토리 - 36: 발 (마네킹) - ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getFocusedSlot()</code>, <code>setFocusedSlot()</code>, <code>clearFocus()</code>, <code>cutItem()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InventoryContextMenuActionHandler}</strong> - 인벤토리 컨텍스트 메뉴 액션 핸들러 (InventoryContextMenuActionHandler) 책임: 컨텍스트 메뉴 선택 시 잘라내기/복사/붙여넣기/복제/드롭/삭제 및 속성 탭 열기 실행 전담
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleContextMenuClick()</code>, <code>openPropertiesTab()</code>, <code>handleMenuItemClick()</code>, <code>findPropertiesPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InventoryDragSplitHandler}</strong> - 인벤토리 드래그 분배 핸들러 (InventoryDragSplitHandler) 책임: 마우스 좌클릭(균등 분배) / 우클릭(1개씩 분배) 드래그 시 슬롯 간 실시간 분배 계산 및 취소 복원 전담
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>applyDragSplitRealtime()</code>, <code>applyDragSplit()</code>, <code>cancelDragSplit()</code>, <code>resetDragState()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InventoryKeyboardHandler}</strong> - 인벤토리 및 핫바 키보드/단축키 핸들러 (InventoryKeyboardHandler) 책임: 핫바 슬롯 선택, 슬롯 스왑, Ctrl+X/C/V 클립보드 스택, Q키 아이템 드롭 조작 전담
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleInventoryKeyPress()</code>, <code>swapInventoryWithHotbar()</code>, <code>handleHotbarSlotClick()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InventoryPanelClickHandler}</strong> - 인벤토리 패널 클릭 핸들러 책임: 인벤토리 슬롯 및 휠 클릭 처리
 *   </li>
 *   <li><strong>{@link KeyboardInputRouter}</strong> - Handles keyboard and character typing input routing.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleKeyPress()</code>, <code>handleCharType()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MouseClickHandler}</strong> - 마우스 클릭 이벤트 처리 전담 모듈
 *   </li>
 *   <li><strong>{@link MouseCursorManager}</strong> - 마우스 커서 관리 책임: 마우스 커서 잠금/해제
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>lockMouse()</code>, <code>unlockMouse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MouseInputRouter}</strong> - Handles mouse click, drag, scroll, and release routing.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleMouseClick()</code>, <code>handleMouseDrag()</code>, <code>handleMouseScroll()</code>, <code>handleMouseRelease()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PanelClickHandler}</strong> - 패널 클릭 핸들러 책임: 각종 패널 클릭 처리
 *   </li>
 *   <li><strong>{@link SculptModeHandler}</strong> - Client-side Sculpt Mode handler.  Sculpt mode lets the player paint blocks onto the world in real-time by holding the left or right mouse button while lookin...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isActive()</code>, <code>setActive()</code>, <code>toggle()</code>, <code>onClientTick()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TabDragHandler}</strong> - 탭 드래그 처리 - 탭 이동 및 도킹 로직 (좌/우 단일 독)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getDragTargetZone()</code>, <code>updateDraggedTabPosition()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ToolHotbarBinding}</strong> - Maps Alt+1 ~ Alt+9 to BuildPali tools. | Alt+ | Tool             | |------|------------------| |  1   | Wand             | |  2   | Sculpt           | |  3  ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;