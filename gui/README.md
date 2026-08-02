# GUI Module

BuildPali 클라이언트 UI 모듈입니다.

## 구성

- `gui/mod-fabric-1_21_1` (`:gui:mod-fabric-1_21_1`): Fabric 클라이언트 UI
- `gui/mod-forge-1_21_1` (`:gui:mod-forge-1_21_1`): Forge 스텁

## 핵심 포인트

- 단일 상위 스크린: `BuildPaliOwoMainScreen`
- 패널/도킹/입력/렌더링은 `platform.fabric.v1_21_1.client` 하위로 구성
- 기본 셸: **상단 헤더 + 좌측 도구 독 + 우측 Inspector 독 + 하단 Status Bar**
- 우측 독은 단일 섹션만 존재할 때 자동 단일 레이아웃으로 렌더링(빈 반쪽 패널 방지)
- 모니터링(콘솔 성격) 탭은 기본 비활성, 개발 모드에서만 활성화:
  `-Dbuildpali.gui.debugConsole=true`
- 상단/사이드바 아이콘은 `assets/buildpali/textures/gui/icons/*.png` 리소스를 사용

## 의존성

- `:api`, `:core:logic`, Fabric API, Owo UI

## 상세 아키텍처

- `mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/package-info.java`
