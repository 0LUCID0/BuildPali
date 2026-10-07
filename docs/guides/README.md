# 📚 가이드 센터

BuildPali 가이드를 목적별로 빠르게 찾기 위한 인덱스입니다.

## 추천 시작 순서

### 일반 사용자
1. `docs/QUICK_START.md`
2. `docs/guides/user-guides/COMMAND_GUIDE.md`
3. `docs/guides/user-guides/SHAPE_GUIDE.md`
4. `docs/guides/user-guides/HOW_EDITS_WORK.md` (편집 대기열, 조용한 배치, 되돌리기 범위)
5. `docs/guides/ai/LOCAL_LLM_GUIDE.md` (선택)

### 서버 운영/테스트
1. `docs/guides/user-guides/SERVER_ADMIN_GUIDE.md` (권한, 로그, 저장 파일)
2. `docs/guides/MOD_COMPATIBILITY.md` (Sodium, ScalableLux, Moonrise, WorldEdit, 권한 모드)
3. `docs/guides/user-guides/MINECRAFT_TEST_GUIDE.md`
4. `tools/scripts/README.md`

### 개발자
1. `docs/STRUCTURE.md` (모듈과 패키지)
2. `docs/guides/ARCHITECTURE_RUNTIME.md` (편집 하나의 길, 스레드, 기록, 빛)
3. `docs/guides/DEVELOPER_PITFALLS.md` (실제로 버그를 냈던 규칙)
4. `docs/guides/MOD_COMPATIBILITY.md` (다른 모드와 부딪히는 곳)
   `docs/guides/TEXTURE_FEATURES.md` (블록 색·질감 측정: 사다리, 팔레트 교체, 비슷한 블록)
5. `docs/guides/dev-environment.md` (개발 환경 설정)
   `docs/guides/RUN_OPTIONS.md` (실행 옵션: `-P`, `-D`, 하네스 플래그)
6. 모듈별 루트 `README.md` (`api/`, `core/`, `3dio/`, `terrain/`, `ai/`, `gui/`, `ml/`)
7. 모듈별 `package-info.java` Javadoc
8. `docs/guides/gui-development/README.md`

## 카테고리

### 구조 · 호환
- `ARCHITECTURE_RUNTIME.md`: 런타임 구조
- `MOD_COMPATIBILITY.md`: 모드 호환성
- `DEVELOPER_PITFALLS.md`: 개발자 함정 모음
- `RUN_OPTIONS.md`: 실행 옵션
- `TEXTURE_FEATURES.md`: 블록 텍스처 특징 명세

### 사용자 기능
- `docs/guides/user-guides/README.md`
- 주요 문서
  - `COMMAND_GUIDE.md`
  - `SHAPE_GUIDE.md`
  - `SELECTION_GUIDE.md`
  - `CLIPBOARD_GUIDE.md`
  - `BRUSH_GUIDE.md`
  - `COLOR_AND_GRADIENT_GUIDE.md`
  - `ALIAS_GUIDE.md`
  - `HOW_EDITS_WORK.md`
  - `SERVER_ADMIN_GUIDE.md`

### AI 사용
- `docs/guides/ai/README.md`
- 주요 문서
  - `LOCAL_LLM_GUIDE.md`
  - `AI_AGENT_GUIDE.md`

### GUI 개발
- `docs/guides/gui-development/README.md`
- 렌더링/도킹/패널 최적화 관련 문서 모음

### 네트워킹 & 프로토콜
- `docs/guides/networking/README.md`
- 주요 문서: `PACKET_SPECIFICATION.md` (1.21.1 패킷 카탈로그 및 안전망)

## 문서 정책

- 사용자 가이드: `docs/guides/`
- 구조/레이어: `docs/STRUCTURE.md`
- 모듈 개요: 각 모듈 루트 `README.md`
- 패키지 상세: 코드의 `package-info.java`
- 단계별 구현 리포트: `docs/archive/`로 이동/보관
