# 빌드빨리 (BuildPali) 문서 색인 (Single Source of Truth)

> **명칭 안내**: 한글 공식 명칭은 **"빌드빨리"**이며, 영문 명칭 **`BuildPali`**는 발음 편의를 위해 '빨리'를 `Pali`로 의역한 표기입니다.

빌드빨리(BuildPali) 문서는 **단일 책임 원칙(SRP)**에 따라 각 주제별 단 하나의 권위 있는(SSOT) 문서만 유지합니다.

## 1. 아키텍처 & 개발 표준

| 문서 | 책임 범위 (Responsibility) |
|------|---------------------------|
| [`docs/STRUCTURE.md`](STRUCTURE.md) | 멀티모듈 구조, `:api` 공유 계약 원칙, 모듈 간 의존성 다이어그램, 색상 책임 분리(`EditorStyle` vs `EditorFixedColors`) 및 패키지 경계 |
| [`docs/guides/ARCHITECTURE_RUNTIME.md`](guides/ARCHITECTURE_RUNTIME.md) | 런타임 편집 파이프라인, 스레드 모델, 비동기 배치 처리 흐름 |
| [`docs/guides/dev-environment.md`](guides/dev-environment.md) | JDK 21 / UTF-8 / Windows 클래스패스 설정, 멀티모드 실행 태스크, `-P`/`-D` 실행 옵션 및 GUI 하네스 플래그 |
| [`docs/guides/DEVELOPER_PITFALLS.md`](guides/DEVELOPER_PITFALLS.md) | owo-lib, Mixin, Fabric 런타임에서 실제 발생했던 함정과 재발 방지 규칙 |
| [`docs/guides/MOD_COMPATIBILITY.md`](guides/MOD_COMPATIBILITY.md) | 외부 모드(Sodium, Iris, WorldEdit, Axiom 등) 호환성 및 충돌 방지 지침 |
| [`docs/CHANGELOG.md`](CHANGELOG.md) | 릴리스 및 주요 아키텍처 변경 이력 |

## 2. 서브시스템 기술 명세

| 문서 | 책임 범위 (Responsibility) |
|------|---------------------------|
| [`docs/guides/gui-development/RENDERING_CLIPPING_GUIDE.md`](guides/gui-development/RENDERING_CLIPPING_GUIDE.md) | owo-lib UI 시저 클리핑(Scissor), HUD 도킹 오버레이, 커스텀 렌더링 규약 |
| [`docs/guides/TEXTURE_FEATURES.md`](guides/TEXTURE_FEATURES.md) | 절차적 텍스처, 팔레트 그라디언트, 표면 페인팅 명세 |
| [`docs/guides/networking/PACKET_SPECIFICATION.md`](guides/networking/PACKET_SPECIFICATION.md) | 클라이언트-서버 CustomPayload 패킷 규격, 청크 분할 전송, Netty 버퍼 한도 |
| [`docs/guides/ai/AI_AGENT_GUIDE.md`](guides/ai/AI_AGENT_GUIDE.md) | `/bp ai` 사용법 및 7계층 AI 아키텍처 파이프라인(컨텍스트·서브에이전트·문법/WFC·물리/레드스톤·VLM 비평·3D 고스트 프리뷰) |
| [`docs/guides/ai/LOCAL_LLM_GUIDE.md`](guides/ai/LOCAL_LLM_GUIDE.md) | Ollama / 로컬 LLM 및 VLM 엔드포인트 연동 설정 |

## 3. 사용자 가이드 및 모듈 README

| 문서 | 책임 범위 (Responsibility) |
|------|---------------------------|
| [`docs/guides/user-guides/COMMAND_GUIDE.md`](guides/user-guides/COMMAND_GUIDE.md) | `/bp` 명령어 전체 레퍼런스 |
| [`docs/guides/user-guides/SELECTION_GUIDE.md`](guides/user-guides/SELECTION_GUIDE.md) | 선택 영역(Cuboid, Poly, Sphere, Cylinder, 다중 선택) 사용 가이드 |
| [`docs/guides/user-guides/BRUSH_GUIDE.md`](guides/user-guides/BRUSH_GUIDE.md) | 지형 브러시, 스무딩, 침식, 식생 브러시 사용 가이드 |
| [`docs/guides/user-guides/CLIPBOARD_GUIDE.md`](guides/user-guides/CLIPBOARD_GUIDE.md) | 클립보드 복사/붙여넣기, 회전/반전, 다중 슬롯, 스키매틱 입출력 가이드 |
| [`docs/guides/user-guides/SERVER_ADMIN_GUIDE.md`](guides/user-guides/SERVER_ADMIN_GUIDE.md) | 서버 권한, 작업량 제한, 안티 그리핑 및 성능 튜닝 가이드 |
| [`api/README.md`](../api/README.md) · [`core/README.md`](../core/README.md) · [`gui/README.md`](../gui/README.md) · [`terrain/README.md`](../terrain/README.md) · [`3dio/README.md`](../3dio/README.md) · [`ai/README.md`](../ai/README.md) | 각 Gradle 모듈의 패키지 구성과 모듈 경계 요약 |
