# 🎨 GUI 개발 가이드

BuildPali GUI 모듈의 핵심 개발 문서 인덱스입니다.

## 핵심 가이드

### 아키텍처
- [DOCKING_SYSTEM_GUIDE.md](DOCKING_SYSTEM_GUIDE.md) - 독 시스템 아키텍처
- [FLOATING_DOCK_GUIDE.md](FLOATING_DOCK_GUIDE.md) - 부유형 패널
- [ENHANCED_CREATIVE_TAB_GUIDE.md](ENHANCED_CREATIVE_TAB_GUIDE.md) - 크리에이티브 탭 확장

### 렌더링/성능
- [RENDERING_CLIPPING_GUIDE.md](RENDERING_CLIPPING_GUIDE.md) - 클리핑 영역 관리
- [OBJECT_POOLING_GUIDE.md](OBJECT_POOLING_GUIDE.md) - 객체 풀링 패턴
- [RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md](RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md) - 우측 바 렌더링/영속성 안정화

### 패널 동작
- [PANEL_RESIZING_AND_SCROLL_GUIDE.md](PANEL_RESIZING_AND_SCROLL_GUIDE.md) - 패널 리사이징/스크롤

## 아카이브

구현 로그/실험/단계 문서는 `docs/archive/gui-history/`로 이동되었습니다.

## 추천 읽기 순서

1. [DOCKING_SYSTEM_GUIDE.md](DOCKING_SYSTEM_GUIDE.md)
2. [PANEL_RESIZING_AND_SCROLL_GUIDE.md](PANEL_RESIZING_AND_SCROLL_GUIDE.md)
3. [RENDERING_CLIPPING_GUIDE.md](RENDERING_CLIPPING_GUIDE.md)
4. [OBJECT_POOLING_GUIDE.md](OBJECT_POOLING_GUIDE.md)

## 현재 기본 셸 정책

- 하단은 Console이 아닌 **Status Bar** 고정
- 우측은 **Inspector 중심 Dock**
- 모니터링/디버그 콘솔 성격의 탭은 기본 비노출, 필요 시 JVM 옵션으로 활성화:
  `-Dbuildpali.gui.debugConsole=true`
