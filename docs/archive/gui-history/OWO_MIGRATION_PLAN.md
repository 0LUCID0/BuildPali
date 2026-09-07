# BuildPali GUI — owo-lib 전환 + Axiom 수준 로드맵

> 작성일: 2026-06-26  
> 목표: 바닐라 DrawContext 기반 GUI → owo-lib 기반 완전 전환 후 Axiom 수준 기능 구현

---

## 현재 상태 요약

| 영역 | 현재 구현 방식 | 문제점 |
|------|--------------|--------|
| `WorldEditorPanelRenderer` | 순수 바닐라 DrawContext | 수동 좌표 계산, 리사이즈 시 깨짐 |
| `BasePanel` 서브클래스들 | 순수 바닐라 DrawContext | 동일 |
| `DockablePanel` | 순수 바닐라 (2000줄) | 레이아웃 경직 |
| `BuildPaliCommandScreen` | ✅ owo-lib 사용 중 | OK |
| `BuildPaliGuiScreen` | 바닐라 `Screen` 상속 | owo-lib 미연동 |

---

## 기술 전략: Embedded owo-lib 방식

`DockablePanel`의 도킹 시스템은 유지하고,  
각 패널의 **콘텐츠만** owo-lib 컴포넌트 트리로 교체.

```
BuildPaliGuiScreen (바닐라 Screen — 도킹 프레임 유지)
  └── DockablePanel (도킹/리사이즈 관리 유지)
        └── OwoEmbeddedPanelContent ← 새로 만들 것
              └── FlowLayout (owo-lib 컴포넌트 트리)
                    ├── section("도형 선택")
                    ├── ButtonGrid(...)
                    └── Slider(...)
```

핵심: owo-lib 컴포넌트는 `component.mount()` → `component.draw()` 패턴으로  
`BaseOwoScreen` 없이도 독립 렌더링 가능.

---

## Phase 1 — OwoEmbeddedPanel 기반 클래스 (지금 시작)

**목표**: owo-lib 컴포넌트를 DockablePanel 내부에 embed하는 인프라 구축

작업 항목:
- [ ] `OwoEmbeddedPanelContent` — 컴포넌트 트리 life-cycle 관리
- [ ] `OwoPanelBuilder` — 섹션/버튼/슬라이더 선언형 빌더 헬퍼
- [ ] `DockablePanel`에 `OwoEmbeddedPanelContent` 연결 훅 추가

---

## Phase 2 — WorldEditor 패널 마이그레이션 (패널별)

패널 목록 (마이그레이션 순서):

| 순서 | 패널 | 현재 렌더러 | 비고 |
|------|------|------------|------|
| 1 | SELECTION | `WorldEditorPanelRenderer.renderSelection` | 가장 단순 |
| 2 | SHAPE | `WorldEditorPanelRenderer.renderShape` | 슬라이더 포함 |
| 3 | OPERATIONS | `WorldEditorPanelRenderer` (신규 추가) | 중요 |
| 4 | BRUSH | 동일 | 브러시 타입 선택 |
| 5 | PATTERN | 동일 | 9슬롯 팔레트 |
| 6 | MASK | 동일 | 마스크 표현식 |
| 7 | CLIPBOARD | 동일 | |
| 8 | HISTORY | 동일 | 타임라인 추가 예정 |
| 9 | TERRAIN | 동일 | |
| 10 | GENERATE | 동일 | |
| 11 | IO | 동일 | 파일 목록 |
| 12 | AI | 동일 | 프롬프트 입력 |
| 13 | SETTINGS | 동일 | |

---

## Phase 3 — DockablePanel 자체를 owo-lib로

**목표**: `DockablePanel` 도킹/탭/리사이즈 시스템을 owo-lib `BaseComponent` 기반으로 재구현

- 커스텀 `DockContainerComponent extends BaseParentComponent`
- 드래그/리사이즈 gizmo를 owo-lib input API로 처리
- 탭 바를 owo-lib `FlowLayout`으로

---

## Phase 4 — BuildPaliGuiScreen → BaseOwoScreen

**목표**: 메인 화면을 `BaseOwoScreen<FlowLayout>` 으로 전환

- 전체 레이아웃을 `build(FlowLayout root)` 에서 선언형으로
- 반응형 레이아웃 (해상도 변경 자동 대응)

---

## Phase 5 — Axiom 수준 기능 추가

| 기능 | 설명 | 구현 위치 |
|------|------|----------|
| **3D 고스트 프리뷰** | 도형/붙여넣기 전 반투명 미리보기 | 새 Mixin + RenderLayer |
| **선택 Gizmo** | 선택 박스 모서리 드래그 핸들 | owo-lib HUD overlay |
| **라디얼 메뉴** | 에디터 도구 전환용 방사형 퀵메뉴 | RadialMenuComponent |
| **블록 스포이드** | 월드 클릭으로 패턴/마스크 슬롯 채우기 | MouseClickMixin |
| **실시간 RegionInfo HUD** | 선택 영역 크기 실시간 표시 | InGameHud overlay |
| **패턴 슬롯 블록 아이콘** | 슬롯에 실제 아이템 아이콘 렌더링 | SlotRenderer 통합 |
| **히스토리 타임라인** | undo/redo 스택 시각화 | HistoryComponent |
| **미러 모드** | X/Y/Z 대칭 빌딩 | SymmetryOverlayMixin |

---

## 색상 시스템 (Axiom 스타일 다크 테마)

```java
// UIThemeManager 에 추가할 Axiom 스타일 색상
DARK_BG      = 0xFF1A1A1A  // 패널 배경
SURFACE      = 0xFF242424  // 카드/섹션 배경
ACCENT_BLUE  = 0xFF4A9EFF  // 주요 액션 버튼
ACCENT_GREEN = 0xFF4CAF50  // 성공/활성
TEXT_PRIMARY = 0xFFEEEEEE  // 주 텍스트
TEXT_MUTED   = 0xFF888888  // 보조 텍스트
BORDER       = 0xFF3A3A3A  // 테두리
BTN_HOVER    = 0xFF2A2A2A  // 버튼 호버
```

---

## 현재 진행 상황

- [x] 마이그레이션 계획 작성
- [x] Phase 1: OwoEmbeddedPanel 인프라 (`BaseOwoEditorPanel`)
- [x] Phase 2: 패널별 마이그레이션 — **전체 11개 완료**
  - [x] SELECTION (`OwoSelectionScreen`)
  - [x] SHAPE (`OwoShapeScreen`)
  - [x] OPERATIONS (`OwoOperationsScreen`)
  - [x] BRUSH (`OwoBrushScreen`)
  - [x] PATTERN (`OwoPatternScreen`)
  - [x] MASK (`OwoMaskScreen`)
  - [x] HISTORY (`OwoHistoryScreen`)
  - [x] TERRAIN (`OwoTerrainScreen`)
  - [x] AI (`OwoAiScreen`)
  - [x] IO (`OwoIoScreen`)
  - [x] SETTINGS (`OwoSettingsScreen`)
- [ ] Phase 3: DockablePanel owo-lib화
- [ ] Phase 4: BaseOwoScreen 전환
- [ ] Phase 5: Axiom 기능 구현

