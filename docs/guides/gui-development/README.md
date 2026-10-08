# 🎨 GUI 개발 가이드

BuildPali GUI 모듈의 핵심 개발 문서 인덱스입니다.

## 핵심 가이드

### 아키텍처
- [DOCKING_SYSTEM_GUIDE.md](DOCKING_SYSTEM_GUIDE.md) - 독, 패널 탭, 스플리터, 레이아웃 저장
- [ENHANCED_CREATIVE_TAB_GUIDE.md](ENHANCED_CREATIVE_TAB_GUIDE.md) - 크리에이티브 탭 확장

### 렌더링/성능
- [RENDERING_CLIPPING_GUIDE.md](RENDERING_CLIPPING_GUIDE.md) - 클리핑 영역 관리
- [RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md](RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md) - 우측 바 렌더링/영속성 안정화

## 아카이브
지금 코드와 맞지 않게 되어 [GUI 히스토리 아카이브](../../archive/gui-history/README.md)로 옮긴 두 문서는 2026-10-08 아카이브 정리로 지워졌습니다(git 기록 `871497d8`에 있음):
- `FLOATING_DOCK_GUIDE.md` (떠 있는 패널: 지금 편집기에는 없는 기능)
- `PANEL_RESIZING_AND_SCROLL_GUIDE.md` (패널 크기 조절 구현 계획: 독 너비는 `DockSplitterHandler`, 저장은 `DockLayoutStore`가 맡게 됨)

## 추천 읽기 순서

1. [DOCKING_SYSTEM_GUIDE.md](DOCKING_SYSTEM_GUIDE.md)
2. [RENDERING_CLIPPING_GUIDE.md](RENDERING_CLIPPING_GUIDE.md)
3. [RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md](RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md)

## 현재 기본 셸 정책

- 하단은 Console이 아닌 **Status Bar** 고정
- 우측은 **Inspector 중심 Dock**
- 모니터링/디버그 콘솔 성격의 탭은 기본 비노출, 필요 시 JVM 옵션으로 활성화:
  `-Dbuildpali.gui.debugConsole=true`
