# 🔧 모드 업데이트 및 적용 가이드

> 최종 업데이트: 2025-12-25

## 문제 상황
빌드는 성공했지만 게임에서 여전히 "Unknown command" 에러가 발생하는 경우

## 원인
게임/서버가 **이전 버전의 JAR 파일**을 사용하고 있어서 새로운 기능이 적용되지 않음

## 해결 방법

### 방법 1: 개발 환경에서 테스트 (권장)

1. **서버/게임 중지**
   - 현재 실행 중인 Minecraft 클라이언트나 서버를 완전히 종료

2. **새 빌드 실행**
   ```powershell
   cd C:\Users\kjm28\아무거나\Workspace\projects\buildpali
   .\gradlew.bat :core:mod-fabric-1_21_1:runClient
   ```
   또는 서버 테스트:
   ```powershell
   .\gradlew.bat :core:mod-fabric-1_21_1:runServer
   ```

3. **자동 적용 확인**
   - Gradle의 `runClient`나 `runServer`는 자동으로 최신 빌드를 사용합니다

### 방법 2: 기존 게임 인스턴스에 적용

#### Step 1: 새 JAR 빌드
```powershell
cd C:\Users\kjm28\아무거나\Workspace\projects\buildpali
.\gradlew.bat :core:mod-fabric-1_21_1:build -x test
```

#### Step 2: JAR 파일 위치 확인
빌드된 파일 위치:
```
core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-0.0.1-SNAPSHOT.jar
```

#### Step 3: 게임/서버 중지
**중요**: 반드시 완전히 종료해야 합니다!

#### Step 4: JAR 파일 교체

**Minecraft 클라이언트 (개발 환경):**
```powershell
Copy-Item "core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-0.0.1-SNAPSHOT.jar" `
          -Destination "core\mod-fabric-1_21_1\run\mods\" -Force
```

**실제 Minecraft 설치 (예시):**
```powershell
# Minecraft 폴더 경로 (각자 환경에 맞게 수정)
$minecraftMods = "$env:APPDATA\.minecraft\mods"

# 이전 버전 백업
Copy-Item "$minecraftMods\buildpali-*.jar" -Destination "$minecraftMods\backup\" -Force

# 새 버전 복사
Copy-Item "core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-0.0.1-SNAPSHOT.jar" `
          -Destination "$minecraftMods\" -Force
```

**서버:**
```powershell
# 서버 mods 폴더 경로 (각자 환경에 맞게 수정)
$serverMods = "C:\MinecraftServer\mods"

# 이전 버전 삭제
Remove-Item "$serverMods\buildpali-*.jar"

# 새 버전 복사
Copy-Item "core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-0.0.1-SNAPSHOT.jar" `
          -Destination "$serverMods\" -Force
```

#### Step 5: 게임/서버 재시작

#### Step 6: 확인
게임 실행 후 다음 명령어로 확인:
```
/bp edit set stone
```

성공하면:
```
⏳ Starting shape generation... (Active jobs: 1/3)
§a✓ Set completed in X.XXs
```

## 빠른 업데이트 스크립트

프로젝트 루트에 `update-mod.bat` 파일을 만들어 사용하세요:

```batch
@echo off
echo ================================
echo BuildPali Mod Update Script
echo ================================
echo.

echo [1/3] Building mod...
call gradlew.bat :core:mod-fabric-1_21_1:build -x test --no-daemon
if errorlevel 1 (
    echo ❌ Build failed!
    pause
    exit /b 1
)

echo.
echo [2/3] Copying to run folder...
copy /Y "core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-0.0.1-SNAPSHOT.jar" "core\mod-fabric-1_21_1\run\mods\"

echo.
echo [3/3] Done!
echo ✅ Mod updated successfully!
echo.
echo Next steps:
echo 1. Stop your game/server
echo 2. Restart it
echo 3. Test with: /bp edit set stone
echo.
pause
```

사용법:
```powershell
.\update-mod.bat
```

## 자동 재시작 스크립트 (고급)

`update-and-restart.bat`:

```batch
@echo off
echo ================================
echo BuildPali Auto Update & Restart
echo ================================
echo.

echo [1/4] Building mod...
call gradlew.bat :core:mod-fabric-1_21_1:build -x test --no-daemon
if errorlevel 1 (
    echo ❌ Build failed!
    pause
    exit /b 1
)

echo.
echo [2/4] Copying JAR...
copy /Y "core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-0.0.1-SNAPSHOT.jar" "core\mod-fabric-1_21_1\run\mods\"

echo.
echo [3/4] Stopping existing instances...
taskkill /F /IM java.exe /FI "WINDOWTITLE eq Minecraft*" 2>nul
timeout /t 3 /nobreak

echo.
echo [4/4] Starting Minecraft client...
call gradlew.bat :core:mod-fabric-1_21_1:runClient

pause
```

## 체크리스트

빌드 후 적용이 안될 때:

- [ ] 빌드가 성공했는가? (`BUILD SUCCESSFUL` 메시지 확인)
- [ ] JAR 파일이 생성되었는가? (`build/libs` 폴더 확인)
- [ ] 게임/서버를 **완전히** 종료했는가?
- [ ] 이전 JAR 파일을 삭제했는가?
- [ ] 새 JAR 파일을 올바른 `mods` 폴더에 복사했는가?
- [ ] 게임/서버를 **재시작**했는가?
- [ ] 로그에서 모드 로딩 메시지를 확인했는가?

## 로그 확인

게임 시작 시 다음 로그를 확인하세요:

```
[BuildPali] Loading aliases from: ...
[BuildPali] Loaded aliases. Total count: X
[BuildPali] Alias names: [...]
```

이 로그가 보이면 모드가 정상적으로 로드된 것입니다.

## 트러블슈팅

### "Unknown command" 에러가 계속될 때

1. **로그 확인**
   ```
   core\mod-fabric-1_21_1\run\logs\latest.log
   ```
   
2. **모드 로딩 확인**
   - 로그에서 "BuildPali Core Initializing" 메시지 확인
   - 없으면 모드가 로드되지 않은 것

3. **Fabric API 확인**
   - BuildPali는 Fabric API가 필요합니다
   - `mods` 폴더에 `fabric-api-xxx.jar` 파일이 있는지 확인

4. **버전 호환성**
   - Minecraft 1.21.1 버전인지 확인
   - Fabric Loader 버전이 호환되는지 확인

### JAR 파일이 복사되지 않을 때

```powershell
# 파일 존재 확인
Test-Path "core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-0.0.1-SNAPSHOT.jar"

# 권한 문제 시 관리자 권한으로 실행
Start-Process powershell -Verb RunAs
```

## 정상 작동 확인

모든 명령어가 작동하는지 테스트:

```
# 1. Set 명령어
/bp edit set stone
/bp edit set 50%oak_log,50%stone

# 2. 별칭 생성
/bp sys alias add test bp shape sphere stone 10

# 3. 별칭 실행
/bp test

# 4. 별칭 목록
/bp sys alias list

# 5. 관리자 기능 (OP인 경우)
/op YourName
/bp sys alias listall
(모든 별칭이 소유자 정보와 함께 표시되어야 함)
```

## 개발 중 빠른 테스트

개발하면서 자주 테스트할 때:

```powershell
# 한 번에 빌드 + 실행
.\gradlew.bat :core:mod-fabric-1_21_1:build -x test && `
.\gradlew.bat :core:mod-fabric-1_21_1:runClient
```

또는 별도 터미널에서:
```powershell
# 터미널 1: 자동 빌드 (파일 변경 감지)
.\gradlew.bat :core:mod-fabric-1_21_1:build -x test --continuous

# 터미널 2: 게임 실행
.\gradlew.bat :core:mod-fabric-1_21_1:runClient
```

## 결론

**가장 간단한 방법:**
1. 게임/서버 종료
2. `.\gradlew.bat :core:mod-fabric-1_21_1:runClient` 실행
3. 자동으로 최신 빌드 적용됨!

이제 모든 기능이 정상 작동할 것입니다! 🎉

