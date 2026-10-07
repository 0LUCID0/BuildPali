# 👷 사용자 가이드

BuildPali 기본 사용법 및 명령어 가이드입니다. 

## 분류별 문서

### 기본 명령어
- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 모든 명령어 레퍼런스
- [SHAPE_GUIDE.md](SHAPE_GUIDE.md) - 도형 생성 명령어
- [SELECTION_GUIDE.md](SELECTION_GUIDE.md) - 선택 도구 사용법
- [CLIPBOARD_GUIDE.md](CLIPBOARD_GUIDE.md) - 클립보드 작업
- [HOW_EDITS_WORK.md](HOW_EDITS_WORK.md) - 편집 대기열, 조용한 배치, 빠른 편집, 되돌리기 범위

### 고급 기능
- [ALIAS_GUIDE.md](ALIAS_GUIDE.md) - 별칭 및 매크로 만들기
- [BRUSH_GUIDE.md](BRUSH_GUIDE.md) - 브러시 도구 사용법
- [COLOR_AND_GRADIENT_GUIDE.md](COLOR_AND_GRADIENT_GUIDE.md) - 그라데이션 도구, 팔레트 교체, 비슷한 블록, 색 패턴
- [LORE_USAGE_GUIDE.md](LORE_USAGE_GUIDE.md) - 아이템 Lore 활용

### 서버 운영
- [SERVER_ADMIN_GUIDE.md](SERVER_ADMIN_GUIDE.md) - 권한, 로그, 저장 파일
- [모드 호환성](../MOD_COMPATIBILITY.md) - 함께 쓰는 모드

### 개발 및 배포
- [MINECRAFT_TEST_GUIDE.md](MINECRAFT_TEST_GUIDE.md) - 테스트 환경 설정
- [MOD_UPDATE_GUIDE.md](MOD_UPDATE_GUIDE.md) - 모드 업데이트 절차
- [OFFLINE_NAME_CACHE_GUIDE.md](OFFLINE_NAME_CACHE_GUIDE.md) - 닉네임 캐시

---

## 빠른 시작 순서

1. [COMMAND_GUIDE.md](COMMAND_GUIDE.md)
2. [SHAPE_GUIDE.md](SHAPE_GUIDE.md)
3. [SELECTION_GUIDE.md](SELECTION_GUIDE.md)
4. [HOW_EDITS_WORK.md](HOW_EDITS_WORK.md)
5. [MINECRAFT_TEST_GUIDE.md](MINECRAFT_TEST_GUIDE.md)

## Windows 실행 팁

- 개발 실행: `.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient`
- 테스트 스크립트: `.\tools\scripts\run_tests.bat`
- 정리 스크립트: `.\tools\scripts\clean-build.ps1`
