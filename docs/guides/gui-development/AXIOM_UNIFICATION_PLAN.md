# BuildPali GUI — AXIOM 스타일 통합 로드맵

> 작성일: 2026-07-02
> 선행 문서: [`OWO_MIGRATION_PLAN.md`](./OWO_MIGRATION_PLAN.md) (Phase 1-2 완료)
> 이 문서: **4중 GUI 정리 + Phase 3-5 완성 + AXIOM 인터랙션 확산** 계획

---

## 배경 — 발견된 현 상태 (2026-07-02 조사)

### 4중 GUI 병존 상태
`OWO_MIGRATION_PLAN.md` 작성 시점 이후 신규 화면이 추가되며 **네 개의 메인 GUI 시스템이 병존**하고 있음:

| 우선순위 | 클래스 | 실제 진입점 | 상태 |
|---|---|---|---|
| 🥇 **마스터** | `BuildPaliOwoMainScreen` | `GuiManager.toggleGui()` — **B키** (`GuiEventHandler`) | 최신, BaseOwoScreen 기반 |
| 🥈 **서브 위성** | `Owo*Screen` 11개 (`owo/` 하위) | `BuildPaliGuiScreen` 툴바 + `BuildPaliCommandScreen` | 활성, owo-lib 컴포넌트 |
| ⚠️ **레거시 프레임** | `BuildPaliGuiScreen` + `DockablePanel` | `ToolHotbarBinding`, `BuildPaliGuiClientMod` **G키** | 하위 호환용 (문서 명시) |
| 🗑️ **완전 데드** | `MainGuiScreen` (+ `BasePanel` + `panels/*Panel` 15개) | `BuildPaliCommandScreen:868` 단 한 곳 | 미사용, 제거 대상 |

### 심각한 키 바인딩 충돌
두 클라이언트 초기화자가 **같은 키를 서로 다른 액션에 이중 바인딩**:

| 키 | `GuiEventHandler` (신형) | `BuildPaliGuiClientMod` (레거시) | 실제 동작 |
|---|---|---|---|
| **B** | GUI 열기 (`toggleGui`) | Sculpt 모드 토글 | 두 액션 동시 실행 🔥 |
| **G** | Face Grab (Selection AXIOM 기능) | `BuildPaliGuiScreen` 열기 | 두 액션 동시 실행 🔥 |

→ 사용자가 B키를 누르면 GUI가 열리는 **동시에** Sculpt가 토글되는 버그. G키도 마찬가지.

### AXIOM 인프라 (이미 완비된 컴포넌트)
| 컴포넌트 | 역할 | 상태 |
|---|---|---|
| `EditorState` | 중앙 편집기 상태 (activeTool, shapePreviewActive, brushActive, mirror, eyedropper, ...) | ✅ 완비 |
| `GhostBlockRenderer` | 3D 고스트 프리뷰 (도형/붙여넣기) | ✅ Shape/Clipboard 연동 |
| `SculptModeHandler` | 연속 스컬프팅 (마우스 홀드) | ✅ Brush 연동 |
| `SelectionGrabHandler` | Face grab 지오메트리 (G키) | ✅ Selection에 이미 존재 |
| `SelectionGizmoRenderer` | 선택 박스 gizmo | ✅ 활성 |
| `ClickInteractionHandler` | 스포이드, Click-replace | ✅ 완비 |
| `SculptPreviewRenderer` | 스컬프트 크로스헤어 원 | ✅ 활성 |
| `BrushCircleRenderer` | 브러시 반경 원 | ✅ 활성 |
| `MirrorModeManager` | X/Y/Z 대칭 빌딩 | ✅ 인프라 존재 |

즉 AXIOM **인프라는 이미 대부분 갖춰져 있음**. 남은 일은 (a) 4중 GUI를 정리해 하나의 진입점으로 통일하고 (b) 아직 AXIOM 스타일이 아닌 섹션들을 인프라와 연결하는 것.

---

## 섹션별 AXIOM 적합도 매트릭스

| 섹션 | 공간 상호작용? | 현재 AXIOM 스타일? | 목표 |
|---|---|---|---|
| **Shape** | ✅ 배치 | ✅ 완전 (프리뷰 + 좌클릭) | 유지 |
| **Clipboard** | ✅ 배치 | ✅ 부분 (paste preview) | Rotate/Flip에도 실시간 프리뷰 추가 |
| **Selection** | ✅ 영역 지정 | ⚠️ Face grab만 (G키) | **Pos1/Pos2 크로스헤어 프리뷰 추가** |
| **Brush** | ✅ 페인팅 | ⚠️ Sculpt 존재 | 브러시 스트로크 프리뷰 통합 |
| **Terrain** | ✅ 지형 변형 | ⚠️ 명령만 | Mesh deform 크로스헤어 프리뷰 |
| **Generate** | ✅ 생성 | ❌ | 트리/광석 배치 프리뷰 |
| **Biome** | ✅ 페인팅 | ❌ | 바이옴 페인트 크로스헤어 |
| **Operations** | ❌ 커맨드 팔레트 | — | AXIOM 무관, UI 폼만 |
| **Mask** | ❌ 표현식 | — | AXIOM 무관 |
| **Pattern** | ❌ 팔레트 | — | AXIOM 무관 |
| **History** | ❌ 타임라인 | — | AXIOM 무관 |
| **IO** | ❌ 파일 | — | AXIOM 무관 |
| **AI** | ❌ 프롬프트 | — | AXIOM 무관 |
| **Settings** | ❌ 설정 | — | AXIOM 무관 |
| **RegionInfo** | ❌ 정보 표시 | — | HUD 오버레이로 이동 (Phase 5) |

**공간 도구 7개**만 AXIOM 대상. 나머지 8개는 데이터/설정/폼이므로 인터랙션 스타일 통일 불필요 (같은 owo-lib 컴포넌트 스타일만 유지).

---

## 실행 계획

### Phase A — 4중 GUI 정리 (이번 스프린트)

#### A-1: 키 바인딩 충돌 해결 ✅ 완료 예정 (이번 세션)
- `BuildPaliGuiClientMod`의 `openGuiKey`(G→BuildPaliGuiScreen), `sculptKey`(B→Sculpt) 삭제
- Sculpt 토글은 `GuiEventHandler`로 이관하여 새 키 할당 (예: `Alt+B` 또는 `V`)
- 결과: B키는 오직 `BuildPaliOwoMainScreen` 진입, G키는 오직 Face Grab

#### A-2: MainGuiScreen 완전 삭제 ✅ 완료 예정 (이번 세션)
삭제 파일:
- `gui/MainGuiScreen.java`
- `gui/BasePanel.java`
- `gui/panels/*Panel.java` (15개: Ai/Biome/Brush/Clipboard/Generate/History/Io/Mask/Operations/Pattern/RegionInfo/Selection/Settings/Shape/Terrain)

수정 파일:
- `BuildPaliCommandScreen:868` — `new MainGuiScreen(...)` → `GuiManager.getInstance().openMainGui()` 로 교체
- `gui/package-info.java` — MainGuiScreen 언급 제거

#### A-3: `BuildPaliGuiScreen` + `DockablePanel` 폐기 (별도 세션)
- `ToolHotbarBinding`의 `new BuildPaliGuiScreen()` 참조 → `BuildPaliOwoMainScreen` 교체
- `BuildPaliGuiClientMod`의 `guiOpen`/`onClientTick` 잔여 로직 제거
- `DockablePanel` (2103줄) 삭제 — owo-lib 대응 컴포넌트가 완성된 후
- `WorldEditorPanelRenderer` 파사드 삭제 — DockablePanel 유일 소비자였음

**주의**: `BuildPaliGuiScreen`은 최근 리팩터링(2026-07-02) 대상이었던 `WorldEditorPanelRenderer`의 유일한 실사용자이므로, 이 폐기가 완료되면 `renderer/section/*`도 함께 제거 가능.

---

### Phase B — owo-lib 컴포넌트 통합 (Phase 3-4 완성)

#### B-1: `BuildPaliOwoMainScreen`에 모든 도구 탭 통합
현재 `Owo*Screen`들은 각각 **독립 오버레이 스크린**. 이를 `BuildPaliOwoMainScreen` 내부의 **탭/사이드바 컴포넌트**로 흡수하여 화면 전환 없이 도구 간 이동 가능하게.

- `BuildPaliOwoMainScreen`에 `TabbedContainer` 도입
- 각 `Owo*Screen`의 owo-lib 컴포넌트 트리를 `Component`로 추출 (스크린 껍데기 분리)
- 활성 도구 상태는 `EditorState.activeTool`이 이미 관리 중이므로 그대로 연동

#### B-2: `EditorRadialScreen` 정비
- R키 라디얼 메뉴는 이미 존재. Phase 5의 "라디얼 메뉴" 요구사항 충족.
- 메인 스크린에서 개별 도구 열기 → 라디얼 메뉴에서 빠른 전환 두 UX 병존.

---

### Phase C — AXIOM 인터랙션 확산 (Phase 5)

#### C-1: SelectionSection AXIOM 강화 (이번 세션 목표)
현재 `SelectionSectionRenderer`는 WorldEdit CUI 랩퍼 스타일. 다음을 추가:

1. **크로스헤어 Pos1/Pos2 프리뷰**: `EditorState`에 `selectionPreviewActive` + `previewPos1Ghost`, `previewPos2Ghost` 추가.
   - "🎯 Pos1 지정" 버튼 → 도구 활성, 크로스헤어에 고스트 큐브 표시, 월드 좌클릭 시 확정
   - "🎯 Pos2 지정" 버튼도 동일
   - ESC로 취소
2. **현재 크로스헤어 좌표 실시간 표시**: 이미 Shape에서 사용 중인 `CommandBuilder.getCrosshairTarget()` 활용
3. **Face grab 안내**: Selection 섹션 헤더에 "G키로 면 잡기" 힌트 추가 (G키 기능이 존재함을 UI에 노출)
4. WorldEdit 명령 랩퍼 부분(합집합/차집합 등)은 그대로 유지 (AXIOM 부적합)

#### C-2: Terrain/Brush/Generate/Biome도 AXIOM 프리뷰 추가 (별도 세션)
- Terrain mesh deform: 크로스헤어 위치에 반경 원 + falloff 미리보기
- Brush: 이미 `BrushCircleRenderer` 있음 → GUI 버튼에서 활성/비활성만 노출
- Generate 트리: 크로스헤어 위치에 트리 실루엣 프리뷰
- Biome: 크로스헤어 위치에 페인트 원

#### C-3: HUD 오버레이 완성
- RegionInfo → InGameHud 오버레이로 이동 (선택 영역 크기 실시간)
- 히스토리 타임라인 → 옆쪽 컴팩트 오버레이

---

## 진행 상황 체크리스트

- [x] 조사 완료 (2026-07-02): 4중 GUI 병존, 키 충돌, AXIOM 인프라 현황 파악
- [x] Phase A-1: 키 바인딩 충돌 해결 (`7691e4f`)
- [x] Phase A-2: MainGuiScreen + panels/*Panel + BasePanel 삭제 (`cb0f1d9`)
- [x] Phase A-3: BuildPaliGuiScreen 폐기 (`663396a`) — **주의**: `DockablePanel`은 폐기 대상이 아님. `BuildPaliOwoMainScreen` 이 embedded owo-lib 방식으로 도킹 인프라를 재사용 중이므로 유지.
- [x] Phase B: **15개 owo 스크린 도킹 통합 완료** (`8b174a1`, `b6e74e3`, `284c45f`) — CLIPBOARD 매핑 수정 + OPERATIONS/BRUSH/GENERATE/MASK/PATTERN/BIOME/REGION_INFO 를 `DockablePanel.PanelType` enum 및 `TabStateManager` 배치에 추가. `OwoGenerateScreen`/`OwoBiomeScreen` 신규 작성.
- [x] Phase C-1: SelectionSection AXIOM Pos 지정 도구 (`fbe01a5`)
- [x] Phase C-2 (부분): Terrain Mesh Deform AXIOM 도구화 (`4952f6e`) — `BrushCircleRenderer` 인프라 재사용, 좌클릭 반복 적용. Generate/Biome/Brush 도구는 owo UI 는 완성됐지만 AXIOM 프리뷰(고스트/원)는 아직 없음.
- [ ] Phase C-2 (남음): Generate 트리 실루엣 프리뷰 (신규 렌더러), Biome 페인트 크로스헤어 프리뷰 (BrushCircleRenderer 재사용 가능).
- [x] Phase C-3: EditorHudRenderer 확장 (`7f44002`, `4952f6e`) — `toolLabel` 에 sculpt/sel_pos1/sel_pos2/mesh_deform 케이스 추가. Phase C-3 의 대부분 (선택 정보/미러/스포이드/브러시/클립보드/작업 큐/토스트/호버 툴팁) 은 EditorHudRenderer 가 이미 구현.
- [ ] Phase C-3 (남음): 히스토리 타임라인 전용 오버레이 컴포넌트.

---

## SOLID 관점 원칙

- **SRP**: 각 `Owo*Screen`은 자신의 도구 UI만 담당. 상태는 `EditorState`가 단일 소스.
- **OCP**: 새 도구 추가 시 새 `Component`만 만들어 `BuildPaliOwoMainScreen`에 등록.
- **LSP**: 모든 도구 컴포넌트가 공통 인터페이스(`ToolPanelComponent`) 구현 예정 (Phase B-1).
- **ISP**: `EditorState`의 도구별 필드는 도구가 자기 것만 참조 (교차 참조 금지).
- **DIP**: 도구 컴포넌트는 `CommandBuilder`/`EditorState` 추상에만 의존. 특정 스크린 클래스에 결합 금지.

