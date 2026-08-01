# 🔧 BuildPali 스크립트 인덱스

`tools/scripts/`에 있는 자동화 스크립트 목록과 사용법입니다.

## 스크립트 목록

| 분류 | 파일 | 설명 |
|---|---|---|
| 테스트 | `run_tests.bat` / `run_tests.sh` | 모듈 테스트 실행 |
| 게임 실행 | `test_minecraft.bat` / `test_minecraft.sh` | Fabric 개발 클라이언트 실행 |
| 빌드 정리 | `clean-build.ps1` / `clean-build.sh` | Gradle 데몬·잠금 프로세스 종료 후 안전하게 `gradlew clean` (rename 백업 해킹 대체) |
| 설치 | `install_mod.bat` / `install_mod.sh` | 빌드 산출물을 로컬 Minecraft mods 폴더에 복사 |
| 문서 커밋 | `commit_docs_changes.ps1` | 문서 변경 커밋 보조 |
| 설정 정규화 | `normalize-settings.ps1` | Gradle/settings 정규화 작업 |
| 의존성 점검 | `detect_gradle_cycles.py` | Gradle 프로젝트 순환 의존성(cycle) 탐지 |
| 버전 스캐폴드 | `scaffold-version.ps1` / `scaffold-version.sh` | 새 버전 디렉터리/파일 생성 보조 |
| 문서 정리 | `cleanup_docs_archive.ps1` | `docs/archive`에서 오래된 문서 정리 |
| 자동화 등록 | `register_docs_cleanup_task.ps1` | Windows 작업 스케줄러에 정리 작업 등록 |
| 데이터셋 큐레이션 | `build_balanced_dataset.py` | 외부 샘플을 균형(train/val/test) 매니페스트로 생성 |
| ML 환경 설정 | `setup_ml_env.ps1` / `setup_ml_env.sh` | 오프라인 건축 모델 학습용 Python 환경 생성 |

## 기본 실행

```powershell
# Windows PowerShell
C:\Users\kjm28\아무거나\Workspace\projects\buildpali\tools\scripts\run_tests.bat
C:\Users\kjm28\아무거나\Workspace\projects\buildpali\tools\scripts\test_minecraft.bat
C:\Users\kjm28\아무거나\Workspace\projects\buildpali\tools\scripts\install_mod.bat
python -u .\tools\scripts\build_balanced_dataset.py --external-root .\datasets\external --output-root .\datasets\curated\balanced
python -u .\tools\scripts\build_balanced_dataset.py --external-root .\datasets\external --output-root .\datasets\curated\balanced_k5 --kfolds 5 --kfold-output-root .\datasets\curated\kfold_k5
.\tools\scripts\setup_ml_env.ps1
```

```bash
# macOS / Linux
./tools/scripts/run_tests.sh
./tools/scripts/test_minecraft.sh
./tools/scripts/install_mod.sh
```

## 문서 아카이브 주기 정리

```powershell
# Dry Run (삭제 대상 확인)
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\scripts\cleanup_docs_archive.ps1 -RetainDays 30 -ExcludeKeyword "ㅇㅇ" -DryRun

# 실제 정리
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\scripts\cleanup_docs_archive.ps1 -RetainDays 30 -ExcludeKeyword "ㅇㅇ"
```

```powershell
# 매일 03:30 자동 실행 작업 등록
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\scripts\register_docs_cleanup_task.ps1 -RetainDays 30 -At "03:30"
```

## 권장 워크플로우

1. 코드 수정
2. `run_tests.*`로 테스트 확인
3. `test_minecraft.*`로 게임 내 확인
4. `install_mod.*`로 로컬 설치

## 참고

- 프로젝트 문서 허브: `docs/README.md`
- 구조 안내: `docs/STRUCTURE.md`
- 가이드 인덱스: `docs/guides/README.md`

## 주의

- `.sh` 파일은 실행 권한이 필요할 수 있습니다.
- 스크립트 내부 Gradle 태스크는 브랜치/시점에 따라 다를 수 있으니 실행 전 확인하세요.
