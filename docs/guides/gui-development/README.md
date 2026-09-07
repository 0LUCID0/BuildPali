# 🎨 GUI 개발 가이드

BuildPali GUI 모듈의 핵심 개발 문서 인덱스입니다.

## 핵심 가이드

### 아키텍처
- [DOCKING_SYSTEM_GUIDE.md](DOCKING_SYSTEM_GUIDE.md) - 독 시스템 아키텍처
- [FLOATING_DOCK_GUIDE.md](FLOATING_DOCK_GUIDE.md) - 부유형 패널
- [ENHANCED_CREATIVE_TAB_GUIDE.md](ENHANCED_CREATIVE_TAB_GUIDE.md) - 크리에이티브 탭 확장

### 렌더링/성능
- [RENDERING_CLIPPING_GUIDE.md](RENDERING_CLIPPING_GUIDE.md) - 클리핑 영역 관리
- [RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md](RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md) - 우측 바 렌더링/영속성 안정화

### 패널 동작
- [PANEL_RESIZING_AND_SCROLL_GUIDE.md](PANEL_RESIZING_AND_SCROLL_GUIDE.md) - 패널 리사이징/스크롤

## 아카이브
과거 마이그레이션 계획서 및 초기 실험 문서는 [GUI 히스토리 아카이브](../../archive/gui-history/README.md)에 보관되어 있습니다:
- `OWO_MIGRATION_PLAN.md` (owo-lib 마이그레이션 완료 계획서)
- `AXIOM_UNIFICATION_PLAN.md` (Axiom 스타일 UI 통합 계획서)

## 추천 읽기 순서

1. [DOCKING_SYSTEM_GUIDE.md](DOCKING_SYSTEM_GUIDE.md)
2. [PANEL_RESIZING_AND_SCROLL_GUIDE.md](PANEL_RESIZING_AND_SCROLL_GUIDE.md)
3. [RENDERING_CLIPPING_GUIDE.md](RENDERING_CLIPPING_GUIDE.md)
4. [RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md](RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md)

## 현재 기본 셸 정책

- 하단은 Console이 아닌 **Status Bar** 고정
- 우측은 **Inspector 중심 Dock**
- 모니터링/디버그 콘솔 성격의 탭은 기본 비노출, 필요 시 JVM 옵션으로 활성화:
  `-Dbuildpali.gui.debugConsole=true`
