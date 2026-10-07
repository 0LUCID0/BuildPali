# BuildPali 마인크래프트 테스트 가이드

> 최종 업데이트: 2026-08-02

## 요구사항

- Minecraft 1.21.1
- Java 21
- Fabric Loader / Fabric API (프로젝트 설정 버전)

## 권장 실행 절차 (Windows)

```powershell
# 1) 잠금/캐시 정리 (선택)
.\tools\scripts\clean-build.ps1

# 2) 모듈 테스트
.\tools\scripts\run_tests.bat

# 3) 통합 클라이언트 실행 (core + gui + terrain + 3dio + ai)
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient
```

## 인게임 스모크 테스트

```text
/bp help
/bp sys info
/bp sel wand
/bp shape sphere stone 5
/bp edit set stone
/bp clip copy
/bp clip paste
/bp history undo
```

## 실패 시 확인 순서

1. `core\mod-fabric-1_21_1\run\logs\latest.log` 확인
2. `:core:mod-fabric-1_21_1:runAllModsClient --stacktrace` 재실행
3. 남은 잠금이 의심되면 `.\tools\scripts\clean-build.ps1 -Force -PurgeOldBackups` 실행 후 재시도

## 참고 문서

- 빠른 시작: `docs/QUICK_START.md`
- 모드 업데이트: `docs/guides/user-guides/MOD_UPDATE_GUIDE.md`
- 스크립트 인덱스: `tools/scripts/README.md`

