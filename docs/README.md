# 📚 BuildPali 문서 허브

> 최종 업데이트: 2026-08-02  
> 원칙: **사용 가이드는 docs/**, **모듈 개요는 각 모듈 README**, **패키지 상세는 package-info.java**

## 빠른 시작

- 처음 사용자: `docs/QUICK_START.md`
- 명령어 전체: `docs/guides/user-guides/COMMAND_GUIDE.md`
- AI 설정: `docs/guides/ai/LOCAL_LLM_GUIDE.md`
- 프로젝트 구조 요약: `docs/STRUCTURE.md`

## 가이드 맵

- 사용자 가이드: `docs/guides/user-guides/README.md`
- AI 가이드: `docs/guides/ai/README.md`
- GUI 개발 가이드: `docs/guides/gui-development/README.md`
- 가이드 인덱스: `docs/guides/README.md`

## 스크립트 맵

- 스크립트 인덱스: `tools/scripts/README.md`
- 테스트 실행: `tools/scripts/run_tests.bat`
- 통합 게임 실행: `.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient`
- 모드 설치: `tools/scripts/install_mod.bat`
- 빌드 정리: `tools/scripts/clean-build.ps1`
- 설정 정규화: `tools/scripts/normalize-settings.ps1`

## 개발자 아키텍처 확인 위치

모듈 단위 개요:

- `api/README.md`
- `core/README.md`
- `3dio/README.md`
- `terrain/README.md`
- `ai/README.md`
- `gui/README.md`
- `ml/README.md`

패키지 단위 상세:

- API: `api/src/main/java/dev/buildpali/api/package-info.java`
- Core Logic: `core/logic/src/main/java/dev/buildpali/core/logic/package-info.java`
- AI Logic: `ai/logic/src/main/java/dev/buildpali/ai/logic/package-info.java`
- 3D I/O: `3dio/logic/src/main/java/dev/buildpali/io/logic/package-info.java`
- Terrain: `terrain/logic/src/main/java/dev/buildpali/terrain/logic/package-info.java`
- GUI: `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/package-info.java`

## 참고

- 기술 구조 변경 시 `package-info.java`와 `docs/STRUCTURE.md`를 함께 갱신
- 단계별 구현 기록 문서는 `docs/archive/ai-history/`, `docs/archive/project-history/`에서 관리
