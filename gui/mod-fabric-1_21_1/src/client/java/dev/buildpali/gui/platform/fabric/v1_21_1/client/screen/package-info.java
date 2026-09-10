/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.screen</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildPaliActivitySidebar}</strong> - 사이드바 UI 관리자 (Activity Sidebar & Dock Manager) 좌/우 30px 액티비티 바 및 접이식 독을 관리한다.  중요: 독 크기는 collapse 상태에 따라 동적으로 결정된다. - 펼쳐짐: ACTIVITY_W + DOCK_W - 접힘: COLLAPSED...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>createLeftActivityBar()</code>, <code>createRightActivityBar()</code>, <code>createLeftDockContainer()</code>, <code>createRightDockContainer()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliCommandDropdownManager}</strong> - 상단바 실시간 자동완성 드롭다운 관리자.  접두사 모드 (VSCode Ctrl+Shift+P 스타일)     >  — 명령 실행 (기본 모드)   @  — 패널/도구 즉시 이동   :  — 좌표 텔레포트  (예: :100 64 200)   #  — 스키매틱 검색  (예: #my_c...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>of()</code>, <code>withShortcut()</code>, <code>fuzzyScore()</code>, <code>updateDropdown()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliCommandPaletteModal}</strong> - BuildPali 유니버셜 커맨드 팔레트 모달 (BuildPaliCommandPaletteModal) VS Code / Spotlight 스타일로 상단 검색창 및 Ctrl+P 단축키와 연동되어 패널 점프, 도구 활성화, 마인크래프트 명령어 즉시 실행을 완벽하게 처리한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildModal()</code>, <code>runQuery()</code>, <code>closeModal()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliDockManager}</strong> - 독 탭 관리자 (Dock Tab & Panel Manager) - AXIOM 순수 뷰 아키텍처 Screen 상속 객체를 생성하지 않고, PanelViews를 통해 순수 UI 컴포넌트를 직접 마운트한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>rebuildAllDockTabs()</code>, <code>switchLeftToolContext()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliHeaderBar}</strong> - 상단바 UI 관리자 (Header Bar Manager) SRP 원칙에 따라 사이드바 토글, 중앙 Command Center(클릭 시 커맨드 팔레트 모달, Ctrl+P), 설정 버튼을 통합 관리한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>createHeaderBar()</code>, <code>rebuild()</code>, <code>openCommandPalette()</code>, <code>executeCommand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliModalCoordinator}</strong> - 모달 오버레이 생명주기 관리자 (BuildPaliModalCoordinator) SRP 원칙에 따라 환경설정 모달 및 커맨드 팔레트 모달의 생성, 마운트, 닫기 및 ESC 키 닫기 라이프사이클을 전담한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>openSettingsModal()</code>, <code>closeSettingsModal()</code>, <code>openCommandPaletteModal()</code>, <code>closeCommandPaletteModal()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliOwoMainScreen}</strong> - BuildPali 메인 화면 — BaseOwoScreen 기반. 단일 책임 원칙(SRP)에 따라 Framebuffer 렌더링, 스플리터 드래그, 독 네비게이션, 입력 분기, 라이프사이클을 독립 전용 서브모듈로 위임합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>openWithSettingsModal()</code>, <code>rebuildAllDockTabs()</code>, <code>render()</code>, <code>renderBackground()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliSettingsModal}</strong> - ⚙ BuildPali 2열 IDE 표준 모달 설정창 (Settings Modal Coordinator) SRP 원칙에 따라 카테고리 패널 개별 파일(KeybindingsSettingsPanel 등)로 렌더링을 위임한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildModal()</code>, <code>openSubModal()</code>, <code>rebuildDetail()</code>, <code>closeModal()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliStatusBar}</strong> - 하단 전용 상태 표시줄 관리자 (Bottom Status Bar Manager) 3D 뷰포트 캔버스 위를 더럽히지 않고, 모든 정보(선택영역, P1/P2 좌표, 렌즈/스케일, FPS)를 오직 하단바 영역으로만 통합하여 깔끔하게 렌더링한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>createStatusBar()</code>, <code>tick()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliSubModal}</strong> - Layer 2: 설정 모달 상단에 뜨는 서브 모달 팝업 레이어 (Nested Sub-Modal Overlay) (컬러 스펙트럼 피커, 단축키 입력 리스너, 기본값 리셋 확인창 전담)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>createSubModal()</code>, <code>closeSubModal()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliSubScreenRouter}</strong> - AXIOM 스타일 단일 통합 에디터 패널 라우터 (BuildPaliSubScreenRouter) 독립된 18개의 스크린을 띄우지 않고, 단일 메인 에디터 화면(BuildPaliOwoMainScreen) 내의 좌/우측 독(Dock) 또는 인스크린 모달로 즉시 인플레이스 활성화/전환한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>routeToPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandPresetStore}</strong> - Stores user command presets for AXIOM OWO screen.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>load()</code>, <code>save()</code>, <code>defaults()</code>, <code>copy()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DockNavigationCoordinator}</strong> - 도크 탭 패널 활성화, 툴 메뉴 선택, 탭 상태 동기화 및 툴바 컨텍스트 텍스트 생성 전담 코디네이터.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getLeftToolMenu()</code>, <code>setLeftToolMenu()</code>, <code>getActiveDockContext()</code>, <code>setActiveDockContext()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DockSplitterHandler}</strong> - 도크 스플리터 드래그 리사이징 및 화면 폭 맞춤 크기 계산 전담 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getDraggingSplitter()</code>, <code>isDragging()</code>, <code>handleMouseClick()</code>, <code>handleMouseDrag()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditorRadialScreen}</strong> - 에디터 도구 방사형 퀵메뉴 화면.  R키를 누르면 화면 중앙에 원형 메뉴가 나타난다. 마우스를 원하는 도구 방향으로 이동 후 클릭하면 해당 owo 패널이 열린다.   배치 (8방향)    [히스트] [마스크]  [도형] [편집]    ●    [선택] [패턴]  [브러시] [지형/AI]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>render()</code>, <code>mouseClicked()</code>, <code>close()</code>, <code>shouldPause()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FuzzyMatcher}</strong> - 퍼지 매칭(Fuzzy Match) 유틸리티.  VSCode 스타일 비연속 문자 매칭 + 스코어 기반 정렬을 제공한다.   스코어 산정 기준     접두어 완전 일치  → +100   단어 이니셜 일치  → +50   포함(contains)   → +30   비연속 퍼지       ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>score()</code>, <code>scoreAny()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GuiIconResources}</strong> - Shared icon resources and renderers for shell-level GUI controls.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>icon()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MainScreenInputCoordinator}</strong> - 메인 화면 입력 이벤트 코디네이터. 단일 책임 원칙(SRP)에 따라 BaseOwoScreen의 입력 이벤트(마우스, 키보드)를 전용 서브시스템(모달, 스플리터, 드롭다운, 인풋 디스패처)으로 분기 및 라우팅합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleMouseClicked()</code>, <code>handleMouseDragged()</code>, <code>handleMouseReleased()</code>, <code>handleMouseScrolled()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MainScreenLifecycleCoordinator}</strong> - 메인 화면 라이프사이클 및 정리(Teardown) 코디네이터. 단일 책임 원칙(SRP)에 따라 화면 종료 시 상태 저장, 시점 복원, 메모리 리소스 해제를 전담합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>restorePerspective()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PaletteHistoryStore}</strong> - 커맨드 팔레트 MRU(Most Recently Used) 히스토리 저장소.  로컬 디스크(config/buildpali/palette_history.json)에 최대 8개의 최근 실행 명령을 영속화한다. 동일 명령이 재실행되면 기존 항목을 제거하고 최상단에 재삽입한다 (LRU 방식).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>push()</code>, <code>togglePin()</code>, <code>isPinned()</code>, <code>getPinned()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ScreenDimRenderer}</strong> - 모달 표시 시 에디터 배경을 오프스크린 FBO에 렌더링하고, 텍스트 배칭 번짐을 차단하기 위해 화면 전체에 밝기 배수 tint를 합성하는 전담 렌더러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>dispose()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WelcomeOverlayBuilder}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setup()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;