# ⚡ Quick Start

BuildPali를 가장 빠르게 실행하는 최소 절차입니다.

## 1) 정리 (권장)

```powershell
.\tools\scripts\clean-build.ps1
```

## 2) 기본 테스트

```powershell
.\tools\scripts\run_tests.bat
```

## 3) 게임 실행 (Fabric 개발 환경)

```powershell
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient
```

## 4) 인게임 확인

```text
/bp sys info
/bp shape sphere stone 10
/bp sel wand
/bp ai agent "build a small tower"
```

## 다음 문서

- 전체 구조/모듈 맵: `docs/STRUCTURE.md`
- 명령어: `docs/guides/user-guides/COMMAND_GUIDE.md`
- 테스트/적용: `docs/guides/user-guides/MINECRAFT_TEST_GUIDE.md`
- AI 설정: `docs/guides/ai/LOCAL_LLM_GUIDE.md`
- 스크립트 전체: `tools/scripts/README.md`
