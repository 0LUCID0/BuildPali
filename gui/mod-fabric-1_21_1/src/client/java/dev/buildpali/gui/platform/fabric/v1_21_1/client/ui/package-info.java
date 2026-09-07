/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.ui</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AdaptiveContainer}</strong> - 제약조건 기반 적응형 레이아웃 팩토리 (AdaptiveContainer) OwO-UI의 Sizing.fill()과 Sizing.content() 충돌로 인한 0px 찌그러짐을 영구 방지하고, 마인크래프트 창 크기(Window Size) 및 GUI 스케일 변경 시 항상 최적의 비율로...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>autoCard()</code>, <code>fluidCard()</code>, <code>resolveWidth()</code>, <code>resolveHeight()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AsyncUIDispatcher}</strong> - ⚡ 비동기 스레드 안전 UI 디스패처 (AsyncUIDispatcher) AI 파이프라인, 스키매틱 백그라운드 IO, 비동기 스레드에서 발생하는 UI 변경 요청을 마인크래프트 Render Thread로 안전하게 배칭 전송하여 ConcurrentModificationException...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>runOnRenderThread()</code>, <code>drainQueue()</code>, <code>postToast()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BPUI}</strong> - BuildPali Type-Safe UI Facade (BPUI) OwO-UI의 Fabric Loom 제네릭 난독화 결함을 단일 창구에서 래핑하여, 화면 코드에서 (Component)나 w() 등의 번거로운 캐스팅 없이 깔끔하게 컴포넌트를 조립할 수 있게 한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>button()</code>, <code>textBox()</code>, <code>label()</code>, <code>discreteSlider()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FloatingTooltipManager}</strong> - 플로팅 레이블(툴팁) 통합 관리자 아이콘 버튼 호버 시 화면 최상단 레이어에 부드러운 다크 툴팁 패널을 렌더링한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setTooltip()</code>, <code>clear()</code>, <code>render()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GuiColors}</strong> - GUI 색상 상수 (WCAG AA 대비율 기준 충족) 하드코딩된 색상 값을 의미있는 이름으로 관리
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>argb()</code>, <code>rgb()</code>, <code>withAlpha()</code>, <code>lighten()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PanelPositionHelper}</strong> - 패널 렌더링 및 이벤트 위치 동기화 유틸리티 모든 패널이 이동해도 렌더링과 클릭 이벤트가 정확하게 일치하도록 보장
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>toAbsoluteX()</code>, <code>toAbsoluteY()</code>, <code>toRelativeX()</code>, <code>toRelativeY()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UIAnimationManager}</strong> - UI 애니메이션 관리 모듈 Axiom 스타일의 부드러운 애니메이션 구현
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>startFadeIn()</code>, <code>startFadeOut()</code>, <code>startSlideInLeft()</code>, <code>startSlideInRight()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UIButtonStyler}</strong> - Applies a unified themed style to all owo buttons in a component tree.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UIFeedbackRenderer}</strong> - UI 피드백 렌더링 모듈 (로딩, 진행, 알림) Axiom 스타일의 세련된 피드백 시스템
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>renderSpinner()</code>, <code>showToast()</code>, <code>shouldShowToast()</code>, <code>getCurrentToastMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UIIconLibrary}</strong> - UI 아이콘 라이브러리 - 일관된 아이콘 심볼 관리 Minecraft 호환 문자 아이콘 활용
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getSymbol()</code>, <code>registerCustomIcon()</code>, <code>getCustomIcon()</code>, <code>debugPrintIcons()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UIImageButtonFactory}</strong> - Shared themed image-button factory for owo screens.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>create()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UIResponsiveManager}</strong> - UI 반응형 디자인 및 접근성 관리 모듈 Axiom 스타일의 반응형 레이아웃 및 접근성 구현
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>updateScreenSize()</code>, <code>getScreenSize()</code>, <code>isSmallScreen()</code>, <code>isMediumScreen()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UiScale}</strong> - Axiom 스타일 UI 스케일 팩터 (UiScale)  Axiom의 getUiScale() = globalScale × contentScale 공식을 owo 환경에 이식한 것.      contentScale  (OS DPI): Axiom은 ImGui가 raw 프레임버퍼에 그리므로...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>user()</code>, <code>setUser()</code>, <code>effective()</code>, <code>scale()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UIThemeManager}</strong> - UI 테마 및 색상 관리 모듈 Axiom 스타일의 일관된 디자인 시스템 구현
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getColor()</code>, <code>setTheme()</code>, <code>getTheme()</code>, <code>toggleTheme()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ViewportRenderer}</strong> - 브라우저 탭 스타일 Viewport 렌더링 헬퍼 모든 패널에서 일관된 스크롤바와 Viewport를 제공
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>x</code>, <code>y</code>, <code>width</code>, <code>height</code></li>
 *       <li><strong>Key Methods:</strong> <code>endViewport()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VirtualScrollContainer}</strong> - 가상 스크롤 뷰 컨테이너 (VirtualScrollContainer) 대규모 데이터(5,000개 이상의 블록, 스키매틱 목록, NBT 트리)를 렌더링할 때 화면에 실제로 보이는 슬롯(예: 15~20개)만 인스턴스화하고 스크롤 시 데이터를 재활용하는 객체 풀링(Object Pooli...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setData()</code>, <code>scroll()</code>, <code>setScrollOffset()</code>, <code>getContainer()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WidgetTooltipManager}</strong> - 위젯 툴팁 관리자 - 마우스 오버 시 도움말 표시 Axiom 스타일의 일관된 툴팁 구현
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>text</code>, <code>type</code>, <code>width</code></li>
 *       <li><strong>Key Methods:</strong> <code>getLabel()</code>, <code>getBorderColor()</code>, <code>registerTooltip()</code>, <code>unregisterTooltip()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;