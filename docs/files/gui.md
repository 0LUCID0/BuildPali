# 파일 지도: gui

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## gui

- `README.md` — 빌드빨리 (BuildPali) GUI 모듈 패키지 지도

## gui/common

- `build.gradle.kts` — Builds gui/common: editor helpers with no Minecraft or loader types (layout math, colour math, search), unit tested headless.

## gui/common/src/main/java/dev/buildpali/gui/common/ai

Version-independent AI chat message model, project metadata records, and turn-state reducer for the editor copilot panel.

- `AiChatMessage.java` — AI 코파일럿 대화 메시지 모델 (AiChatMessage) 역할(User, Assistant, System), 텍스트 내용, 명령어 코드블록(Commands), 진행/오류/승인 상태를 포함합니다.
- `AiChatTurnReducer.java` — Pure turn-state reducer for AI chat cards.
- `AiProjectContext.java` — AI 프로젝트 작업 범위, 선호 스타일, 기본 자재 및 지침 컨텍스트.
- `ProjectObjectRef.java` — 프로젝트 내에 등록된 3D 월드 오브젝트 참조 모델.

## gui/common/src/main/java/dev/buildpali/gui/common/camera

Version-independent viewport mouse/wheel binding rules and control schemes.

- `ViewportBindings.java` — Which button, wheel and modifier keys do what in the viewport, for each control scheme and as the user changed it.

## gui/common/src/main/java/dev/buildpali/gui/common/layout

Platform-free layout maths: modal and panel widths and fill percents from the scaled window size, same on every screen.

- `ResizeEdge.java` — Edge and corner handles used for resizing floating editor panels.
- `ResponsiveLayoutMath.java` — 플랫폼 비종속 반응형 레이아웃 연산 유틸리티 (Responsive Layout Math).
- `ScissorEdges.java` — A GUI clip rectangle in window pixels, its edges rounded the way a filled rectangle's are drawn (a pixel is inside when its centre is).
- `UiScale.java` — Axiom 스타일 UI 스케일 팩터 (UiScale) Axiom의 getUiScale() = globalScale × contentScale 공식을 owo 환경에 이식한 것.
- `ViewportBounds.java` — The rectangle left for the 3D viewport after the toolbar and both side docks take their space, with a point hit test.

## gui/common/src/main/java/dev/buildpali/gui/common/math

Renderer-free maths for editor panels: RGB/HSV colour conversion, and checking and pretty-printing deform formulas.

- `CameraOffsetHelper.java` — Shared FOV communication helper between the editor GUI and the world renderer.
- `ColorMath.java` — 순수 수학 기반 색상 변환 유틸리티 (ColorMath) AWT나 마인크래프트 렌더러에 비의존적인 순수 Java RGB HSV 및 Hex 변환기.
- `DeformFormulaValidator.java` — 기하 수식 검증 및 구문 무결성 검사 유틸리티 (DeformFormulaValidator).
- `DeformMathConverter.java` — 수식 문자열을 LaTeX 수식 및 유니코드 프리티 매스 표기로 변환하는 순수 공통 수학 유틸리티.
- `FlightSpeedSteps.java` — The values one mouse-wheel notch moves the editor camera's flight speed between.
- `MeshLineClipper.java` — Pure Liang-Barsky 2D segment clipper for mesh previews.

## gui/common/src/main/java/dev/buildpali/gui/common/search

Fuzzy text matching and scoring used to rank search results in the editor (palette, catalogs, settings search).

- `FuzzyMatcher.java` — 퍼지 매칭(Fuzzy Match) 유틸리티.

## gui/common/src/main/java/dev/buildpali/gui/common/toast

Platform-free toast notification queue: capacity, timeouts and fade alpha for stacked notifications.

- `ToastQueue.java` — 플랫폼 비종속 토스트 알림 큐 (Toast Queue).

## gui/common/src/main/java/dev/buildpali/gui/common/tree

Version-independent virtualized tree state and row flattening for editor outliners and lists.

- `VirtualTreeState.java` — Pure state and flattening logic for the editor's virtualized tree widget (supports 5,000+ rows without lag).

## gui/common/src/main/java/dev/buildpali/gui/testing

Pure-logic plan for the in-game editor harness: which cases belong to which suite, deterministic shards, report names.

- `EditorTestPlan.java` — Pure-logic planner for splitting the in-game editor regression harness into domain suites (-PeditorTestSuite=...) and deterministic contiguous shards (-PeditorTestShard=k/N).

## gui/common/src/test/java/dev/buildpali/gui/common

- `ResponsiveLayoutMathTest.java` — Checks that responsive widths and fill percentages scale sensibly between small and large screen resolutions.
- `ToastQueueTest.java` — Checks the toast queue's capacity limit, expiry after the timeout and fade-out alpha.

## gui/common/src/test/java/dev/buildpali/gui/common/ai

- `AiChatTurnReducerTest.java` — Checks that AI chat events fold into one turn card per request (thinking, approval, progress, done, error).

## gui/common/src/test/java/dev/buildpali/gui/common/camera

- `ViewportBindingsTest.java` — Checks what each button, wheel and modifier does in the two control schemes, changed one by one, and swapped.

## gui/common/src/test/java/dev/buildpali/gui/common/layout

- `ResponsiveLayoutBoundsTest.java` — Checks that responsive widths and fill, column and weighted percentages stay inside the screen at every size.
- `ScissorEdgesTest.java` — Checks that a panel body's clip area starts right under its header at fractional scales and is unchanged at whole scales.

## gui/common/src/test/java/dev/buildpali/gui/common/math

- `ColorMathTest.java` — Checks RGB/HSV conversion both ways, round-trip stability, hex parsing and formatting, and clamping used by the colour picker.
- `DeformFormulaValidatorTest.java` — Checks that deform formulas with unbalanced parentheses or empty input are rejected before they are sent.
- `DeformMathConverterTest.java` — Checks the pretty-printed form of deform formulas: trig, absolute value, fractions, multiplication and number normalisation.
- `FlightSpeedStepsTest.java` — Checks the editor camera's flight speed steps: reachable by scrolling both ways, off-step snapping, and the label.

## gui/common/src/test/java/dev/buildpali/gui/common/search

- `FuzzyMatcherTest.java` — Checks fuzzy search scoring order (prefix, initials, contains, fuzzy) and result ranking for empty and mismatched queries.

## gui/common/src/test/java/dev/buildpali/gui/common/tree

- `VirtualTreeStateTest.java` — Unit tests for VirtualTreeState expand/collapse, filtering, and 5,000-row flattening.

## gui/common/src/test/java/dev/buildpali/gui/testing

- `EditorTestPlanTest.java` — Checks harness planning: shard parsing and partition, cuts that keep a case group together, suites and report names.

## gui/mod-fabric-1_21_1

- `README.md` — BuildPali GUI (Fabric 1.21.1)
- `build.gradle.kts` — Builds the editor GUI Fabric 1.21.1 mod (ImGui editor, viewport overlays) and its in-game harness run tasks.
- `gradle.properties` — Gradle properties of the module that override the root gradle.properties for this module only.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui

Central BuildPali client GUI entry points (dev.buildpali.gui.GuiManager).

- `GuiManager.java` — Central manager for BuildPali GUI system.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/fabric

Starts the module in the Fabric environment.

- `GuiClientInitializer.java` — Fabric client entry point for BuildPali GUI.
- `GuiEventHandler.java` — Fabric 이벤트 핸들러 — 키 바인딩 및 틱 이벤트.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/integration

Converts client editor actions into commands and server requests.

- `BrushCommandHelper.java` — Handles brush and terrain sculpt commands.
- `ClipboardCommandHelper.java` — Helper for clipboard, history snapshot, and rollback/rerun operations.
- `CommandBuilder.java` — The GUI commands that don't belong to one domain helper: AI prompt, fast mode, limit.
- `CommandContextHelper.java` — Shared context and transport utility for client-side command dispatching.
- `CoreEditorView.java` — Puts what the server sent, as the core client hands it over, into the editor's stores.
- `EditCommandHelper.java` — Whole-selection edit operations.
- `GenCommandHelper.java` — Handles procedural generation commands (trees, ores, noise, heightmaps, caves, mazes, biomes).
- `GuiEditorPackets.java` — Everything the editor asks of the server, sent as structured packets through the core client's senders rather than as /bp chat commands.
- `SelectionCommandHelper.java` — Handles selection manipulation, coordinates, and boolean selection operations.
- `ShapeCommandHelper.java` — Handles generation and dispatching of 3D geometric shape commands.
- `SystemCommandHelper.java` — Helper for System, Schematic, Object, and Navigation commands.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client

Connects client-side editing services to the game.


## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/accessor

Mixin accessors for private Minecraft client fields the editor reads: font providers, item-use cooldown, sprite pixels.

- `FontStorageAccessor.java` — The providers a font storage was built from (the editor font borrows the vanilla fallbacks of buildpali:editor).
- `MinecraftClientAccessor.java` — Fast Place: the ticks until right-click may use the held item again.
- `SpriteContentsAccessor.java` — A sprite's pixels, kept on the CPU for animation uploads: the blueprint picture samples them.
- `TextRendererAccessor.java` — The resource-loaded storage of a font id (buildpali:editor), to reuse its vanilla fallback providers.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ai

Maintains AI chat sessions and discovers available models.

- `AiModelDiscoveryClient.java` — 실시간 LLM 모델 목록 비동기 탐색기 (AiModelDiscoveryClient).
- `AiSessionManager.java` — AI 코파일럿 멀티턴 대화 세션 매니저 (AiSessionManager).

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ai/project

AI build projects: chat sessions grouped with their build context, saved under config/buildpali/ai/projects/.

- `AiProject.java` — 프로젝트 단위 작업 공간 (AiProject).
- `AiProjectManager.java` — 프로젝트 및 세션 총괄 싱글톤 매니저 (AiProjectManager).
- `AiSession.java` — 개별 AI 대화 스레드/세션 (AiSession).

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/autocomplete

Completes biome names during editor input.

- `BiomeAutocomplete.java` — Biome 자동완성 및 제안 관리.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/camera

Controls the editor camera and synchronizes its position.

- `CameraChunkSync.java` — Tells the server which chunk the editor camera is in, when it changes, so the chunks it sends (and keeps loaded) follow the camera and the viewport is drawn in full wherever it flies; and when the camera is off, so th...
- `CameraController.java` — 카메라 제어 - 줌, 회전, 이동 기능
- `EditorBackdrop.java` — Decides when the space round the loaded chunks is one plain colour, without distance fog or the sky's round edges: with the editor open or its camera on, so that far builds are seen clearly.
- `EditorCameraManager.java` — BuildPali 에디터 카메라 관리자 (Axiom 스타일 독립 Freecam / 6DOF 비행 엔진) 플레이어 엔티티 본체와 분리된 가상 카메라 뷰포트를 제공합니다.
- `OptimalShotDirector.java` — OptimalShotDirector: 생성된 건축물의 크기(Bounding Box)를 동적으로 스캔하고, 주변 지형 및 장애물과의 충돌/시야 차단을 레이캐스팅으로 분석하여 다각도(정면, 3/4 쿼터뷰, 로우앵글 웅장샷, 하이앵글 조감샷) 최적 카메라를 자동 산출합니다.
- `PrecisionZoom.java` — Precision zoom: while its key is held in the editor (C), the view narrows to #ZOOM times, toward the cursor - the editor camera turns so the spot under the cursor stays under it - and letting go goes back.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/chat

The editor's unified chat: routes typed lines, sorts incoming chat into rooms, tracks unread state, completes commands.

- `CommandAutoCompleteHelper.java` — 플레이어 권한 기반 실시간 명령어 및 수신자 자동완성 헬퍼 (CommandAutoCompleteHelper)
- `OmniChatDispatcher.java` — Single outgoing entry point for the unified chat composer: dispatches slash commands, @ai prompts, whispers, group chats, and global chat.
- `OmniChatManager.java` — Coordinates unified AI and Minecraft chat channels, whisper/group rooms, input history, and connection lifecycle.
- `OmniChatPatternParser.java` — Single source of truth for stripping Minecraft color codes and classifying incoming player and game chat messages.
- `OmniChatPrefixHelper.java` — 옴니채팅 그룹 채널 접두사 감지 및 메시지 발송 헬퍼.
- `OmniChatReceiver.java` — Routes incoming player and game chat events into bounded OmniChat rooms and updates unread counters.
- `OmniChatRoomStorage.java` — Bounded storage and unread-counter tracker for global, whisper, group, and unified Minecraft chat rooms.
- `VariableInput.java` — Reads and completes the /bp line typed in the editor's inputs with $names in it, as the game's chat does.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/config

Provides client configuration persistence and disk serialization services for editor settings and keybindings.

- `EditorBackendSyncManager.java` — Handles two-way synchronization of editor settings with AI and Core backend configuration files and schedules runtime reload packets in single-player sessions.
- `EditorConfigPersistenceManager.java` — 에디터 환경 설정 및 단축키 디스크 영속성 매니저 (JSON 기반).
- `EditorSettingsDtoMapper.java` — Handles DTO mapping, state copy, and field conversions for editor settings serialization.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/contextmenu

Displays context menus and dispatches selected actions.

- `ContextMenuClickHandler.java` — GUI 컨텍스트 메뉴 클릭 핸들러 책임: 우클릭 컨텍스트 메뉴 클릭 처리
- `ContextMenuRenderer.java` — 컨텍스트 메뉴 렌더러 Ctrl+우클릭으로 표시되는 메뉴

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/creative

Filters and organizes block choices for creative editing.

- `BlockCandidateFilter.java` — Pure block-filtering logic shared across gradient ladders, gradient tools, and palette replace suggestions.
- `BlockHistoryManager.java` — 히스토리 및 핫바 타임머신 기능 5: History & Undo - 최근 사용한 블록을 최신순으로 모아 표시 - Ctrl+Z를 통해 핫바 상태를 이전으로 되돌림
- `BlockPropertyFilter.java` — 시각적 속성 필터 패널 기능 6: Visual Property Filter - 슬라이더, 콤보박스, 토글 UI로 블록 필터링 - 빛 밝기, 폭발 저항, 재질, 불타는 여부 등
- `BlockStateInspector.java` — 인게임 BlockState/NBT 실시간 에디터 기능 10: Inspector Mode - 블록을 꺼내기 전에 방향, 속성 등을 미리 세팅 - BlockState 속성 실시간 편집
- `BlockViewport3D.java` — 3D 뷰포트 실시간 미리보기 기능 3: 3D Model Viewport - 블록의 3D 형태와 방향을 미니 캔버스에서 확인 - 마우스 드래그로 회전
- `ColorFilterSystem.java` — 색상 및 재질 동적 필터링 시스템 기능 1: Color & Material Picker - 스포이드로 색상 선택 - 유사도 순으로 블록 정렬 및 추천
- `CustomCollectionManager.java` — 사용자 커스텀 폴더 시스템 기능 8: Custom Collections - 나만의 폴더 생성 - 드래그 앤 드롭으로 블록 수집 - 프로젝트별 블록 관리
- `EnhancedCreativeTabManager.java` — 개선된 크리에이티브 탭 통합 관리자 10가지 핵심 기능을 통합 관리: 1.
- `FabricClientTexturePaletteQuery.java` — Fabric client implementation of TexturePaletteQuery connecting the agent directly to the GUI module's live resource pack texture and gradient search system (SimilarBlocks, GradientBuilder).
- `GradientBuilder.java` — 블록 그라데이션 자동 생성 기능 4: Gradient Builder - 시작 블록과 끝 블록 지정 - 두 블록 사이를 자연스럽게 이어주는 중간 블록 자동 계산 (텍스처 특징의 사다리)
- `PalettePresetManager.java` — 건축 팔레트 프리셋 저장소 기능 2: Palette Presets - 자주 사용하는 블록 조합(10~15개) 저장 - 커스텀 슬롯에서 한 번에 불러오기
- `RadialVariationMenu.java` — 방사형 베리에이션 퀵 메뉴 기능 7: Radial Menu - 블록 우클릭으로 원형 메뉴 표시 - 해당 블록의 파생형(계단, 반블록, 담장 등) 즉시 선택
- `SimilarBlocks.java` — Blocks like a given one, from the building blocks the candidate flags leave in, by their top faces (TextureSimilarity): alike in look (colour and surface), or the same surface in other colours.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/deform

Client helpers for the deform tool: the player's saved deform formula presets and 2D clipping for mesh previews.

- `DeformPresetStore.java` — 사용자 맞춤형 기하 변형 수식 프리셋 저장소 (config/buildpali/presets/user_deform.json).

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/dock

Dock layout and panel icon metadata for the BuildPali editor UI.

- `DockLayoutStore.java` — 도크 탭 레이아웃 영속성 전담 저장소 (Dock Layout Store).
- `DockZoneManager.java` — 도크 영역(PanelZone) 판정, 패널 배치 정규화, 화면 좌표 기반 히트테스팅 및 영역 순환을 전담하는 관리자.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/docking

Provides floating canvas windows, dragging, and split mechanics for 3D viewports.

- `DockedPanelLayoutCalculator.java` — Calculates screen bounds [x, y, width, height] for docked panels based on docking mode, screen dimensions and split ratio.
- `DockingSystem.java` — 통합 도킹 시스템 책임: - 도킹된 패널(LEFT, RIGHT, TOP, BOTTOM)의 레이아웃 관리 - 플로팅 패널의 Z-order 관리 - 패널 간 드래그/리사이징/분할 처리 - 스크린 경계 내 패널 배치 도킹 모드: - FIXED_LEFT(0): 좌측 도킹 (고정 너비) - FIXED_RIGHT(1): 우측 도킹 (고정 너비) - FLOATING(2): 자유 배치 (플레이어가 이...
- `FloatingPanelResizeHandler.java` — Handles resize edge calculations and coordinate updates for floating panels.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/focus

Which editor zone (menu bar, docks, 3D viewport) has keyboard focus, and the shortcuts that move focus between them.

- `FocusManager.java` — 전역 에디터 포커스 관리자 (Focus Manager).

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/gizmo

Displays and manipulates selection and entity handles.

- `ArmorStandJoints.java` — Joint pivots, pose getters/setters, ray picking, and SNBT formatting for the armor stand 3D joint gizmo.
- `DisplayModelBox.java` — The box a display's model fills before it is sized and turned: what the gizmo's face plates lie on.
- `EntityGizmoController.java` — Viewport click-to-select & gizmo drag controller for displays and armor stands; the game never sends markers to a client (§9.12).
- `EntityGizmoMath.java` — Pure math & spec formatting utilities for viewport entity gizmo snapping (§9.12).
- `EntityGizmoPreview.java` — Draws the picked entities where the gizmo is taking them, during a drag and until the server's answer arrives.
- `EntityGizmoRenderer.java` — 3D viewport renderer for entity center markers and the selected entity's transform gizmo (§9.12).
- `EntityValues.java` — The selected entity's values as the entity window shows them, read from the entity itself: the gizmo, the window and an undo all change that one, so none of them can show an older value.
- `GizmoLayout.java` — Where the selection gizmo's handles are, one place for drawing them and for the mouse finding them (so what's hovered is what's drawn there): a face plate on each face (resize, or extrude): a square on the face's midd...
- `SelectionGizmoRenderer.java` — 3D Selection Gizmo Renderer.
- `SelectionGizmoStyleManager.java` — Chooses how the selection gizmo is drawn (arrows or voxels): parses, labels and cycles the style and saves it.
- `SelectionGrabCollisionHandler.java` — 선택 박스 이동 시 충돌 검사 및 겹침 확인 모달을 관리하는 헬퍼.
- `SelectionGrabDragController.java` — 선택 박스 Grab 드래그 모션 및 이동/회전/반전 변형을 제어하는 컨트롤러.
- `SelectionGrabHandler.java` — 선택 박스 Grab 시스템.
- `SelectionGrabPreviewHelper.java` — 선택 박스 Grab 프리뷰(Extrude, Rotate, Stack, Clone, Ghost) 및 라벨 변환 헬퍼.
- `SelectionGrabRayHelper.java` — 선택 박스 Grab 시스템의 3D 광선 판정 및 직선 투영 수학 헬퍼.
- `SelectionObject3D.java` — 선택 블록 집합을 하나의 편집 객체처럼 다루기 위한 뷰 모델.
- `SelectionOverlapPolicyManager.java` — Decides what happens when a moved selection would overlap blocks (ask, always allow, always cancel), and saves that choice.
- `VoxelGizmoRenderer.java` — Voxel-style Selection Gizmo Renderer.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/hud

Renders editor information over the game view.

- `EditorHudRenderer.java` — 게임 HUD 오버레이 렌더러.
- `FirstPersonBuilderHud.java` — Minimal 1st-person HUD strip above the hotbar showing the active builder tool mode and enabled CapabilityState / Symmetry flags.
- `SchematicProgressHud.java` — HUD overlay showing schematic verification progress (top-right corner).
- `SchematicProgressTracker.java` — Tracks schematic verification progress in real time.
- `ShortcutHudRenderer.java` — 게임 화면 단축키 HUD 오버레이.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/i18n

Resolves translated editor text.

- `GuiText.java` — GUI 텍스트 국제화 시스템 하드코딩된 텍스트를 키로 관리하여 다국어 지원 및 유지보수 용이성 향상

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui

Dear ImGui core integration engine: GL3 context lifecycle, dynamic Hangul font atlas, theme bridge, GLFW input routing, 5-region responsive layout, and overlay window management.

- `EditorWorkspaceLayout.java` — Pure-logic model of customizable workspace blocks, slot assignments, vertical dock splits (up to 3), tab groups, ordering, visibility, and user-pinned dynamic shortcuts (persisted as JSON).
- `IconSize.java` — Sizes and places the 16 x 16 pixel icons for the screen's resolution: each pixel of the picture covers a whole number of screen pixels, so its lines are equally thick at 1.3x, 2x or 2.65x.
- `ImGuiContextManager.java` — Owns the lazy Dear ImGui context and ImGuiImplGl3 renderer, wiring clipboard, dynamic font preparation, display scaling, and GL state save/restore around Minecraft Blaze3D.
- `ImGuiFit.java` — Ends the editor's ImGui windows, child panes and popups, so one place sees whether their content fit: a control past the right edge is cut or out of reach, one below the bottom without a scrollbar is out of reach.
- `ImGuiFontManager.java` — Manages the FreeType-baked SUIT (or user custom TTF) ImFontAtlas at physical pixel resolution with ImGuiFontRanges pre-baking KS X 1001 Hangul syllables and on-demand dynamic glyph capture.
- `ImGuiFontRanges.java` — Tracks BMP codepoints required by the ImGui font atlas and compiles contiguous [start, end, ..., 0] range tables with baseline ASCII, UI symbols, Hangul Jamo, and the 2,350 KS X 1001 common Hangul syllables pre-popula...
- `ImGuiInputBridge.java` — Translates Minecraft Screen GLFW key, char, mouse move/button/scroll events into ImGuiIO, and exposes text-input capture strictly via ImGuiIO#getWantTextInput().
- `ImGuiLayoutState.java` — Computes responsive 5-region ImGui skeleton rectangles including the outer activity rails, dock clamping, one dock at a time on a narrow screen, none at first on a small one, and viewport bounds.
- `ImGuiMinecraftOverlay.java` — Renders Minecraft item models into atlas pages sampled by their owning ImGui draw lists.
- `ImGuiSceneFramebuffer.java` — Offscreen framebuffer bridge that renders native Minecraft DrawContext scenes (such as WorldSliceCanvas and TimeDialCanvas) into an OpenGL texture consumed by ImGui.image(...).
- `ImGuiThemeBridge.java` — Synchronizes EditorStyle tokens and BuildPali IDE framing metrics into ImGuiStyle.
- `ImGuiWindowManager.java` — Manages ImGui Popups (max 1 transient), Modals (single blocking backdrop), and independent draggable/closable Windows (multi-window with cascade placement and Escape priority).
- `WorkspaceLayoutHistory.java` — Bounded undo/redo history of serialized EditorWorkspaceLayout JSON snapshots so layout edits can be undone.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels

The editor's Dear ImGui panels: toolset launcher, tool options, right dock, overlay windows and their shared widgets.

- `BlockCatalogGrid.java` — Every block to pick from (search, filters, the ones used last, icons); what a pick does is the Host's.
- `BlockField.java` — A box to type a block in, with the block's icon before it that opens the block list: every field that takes a block.
- `BlockStateRows.java` — One row per state a block has (facing, half, waterlogged), under the names the game's commands use.
- `ClipboardToolOptions.java` — The left dock's clipboard options: what goes with a copy or cut while an area is selected, and how a paste is placed.
- `HotbarRow.java` — The player's real hotbar, drawn joined as in the game: what the hand and hotbar materials would place, changed by dragging a listed block onto a slot or one slot onto another.
- `ImGuiAiPanel.java` — Unified Right Dock chat panel combining AI threads and Minecraft global, whisper, group, and command channels.
- `ImGuiAiTranscript.java` — Renders AI conversation turns with aligned player-head and AI-badge avatars, progress, approval controls, and unified timeline feed.
- `ImGuiAssetModals.java` — Renders the Schematic Browser, Clipboard History, and 3D/Blueprint Export overlay modals.
- `ImGuiBiomeTextOptions.java` — Renders tool options for Biome Paint, Clentaminator, and 3D Block Text placement.
- `ImGuiBrushOptions.java` — Renders brush tool options (sculpt, terrain, paint, scatter, fallback) and the inline brush mask editor.
- `ImGuiDeformStudioPanel.java` — Renders the deform studio window with per-axis or raw expression fields, brush arming, and saved formula slots.
- `ImGuiEntityPanels.java` — The editor's entity screens: making and finding entities in the left dock, the picked one's values in the right.
- `ImGuiGeneratorToolOptions.java` — Renders tool options for procedural generators: features/trees, structures, and mazes.
- `ImGuiHistoryPanel.java` — Renders the Right Dock History panel with undo/redo actions, executed command log, and spatial rollback/rerun tools.
- `ImGuiInspectorPanels.java` — Renders the Right Dock Inspector panels for aimed block properties/NBT and current selection bounds/distribution.
- `ImGuiKeybindSheetPanel.java` — Renders the keybind cheat sheet / editor table and handles interactive key rebind capture.
- `ImGuiLayoutBoard.java` — Interactive mobile-home-screen style workspace block board supporting live drag-and-drop between layout zones, animated sibling parting, insertion placeholder preview, and a Hidden tray.
- `ImGuiLibraryPanels.java` — Renders the Right Dock Library panels for schematic I/O search and the stored clipboards.
- `ImGuiMaskBuilderModal.java` — Renders the visual mask builder modal for composing grouped brush or global mask recipes.
- `ImGuiMaterialStudios.java` — Renders the Scatter Studio and Multi-Gradient Builder material studio windows.
- `ImGuiMcChatView.java` — Renders Minecraft chat transcripts with player skin-head avatars, matching AI badge avatars, and the whisper/group room lobby.
- `ImGuiMonitoringPanel.java` — Renders the Right Dock Monitoring panel displaying server TPS and active edit job progress with pause/resume and cancel controls.
- `ImGuiNbtEditorPanel.java` — Renders the Entity NBT and Block Entity (sign lines + pretty-printed SNBT) editor windows.
- `ImGuiNumberInputs.java` — Provides directly typeable integer, float, 3-axis vector boxes, and labeled stepper sliders with limit clamping.
- `ImGuiOnboardingModal.java` — Renders the first-run control-scheme onboarding card and confirmation decision modal.
- `ImGuiOverlayPanels.java` — Coordinates the editor's modal, popup, and studio overlay owners and shared replace/slot helpers.
- `ImGuiPatternBar.java` — Draws proportional Minecraft block pattern bars with block icons, share percentages, and click-to-edit inline input.
- `ImGuiPickerPopup.java` — Renders the Brush and Biome searchable picker popup with category filtering.
- `ImGuiQuickBar.java` — Renders and persists the customizable Right Dock pinned quick bar for world time, weather, capabilities, and gamerules.
- `ImGuiRightPanels.java` — Coordinates the right dock's dedicated panel owners (quick bar, inspector, entity, library, history, world, monitoring, and AI).
- `ImGuiSelectionToolOptions.java` — Renders tool options for selection tools (box, magic, freehand, lasso, ruler) and image/heightmap brushes.
- `ImGuiSettingsPanel.java` — The settings window: which settings there are, on which page and under which heading; SettingRows draws them.
- `ImGuiShapeLineOptions.java` — Renders geometry tool options for shapes, lines, catenary curves, gradients, sweeps, and spline paths.
- `ImGuiSlopeOptions.java` — The slope tool's options: how wide, how its sides run out, and whether it fills, cuts, smooths and covers.
- `ImGuiStatusBar.java` — The bar under the viewport: what is being done, what the mouse does, and the state the next edit will meet.
- `ImGuiToolOptionsPanel.java` — Dispatches active tool options with remembered Basic/Advanced disclosure, Symmetry switches, and Selection More actions.
- `ImGuiToolsetLauncher.java` — Mobile-app-style animated Axiom-aligned toolset launcher for the Left Dock and Top Context Bar.
- `ImGuiTutorialOverlay.java` — Renders the in-editor interactive tutorial part list, floating step callout, and highlighted region frame.
- `ImGuiVirtualTree.java` — Virtualized ImGui tree renderer that draws only the visible slice of flattened VirtualTreeState.Row entries.
- `ImGuiWidgets.java` — Shared Dear ImGui widgets so every editor panel draws the same surfaces, borders, accent headers, icon tiles and toggles.
- `ImGuiWorldPanel.java` — Renders the World dock panel's interactive diorama, clock dial, icon grid, and searchable gamerule list.
- `MacroWindow.java` — The window for the player's macros: record, play, and change the steps, dragging one to another place.
- `PatternWindow.java` — The window that chooses the current material: one block and its states, or a mix of several.
- `SettingRows.java` — One row per setting: its name and help at the left, its control at the right, a mark and a way back when it was changed.
- `SliderRest.java` — Lets whatever is dragged rest a little where people aim: a slider at its marks and where it was, a dock at its usual width.
- `ToolsetTileRenderer.java` — Pure ImGui draw-list rendering, grid slot layout geometry, and tooltip helpers for ImGuiToolsetLauncher.
- `WrappedText.java` — Breaks a control's text into lines as wide as its place, so a narrow dock shows all of it and hides nothing behind dots.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input

Routes pointer and keyboard input to active tools.

- `ActiveToolExecutionHandler.java` — AXIOM 스타일 활성 도구 실행 핸들러 (ActiveToolExecutionHandler) 책임: 패널 외부 중앙 뷰포트 좌클릭 시 활성 도구(Replace, Pattern, Brush, Shape 등) 실행 및 커맨드 발송
- `BlockEyedropper.java` — Takes a block of the world as the material, with its state: the one place every eyedropper click and key goes through.
- `CapabilityClient.java` — The capabilities' client side: clicks for Replace Mode, Force Place, Tinker and Angel Placement become editor packets (the vanilla click is cancelled, so nothing is placed twice), and Fast Place clears the item-use co...
- `ClickInteractionHandler.java` — Handles click-based interactions for eyedropper and click-replace modes.
- `CountSelectionHandler.java` — 아이템 개수 선택 모드 핸들러 (CountSelectionHandler) 책임: 마우스 휠 스크롤을 통한 아이템 개수 조절 및 분할 스택 적용 전담
- `EditorKeyActions.java` — Runs the editor's viewport keys (Settings > Keybindings) once text input has had its turn, so each key does one thing whichever screen hosts the editor.
- `GuiInputDispatcher.java` — GUI 입력 디스패처 (GuiInputDispatcher) 책임: SRP(단일 책임 원칙)에 따라 입력 이벤트를 MouseInputRouter 및 KeyboardInputRouter로 라우팅하는 최상위 디스패처.
- `HeldKeys.java` — The keys held down, as the key events said (press, release), next to the keyboard's own state.
- `InputGate.java` — While the editor harness runs, the game takes only the input the harness sends: the real mouse (moving, pressing, scrolling over the window), the real keyboard (keys, typed text) and the keyboard's state (a key held)...
- `InteractionReach.java` — How far the viewport reaches: what can be seen and is still big enough on screen to point at.
- `InventoryClickHandler.java` — 인벤토리 클릭 디스패처 - 통합 인벤토리 시스템 상호작용 단일 책임 원칙(SRP)에 따라 세부 알고리즘을 독립 서브모듈로 위임하고, 마우스 슬롯 클릭 이벤트 분배 및 포커스 상태 관리를 전담합니다.
- `InventoryContextMenuActionHandler.java` — 인벤토리 컨텍스트 메뉴 액션 핸들러 (InventoryContextMenuActionHandler) 책임: 컨텍스트 메뉴 선택 시 잘라내기/복사/붙여넣기/복제/드롭/삭제 및 속성 탭 열기 실행 전담
- `InventoryDragSplitHandler.java` — 인벤토리 드래그 분배 핸들러 (InventoryDragSplitHandler) 책임: 마우스 좌클릭(균등 분배) / 우클릭(1개씩 분배) 드래그 시 슬롯 간 실시간 분배 계산 및 취소 복원 전담
- `InventoryKeyboardHandler.java` — 인벤토리 및 핫바 키보드/단축키 핸들러 (InventoryKeyboardHandler) 책임: 핫바 슬롯 선택, 슬롯 스왑, Ctrl+X/C/V 클립보드 스택, Q키 아이템 드롭 조작 전담
- `InventoryPanelClickHandler.java` — 인벤토리 패널 클릭 핸들러 책임: 인벤토리 슬롯 및 휠 클릭 처리
- `KeyboardInputRouter.java` — Handles keyboard and character typing input routing.
- `MouseClickHandler.java` — 마우스 클릭 이벤트 처리 전담 모듈
- `MouseCursorManager.java` — 마우스 커서 관리 책임: 마우스 커서 잠금/해제
- `MouseInputRouter.java` — Handles mouse click, drag, scroll, and release routing.
- `PanelTabMouseInteractionHandler.java` — Handles mouse interactions with docked panels, tabs, scrollbars, inventory hotbars, and the player mannequin.
- `ScreenLasso.java` — The lasso: a loop drawn on the viewport with the mouse; let go, the blocks seen inside it are selected (new, added or taken out, as the tool's mode says).
- `SculptModeHandler.java` — Client-side Sculpt Mode handler.
- `SelectionModeResolver.java` — Resolves the effective selection combine mode ("new", "union", "subtract", "intersect"), supporting temporary Shift (union), Alt (subtract), and Shift+Alt (intersect) overrides while never stealing modifiers owned by...
- `ShapedBoxSelect.java` — The box select in a shape mode (sphere, cylinder, ellipsoid), as the wand makes the shape: the block pressed is the centre, the block under the cursor gives its size.
- `StrokeSurface.java` — A brush (or shape) stroke paints the surface as it was when the stroke began, as Axiom's does.
- `TabDragHandler.java` — 탭 드래그 처리 - 탭 이동 및 도킹 로직 (좌/우 단일 독)
- `ToolClickGuard.java` — While a click tool of the editor is on (sculpt mode, the eyedropper, click-replace, the selection-point, mesh-deform, biome and tree tools), a left or right click on a block is the tool's and not also a vanilla break...
- `ViewportMouseInteractionHandler.java` — Handles mouse events within the 3D editor viewport: camera rotation/pan/dolly, tool continuous dragging/painting, stroke undo grouping, catenary slack adjustment, and item dropping into the viewport.
- `ViewportRaycastManager.java` — 2D 마우스 화면 좌표를 3D 마인크래프트 월드 좌표로 투사하는 스크린-투-월드 레이캐스터.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/inventory

Handles slot clicks, collection and quick moves.

- `InventoryCollectHandler.java` — 인벤토리 더블클릭 아이템 모으기 및 동일 아이템 병합 전담 처리기.
- `InventoryQuickMoveHandler.java` — 인벤토리 Shift+클릭 빠른 이동(Quick Move) 전담 처리기.
- `InventorySlotClipboard.java` — 인벤토리 슬롯 클립보드(잘라내기, 복사, 붙여넣기, 복제, 삭제) 전담 처리기.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/inventory

Synchronizes editor inventory state with the game.

- `CustomEnchantmentScreenHandler.java` — Enchanting table screen that offers enchantments for a chosen bookshelf power (0-15), used by the functional blocks panel.
- `InventorySyncManager.java` — GUI 내부와 외부의 인벤토리 변경을 동기화하는 매니저 - GUI에서 변경된 인벤토리를 추적 - 외부에서 변경된 인벤토리를 감지 - 양쪽 변경사항을 동기화

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/io

Exports editor geometry for external viewers.

- `Web3DViewerExporter.java` — 선택 영역 3D 웹 프리뷰어 HTML 내보내기 (Web3DViewerExporter) - Three.js 기반 단독 실행형 HTML 생성 - 브라우저에서 마우스 3D 회전(Orbit), 줌, 팬, 그리드 토글 지원 - 1클릭 브라우저 즉시 열기 지원

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/layout

Calculates viewport, panel and slot geometry.

- `GuiLayoutConstants.java` — GUI 레이아웃 상수 정의 책임: GUI 레이아웃 관련 상수 관리
- `PanelLayoutManager.java` — 패널 레이아웃 관리자 책임: 패널 생성, 배치, 도킹 상태 관리
- `SlotPositionCalculator.java` — 슬롯 위치 계산 유틸리티 책임: 인벤토리 슬롯의 화면 좌표 계산 (중앙 정렬 지원)

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/lifecycle

Coordinates editor startup and shutdown.

- `GuiLifecycleManager.java` — GUI 생명주기 관리자 책임: init(), close() 관련 초기화 및 종료 로직만

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/menu

Dispatches menu actions in the editor.

- `MenuBarClickHandler.java` — 메뉴 바 클릭 핸들러 책임: 상단 메뉴 바 클릭 처리
- `MenuServiceModule.java` — 메뉴 아이템 클릭 처리 모듈

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/mixin

Connects editor controls to the game client and renderer.

- `BackgroundRendererBackdropMixin.java` — While EditorBackdrop says so, moves the fog out of sight and paints the background in the sky's own colour: the sky is a flat disc over the background, and with two colours its edge shows as a ring round the loaded ch...
- `BulldozerMixin.java` — Bulldozer (Axiom's): in creative, breaking a block starts a 5-tick cooldown before the next one; with Bulldozer on it's cleared, so holding left-click breaks a block every tick.
- `CameraMixin.java` — BuildPali CameraMixin: 에디터 카메라 모드 활성화 시 Minecraft Camera의 위치와 회전을 EditorCameraManager의 6DOF 좌표로 오버라이드합니다.
- `ClientNoClipMixin.java` — No Clip, this client's side: the local player, flying, moves through blocks.
- `GameRendererFovMixin.java` — FOV를 조정하여 줌 효과를 구현하는 Mixin
- `GlyphRendererPixelSnapMixin.java` — At a fractional editor GUI scale, draws each glyph from a whole screen pixel (GlyphPixelSnap).
- `GuiMixinPlugin.java` — Leaves out the GUI mixins another mod makes pointless or impossible.
- `HarnessWindowMixin.java` — Keeps the harness window from taking focus at creation or when Minecraft first shows it.
- `InGameHudMixin.java` — Hides the vanilla HUD under BuildPali screens and draws the editor HUD and shortcut panel while the free editor camera is on.
- `InputUtilGateMixin.java` — While the harness runs, "is this key held" is what the harness's key events said, not the real keyboard: a key held by someone at the computer (Shift, Alt...) changed what a drag or a click did (Screen.hasShiftDown an...
- `KeyboardHeldKeysMixin.java` — Every key event the game takes, for HeldKeys (the held keys as the events said); while the harness runs, the real keyboard's events are left out (InputGate).
- `MinecraftClientGuiScaleMixin.java` — While the editor screen is open, the window's GUI scale is the editor's own (EditorGuiScale); held keys let go on focus loss.
- `MouseGizmoMixin.java` — Intercepts mouse cursor position updates to drive the selection-gizmo drag.
- `MouseInputGateMixin.java` — The real mouse left out while the harness runs (InputGate).
- `NativeImageGlyphLightHintMixin.java` — The editor's glyph bitmaps render with the same light hinting as their metrics (TrueTypeFontLightHintMixin), so the bitmap matches the size and bearing it was measured at.
- `ServerPacketBytesMixin.java` — Hands every packet the integrated server sends a player to the speed bench's byte count (applied in bench runs only).
- `TextFieldEditorThemeMixin.java` — The editor's text fields in the editor's colours.
- `TextRendererEditorFontMixin.java` — Redirects vanilla default font lookups to the bundled SUIT TTF or user custom font while the editor is open.
- `TrueTypeFontLightHintMixin.java` — Glyph metrics of the editor's fonts load with light hinting (EditorFontHinting).
- `WorldRendererCameraCentreMixin.java` — The game centres the grid of chunk sections it builds and draws on the player, not on the camera.
- `WorldRendererDarkSkyMixin.java` — Leaves out the black disc the game draws under the camera when the player is below sea level: the editor camera may be high above, where it shows as a black circle outside the chunks.
- `WorldRendererEntityPreviewMixin.java` — Lets the entity gizmo draw the entities it drags where they are going, without changing the entities themselves.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/panel

Maintains dockable panel content and state.

- `BrushPanelState.java` — Brush tool configuration (type, radius, intensity, block) state.
- `ComponentEditor.java` — 컴포넌트 편집기 - 아이템의 컴포넌트 데이터를 편집합니다
- `DockablePanel.java` — 도킹 가능한 패널 - 탭에 부착되는 콘텐츠 컨테이너 퍼사드 패턴 및 SRP 준수를 위한 리팩토링 완료: - 패널의 위치, 크기, 도킹 상태 관리 및 레이아웃 배치 로직 담당 - 실제 콘텐츠 렌더링은 DockablePanelContentRenderer 로 위임 - 스크롤 오프셋 및 스크롤바 조작은 PanelScrollManager 로 위임 - 클릭/키보드 등 사용자 입력 처리는 Panel...
- `FunctionalBlocksPanel.java` — Popup that opens crafting, anvil, enchanting and other workstation screens anywhere, without placing the block.
- `GeneratePanelState.java` — Procedural generation (trees, ores, noise, maze, heightmaps, layers) panel state.
- `IoPanelState.java` — Schematic and structure file I/O configuration and selection state.
- `ItemComponentBindingHelper.java` — 아이템의 DataComponent 로딩 및 저장 바인딩 헬퍼.
- `ItemPropertiesPanel.java` — Panel for editing the selected item's name, lore, enchantments and NBT; owns its state and routes events to helpers.
- `MaskPatternBiomePanelState.java` — Mask presets, pattern palette slots, and biome filtering configuration state.
- `MeshDeformPanelState.java` — 3D Mesh deformation sculpting tools panel state.
- `OperationsPanelState.java` — World editing operations (fill, replace, stack, move, smooth, deform) panel state.
- `PanelConfig.java` — 패널 및 탭 설정 영속성 관리
- `PanelInputHandler.java` — 패널 마우스 및 키보드 입력 핸들러 책임: - 월드 에디터 및 속성 편집기 패널 마우스 클릭 처리 - 월드 에디터 패널의 텍스트 박스 입력/수정 키 처리 (Ctrl+A, C, V, X 및 방향키/백스페이스) - 인벤토리/마네킹 슬롯 클릭 좌표 해석 및 슬롯 인덱스 반환
- `PanelScrollGeometry.java` — Calculates scroll boundaries and viewport geometry for different panel types.
- `PanelScrollManager.java` — 패널 스크롤 관리 클래스 책임: - 패널별 가로/세로 스크롤 오프셋 변수 보유 및 관리 - 마우스 휠 스크롤 감지 및 변위 적용 - 스크롤바 드래그 핸들러 위임
- `PanelScrollbarDragHandler.java` — Handles scrollbar click, drag, and release events for a DockablePanel.
- `SelectionPanelState.java` — Selection panel mode and distribution analysis state.
- `ShapePanelState.java` — Shape panel interaction and configuration state.
- `TerrainPanelState.java` — Terrain sculpted brush configuration and interaction state.
- `WorldEditorPanelState.java` — Root aggregator for world editor panel states.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/panel/properties

Edits item properties and synchronizes their values.

- `ItemPropertyDataSync.java` — 아이템 속성 데이터 동기화 관리자 (ItemPropertyDataSync) 책임: Minecraft 1.21.1 DataComponentTypes 및 NBT 직렬화/역직렬화, 변경사항 유효성 반영, 해시 기반 외부 변경 감지 전담
- `ItemPropertyInputEditor.java` — 아이템 속성 텍스트/입력 필드 편집기 (ItemPropertyInputEditor) 책임: 편집 중인 필드 상태 관리 및 키보드 타이핑, 백스페이스, 엔터 입력 버퍼 처리 전담
- `ItemPropertyMouseHandler.java` — Handles mouse hit-testing, clicks, checkbox toggles, and button events for the item properties panel.
- `ItemPropertyScrollHandler.java` — 아이템 속성 패널 스크롤 핸들러 (ItemPropertyScrollHandler) 책임: 속성 패널의 가로/세로 뷰포트 스크롤 오프셋 계산, 마우스 휠, 스크롤바 드래그 전담
- `ItemPropertySectionRenderer.java` — Renders the content sections of the item properties panel (icons, fields, lore, enchants, NBT).
- `ItemPropertyValidator.java` — 아이템 속성 유효성 검증기 (ItemPropertyValidator) 책임: 개수, 내구도, 이름, Lore, NBT 데이터의 형식 및 제약조건 검증 전담

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/pattern

Client-side pattern editing data: the creative block catalog to pick from and the weighted pattern model behind it.

- `BlockCatalogRegistry.java` — 크리에이티브 인벤토리 블록 카탈로그 레지스트리 (BlockCatalogRegistry) 마인크래프트의 Registries#BLOCK에 등록된 모든 배치 가능한 블록을 카테고리별(건축, 자연, 색상, 기능, 전체)로 분류하고, 핵심 건축 자재(Stone, Planks, Concrete, Dirt 등)를 최우선 순위로 정렬하여 인덱싱한다.
- `BlockPatternCodec.java` — Serializes and parses BuildPali native pattern syntax to and from BlockPatternModel.
- `BlockPatternModel.java` — BE(베드락 에디터) 스타일 블록 패턴 데이터 모델.
- `BlockStateText.java` — Reads and changes the [name=value] part of one block written as text, leaving the rest as it was typed.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/performance

Measures rendering and input responsiveness.

- `EventBatcher.java` — 이벤트 배칭 시스템 짧은 시간 내 발생하는 이벤트를 그룹화하여 배치 처리함으로써 불필요한 처리를 줄이고 성능을 개선합니다.
- `InputLatencyMonitor.java` — 입력 지연 측정 도구 사용자 입력부터 화면 반영까지의 시간을 측정하여 UI 반응성을 모니터링합니다.
- `MemoryProfiler.java` — 메모리 프로파일링 모듈 힙 메모리 사용량, GC 이벤트, 메모리 누수를 추적
- `RenderingPerformanceMonitor.java` — 렌더링 성능 모니터링 모듈 FPS, 드로우 콜, 렌더링 시간 등을 추적하여 병목 지점 식별

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/pool

Reuses temporary objects during editor interaction.

- `ObjectPool.java` — 객체 풀링 시스템 자주 생성/삭제되는 객체를 재사용하여 GC 압력 감소
- `ObjectPoolManager.java` — 전역 객체 풀 관리자

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render

Draws editing overlays and structure previews.

- `AiStructureGhostPreview.java` — Renders 3D holographic ghost block previews for proposed AI architectural structures prior to physical world block placement.
- `AlphaOverrideVertexConsumer.java` — : 알파 오버라이드 VertexConsumer 래퍼.
- `AnnotationRenderer.java` — Draws the annotations as labels above their blocks, facing the camera and seen through walls (so a note on the far side of a build still shows), within 128 blocks.
- `BlockColorHelper.java` — 블록 ID → 대표 색상 매핑.
- `BlockColorUpload.java` — Sends the server the block colours of the pack this player uses, so their colour patterns and pictures pick from what they see: on joining a world and again after every resource reload.
- `BlockFaceTable.java` — What each face of each block state looks like in the loaded resource pack: the measures of TextureFeatures, per block state × world direction.
- `BlockTextureColors.java` — What a block looks like, as one colour: its top face's representative colour from BlockFaceTable (tinted as grass and leaves are, averaged in linear light), so it follows the loaded resource pack.
- `BlockTintHelper.java` — Shared client block/fluid tint resolution for 2D thumbnails, 3D previews, and face color sampling.
- `BlueprintPreview3DRenderer.java` — Draws blueprint previews in GUI panels from cached GPU meshes and captures their offscreen thumbnails.
- `BlueprintTextureRenderer.java` — The blueprint browser's picture drawn with the blocks' own textures and 3D models.
- `BlueprintThumbnailTexture.java` — The blueprint browser's picture of the picked blueprint: one dynamic texture whose pixels are replaced in place, so the browser can draw it before the server's thumbnail arrives (transparent until then) and show it wi...
- `BrushCircleRenderer.java` — 브러시 반경 원형 HUD 렌더러.
- `BuilderGhosts.java` — The builder tools' block ghosts while a selection is dragged: what the selection's blocks will be when the drag is let go - extruded (the face's layer repeated outward, or the layers to be carved outlined in red), sta...
- `CatenaryCurveRenderer.java` — Mathematically evaluates and renders 3D catenary curves for rope/cable previews.
- `ClipboardPasteGhostRenderer.java` — 클립보드 붙여넣기 영역 바운딩 박스 및 반투명 채우기 렌더러.
- `ColoredCubeBatchRenderer.java` — Low-level OpenGL/Tessellator utility for batching and rendering colored cubes in 3D world space.
- `GhostBlockRenderer.java` — The viewport's block ghosts, one place for all: the shape tool's and the sphere brushes' (in their material, or as outlines when it names no block), the clipboard's paste ghost (or its box until its blocks arrive), th...
- `GhostMesh.java` — A ghost's geometry, built once and kept on the GPU.
- `GhostPreviewRenderer.java` — The shape tool's and the sphere brushes' ghost: which cells the next click fills, and where.
- `GhostRemovals.java` — What a ghost shows of the blocks an edit takes away.
- `GhostSemanticOverlay.java` — Coordinates semantic ghost states that depend on external protection or permission systems (for example Common Protection API claims).
- `GhostStats.java` — What the viewport's ghosts cost on the render thread: the CPU time each frame spends drawing them, for the harness's ghost bench.
- `GradientGhost.java` — The gradient tool's ghost: while the end point is being picked, the selection as it would be painted with the end at the block under the cursor.
- `GuiRenderDispatcher.java` — GUI 렌더링 디스패처 책임: render() 메서드에서 각 렌더링 모듈 호출만 담당
- `MazePreview.java` — The maze panel's settings and their preview.
- `MazeSettings.java` — The maze tool's settings, as the panel edits them: one object, so the command line (#options()) and the preview read the same values, and a test can keep them (#copy()) and put them back (#set).
- `PanelContentRenderer.java` — 패널 콘텐츠 렌더러 - 퍼사드 패턴 단일 책임 원칙(SRP)을 준수하여 리팩토링됨: - 크리에이티브 검색 입력 및 플레이어 인벤토리 손 교체 인터랙션 위임
- `PastePreview.java` — Turns the sample in the full copy's bounds and uses its complete footprint when predicting a landing.
- `PlayerMannequinRenderer.java` — 플레이어 마네킹 렌더러 - 인벤토리 시스템의 3D 시각화 ============================================================ 중요: 마네킹은 인벤토리의 일부입니다!
- `PreviewPalette.java` — Colours of the in-world editor previews.
- `RenderingModule.java` — GUI 렌더링 로직 모듈화 - EditorStyle 디자인 토큰 통합 Axiom 스타일의 세련된 렌더링 구현
- `RulerLabelRenderer.java` — The ruler's measurement, on its line in the viewport: at the line's middle, facing the camera and seen through walls.
- `SculptPreviewRenderer.java` — Real-time sculpt/mesh-deform preview renderer.
- `SeeThroughLines.java` — Lines drawn over the world, not hidden by blocks in front of them: the parts of a selection box behind terrain.
- `SelectionBoxRenderer.java` — 3D overlay render coordinator.
- `SelectionHandleRenderer.java` — Renders boxes, line segments, quads, face handles, and axis arrows in 3D world space.
- `SelectionSkin.java` — A shaped selection (sphere, cylinder, ellipsoid, their unions and differences...) drawn as Minecraft draws blocks: its outer block faces, see-through, worked out on a thread of its own (a sphere of radius 120 takes a...
- `SlopePreview.java` — The slope tool's ghost while its second point is picked: the blocks the click would put in and, in red, those it would take away, worked out from the client's world by the plan the server runs (TerrainSlope).
- `SlotRenderer.java` — 슬롯 렌더링 유틸리티 클래스
- `SymmetryMirrorRenderer.java` — Renders symmetry mirror planes, the rotation axis with the borders of its slices, and mirror origin markers.
- `TextToolPreview.java` — The text tool's ghost: the letters where a click puts them, in the material, laid out by the same BlockText#placed the server uses (the block aimed at, the camera's facing, the panel's text, scale, depth, standing or...
- `ToolTargetPreviews.java` — What the click tools take before the click, where they showed nothing: magic select: the blocks it would select (the same search the server runs, from the block aimed at), as one see-through body in the selection's co...
- `TreePreviewRenderer.java` — Renders tree silhouette previews deterministic with the server-side tree generator.
- `VerificationRenderer.java` — In-game schematic verification renderer.
- `VlmCritiqueOverlayRenderer.java` — In-game Augmented Reality (AR) visual overlay for highlighting VLM critique regions and physical structural stability flaws directly inside the 3D viewport.
- `ZoomRenderer.java` — 줌 렌더링 관리 책임: 프레임버퍼 기반 확대/축소 렌더링

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative

Displays creative inventory categories and block choices.

- `CreativeCategoryManager.java` — 크리에이티브 카테고리 관리 클래스 책임: - 카테고리 정의 및 필터링 - 활성화된 카테고리 관리 - 카테고리별 아이템 필터링
- `CreativeInventoryHandler.java` — 크리에이티브 인벤토리 인터랙션 처리 클래스 책임: - 카테고리 체크박스 클릭 처리 - 아이템 그리드 클릭 처리 (마우스 좌/우/휠 클릭을 Minecraft 인벤토리에 매핑) - 검색 박스 및 내장 보조 기능 단축 버튼 클릭 처리 - 마우스 휠 스크롤 처리 (행 단위 스크롤) - 향상된 기능 버튼 클릭 및 패널 인터랙션 위임
- `CreativeInventoryRenderer.java` — 크리에이티브 인벤토리 렌더링 전담 클래스 책임: - 크리에이티브 아이템 그리드 렌더링 - 카테고리 체크박스 렌더링 - 검색 바 및 내장 보조 기능 버튼 렌더링 - 향상된 기능 버튼 및 오버레이 렌더링 위임 - 하단 상태 로그/요약 정보 표시
- `CreativeSearchManager.java` — 크리에이티브 검색 관리 클래스 책임: - 검색 쿼리 관리 - 검색 결과 캐싱 - 아이템 검색 로직
- `EnhancedFeaturePanelManager.java` — 향상된 기능 패널 관리 클래스 책임: - 10가지 향상된 기능 패널 상태 관리 (열림/닫힘 및 내부 데이터) - 패널 토글 - 패널 인터랙션 처리 (슬라이더 조절, 버튼 클릭 등)
- `EnhancedFeaturePanelRenderer.java` — 향상된 기능 오버레이 패널 렌더러 코디네이터 책임: - 10가지 향상된 크리에이티브 기능 패널의 가시성 상태에 따른 렌더링 조정
- `FeatureWidgetRenderer.java` — Common UI widget rendering utilities for creative overlay panels.
- `FilterPanelsRenderer.java` — Renders filter and inspection panels: Property Filter, Color Filter, BlockState Inspector.
- `InteractivePanelsRenderer.java` — Renders interactive creative panels: 3D Viewport, History Time-machine, Radial Menu.
- `PalettePanelsRenderer.java` — Renders palette and collection management panels: Custom Collections, Gradient Builder, Share Codec, Palette Presets.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/inventory

Draws the player inventory in editor views.

- `PlayerInventoryRenderer.java` — 플레이어 인벤토리 렌더링 전담 클래스 책임: - 플레이어 인벤토리 슬롯 렌더링 (핫바, 인벤토리 그리드) - 3D 플레이어 마네킹 렌더링 위임 - 포커싱 및 선택 하이라이트 렌더링 - 손 교체 버튼 렌더링 및 처리

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen

BuildPali editor screen infrastructure: Dear ImGui BuildPaliEditorScreen, EditorUiSurface, EditorScreenId, GuiIconResources, and context menu overlays.

- `BuildPaliEditorScreen.java` — The editor screen: lays out the top bar, activity rails, docks, viewport bar and status bar, and routes mouse and keys.
- `BuildPaliModMenu.java` — Gives BuildPali's Mod Menu entry a config button that opens the editor's settings, in or out of a world.
- `BuildPaliSettingsScreen.java` — Shows the editor's settings on their own, without a world, so Mod Menu can open them from the title screen.
- `BuilderContextMenuScreen.java` — Compact, resolution-responsive 1st-person Builder Context HUD opened while holding the bound context key.
- `BuilderContextMenuWidgets.java` — Interactive widgets and live theme-token color helpers for BuilderContextMenuScreen.
- `EditorActionDispatcher.java` — Routes semantic editor action identifiers (from panels, toolbars, and tests) to state mutations and commands.
- `EditorActivityDockController.java` — Owns the activity rails, left/right dock containers, top context bar, active right-group/panel selection, and pin state.
- `EditorCameraFlightHandler.java` — 에디터 카메라 비행 및 뷰포트 자유 비행 키보드 제어 핸들러 (EditorCameraFlightHandler)
- `EditorDevReloader.java` — Captures and restores dev-environment UI reload snapshots across live hotswap screen reconstructions.
- `EditorGameMenu.java` — Vanilla owns the menu and its child screens.
- `EditorKeyDispatcher.java` — Dispatches editor keyboard shortcuts, escape priority chain, command-palette enter/tab completion, and dev reload.
- `EditorMouseGestureHandler.java` — Owns mouse gesture state for dock splitters, popup-outside clicks, viewport camera orbits, tool clicks, and picking.
- `EditorOverlayRenderer.java` — Renders editor overlay popups (including the command palette), modals, independent windows, and onboarding card.
- `EditorScreenId.java` — Authoritative registry of editor screen, tool, section, panel, popup, modal, and window IDs defined in docs/spec/GUI_SCREEN_SPEC.md.
- `EditorScreenRouter.java` — Routes screen/overlay opening, palette command execution, and semantic control text/visibility queries.
- `EditorToastsRenderer.java` — Renders transient toast notifications anchored inside the viewport's top-right edge.
- `EditorTopBarRenderer.java` — Renders the editor top bar, classic/compact header menus, centered command center pill, and right-side actions.
- `EditorUiSurface.java` — UI-library-independent surface contract implemented by BuildPaliEditorScreen.
- `GuiIconResources.java` — The editor's icons: 16x16 white line drawings (1px lines, 2px for the plain glyphs like close and check, a pixel of margin), tinted when drawn and drawn whole at 16px (#draw).
- `MainScreenCommandRouter.java` — Handles chat opening, palette command execution, and command dropdown routing for BuildPali screen.
- `SavedViewBarRenderer.java` — Owns saved-camera-view UI state and rendering (dropdown list, tab bar, overflow menu, save popup, and context menu) extracted from BuildPaliEditorScreen.
- `VersionNoticeBadge.java` — Renders the top-bar "NEW" version badge, its shimmer timer, and the update details popup.
- `WorkspaceBlockWidgets.java` — Renders workspace blocks (actions, shortcuts, material bar, tool launcher) and the viewport selection bar.
- `WorkspaceDockRenderer.java` — Renders a side dock's workspace blocks across up to three vertical split panes and optional tab stacks.
- `WorkspaceFloatingRenderer.java` — Renders floating workspace blocks and the minimize/restore strip shown when both docks are collapsed.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/activity

Package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity .

- `ActivitySidebarLayoutCalculator.java` — Calculates responsive width constraints and budget allocation for activity bars and dock panels.
- `RightActivity.java` — The right activity bar's groups: what you look at and keep - the inspector, the library, the world and its jobs, the AI.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/color

Package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color .

- `PaletteHistoryStore.java` — 커맨드 팔레트 MRU(Most Recently Used) 히스토리 저장소.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/command

Package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command .

- `CommandCenterRouter.java` — Routes Command Centre / Command Palette actions cleanly without owo-lib dependencies.
- `CommandPresetStore.java` — Stores user command presets for AXIOM OWO screen.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/dock

Package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock .

- `PanelIcons.java` — One 16px icon per panel and per work section, so a list never shows two different things with one picture: the panel dropdown, the command centre's panels and sections, the right activity bar (its group's main panel)...
- `PanelZone.java` — 에디터 주요 패널 영역 (Panel Zone) 활성 상태(Active State) 추적 및 단축키 라우팅을 위한 단위입니다.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/modal

Presents modal decisions over the editor.

- `DecisionModalScreen.java` — 재사용 가능한 2-버튼 결정 모달.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/palette

The command palette's data: everything it can find, its recent entries, and the hints under a command being typed.

- `CommandAssist.java` — What the palette says under a command being typed ("/bp edit replace gr"): the arguments still to come, the next one marked, and what is wrong with it so far - from the command tree the client has, as chat's own sugge...
- `PaletteCatalog.java` — Everything the command palette can find: quick tools, selection work sections, right panels, popups/modals/windows (by screen ID, translated label, Hangul chosung, and keywords), user aliases, and server /bp commands.
- `PaletteEntry.java` — One thing the command palette can find: an operation on the selection (opens its small window), selection work, a tool (switches it on), a panel (opens it) or a /bp command (goes into the input, for its arguments).

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/settings

What the ImGui settings window uses that is not drawing: the screen-pixel eyedropper of the colour picker.

- `ScreenColorPick.java` — The colour picker's eyedropper: armed by its button, the next left click anywhere on the editor screen takes the colour of that screen pixel instead of clicking.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state

Maintains editor selections, tools and synchronized client state.

- `AliasListStore.java` — The aliases the server says this player can run (own, shared with them, published), with their usage line - for the command palette.
- `AnimatedRebuild.java` — Animated Rebuild (Axiom's window): the selection seems to build itself block by block — bottom up, from the centre out, or at random — for recording a build.
- `AnnotationStore.java` — Annotations (Axiom's): short notes pinned to blocks, drawn floating in the world while building.
- `BasicMaskChipCodec.java` — Codec between simple block-chip masks (stone,dirt or !stone,dirt) and full BuildPali mask syntax (spec §0).
- `CapabilityState.java` — Axiom's building capabilities, toggled in the World panel.
- `ClientPermissionStore.java` — Client-side cache of the connected server's BuildPali permission summary (§9.5), populated by permissions_summary S2C packets on join, handshake, and live permission/config changes.
- `ClientProtectionStore.java` — Client-side cache for the current selection/preview box's protected-block bitset received from protection_preview S2C packets.
- `ClipboardGhostStore.java` — Thread-safe store for the ghost-block maps the server sends.
- `ClipboardHistoryStore.java` — The clipboards the server keeps for this player: their own last ones and those other players sent.
- `ControlDensity.java` — How much the editor's tools and action tiles write beside their icon; the hover tooltip always has everything.
- `CurrentMaterial.java` — The material: one pattern ("stone", "weight(3,stone),andesite") that every tool builds with.
- `EditorSelectionState.java` — 에디터 선택 영역 및 다중 선택 상태.
- `EditorSettingsState.java` — 에디터 모달 설정 및 전역 환경설정 상태.
- `EditorState.java` — 에디터 확장 기능 상태 싱글톤.
- `EditorToolInteractionState.java` — Manages viewport interaction states: mirror/symmetry, eyedropper, toasts, clipboard preview, and drag painting.
- `EditorToolState.java` — 에디터 뷰포트 도구 및 브러시/도형/클립보드 상태.
- `FavoriteBlocks.java` — The blocks marked in the block list (up to 32, newest first), kept with the settings: its favourites category.
- `FirstPersonToolMode.java` — 1st-person builder tool modes, flight speed multiplier, and hotbar preset swapper state.
- `GuiStateManager.java` — GUI 상태 관리 - 모든 GUI 상태를 중앙에서 관리
- `HistoryListStore.java` — The history view's rows as the server last sent them (core's history-list receiver calls #set): "time\twhat it did", the undo side first — most recent first — then the redo side, next first.
- `JobListStore.java` — The player's edit jobs and the server's tick time as the server last sent them (core's jobs receiver calls #set); the job monitor and the monitoring panel ask again with #requestIfStale while they are drawn.
- `MacroListStore.java` — The macros the server says this player can play, for the macro window: which there are, whose, and their steps.
- `MaskRecipe.java` — A mask put together from conditions instead of typed: groups of conditions, where a block matches when every condition of any one group holds (the mask text's | between groups, & inside one, !
- `NbtViewStore.java` — The NBT editor's target as the server last sent it (core's nbt-view receiver calls #set, on the client thread).
- `RecentBlocks.java` — The blocks used last (up to 24, newest first), kept with the settings: the first row of every block list.
- `RegistryIdStore.java` — The ids of registries the client doesn't get by itself - configured features, structures - as the server has them (vanilla's and every mod's).
- `SavedViewStore.java` — Saved views (Axiom's Views): named camera spots — where the eye was and where it looked — kept per world or server in config/buildpali/views.json.
- `SchematicListStore.java` — Thread-safe store for the schematic (blueprint) list the server pushes.
- `SelectionShapeStore.java` — The blocks of the current selection when it is not a plain box (magic select, a union of boxes, a sphere...), from the server's selection_shape payload, so the viewport can show exactly what is selected rather than it...
- `ServerLimits.java` — The connected server's limits (core EditLimits, answered to a "limits" request): the radius limits by cost, the volume, clipboard and history sizes.
- `ServerVersionStore.java` — Which BuildPali the connected server runs, and whether the editor can talk to it.
- `TabStateManager.java` — 탭 상태 관리자.
- `UpdateNotice.java` — The version of the mod worth getting: asked of the release site once at the start, or the server's own when joined.
- `VerificationStore.java` — Thread-safe store for the schematic verification data received from the server.
- `WorldRuleStore.java` — The world panel's game rules as the server last sent them (core's world-rules receiver calls #set), so its levers show where each rule stands.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tab

Manages editor tab selection and panel visibility.

- `TabManager.java` — 탭 매니저 - 브라우저 스타일 탭 UI 컨테이너 역할: - 탭 UI 렌더링 및 레이아웃 - 탭 추가/제거/전환 - 탭 드래그 & 도킹 - 탭 리사이징 - 포커싱 상태 관리 제외된 역할 (DockablePanel 또는 별도 핸들러로 분리): - 패널 내부 콘텐츠 렌더링 - 비즈니스 로직 (인벤토리, 크리에이티브 등) - 이벤트 처리 (클릭, 드래그 등 - 패널에 위임)
- `TabPanelManager.java` — 탭/패널 통합 관리 모듈 메뉴, 컨트롤 클릭, 버튼 등 모든 경로에서 동일한 탭/패널을 생성/관리

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tool

Pure UI-framework-independent tool logic extracted from editor panels and modals.

- `BrushToolLogic.java` — Pure brush configuration and command-dispatch logic independent of UI toolkit widgets.
- `FeatureToolLogic.java` — Pure command formatting for the feature placement tool.
- `GradientToolLogic.java` — Pure gradient ladder computation and command dispatch logic independent of UI widgets.
- `LastToolEdit.java` — The editor's last edit with a tool, so that a value changed in the tool's options can be applied to it ("apply to the last edit").
- `LeftToolCatalog.java` — Shallow depth-bounded (max depth <= 2) left command categories reinterpreting /bp command trees for textless icon-first GUI interaction while preserving canonical tool/action IDs.
- `MultiGradientLogic.java` — Pure multi-stop gradient ordering logic.
- `PaletteReplaceLogic.java` — Pure selection palette-counting, analogy/color-shift suggestion, and replacement execution logic.
- `QuickToolRegistry.java` — Registry of the 12 primary quick tools defined in GUI_SCREEN_SPEC.md §2.
- `SlopeToolLogic.java` — The slope tool's two points and options as the /bp generate slope line its second click sends, and as the plan its preview draws.
- `StructureToolLogic.java` — Pure command formatting for the structure placement tool.
- `TextToolLogic.java` — Pure placement execution for the 3D voxel text tool.
- `ToolIcons.java` — The one place that decides which icons16 picture a tool, brush, shape or tool value has, so a tool looks the same in every list.
- `ToolsetGridModel.java` — Pure-logic model of the mobile-app-style customizable left toolset launcher.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tutorial

The in-editor guided tutorial: its parts and steps, region callouts and per-part completion.

- `EditorTutorialManager.java` — In-editor interactive tutorial state machine with guided parts, region callouts, per-part completion tracking, and multiplayer ghost-only vs in-world apply gating (GUI_SCREEN_SPEC §9.6).

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui

Theme, scale, typography, and toast feedback helpers for the BuildPali editor UI.

- `AsyncUIDispatcher.java` — 비동기 스레드 안전 UI 디스패처 (AsyncUIDispatcher) AI 파이프라인, 스키매틱 백그라운드 IO, 비동기 스레드에서 발생하는 UI 변경 요청을 마인크래프트 Render Thread로 안전하게 배칭 전송하여 ConcurrentModificationException 및 크래시를 원천 차단한다.
- `EditorFixedColors.java` — 빌드빨리 (BuildPali) 고정 시맨틱·도메인 색상 상수 저장소 (Immutable Semantic & Domain Colors).
- `EditorFont.java` — Resolves the BuildPali editor's bundled modern UI font (buildpali:editor) or a user-loaded custom font from config/buildpali/fonts/ when the editor screen is open.
- `EditorFontHinting.java` — Which FreeType faces load their glyphs with light hinting: the ones UserFontManager opens for the editor.
- `EditorGuiScale.java` — The GUI scale the editor lays out at, independent of Minecraft's integer GUI scale.
- `EditorStyle.java` — 빌드빨리 (BuildPali) 변경 가능 테마 색상 관리기 (Mutable Theme Colors — Axiom's Style Editor).
- `EditorStyleChrome.java` — Physical-pixel primitive chrome rendering helpers backing EditorStyle.
- `GameArt.java` — The game's own art, drawn into the world panel's pictures (the cross-section and the dial): its blocks from the block atlas (animated as the game animates them), its items with the thickness of a dropped item, its mob...
- `GlyphPixelSnap.java` — Puts each glyph's top-left corner on a whole screen pixel while the editor runs at a fractional GUI scale.
- `LeverComponent.java` — An on/off lever backed by vanilla ButtonWidget: the label on the left, the state word and a switch on the right; a click (or Enter/Space) flips it.
- `PanelPositionHelper.java` — 패널 렌더링 및 이벤트 위치 동기화 유틸리티 모든 패널이 이동해도 렌더링과 클릭 이벤트가 정확하게 일치하도록 보장
- `SliceLayout.java` — The world panel's picture as data, apart from its drawing (WorldSlice) so a unit test can check it without the game: the ground, the cave carved out of it, what stands in the cave, the vines, and where each rule's thi...
- `TimeDialCanvas.java` — Pure DrawContext port of BuildPali's circular sky dial (TimeDial): noon at top, midnight at bottom, sunrise left, sunset right, plus live weather/flow corner switches and centered digital time readout with up/down ste...
- `TimeDialMath.java` — Pure text-scaling, clock formatting, and sky simulation math for the world panel's time dial display.
- `TimeDialRenderer.java` — Sky palette and 2D primitive renderer for TimeDialCanvas and WorldSliceCanvas.
- `ToastNotificationManager.java` — 큐 기반 고성능 토스트 알림 관리자 (Toast Notification Manager).
- `UIAnimationManager.java` — UI 애니메이션 관리 모듈 Axiom 스타일의 부드러운 애니메이션 구현
- `UIFeedbackRenderer.java` — UI 피드백 렌더링 모듈 (로딩, 진행, 알림) Axiom 스타일의 세련된 피드백 시스템
- `UIResponsiveManager.java` — UI 반응형 디자인 및 접근성 관리 모듈 Axiom 스타일의 반응형 레이아웃 및 접근성 구현
- `UIThemeManager.java` — 빌드빨리 (BuildPali) UI 테마 및 색상 브리지 모듈.
- `UserFontManager.java` — Discovers and loads user-provided .ttf/.otf fonts from config/buildpali/fonts/ at runtime for both the editor UI and the Text tool.
- `ViewportRenderer.java` — 브라우저 탭 스타일 Viewport 렌더링 헬퍼 모든 패널에서 일관된 스크롤바와 Viewport를 제공
- `WidgetTooltipManager.java` — 위젯 툴팁 관리자 - 마우스 오버 시 도움말 표시 Axiom 스타일의 일관된 툴팁 구현
- `WorldSliceCanvas.java` — Pure DrawContext port of BuildPali's interactive World cross-section diorama (WorldSlice): 8x20 block cross-section (128x320 px + 11 px caption) rendered using authentic Minecraft block/entity/HUD art inside an offscr...

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util

Resolves key combinations and editor input preferences.

- `BuildPaliKeybindingManager.java` — Editor shortcuts, each with a primary and a secondary key (Ctrl/Shift/Alt chords) and a scope that limits conflict checks.
- `GuiText.java` — GUI text whose translation formats numbers: %d, %,d (1,000,000 or configured notation), %.1f.
- `KeyComboParser.java` — Parses human-readable keybind combo strings (e.g.
- `KeymapPresetManager.java` — The control schemes, each with its keys and its mouse buttons, and the user's own saved key set.
- `LargeNumberFormatter.java` — Formats counts, volumes, and large numbers according to configurable notation preferences.
- `MirrorModeManager.java` — The editor's symmetry: tells the server which axes are mirrored, into how many slices the circle is divided and where the middle is.
- `ModuleAvailabilityRegistry.java` — 런타임에 어떤 BuildPali 선택적 모듈이 로드되어 있는지 확인하는 레지스트리.
- `ServerResponseParser.java` — BuildPali 서버 응답 메시지 파싱.
- `ToolPresetManager.java` — : 도구 프리셋 관리자.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing

Runs editor regression cases and diagnostics inside the Fabric development client.

- `EditorInteractionTestHarness.java` — In-game editor regression harness: orchestrates world open, setup, tick phases, region queries, and shutdown.
- `HarnessCaseRunner.java` — Steps through queued editor harness cases with chunk readiness checks, snapshots, server barriers, diffs, and undo.
- `HarnessChunks.java` — Generates and holds the chunks of every queued case region before the first case, so a slow machine's world generation does not happen inside a case (on a CI runner a region still generating read as void_air and its e...
- `HarnessCommandAudit.java` — Runs every /bp command family once in an isolated spot west of the case grid and clears its blocks afterwards.
- `HarnessFiles.java` — Editor harness helpers.
- `HarnessLight.java` — Editor harness helpers.
- `HarnessPairClient.java` — One of two editors on a dedicated server, led by tools/checks/two_editors.py: each line it gets on a local port is one step, answered with one line.
- `HarnessPlayer.java` — Editor harness helpers.
- `HarnessRegistry.java` — Central case registry, level classification, and deterministic execution order for EditorInteractionTestHarness.
- `HarnessReportWriter.java` — Formats and writes the regression report and closing screenshot, then transitions the harness to EditorInteractionTestHarness.Phase#QUIT.
- `HarnessUi.java` — Editor harness helpers: screen-ID-based UI control, screenshots, matrices, and chat capture.
- `HarnessWorld.java` — Editor harness helpers.
- `LayoutAudit.java` — -PeditorTestFlag=layout: opens each editor panel, tool, popup, modal, and window at several window sizes and GUI scales, checking region bounds, viewport preservation, and overlap via EditorUiSurface, and content that...
- `LayoutStates.java` — Every dock panel in each state it can be in (empty, filled, busy, failed, all options), for the layout audit to photograph.
- `MinecraftTestHarnessRunner.java` — Automated in-game test harness runner (-Dbuildpali.testHarness=true).

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/bench

In-game bulk edit speed benchmark harness and ETA/world sampling helpers.

- `BenchLightProbe.java` — Splits the light part of a speed-bench step into its pieces: when the light engine's task queue filled and emptied, when it stopped having updates, and how much CPU the worker threads (where light runs) and the server...
- `BenchPacketBytes.java` — Counts the bytes the server sends to players while the speed bench measures, by encoding each play packet with the game's own codec: the integrated server's local connection never encodes, so this is the size a real c...
- `BenchmarkEtaTracker.java` — Tracks action bar progress messages and calculates ETA accuracy metrics during benchmarks.
- `BenchmarkStepPlanner.java` — Plans benchmark test boxes, engines, steps, and chunk forceload ranges.
- `BenchmarkWorldSampler.java` — Handles sampling and block verification in the world during edit speed benchmarks.
- `EditSpeedBenchmark.java` — Integrated server benchmark execution coordinator.
- `EditSpeedBenchmarkReport.java` — 벤치마크 결과 레포트 생성 및 파일 출력 유틸리티.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/cases/core

Core edit, selection, history, pattern/mask, lighting, and block face-table regression cases.

- `EditCases.java` — Editor harness cases: Region edits (set, replace, fills, paste order), shapes, physics and light.
- `FaceTableCases.java` — Editor harness cases: the block face table measured from the vanilla pack, and the server colour tables built from it.
- `HistoryCases.java` — Editor harness cases: Undo, redo and the history commands.
- `LightFillCases.java` — Editor harness cases: section-aligned fills, their undo, and the light they leave (fast build vs vanilla).
- `LightPlacementCases.java` — Editor harness case for light placement against the game's real light: no dark floor cell left, light as vanilla's.
- `MultiPlayerCases.java` — Editor harness cases: an edit while its player goes to another dimension, and the undo asked for from there.
- `PatternMaskCases.java` — Editor harness cases: Pattern and mask syntax, FAWE extensions included.
- `SameBlockCases.java` — Editor harness case: cells written again with the block another builder had put there stay when that one undoes, by every route an edit is written.
- `SelectionCases.java` — Editor harness cases: selection commands (set, walls, stack, move, expand, clone) and gizmo rotate, flip, extrude, drag.
- `SelectionViewportCases.java` — Editor harness cases: viewport reach and cursor ray, editor camera, magic/lasso/freehand selection, ring rotate, builder ghosts.
- `VanillaParityCases.java` — Editor harness case: a row of edits against the game's own /fill, cell by cell, and their undo and redo.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/cases/system

Command tree, alias, permission, chunk, utility/world panel, mod compatibility, and MCP regression cases.

- `AiRunnerCases.java` — The AI command runner, fed commands without a model, reports a failed command as failed and waits for its edits.
- `AliasArgCases.java` — Alias arguments, run as the player types them: the same alias the same both ways (/bp name and /name), defaults, name=value, the errors naming the missing or wrong argument with the usage line, $pos, and the suggestio...
- `AxiomCompareCases.java` — How Axiom picks blocks by colour, measured from the outside when it is in the run (no region is edited): its public colour map (BlockColourMap.getLab, getNearestLab[N]) is called and only its answers are looked at.
- `BlockEntityPolicyCases.java` — The block-entity policy on each write path (paste, set with NBT from chat and the GUI, the NBT panel, undo) for each actor (operator, player without the node, AI): a sign's click command and a command block's command...
- `ChatVariableCases.java` — Variables in the real chat box and the editor's palette: which words are red, what completion offers after a $name, and that the typed line runs with the values.
- `ChunkLoadCases.java` — Chunks while an edit runs: the player teleported to ground never visited gets its chunk about as soon with a big edit running as with none (the edit's writes took the whole tick, and the server's chunk work between ti...
- `CommandCases.java` — Editor harness cases: The command tree: every GUI button's command parses, refusals, and help covering every command.
- `CommandRootCases.java` — The aliases mounted as root commands: each name tried once (each preset is listed under two owners, and was tried twice), and all of them again in the dispatcher a /reload makes (one record of what was ours, shared by...
- `DocTreeCases.java` — Every /bp command path the server really has, written to command-tree.txt in the run dir ("bp edit set " a line): what the docs' commands and the tree's structure rules are checked against (a literal registered from a...
- `GoldenRunCases.java` — Scores the golden set by running each saved model reply in the world its case describes and reading the AI runner's result: a reply counts when every command it ran succeeded, not when its text matches a form.
- `LandProtectionCases.java` — Edits on a server with a land protection mod (this case plays the mod, through the Common Protection API): with no setting changed, somebody else's land is left alone and the rest is edited, counted and undone.
- `MacroCases.java` — Editor harness cases: a macro keeps what is typed, plays it in order as one edit, and its steps change places by command and by dragging.
- `McpCases.java` — Harness cases for outside programs over MCP in the real game: a proposal's ghost, apply and reject, and what each level of a key lets the program do.
- `ModBlockCases.java` — Editor harness cases: block picking with another mod's blocks loaded, plus UI font and icon checks and text benchmarks.
- `PermissionCases.java` — BuildPali's permission checks as a permission mod answers them (this case plays the mod, through the Fabric Permissions API's check event): a node denied is denied to an operator too and its command refused; a node gr...
- `ResourcePackCases.java` — The face table and the player's colour table under a resource pack: a small pack written for the run (stone a flat red 16px, dirt a flat blue 32px, oak planks 64px stripes, red wool painted blue) is turned on, and the...
- `ServerBuildCases.java` — Editor harness cases: a command block's and a function's /bp builds without a player, and its count reaches a score.
- `UtilCases.java` — Editor harness cases: Util and sys commands, jobs, world rules and sync.
- `UtilWorldPanelCases.java` — World properties panel, sky clock, bed/farm/mob detail, and block rule cases (migrated off owo-lib).
- `VanillaRunCases.java` — Editor harness cases: /bp run undoes what the game's own commands change, blocks, chests and entities.
- `WorldRelightCase.java` — Exercises a full lighting pass on a loaded End chunk from a command source with no player selection.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/cases/tools

Brush, tool, tool-sweep, generator/maze, schematic, clipboard, and format regression cases.

- `BrushCases.java` — Editor harness cases: Brushes: shapes, masks, smoothing, blend, script and procedural brushes.
- `ClipboardCases.java` — Editor harness cases: Clipboard copy/paste, transforms and clipboard history.
- `EntityCases.java` — Editor harness cases: entities copied, turned, pasted, removed and undone along with the blocks.
- `FormatCases.java` — Blueprint formats (regions 249-252): core's vanilla structure .nbt keeps a copy's shape and is the game's own format both ways, and the 3D I/O module reads Litematica's bit array, a value split over two longs included.
- `GenCases.java` — Editor harness cases: Generators (vanilla features, ores, recipes, terrain) and the biome panel.
- `GenMazeCases.java` — Editor harness cases: maze generation in shapes, levels and masks, a preview that is the real maze, solution paths and materials.
- `LastToolEditCases.java` — Editor harness cases: a changed tool value applied to the last edit, and when that is refused or not offered.
- `ObjectCases.java` — Editor harness cases: what an object command must leave alone, in another dimension and where the world changed.
- `PathCases.java` — Editor harness cases: the flat path, on the ground, smoothed and with a gradient along it.
- `SchemCases.java` — Editor harness cases: schematics and their browser, WorldEdit interop, block entities, NBT, objects and display entities.
- `SlopeCases.java` — Editor harness cases: the slope between two points, by its command and with the mouse.
- `SymmetryCases.java` — Editor harness cases: blocks with a direction in the slices of the symmetry, its ghost against what is placed, and its number in the panel.
- `ToolCases.java` — Editor harness cases: Bound tools, far clicks, wand and the tool panel.
- `ToolSweepCases.java` — Editor harness cases: every tool-row tool picked and used by mouse alone, and its exact result checked against a twin.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/cases/ui

ImGui UI panel, modal, style editor, mouse, keyboard, and client-state regression cases.

- `ClientStateCases.java` — Editor harness cases: Chat feedback, client-side editor state and the server's capability answers.
- `KeyCases.java` — The editor's keys, pressed and released through Minecraft's own keyboard handler (key events, as the keyboard sends them), each checked for what it should do: undo and redo put the blocks back and forth, copy / cut /...
- `MouseCases.java` — Editor harness cases driven by real mouse events: box selection, gizmo faces, arrows and rings, brush strokes, shape clicks.
- `UiCases.java` — Editor harness cases: Editor UI panels, modals, settings, keys, window resize, palette, hotbar history, annotations.
- `UiPanelCases.java` — Editor harness cases: every panel and modal opens, window stacking and Escape, permission locks, docks and bars on small screens.
- `UiSettingsStyleCases.java` — Mask, saved view, annotation, palette, rebuild, theme style, hotkeys, and settings cases.
- `UiToolsPaletteCases.java` — Tool row, feature/structure/text tools, command palette, pattern bar, splitter, and responsive layout cases.
- `VersionCases.java` — Editor harness cases: the server's version reaches the client, a server that speaks another format locks only the editor, and the label for a version worth getting shows, opens and is skipped.
- `WindowValueCases.java` — Editor harness cases: a block picked, changed and mixed in the material window, and each window opens on the value its dock, brush or block has now, and writes it back to the same place.

## gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/vlm

Reference images (dropped files or viewport snapshots) attached to AI requests for vision-model build analysis.

- `VlmImageAttachmentManager.java` — Manages reference image attachments (external drag-and-drop or in-game viewport snapshots) for Vision-Language Model (VLM) architectural analysis and visual critic loops.

## gui/mod-fabric-1_21_1/src/client/resources

- `buildpali-gui.accessors.mixins.json` — Mixin configuration of the module: which mixin classes apply on which side.
- `buildpali-gui.client.mixins.json` — Mixin configuration of the module: which mixin classes apply on which side.

## gui/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric

Development launch support for the Fabric dev runs (other modules' run tasks use it as their main class).

- `LauncherWrapper.java` — Dev-run main class that expands Gradle's pathing-jar classpath into real entries before handing over to Fabric's Knot launcher.

## gui/mod-fabric-1_21_1/src/main/resources

- `fabric.mod.json` — Fabric metadata of the module: id, version, entry points, mixin configs and dependencies.

## gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali-gui

- `icon.png` — The mod icon the Fabric mod list shows for the module whose asset namespace holds it.

## gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/bench

- `latin_font_symbols.txt` — The symbols that passed: the only non-ASCII glyphs UI text may use (checkUiSymbols).
- `surface-labels.txt` — Human judgements of block surfaces used to score the surface-colour heuristics in the harness.
- `symbols.txt` — Symbols the UI symbol check measures against the game font (which ones render at scale 1).

## gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/font

- `editor.json` — Font definition that binds the editor's TTF font to the game's font system.
- `suit_license.txt` — License of the bundled SUIT font (SIL Open Font License).
- `suit_medium.ttf` — The editor's bundled UI font (SUIT), used by the ImGui editor at fractional scales.

## gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/lang

- `en_us.json` — English UI and chat strings of the module whose asset namespace holds it (the key source every other language follows).
- `ko_kr.json` — Korean UI and chat strings of the module whose asset namespace holds it.

## gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/textures/gui/icons

- `action_biome.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_builder.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_clear_query.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_fill.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_form_inputs.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_generated.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_indent.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_option_bullet.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_overlay.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_radius.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_record.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_retry.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_set.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `action_terraform.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `ai_sparkle.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `air_mask.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `axis_x.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `axis_y.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `axis_z.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `book.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `brush_sculpt.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `category_blocks.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `category_colors.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `category_nature.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `category_redstone.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `check.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `checkbox_off.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `checkbox_on.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `close.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `copy.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `cube.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `cylinder.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `diamond.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `dropdown.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `file.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `flat_slab.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `gift.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `history_clock.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `lightning.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `lock.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `mountain.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `package.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `play.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `save.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `scenario.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `search.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `selection_box.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `shape_cone.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `shape_dome.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `shape_pyramid.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `shape_torus.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `sort.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `sphere.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `sprout.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `star.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `stone_mask.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `style1_box.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `style1_brush.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `style1_sphere.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `style1_wand.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `style3_box.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `style3_brush.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `style3_sphere.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `style3_wand.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `swap.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `target.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `tools.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `trash.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `wand_magic.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.
- `water.png` — Larger editor icons for actions, categories, shapes and theme styles, looked up by name in `GuiIconResources`.

## gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/textures/gui/icons16

- `action_radius.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `air.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `alert_block.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `arch.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `armor_stand.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `arrow_down.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `arrow_up.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `axis_x.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `axis_y.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `axis_z.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `back.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `biome.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `blend.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `block.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `block_pause.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `block_to_block.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `blocks.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `brush.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `camera.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `catenary.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `cave.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `center.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chat.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chat_hammer.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chat_new.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `check.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `checkerboard.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chest.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chevron_left.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chevron_right.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chevrons_left.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chevrons_right.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `chunk.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `circle.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `close.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `code.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `command.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `cone.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `connect.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `contract.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `copy.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `cracked_block.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `cube.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `curved_arrow_block.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `cut.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `cylinder.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `deform.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `deselect.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `disconnect.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `display.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `distort.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `dome.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `drain.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `droplet.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `edit.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `ellipsoid.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `equalize.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `erosion.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `expand.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `export.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `extend_both.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `extrude.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `eye.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `eyedropper.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `faces.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `facing_dir.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `fall.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `fill.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `fill_box.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `fillgaps.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `filter.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `filter_color.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `flatten.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `flip.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `flower.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `folder.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `format_code.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `fps.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `frame.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `freehand.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `ghost.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `globe.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `gradient.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `gravity.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `grid.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `grow.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `half_slab.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `heightmap.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `help.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `history.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `hollow.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `house.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `image.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `info.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `inset.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `intersect.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `keyboard.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `lasso.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `lay.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `layers.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `light_bulb.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `line.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `list_view.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `lock.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `lower.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `magic.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `marquee.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `mask.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `maze.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `melt.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `minus.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `monitoring.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `mountain.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `mouse_left.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `mouse_middle.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `mouse_right.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `mouse_wheel.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `move.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `naturalize.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `noise.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `normalize.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `ore.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `outline.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `outset.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `package.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `palette.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `particle_spray.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `paste.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `path.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pause.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pencil.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `person.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pillar.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pin.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `place.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `play.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `plus.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pose_run.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pose_salute.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pose_sit.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pose_stand.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pour_bucket.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `pyramid.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `raise.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `record.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `recursive.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `redo.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `refresh.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `regen.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `region.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `removemobs.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `replace.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `replace_one.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `roller.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `roller_swap.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `rotate.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `roughen.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `rule_growth.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `rule_mobs.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `ruler.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `save.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `scatter.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `script.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `sculpt.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `search.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `selection.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `selection_new.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `settings.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `shade.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `shape.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `shapes.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `shatter.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `sign.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `smooth.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `snow_drift.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `snowflake.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `solid.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `sparkles.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `spawn.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `speed_block.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `sphere.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `spiral.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `spline.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `spray.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `stack.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `star.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `step_forward.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `stop.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `strokes.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `subtract.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `sun.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `surface.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `swap.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `sweep.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `sword.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `tag.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `target_ray.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `terrain_noise.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `text.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `thaw.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `tools.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `torus.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `trash.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `tree.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `undo.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `union.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `unlock.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `wall.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `wall_pass_arrow.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `warning.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `waterlog.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `wave_smooth.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `wedge.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `weld.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.
- `winged_block.png` — The editor's 16x16 line icons (tools, actions, panels), one per name `GuiIconResources.icon16` asks for.

## gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/textures/gui/modules

- `3dio.png` — Module badges the editor shows per installed module; `_gray` is the badge of a module that is absent.
- `3dio_gray.png` — Module badges the editor shows per installed module; `_gray` is the badge of a module that is absent.
- `ai.png` — Module badges the editor shows per installed module; `_gray` is the badge of a module that is absent.
- `ai_gray.png` — Module badges the editor shows per installed module; `_gray` is the badge of a module that is absent.
- `core.png` — Module badges the editor shows per installed module; `_gray` is the badge of a module that is absent.
- `core_gray.png` — Module badges the editor shows per installed module; `_gray` is the badge of a module that is absent.
- `terrain.png` — Module badges the editor shows per installed module; `_gray` is the badge of a module that is absent.
- `terrain_gray.png` — Module badges the editor shows per installed module; `_gray` is the badge of a module that is absent.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui

- `FirstPersonBuilderModeTest.java` — Checks builder mode: tool cycling, flight speed limits, capability tags, and shortcuts that avoid vanilla keys.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/integration

- `CoreEditorViewTest.java` — What the server sends about the selection, against a box being dragged in the editor.
- `EditCommandHelperTest.java` — Pins that patterns the editor writes from a list of blocks are in the form /bp takes, not WorldEdit's percent form.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client

- `GuiLangKeysTest.java` — Every key the GUI asks for by name is in both language files.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ai

- `AiModelDiscoveryClientUnquoteTest.java` — Checks that a model name quoted as a command argument loses its quotes before Ollama sees it; plain names are trimmed.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ai/project

- `AiProjectManagerTest.java` — Checks the AI project lifecycle: default project, creating projects, sessions and objects, and a save/reload round trip.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/autocomplete

- `BiomeAutocompleteTest.java` — Checks biome name suggestions: empty, partial and unknown queries, short and grouped lists, known-biome checks and cache reset.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/chat

- `OmniChatTest.java` — Unit tests for OmniChat message parsing, bounded room storage, unread tracking, input history, and disconnect reset.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/creative

- `BlockHistoryManagerTest.java` — Checks the recently and most used block lists that the block picker builds from recorded block use.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/dock

- `DockLayoutStoreTest.java` — Checks that dock layouts save and restore their tab state and that stored panel type names parse back.
- `DockZoneManagerTest.java` — Checks which dock zone a screen point falls in, cycling between zones in both directions, and the default panel placement.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/focus

- `FocusManagerTest.java` — Checks the focused editor zone, its change listener, and the shortcuts that move focus between zones.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/gizmo

- `DisplayModelBoxTest.java` — DisplayModelBox: the preview of a one-way size change leaves the far face where it is.
- `EntityGizmoMathTest.java` — Checks entity gizmo steps under modifier keys, snapping of positions and angles, and locale-independent number formatting.
- `StackCountTest.java` — Checks how many copies a stack drag makes: none for a nudge, rounding to the nearest selection length, one per block for 1x1.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui

- `EditorFontCoverageTest.java` — Pins that the built-in editor font can draw every character of the editor's own text; a missing one shows as a question mark.
- `EditorWorkspaceLayoutTest.java` — Checks the workspace layout: floating and detached blocks, defaults, moving tool options, JSON round trip, icons.
- `IconSizeTest.java` — Checks that icons keep whole pixels, and a readable share of their button, at the scale each common screen gets.
- `ImGuiFontRangesTest.java` — Checks that text seen at runtime adds extended Hangul glyph ranges to the ImGui font and that adjacent ranges merge.
- `ImGuiLayoutStateTest.java` — Checks dock slide animation speed, dock width clamping, and collapsing one dock when the screen is narrow.
- `ImGuiWindowManagerTest.java` — Checks ImGui window management: popup/modal replacement, kept placement, cascading and clamping, Escape order, session restore.
- `WorkspaceLayoutHistoryTest.java` — Checks bounded undo/redo history for workspace layout JSON snapshots, deduplication, and redo clearing.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels

- `ImGuiStatusBarTest.java` — Checks which widgets of the bottom bar stay when it gets narrower.
- `SliderRestTest.java` — Checks that a drag rests on its marks, is never thrown forward or back, and is at the mouse again away from them.
- `WrappedTextTest.java` — Checks that a text is broken into lines of its width with every character kept, at words and joints where it can.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input

- `InputGateTest.java` — Checks that harness input can reach screens without releasing the real cursor gate.
- `SelectionModeResolverTest.java` — Checks temporary Shift/Alt/Shift+Alt selection combine overrides and viewport USE chord exclusion.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/panel/properties

- `ItemPropertyValidatorTest.java` — Checks validation of item display names, lore, NBT, count and durability before an item edit is sent.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/pattern

- `BlockPatternModelShareTest.java` — The pattern bar's arithmetic: shares as percent or whole numbers, added, typed, locked, written out.
- `BlockStateTextTest.java` — One block as text: its id, its states changed one at a time, and lists of blocks added to and taken from.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render

- `MazeSettingsTest.java` — The maze panel's settings against the maze generator: it offered hexagons and triangles, which no maze has.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen

- `EditorScreenIdTest.java` — Checks that every right panel has a group and every overlay screen ID has a lang key, round-trips, and is registered.
- `ModalUxLogicTest.java` — Checks logic behind several modals: line clipping, deform assignment parsing, cheat-sheet combos, settings search and gradients.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/activity

- `ActivitySidebarLayoutCalculatorTest.java` — Checks that a viewport too small for both docks hides them instead of squeezing them below their minimum width.
- `RightActivityTest.java` — Checks that the right inspector has five tabs and that every panel type routes to its activity group.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/palette

- `PaletteCatalogRecentTest.java` — Checks the command palette's recent list: stable IDs across languages, legacy fallbacks, dropped unresolved entries and the cap.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state

- `BasicMaskChipCodecTest.java` — Checks that simple include/exclude block masks become chips and back, while complex mask syntax is left to advanced mode.
- `ClientPermissionStoreTest.java` — Checks client permission state: allow-all before the server summary, strict map after, required nodes, snapshot and restore.
- `ClientProtectionStoreTest.java` — A selection the server has not answered for is never taken for free land, and is asked for again soon.
- `ClipboardGhostStoreTest.java` — Checks the clipboard ghost preview store: defensive copies, clipboard kept apart from drag previews, null input and clearing.
- `ClipboardHistoryStoreTest.java` — Checks that the server's clipboard history rows show newest first with their slots and that bad rows are skipped.
- `ControlDensityTest.java` — Checks the three display densities, the command a tooltip names, and the key shown after a tool's or action's name.
- `EditorSettingsTickBudgetTest.java` — Checks that the editor's settings show and restore the same edit tick budget default the server starts from.
- `MaskRecipeTest.java` — The mask builder's recipe: conditions to mask text and back.
- `RecentBlocksTest.java` — The blocks used last: newest first, each once, blocks only, and no shuffling while a mix is being adjusted.
- `SavedViewStoreTest.java` — Checks saved camera views: reordering tabs and keeping symmetry and slice height, with defaults for old saves.
- `UpdateNoticeTest.java` — Which version the editor's label recommends, and what is read from the release site's answer.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tool

- `LeftToolCatalogCommandHintTest.java` — Verifies the client tool catalog's command hints against docs/spec/command-tree.txt, ensures canonical erode naming, and checks that palette keyword lang keys match lowercased EditorScreenId IDs.
- `SlopeToolLogicTest.java` — The ground block a click of the slope tool means, also where there is no ground at all.
- `ToolIconsTest.java` — Checks that every tool, brush, shape and screen asks for a picture that exists, and that one list never repeats a picture.
- `ToolsetGridModelTest.java` — Checks the toolset grid: every tool once by default, folder identity and depth, JSON round trip and recent tools.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tutorial

- `EditorTutorialManagerTest.java` — Checks tutorial parts, steps and lang keys, progress and reset, and world changes that respect permissions.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui

- `EditorFontHintingTest.java` — Checks that the editor font gets light hinting on faces it opened, replacing another target and leaving other faces alone.
- `EditorGuiScaleTest.java` — Checks editor GUI scale steps, clamping and labels, and the integer/even fallback for bitmap and Unicode fonts.
- `EditorStyleTest.java` — Checks editor theme presets: export/import round trip, rejecting bad imports, colour maths, WCAG contrast, per-preset colours.
- `GlyphPixelSnapTest.java` — Checks that text at fractional GUI scales lands on whole pixels, moves a line as one, and leaves whole scales unchanged.
- `SliceLayoutTest.java` — The world panel's picture as data: the unit level, no game.
- `ToastNotificationManagerTest.java` — Checks toast notifications: queueing, concurrent limit, lifecycle and fade, and their size on small and large screens.

## gui/mod-fabric-1_21_1/src/test/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util

- `BuildPaliKeybindingManagerTest.java` — Checks keybinding presets, rebinding and unbinding, conflict detection, secondary keys, custom slots and DTO round trips.

## gui/mod-forge-1_21_1

- `build.gradle.kts` — Skeleton build of the GUI Forge 1.21.1 port; not a supported target yet.
- `gradle.properties` — Gradle properties of the module that override the root gradle.properties for this module only.
