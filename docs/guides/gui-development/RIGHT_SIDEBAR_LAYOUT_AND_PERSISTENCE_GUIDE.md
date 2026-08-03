# 우측 사이드바 레이아웃/영속성 안정화 가이드

## 목적

`BuildPaliOwoMainScreen`에서 우측 아이콘바/독이 간헐적으로 렌더링되지 않거나, 실행마다 우측 접힘 상태가 일관되지 않던 문제를 정리한 문서입니다.

## 증상

1. 우측 바가 화면에서 밀려 사라짐
2. 상단바 토글 로직은 정상인데 우측이 처음부터 접힌 것처럼 보임
3. 구 설정 파일을 로드할 때 패널 타입/폭 복원이 불안정함

## 원인

1. 바디 레이아웃이 `left + center(fill) + right` 구조일 때, 동적 폭 변경(접기/펼치기) 타이밍에 center가 폭을 과점유하면서 우측이 밀릴 수 있음
2. 초기화 시 저장된 접힘 상태를 강제 가시화 로직이 덮어쓰는 경로가 있었음
3. 설정 파일에 스키마 버전이 없어 레거시 포맷 처리 기준이 약했음

## 적용한 수정

### 1) 우측 바 밀림 방지

- 좌/우 사이드바를 각각 고정 묶음으로 구성
- 중앙 뷰포트 폭을 런타임 계산으로 고정:
  - `centerWidth = screenWidth - leftReserved - rightReserved`
  - `centerViewport.sizing(Sizing.fixed(centerWidth), Sizing.fill())`
- 접기/펼치기/도크 강제 표시 시마다 `updateBodyLayoutWidths()` 실행

대상: `BuildPaliOwoMainScreen`

### 2) 우측 접힘 상태 영속성 보존

- init 단계에서 `ensureRightDockVisible()` 강제 호출 제거
- 설정에 저장된 `rightSidebarCollapsed` 값을 그대로 반영

대상: `BuildPaliOwoMainScreen`, `GuiLifecycleManager`

### 3) 설정 스키마/마이그레이션 강화

- `PanelConfig.Config`에 `schemaVersion` 추가
- 현재 버전: `2`
- 로드 시 버전 기반 마이그레이션 실행:
  - 도킹 패널 폭 정규화(좌/우 현재 상수 폭으로 보정)
  - splitRatio 비정상 값 보정
- 레거시 탭 병합(`leftTopTabs/rightBottomTabs`) 유지
- 레거시 패널 타입 문자열 별칭 복원 강화
  - 예: `PROPERTY` -> `PROPERTIES`, `NBT` -> `NBT_EDITOR`

대상: `PanelConfig`, `TabStateManager`

## 현재 동작 요약

1. 상단바 우측 토글 버튼은 우측 사이드바 전체(아이콘바+독) 상태를 반전
2. 상태 반전 직후 우측/좌측 예약 폭을 재계산하여 중앙 폭을 재고정
3. 종료 시 collapse 상태와 탭 상태가 저장되고, 다음 실행에서 동일 상태로 복원

## 운영 참고

- 실제 설정 파일 위치(공유 runDir 기준): `.\.gradle\mc-run\config\buildpali-gui-panels.json`
- 좌/우 독 기본 폭은 `GuiLayoutConstants`의 `LEFT_PANEL_WIDTH`, `RIGHT_PANEL_WIDTH`를 기준으로 동작
